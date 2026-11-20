package com.mit.tradesim.core.database.dao

import androidx.room.*
import com.mit.tradesim.core.database.entity.OrderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OrderDao {
    @Query("SELECT * FROM orders ORDER BY created_at DESC")
    fun getAllOrders(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders ORDER BY created_at DESC")
    suspend fun getAllOrdersOnce(): List<OrderEntity>

    @Upsert
    suspend fun upsertOrders(orders: List<OrderEntity>)

    @Upsert
    suspend fun upsertOrder(order: OrderEntity)
}
