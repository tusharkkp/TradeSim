package com.mit.tradesim.core.data

import com.mit.tradesim.core.database.TradeSimDatabase
import com.mit.tradesim.core.database.entity.AIChatEntity
import com.mit.tradesim.core.database.entity.AIChatSessionEntity
import com.mit.tradesim.core.database.entity.AccountEntity
import com.mit.tradesim.core.database.entity.NotificationEntity
import com.mit.tradesim.core.database.entity.OrderEntity
import com.mit.tradesim.core.database.entity.PositionEntity
import com.mit.tradesim.core.database.entity.PriceAlertEntity
import com.mit.tradesim.core.database.entity.QuoteEntity
import com.mit.tradesim.core.database.entity.WatchlistEntity
import com.mit.tradesim.core.model.*
import com.mit.tradesim.core.network.ApiClient
import com.mit.tradesim.core.network.StockSearchResultItem
import com.mit.tradesim.core.network.WebSocketManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.Json

val DEFAULT_WATCHLIST_SYMBOLS = listOf(
    "AAPL", "TSLA", "NVDA", "MSFT", "GOOGL", "AMZN", "META",
    "NFLX", "AMD", "INTC", "COIN", "SPY", "QQQ", "JPM", "DIS",
    "BA", "UBER", "PYPL", "BABA", "ORCL", "PLTR", "CRM", "WMT",
    "V", "MA", "COST", "BRK.B", "JNJ", "XOM", "NKE", "SBUX",
    "ADBE", "SPOT", "SNAP", "IBM", "QCOM", "CSCO", "TXN", "AVGO",
    "RIVN", "ARM", "CRWD", "PANW", "SMCI"
)

class TradeSimRepository(
    private val apiClient: ApiClient = ApiClient(),
    val webSocketManager: WebSocketManager = WebSocketManager(),
    val database: TradeSimDatabase? = null
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _quotes = MutableStateFlow<Map<String, StockQuote>>(emptyMap())
    val quotes: StateFlow<Map<String, StockQuote>> = _quotes.asStateFlow()

    private val _portfolio = MutableStateFlow<Portfolio?>(null)
    val portfolio: StateFlow<Portfolio?> = _portfolio.asStateFlow()

    private val _orders = MutableStateFlow<List<Order>>(emptyList())
    val orders: StateFlow<List<Order>> = _orders.asStateFlow()

    private val _watchlistSymbols = MutableStateFlow<Set<String>>(emptySet())
    val watchlistSymbols: StateFlow<Set<String>> = _watchlistSymbols.asStateFlow()

    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    private val _unreadNotificationCount = MutableStateFlow(0)
    val unreadNotificationCount: StateFlow<Int> = _unreadNotificationCount.asStateFlow()

    private val _alerts = MutableStateFlow<List<PriceAlert>>(emptyList())
    val alerts: StateFlow<List<PriceAlert>> = _alerts.asStateFlow()

    private val _notificationEvents = MutableSharedFlow<AppNotification>(extraBufferCapacity = 20)
    val notificationEvents: SharedFlow<AppNotification> = _notificationEvents.asSharedFlow()

    private val _serverAvailable = MutableStateFlow(false)
    val serverAvailable: StateFlow<Boolean> = _serverAvailable.asStateFlow()

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = true }

    private val defaultWelcomeMessage = ChatMessageUI(
        sender = ChatMessageUI.SenderType.AI,
        text = "Welcome to Trade AI. I am your quantitative algorithmic advisor powered by high-speed Groq inference and machine learning models.\n\nAsk for trade setups, dynamic Stop Loss & Target Profit levels, risk-to-reward ratios, or overall portfolio risk analysis.",
        timestamp = System.currentTimeMillis()
    )

    private val _currentSessionId = MutableStateFlow<String>("default")
    val currentSessionId: StateFlow<String> = _currentSessionId.asStateFlow()

    private val _aiSessions = MutableStateFlow<List<AIChatSessionEntity>>(emptyList())
    val aiSessions: StateFlow<List<AIChatSessionEntity>> = _aiSessions.asStateFlow()

    private val _aiChatMessages = MutableStateFlow<List<ChatMessageUI>>(listOf(defaultWelcomeMessage))
    val aiChatMessages: StateFlow<List<ChatMessageUI>> = _aiChatMessages.asStateFlow()

    private val _aiSuggestionChips = MutableStateFlow<List<String>>(
        listOf(
            "Analyze AAPL Setup",
            "NVDA Buy or Sell?",
            "TSLA Stop-Loss & Target",
            "MSFT Swing Trade",
            "Explain ATR Stop Loss"
        )
    )
    val aiSuggestionChips: StateFlow<List<String>> = _aiSuggestionChips.asStateFlow()

    init {
        // 1. Immediately load local Room database cache for instant offline view
        scope.launch {
            loadRoomCache()
        }

        // 2. Listen for real-time price ticks from WebSocket and persist to Room
        scope.launch {
            webSocketManager.ticksFlow.collect { quote ->
                _quotes.update { current ->
                    current + (quote.symbol.uppercase() to quote)
                }
                // Dynamically update portfolio valuation with live tick
                recalculatePortfolioValuation(quote)

                // Cache quote to Room in background
                database?.quoteDao()?.upsertQuote(QuoteEntity.fromDomainModel(quote))
            }
        }
    }

    private suspend fun loadRoomCache() {
        database?.let { db ->
            try {
                val cachedQuotes = db.quoteDao().getAllQuotesOnce()
                if (cachedQuotes.isNotEmpty()) {
                    _quotes.update { current ->
                        current + cachedQuotes.associate { it.symbol to it.toDomainModel() }
                    }
                }

                val cachedOrders = db.orderDao().getAllOrdersOnce()
                if (cachedOrders.isNotEmpty()) {
                    _orders.value = cachedOrders.map { it.toDomainModel() }
                }

                val cachedPositions = db.positionDao().getAllPositionsOnce()
                val cachedAccount = db.accountDao().getAccount()
                if (cachedAccount != null || cachedPositions.isNotEmpty()) {
                    _portfolio.value = Portfolio(
                        account_id = "default",
                        cash_balance = cachedAccount?.cash_balance ?: 100000.0,
                        equity_value = cachedAccount?.equity_value ?: 0.0,
                        invested_value = cachedAccount?.invested_value ?: 0.0,
                        total_portfolio_value = cachedAccount?.total_portfolio_value ?: 0.0,
                        day_pnl = cachedAccount?.day_pnl ?: 0.0,
                        day_pnl_percent = cachedAccount?.day_pnl_percent ?: 0.0,
                        positions = cachedPositions.map { it.toDomainModel() }
                    )
                }

                val cachedWatchlist = db.watchlistDao().getAllWatchlistSymbols()
                if (cachedWatchlist.isNotEmpty()) {
                    _watchlistSymbols.value = cachedWatchlist.map { it.uppercase() }.toSet()
                }

                val cachedNotifs = db.notificationDao().getAllNotifications()
                if (cachedNotifs.isNotEmpty()) {
                    _notifications.value = cachedNotifs.map { it.toDomainModel() }
                    _unreadNotificationCount.value = cachedNotifs.count { !it.is_read }
                }

                val cachedAlerts = db.priceAlertDao().getAllAlerts()
                if (cachedAlerts.isNotEmpty()) {
                    _alerts.value = cachedAlerts.map { it.toDomainModel() }
                }

                val cachedSessions = db.aiChatSessionDao().getAllSessions()
                if (cachedSessions.isNotEmpty()) {
                    _aiSessions.value = cachedSessions
                    val activeId = cachedSessions.first().id
                    _currentSessionId.value = activeId
                    val cachedChat = db.aiChatDao().getMessagesForSession(activeId)
                    if (cachedChat.isNotEmpty()) {
                        _aiChatMessages.value = cachedChat.map { it.toDomainModel(json) }
                    } else {
                        _aiChatMessages.value = listOf(defaultWelcomeMessage.copy(sessionId = activeId))
                    }
                } else {
                    val initialSession = AIChatSessionEntity(
                        id = "default",
                        title = "New Analysis",
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis()
                    )
                    _aiSessions.value = listOf(initialSession)
                    _currentSessionId.value = "default"
                    db.aiChatSessionDao().insertSession(initialSession)
                    val cachedChat = db.aiChatDao().getMessagesForSession("default")
                    if (cachedChat.isNotEmpty()) {
                        _aiChatMessages.value = cachedChat.map { it.toDomainModel(json) }
                    } else {
                        _aiChatMessages.value = listOf(defaultWelcomeMessage.copy(sessionId = "default"))
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun createNewChatSession(initialTitle: String = "New Analysis"): String {
        val newId = java.util.UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val newSession = AIChatSessionEntity(
            id = newId,
            title = initialTitle,
            createdAt = now,
            updatedAt = now
        )
        _aiSessions.update { listOf(newSession) + it }
        _currentSessionId.value = newId
        _aiChatMessages.value = listOf(
            defaultWelcomeMessage.copy(
                id = java.util.UUID.randomUUID().toString(),
                sessionId = newId,
                timestamp = now
            )
        )
        scope.launch {
            database?.aiChatSessionDao()?.insertSession(newSession)
        }
        return newId
    }

    fun switchChatSession(sessionId: String) {
        if (_currentSessionId.value == sessionId) return
        _currentSessionId.value = sessionId
        scope.launch {
            database?.let { db ->
                val cached = db.aiChatDao().getMessagesForSession(sessionId)
                if (cached.isNotEmpty()) {
                    _aiChatMessages.value = cached.map { it.toDomainModel(json) }
                } else {
                    _aiChatMessages.value = listOf(
                        defaultWelcomeMessage.copy(
                            id = java.util.UUID.randomUUID().toString(),
                            sessionId = sessionId
                        )
                    )
                }
            } ?: run {
                _aiChatMessages.value = listOf(
                    defaultWelcomeMessage.copy(
                        id = java.util.UUID.randomUUID().toString(),
                        sessionId = sessionId
                    )
                )
            }
        }
    }

    fun deleteChatSession(sessionId: String) {
        scope.launch {
            database?.let { db ->
                db.aiChatDao().clearMessagesForSession(sessionId)
                db.aiChatSessionDao().deleteSession(sessionId)
            }
            val remaining = _aiSessions.value.filter { it.id != sessionId }
            if (remaining.isEmpty()) {
                val freshId = java.util.UUID.randomUUID().toString()
                val freshSession = AIChatSessionEntity(
                    id = freshId,
                    title = "New Analysis",
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                )
                _aiSessions.value = listOf(freshSession)
                _currentSessionId.value = freshId
                _aiChatMessages.value = listOf(
                    defaultWelcomeMessage.copy(
                        id = java.util.UUID.randomUUID().toString(),
                        sessionId = freshId
                    )
                )
                database?.aiChatSessionDao()?.insertSession(freshSession)
            } else {
                _aiSessions.value = remaining
                if (_currentSessionId.value == sessionId) {
                    switchChatSession(remaining.first().id)
                }
            }
        }
    }

    fun addAIChatMessage(message: ChatMessageUI) {
        val activeSessionId = _currentSessionId.value
        val msgWithSession = if (message.sessionId.isEmpty() || message.sessionId == "default") {
            message.copy(sessionId = activeSessionId)
        } else {
            message
        }
        _aiChatMessages.update { current -> current + msgWithSession }

        scope.launch {
            database?.aiChatDao()?.insertMessage(AIChatEntity.fromDomainModel(msgWithSession, json))

            // Auto-title session if this is the first user prompt
            if (msgWithSession.sender == ChatMessageUI.SenderType.USER) {
                val currentSession = _aiSessions.value.find { it.id == activeSessionId }
                if (currentSession != null && (currentSession.title == "New Analysis" || currentSession.title == "New Chat")) {
                    val newTitle = deriveSessionTitle(msgWithSession.text)
                    val now = System.currentTimeMillis()
                    database?.aiChatSessionDao()?.updateSessionTitle(activeSessionId, newTitle, now)
                    _aiSessions.update { sessions ->
                        sessions.map { if (it.id == activeSessionId) it.copy(title = newTitle, updatedAt = now) else it }
                    }
                }
            }
        }
    }

    private fun deriveSessionTitle(text: String): String {
        val clean = text.trim().replace(Regex("[#*`_]"), "")
        val words = clean.split(Regex("\\s+"))
        return if (words.size <= 4) {
            clean.take(28)
        } else {
            words.take(4).joinToString(" ")
        }
    }

    fun setAISuggestionChips(chips: List<String>) {
        if (chips.isNotEmpty()) {
            _aiSuggestionChips.value = chips
        }
    }

    fun clearAIChatHistory() {
        val activeSessionId = _currentSessionId.value
        _aiChatMessages.value = listOf(
            defaultWelcomeMessage.copy(
                id = java.util.UUID.randomUUID().toString(),
                sessionId = activeSessionId
            )
        )
        scope.launch {
            database?.aiChatDao()?.clearMessagesForSession(activeSessionId)
        }
    }

    fun start() {
        scope.launch {
            checkServer()
            refreshPortfolio()
            refreshOrders()
            refreshWatchlist()
            refreshNotifications()
            refreshAlerts()
            webSocketManager.connect()
            // Subscribe to full 45+ stock catalog
            webSocketManager.subscribe(DEFAULT_WATCHLIST_SYMBOLS)
        }

        // Periodic background poll for live notifications, executed limit orders, and price alert triggers
        scope.launch {
            while (isActive) {
                delay(3000)
                try {
                    refreshNotifications()
                } catch (ignored: Exception) {}
            }
        }
    }


    suspend fun checkServer(): Boolean {
        val isHealthy = apiClient.checkHealth()
        _serverAvailable.value = isHealthy
        return isHealthy
    }

    suspend fun refreshPortfolio() {
        apiClient.getPortfolio().onSuccess { p ->
            _portfolio.value = p
            // Persist portfolio and account to Room
            database?.let { db ->
                db.positionDao().clearPositions()
                db.positionDao().upsertPositions(p.positions.map { PositionEntity.fromDomainModel(it) })
                db.accountDao().upsertAccount(
                    AccountEntity(
                        cash_balance = p.cash_balance,
                        equity_value = p.equity_value,
                        invested_value = p.invested_value,
                        total_portfolio_value = p.total_portfolio_value,
                        day_pnl = p.day_pnl,
                        day_pnl_percent = p.day_pnl_percent
                    )
                )
            }
        }
    }

    suspend fun getPortfolioHistory(timeframe: String = "1D"): List<com.mit.tradesim.core.model.PortfolioHistoryPoint> {
        val res = apiClient.getPortfolioHistory(timeframe)
        return res.getOrDefault(emptyList())
    }

    suspend fun refreshOrders() {
        apiClient.getOrders().onSuccess { list ->
            _orders.value = list
            // Persist orders to Room
            database?.orderDao()?.upsertOrders(list.map { OrderEntity.fromDomainModel(it) })
        }
    }

    suspend fun searchStocks(query: String): List<StockSearchResultItem> {
        val result = apiClient.searchStocks(query)
        val items = result.getOrDefault(emptyList())

        // Ensure newly discovered symbols are subscribed in the WebSocket
        val symbolsToSubscribe = items.map { it.symbol.uppercase() }
        if (symbolsToSubscribe.isNotEmpty()) {
            webSocketManager.subscribe(symbolsToSubscribe)
        }
        return items
    }

    suspend fun fetchQuote(symbol: String): StockQuote? {
        val result = apiClient.getQuote(symbol)
        result.onSuccess { q ->
            _quotes.update { it + (q.symbol.uppercase() to q) }
            database?.quoteDao()?.upsertQuote(QuoteEntity.fromDomainModel(q))
            webSocketManager.subscribe(listOf(q.symbol.uppercase()))
        }
        return result.getOrNull()
    }

    suspend fun getCandles(symbol: String, timeframe: String = "1D"): List<com.mit.tradesim.core.model.CandleItem> {
        return apiClient.getCandles(symbol, timeframe).getOrDefault(emptyList())
    }

    suspend fun placeOrder(
        symbol: String,
        side: String,
        orderType: String = "MARKET",
        quantity: Double,
        targetPrice: Double? = null
    ): Result<Order> {
        val result = apiClient.placeOrder(symbol, side, orderType, quantity, targetPrice)
        if (result.isSuccess) {
            refreshPortfolio()
            refreshOrders()
            refreshNotifications()
        }
        return result
    }

    suspend fun cancelOrder(orderId: String): Result<Order> {
        val result = apiClient.cancelOrder(orderId)
        if (result.isSuccess) {
            refreshOrders()
            refreshNotifications()
        }
        return result
    }

    suspend fun resetAccount(): Result<Boolean> {
        val result = apiClient.resetAccount()
        if (result.isSuccess) {
            refreshPortfolio()
            refreshOrders()
        }
        return result
    }

    // Watchlist
    suspend fun refreshWatchlist() {
        apiClient.getWatchlist().onSuccess { symbols ->
            val set = symbols.map { it.uppercase() }.toSet()
            _watchlistSymbols.value = set
            database?.watchlistDao()?.let { dao ->
                dao.clear()
                dao.insertAll(symbols.map { WatchlistEntity(it.uppercase()) })
            }
        }
    }

    suspend fun toggleWatchlist(symbol: String): Boolean {
        val sym = symbol.uppercase()
        val current = _watchlistSymbols.value
        val isNowFavorite = !current.contains(sym)
        _watchlistSymbols.value = if (isNowFavorite) current + sym else current - sym

        database?.watchlistDao()?.let { dao ->
            if (isNowFavorite) dao.insert(WatchlistEntity(sym))
            else dao.delete(sym)
        }

        scope.launch {
            apiClient.toggleWatchlist(sym)
        }
        return isNowFavorite
    }

    fun isWatchlisted(symbol: String): Boolean {
        return _watchlistSymbols.value.contains(symbol.uppercase())
    }

    // Notifications
    suspend fun refreshNotifications() {
        apiClient.getNotifications().onSuccess { res ->
            val prevIds = _notifications.value.map { it.id }.toSet()
            val newUnread = res.notifications.filter { !it.is_read && !prevIds.contains(it.id) }

            _notifications.value = res.notifications
            _unreadNotificationCount.value = res.unread_count
            database?.notificationDao()?.let { dao ->
                dao.upsertNotifications(res.notifications.map { NotificationEntity.fromDomainModel(it) })
            }

            for (notif in newUnread) {
                _notificationEvents.tryEmit(notif)
            }
        }
    }

    suspend fun markNotificationAsRead(id: String) {
        _notifications.update { list ->
            list.map { if (it.id == id) it.copy(is_read = true) else it }
        }
        _unreadNotificationCount.update { (it - 1).coerceAtLeast(0) }
        database?.notificationDao()?.markAsRead(id)
        scope.launch {
            apiClient.markNotificationAsRead(id)
        }
    }

    suspend fun markAllNotificationsAsRead() {
        _notifications.update { list -> list.map { it.copy(is_read = true) } }
        _unreadNotificationCount.value = 0
        database?.notificationDao()?.markAllAsRead()
        scope.launch {
            apiClient.markAllNotificationsAsRead()
        }
    }

    // Alerts
    suspend fun refreshAlerts() {
        apiClient.getAlerts().onSuccess { list ->
            _alerts.value = list
            database?.priceAlertDao()?.let { dao ->
                dao.clear()
                dao.upsertAlerts(list.map { PriceAlertEntity.fromDomainModel(it) })
            }
        }
    }

    suspend fun createPriceAlert(symbol: String, targetPrice: Double, condition: String): Result<PriceAlert> {
        val result = apiClient.createAlert(symbol, targetPrice, condition)
        result.onSuccess { alert ->
            _alerts.update { listOf(alert) + it }
            database?.priceAlertDao()?.upsertAlert(PriceAlertEntity.fromDomainModel(alert))
            refreshNotifications()
        }
        return result
    }

    suspend fun deletePriceAlert(alertId: String): Result<Boolean> {
        val result = apiClient.deleteAlert(alertId)
        if (result.isSuccess) {
            _alerts.update { list -> list.filterNot { it.id == alertId } }
            database?.priceAlertDao()?.deleteAlert(alertId)
        }
        return result
    }

    // Screener
    suspend fun fetchScreener(category: String): List<StockQuote> {
        val res = apiClient.getScreener(category)
        val list = res.getOrDefault(emptyList())
        if (list.isNotEmpty()) {
            _quotes.update { current ->
                current + list.associateBy { it.symbol.uppercase() }
            }
            webSocketManager.subscribe(list.map { it.symbol.uppercase() })
        }
        return list
    }

    private fun recalculatePortfolioValuation(quote: StockQuote) {
        val current = _portfolio.value ?: return
        val matchingPos = current.positions.find { it.symbol.equals(quote.symbol, ignoreCase = true) } ?: return

        val updatedPositions = current.positions.map { pos ->
            if (pos.symbol.equals(quote.symbol, ignoreCase = true)) {
                val marketVal = pos.shares * quote.price
                val costBasis = pos.shares * pos.average_entry_price
                val pnl = marketVal - costBasis
                val pnlPct = if (costBasis > 0) (pnl / costBasis) * 100 else 0.0
                pos.copy(
                    current_price = quote.price,
                    market_value = marketVal,
                    unrealized_pnl = pnl,
                    unrealized_pnl_percent = pnlPct
                )
            } else {
                pos
            }
        }

        val newEquity = updatedPositions.sumOf { it.market_value ?: (it.shares * it.average_entry_price) }
        val newInvested = updatedPositions.sumOf { it.shares * it.average_entry_price }
        val newPnl = newEquity - newInvested
        val newPnlPct = if (newInvested > 0) (newPnl / newInvested) * 100 else 0.0

        _portfolio.value = current.copy(
            equity_value = newEquity,
            invested_value = newInvested,
            total_portfolio_value = newEquity,
            day_pnl = newPnl,
            day_pnl_percent = newPnlPct,
            positions = updatedPositions
        )
    }

    // Trade AI Copilot
    suspend fun sendAIChat(request: com.mit.tradesim.core.model.AIChatRequest): Result<com.mit.tradesim.core.model.AIChatResponse> {
        return apiClient.sendAIChat(request)
    }

    suspend fun getAIStockAnalysis(symbol: String): Result<com.mit.tradesim.core.model.TradeSetup> {
        return apiClient.getAIStockAnalysis(symbol)
    }
}
