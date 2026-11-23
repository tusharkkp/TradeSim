package com.mit.tradesim.core.model

import kotlinx.serialization.Serializable

@Serializable
data class Portfolio(
    val account_id: String = "default",
    val cash_balance: Double,
    val equity_value: Double,
    val invested_value: Double = 0.0,
    val total_portfolio_value: Double,
    val day_pnl: Double,
    val day_pnl_percent: Double,
    val positions: List<Position> = emptyList()
)

@Serializable
data class PortfolioHistoryPoint(
    val timestamp: Long,
    val equity_value: Double,
    val invested_value: Double,
    val pnl: Double,
    val pnl_percent: Double
)

@Serializable
data class PortfolioHistoryResponse(
    val timeframe: String,
    val points: List<PortfolioHistoryPoint> = emptyList()
)
