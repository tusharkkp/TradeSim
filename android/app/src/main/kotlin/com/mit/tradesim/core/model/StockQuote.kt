package com.mit.tradesim.core.model

import kotlinx.serialization.Serializable

@Serializable
data class StockQuote(
    val symbol: String,
    val price: Double,
    val change: Double = 0.0,
    val change_percent: Double = 0.0,
    val volume: Long? = null,
    val timestamp: Long = System.currentTimeMillis()
)
