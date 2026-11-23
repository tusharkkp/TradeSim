package com.mit.tradesim.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.mit.tradesim.core.database.dao.AIChatDao
import com.mit.tradesim.core.database.dao.AIChatSessionDao
import com.mit.tradesim.core.database.dao.AccountDao
import com.mit.tradesim.core.database.dao.NotificationDao
import com.mit.tradesim.core.database.dao.OrderDao
import com.mit.tradesim.core.database.dao.PositionDao
import com.mit.tradesim.core.database.dao.PriceAlertDao
import com.mit.tradesim.core.database.dao.QuoteDao
import com.mit.tradesim.core.database.dao.WatchlistDao
import com.mit.tradesim.core.database.entity.AIChatEntity
import com.mit.tradesim.core.database.entity.AIChatSessionEntity
import com.mit.tradesim.core.database.entity.AccountEntity
import com.mit.tradesim.core.database.entity.NotificationEntity
import com.mit.tradesim.core.database.entity.OrderEntity
import com.mit.tradesim.core.database.entity.PositionEntity
import com.mit.tradesim.core.database.entity.PriceAlertEntity
import com.mit.tradesim.core.database.entity.QuoteEntity
import com.mit.tradesim.core.database.entity.WatchlistEntity

@Database(
    entities = [
        QuoteEntity::class,
        PositionEntity::class,
        OrderEntity::class,
        AccountEntity::class,
        WatchlistEntity::class,
        PriceAlertEntity::class,
        NotificationEntity::class,
        AIChatEntity::class,
        AIChatSessionEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class TradeSimDatabase : RoomDatabase() {
    abstract fun quoteDao(): QuoteDao
    abstract fun positionDao(): PositionDao
    abstract fun orderDao(): OrderDao
    abstract fun accountDao(): AccountDao
    abstract fun watchlistDao(): WatchlistDao
    abstract fun priceAlertDao(): PriceAlertDao
    abstract fun notificationDao(): NotificationDao
    abstract fun aiChatDao(): AIChatDao
    abstract fun aiChatSessionDao(): AIChatSessionDao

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
