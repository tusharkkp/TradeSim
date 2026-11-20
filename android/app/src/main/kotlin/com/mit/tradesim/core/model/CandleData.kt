package com.mit.tradesim.core.model

import kotlinx.serialization.Serializable

@Serializable
data class CandleItem(
    val timestamp: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Long
)

@Serializable
data class CandlesResponse(
    val symbol: String,
    val timeframe: String,
    val candles: List<CandleItem> = emptyList()
)
