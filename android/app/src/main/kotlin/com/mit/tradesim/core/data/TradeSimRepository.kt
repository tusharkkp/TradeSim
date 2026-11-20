package com.mit.tradesim.core.data

import com.mit.tradesim.core.database.TradeSimDatabase
import com.mit.tradesim.core.database.entity.AccountEntity
import com.mit.tradesim.core.database.entity.OrderEntity
import com.mit.tradesim.core.database.entity.PositionEntity
import com.mit.tradesim.core.database.entity.QuoteEntity
import com.mit.tradesim.core.model.Order
import com.mit.tradesim.core.model.Portfolio
import com.mit.tradesim.core.model.StockQuote
import com.mit.tradesim.core.network.ApiClient
import com.mit.tradesim.core.network.StockSearchResultItem
import com.mit.tradesim.core.network.WebSocketManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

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
    private val database: TradeSimDatabase? = null
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _quotes = MutableStateFlow<Map<String, StockQuote>>(emptyMap())
    val quotes: StateFlow<Map<String, StockQuote>> = _quotes.asStateFlow()

    private val _portfolio = MutableStateFlow<Portfolio?>(null)
    val portfolio: StateFlow<Portfolio?> = _portfolio.asStateFlow()

    private val _orders = MutableStateFlow<List<Order>>(emptyList())
    val orders: StateFlow<List<Order>> = _orders.asStateFlow()

    private val _serverAvailable = MutableStateFlow(false)
    val serverAvailable: StateFlow<Boolean> = _serverAvailable.asStateFlow()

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
                        total_portfolio_value = cachedAccount?.total_portfolio_value ?: 100000.0,
                        day_pnl = cachedAccount?.day_pnl ?: 0.0,
                        day_pnl_percent = cachedAccount?.day_pnl_percent ?: 0.0,
                        positions = cachedPositions.map { it.toDomainModel() }
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun start() {
        scope.launch {
            checkServer()
            refreshPortfolio()
            refreshOrders()
            webSocketManager.connect()
            // Subscribe to full 45+ stock catalog
            webSocketManager.subscribe(DEFAULT_WATCHLIST_SYMBOLS)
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
                        total_portfolio_value = p.total_portfolio_value,
                        day_pnl = p.day_pnl,
                        day_pnl_percent = p.day_pnl_percent
                    )
                )
            }
        }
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
        }
        return result
    }

    suspend fun cancelOrder(orderId: String): Result<Order> {
        val result = apiClient.cancelOrder(orderId)
        if (result.isSuccess) {
            refreshOrders()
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
        val newTotal = current.cash_balance + newEquity
        val newDayPnl = newTotal - 100000.0
        val newDayPnlPct = (newDayPnl / 100000.0) * 100

        _portfolio.value = current.copy(
            equity_value = newEquity,
            total_portfolio_value = newTotal,
            day_pnl = newDayPnl,
            day_pnl_percent = newDayPnlPct,
            positions = updatedPositions
        )
    }
}
