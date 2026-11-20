package com.mit.tradesim.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mit.tradesim.core.model.Order

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey val id: String,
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
) {
    fun toDomainModel(): Order = Order(
        id = id,
        symbol = symbol,
        side = side,
        order_type = order_type,
        status = status,
        quantity = quantity,
        target_price = target_price,
        executed_price = executed_price,
        executed_quantity = executed_quantity,
        created_at = created_at,
        executed_at = executed_at
    )

    companion object {
        fun fromDomainModel(o: Order): OrderEntity = OrderEntity(
            id = o.id,
            symbol = o.symbol,
            side = o.side,
            order_type = o.order_type,
            status = o.status,
            quantity = o.quantity,
            target_price = o.target_price,
            executed_price = o.executed_price,
            executed_quantity = o.executed_quantity,
            created_at = o.created_at,
            executed_at = o.executed_at
        )
    }
}
