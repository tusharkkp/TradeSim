package com.mit.tradesim.core.model

import kotlinx.serialization.Serializable

@Serializable
data class Position(
    val id: String,
    val symbol: String,
    val shares: Double,
    val average_entry_price: Double,
    val current_price: Double? = null,
    val market_value: Double? = null,
    val unrealized_pnl: Double? = null,
    val unrealized_pnl_percent: Double? = null,
    val updated_at: String = ""
)
