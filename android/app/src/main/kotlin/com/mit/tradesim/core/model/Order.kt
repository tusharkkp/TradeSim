package com.mit.tradesim.core.model

import kotlinx.serialization.Serializable

@Serializable
data class Order(
    val id: String,
    val symbol: String,
    val side: String,
    val order_type: String,
    val status: String,
    val quantity: Double,
    val target_price: Double? = null,
    val executed_price: Double? = null,
    val executed_quantity: Double = 0.0,
    val created_at: String = "",
    val executed_at: String? = null
)
