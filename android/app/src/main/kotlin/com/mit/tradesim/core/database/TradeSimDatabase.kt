package com.mit.tradesim.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.mit.tradesim.core.database.dao.AccountDao
import com.mit.tradesim.core.database.dao.OrderDao
import com.mit.tradesim.core.database.dao.PositionDao
import com.mit.tradesim.core.database.dao.QuoteDao
import com.mit.tradesim.core.database.entity.AccountEntity
import com.mit.tradesim.core.database.entity.OrderEntity
import com.mit.tradesim.core.database.entity.PositionEntity
import com.mit.tradesim.core.database.entity.QuoteEntity

@Database(
    entities = [QuoteEntity::class, PositionEntity::class, OrderEntity::class, AccountEntity::class],
    version = 1,
    exportSchema = false
)
abstract class TradeSimDatabase : RoomDatabase() {
    abstract fun quoteDao(): QuoteDao
    abstract fun positionDao(): PositionDao
    abstract fun orderDao(): OrderDao
    abstract fun accountDao(): AccountDao

    companion object {
        @Volatile
        private var INSTANCE: TradeSimDatabase? = null

        fun getInstance(context: Context): TradeSimDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    TradeSimDatabase::class.java,
                    "tradesim_local.db"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
