package com.mit.tradesim.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: Int = 1,
    val cash_balance: Double = 100000.0,
    val equity_value: Double = 0.0,
    val invested_value: Double = 0.0,
    val total_portfolio_value: Double = 0.0,
    val day_pnl: Double = 0.0,
    val day_pnl_percent: Double = 0.0
)
