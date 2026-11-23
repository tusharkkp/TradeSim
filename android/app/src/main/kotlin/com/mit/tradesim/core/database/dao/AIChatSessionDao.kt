package com.mit.tradesim.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mit.tradesim.core.database.entity.AIChatSessionEntity

@Dao
interface AIChatSessionDao {
    @Query("SELECT * FROM ai_chat_sessions ORDER BY updatedAt DESC")
    suspend fun getAllSessions(): List<AIChatSessionEntity>

    @Query("SELECT * FROM ai_chat_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: String): AIChatSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: AIChatSessionEntity)

    @Query("UPDATE ai_chat_sessions SET title = :title, updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun updateSessionTitle(sessionId: String, title: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM ai_chat_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: String)

    @Query("DELETE FROM ai_chat_sessions")
    suspend fun clearAllSessions()
}
