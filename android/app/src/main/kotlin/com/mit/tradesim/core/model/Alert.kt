package com.mit.tradesim.core.model

import kotlinx.serialization.Serializable

@Serializable
data class PriceAlert(
    val id: String,
    val symbol: String,
    val target_price: Double,
    val condition: String,
    val is_triggered: Boolean = false,
    val triggered_at: String? = null,
    val created_at: String? = null
)

@Serializable
data class AppNotification(
    val id: String,
    val title: String,
    val message: String,
    val notification_type: String = "PRICE_ALERT",
    val symbol: String? = null,
    val is_read: Boolean = false,
    val created_at: String? = null
)

@Serializable
data class NotificationListResponse(
    val notifications: List<AppNotification> = emptyList(),
    val unread_count: Int = 0
)
