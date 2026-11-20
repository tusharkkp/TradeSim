package com.mit.tradesim.core.data

import com.mit.tradesim.core.model.Order
import com.mit.tradesim.core.model.Portfolio
import com.mit.tradesim.core.model.Position
import com.mit.tradesim.core.model.StockQuote
import com.mit.tradesim.core.network.ApiClient
import com.mit.tradesim.core.network.WebSocketManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class TradeSimRepository(
    private val apiClient: ApiClient = ApiClient(),
    val webSocketManager: WebSocketManager = WebSocketManager()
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
        // 1. Listen for real-time price ticks from WebSocket
        scope.launch {
            webSocketManager.ticksFlow.collect { quote ->
                _quotes.update { current ->
                    current + (quote.symbol.uppercase() to quote)
                }
                // Dynamically update portfolio valuation with live tick
                recalculatePortfolioValuation(quote)
            }
        }
    }

    fun start() {
        scope.launch {
            checkServer()
            refreshPortfolio()
            refreshOrders()
            webSocketManager.connect()
            // Default watchlist subscription
            webSocketManager.subscribe(listOf("AAPL", "TSLA", "NVDA", "MSFT", "GOOGL", "AMZN", "META"))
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
        }
    }

    suspend fun refreshOrders() {
        apiClient.getOrders().onSuccess { list ->
            _orders.value = list
        }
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
