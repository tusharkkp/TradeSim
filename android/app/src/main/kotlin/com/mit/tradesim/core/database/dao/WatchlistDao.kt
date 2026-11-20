package com.mit.tradesim.core.database.dao

import androidx.room.*
import com.mit.tradesim.core.database.entity.WatchlistEntity

@Dao
interface WatchlistDao {
    @Query("SELECT symbol FROM watchlist ORDER BY added_at DESC")
    suspend fun getAllWatchlistSymbols(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: WatchlistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<WatchlistEntity>)

    @Query("DELETE FROM watchlist WHERE symbol = :symbol")
    suspend fun delete(symbol: String)

    @Query("SELECT EXISTS(SELECT 1 FROM watchlist WHERE symbol = :symbol)")
    suspend fun isWatchlisted(symbol: String): Boolean

    @Query("DELETE FROM watchlist")
    suspend fun clear()
}
