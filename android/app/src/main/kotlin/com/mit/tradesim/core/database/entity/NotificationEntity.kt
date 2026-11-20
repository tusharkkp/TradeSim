package com.mit.tradesim.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mit.tradesim.core.model.AppNotification

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val message: String,
    val notification_type: String,
    val symbol: String? = null,
    val is_read: Boolean = false,
    val created_at: String? = null
) {
    fun toDomainModel(): AppNotification = AppNotification(
        id = id,
        title = title,
        message = message,
        notification_type = notification_type,
        symbol = symbol,
        is_read = is_read,
        created_at = created_at
    )

    companion object {
        fun fromDomainModel(n: AppNotification): NotificationEntity = NotificationEntity(
            id = n.id,
            title = n.title,
            message = n.message,
            notification_type = n.notification_type,
            symbol = n.symbol,
            is_read = n.is_read,
            created_at = n.created_at
        )
    }
}
