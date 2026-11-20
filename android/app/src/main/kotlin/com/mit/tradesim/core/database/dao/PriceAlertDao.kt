package com.mit.tradesim.core.database.dao

import androidx.room.*
import com.mit.tradesim.core.database.entity.PriceAlertEntity

@Dao
interface PriceAlertDao {
    @Query("SELECT * FROM price_alerts ORDER BY id DESC")
    suspend fun getAllAlerts(): List<PriceAlertEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlert(alert: PriceAlertEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlerts(alerts: List<PriceAlertEntity>)

    @Query("DELETE FROM price_alerts WHERE id = :id")
    suspend fun deleteAlert(id: String)

    @Query("DELETE FROM price_alerts")
    suspend fun clear()
}
