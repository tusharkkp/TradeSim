package com.mit.tradesim.core.model

import kotlinx.serialization.Serializable

@Serializable
data class Portfolio(
    val account_id: String = "default",
    val cash_balance: Double,
    val equity_value: Double,
    val total_portfolio_value: Double,
    val day_pnl: Double,
    val day_pnl_percent: Double,
    val positions: List<Position> = emptyList()
)
