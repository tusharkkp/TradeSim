package com.mit.tradesim.core.database.dao

import androidx.room.*
import com.mit.tradesim.core.database.entity.QuoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuoteDao {
    @Query("SELECT * FROM quotes")
    fun getAllQuotes(): Flow<List<QuoteEntity>>

    @Query("SELECT * FROM quotes")
    suspend fun getAllQuotesOnce(): List<QuoteEntity>

    @Query("SELECT * FROM quotes WHERE symbol = :symbol LIMIT 1")
    suspend fun getQuote(symbol: String): QuoteEntity?

    @Upsert
    suspend fun upsertQuotes(quotes: List<QuoteEntity>)

    @Upsert
    suspend fun upsertQuote(quote: QuoteEntity)
}
