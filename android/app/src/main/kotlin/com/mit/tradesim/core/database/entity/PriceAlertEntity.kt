package com.mit.tradesim.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mit.tradesim.core.model.PriceAlert

@Entity(tableName = "price_alerts")
data class PriceAlertEntity(
    @PrimaryKey val id: String,
    val symbol: String,
    val target_price: Double,
    val condition: String,
    val is_triggered: Boolean,
    val triggered_at: String? = null,
    val created_at: String? = null
) {
    fun toDomainModel(): PriceAlert = PriceAlert(
        id = id,
        symbol = symbol,
        target_price = target_price,
        condition = condition,
        is_triggered = is_triggered,
        triggered_at = triggered_at,
        created_at = created_at
    )

    companion object {
        fun fromDomainModel(alert: PriceAlert): PriceAlertEntity = PriceAlertEntity(
            id = alert.id,
            symbol = alert.symbol,
            target_price = alert.target_price,
            condition = alert.condition,
            is_triggered = alert.is_triggered,
            triggered_at = alert.triggered_at,
            created_at = alert.created_at
        )
    }
}
