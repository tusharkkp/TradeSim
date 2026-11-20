package com.mit.tradesim.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mit.tradesim.core.model.StockQuote

@Entity(tableName = "quotes")
data class QuoteEntity(
    @PrimaryKey val symbol: String,
    val price: Double,
    val change: Double = 0.0,
    val change_percent: Double = 0.0,
    val volume: Long? = null,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toDomainModel(): StockQuote = StockQuote(
        symbol = symbol,
        price = price,
        change = change,
        change_percent = change_percent,
        volume = volume,
        timestamp = timestamp
    )

    companion object {
        fun fromDomainModel(q: StockQuote): QuoteEntity = QuoteEntity(
            symbol = q.symbol.uppercase(),
            price = q.price,
            change = q.change,
            change_percent = q.change_percent,
            volume = q.volume,
            timestamp = q.timestamp
        )
    }
}
