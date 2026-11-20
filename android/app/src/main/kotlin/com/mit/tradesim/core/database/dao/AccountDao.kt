package com.mit.tradesim.core.database.dao

import androidx.room.*
import com.mit.tradesim.core.database.entity.AccountEntity

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE id = 1 LIMIT 1")
    suspend fun getAccount(): AccountEntity?

    @Upsert
    suspend fun upsertAccount(account: AccountEntity)
}
