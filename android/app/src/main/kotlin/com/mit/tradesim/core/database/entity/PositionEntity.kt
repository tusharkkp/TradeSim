package com.mit.tradesim.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mit.tradesim.core.model.Position

@Entity(tableName = "positions")
data class PositionEntity(
    @PrimaryKey val symbol: String,
    val id: String = "",
    val shares: Double,
    val average_entry_price: Double,
    val current_price: Double? = null,
    val market_value: Double? = null,
    val unrealized_pnl: Double? = null,
    val unrealized_pnl_percent: Double? = null
) {
    fun toDomainModel(): Position = Position(
        id = if (id.isNotBlank()) id else symbol,
        symbol = symbol,
        shares = shares,
        average_entry_price = average_entry_price,
        current_price = current_price,
        market_value = market_value,
        unrealized_pnl = unrealized_pnl,
        unrealized_pnl_percent = unrealized_pnl_percent
    )

    companion object {
        fun fromDomainModel(p: Position): PositionEntity = PositionEntity(
            symbol = p.symbol.uppercase(),
            id = p.id,
            shares = p.shares,
            average_entry_price = p.average_entry_price,
            current_price = p.current_price,
            market_value = p.market_value,
            unrealized_pnl = p.unrealized_pnl,
            unrealized_pnl_percent = p.unrealized_pnl_percent
        )
    }
}
