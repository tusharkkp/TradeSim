package com.mit.tradesim.core.database.dao

import androidx.room.*
import com.mit.tradesim.core.database.entity.PositionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PositionDao {
    @Query("SELECT * FROM positions")
    fun getAllPositions(): Flow<List<PositionEntity>>

    @Query("SELECT * FROM positions")
    suspend fun getAllPositionsOnce(): List<PositionEntity>

    @Upsert
    suspend fun upsertPositions(positions: List<PositionEntity>)

    @Query("DELETE FROM positions")
    suspend fun clearPositions()
}
