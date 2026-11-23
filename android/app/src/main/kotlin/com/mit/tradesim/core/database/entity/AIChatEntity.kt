package com.mit.tradesim.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mit.tradesim.core.model.ChatMessageUI
import com.mit.tradesim.core.model.TradeSetup
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "ai_chat_messages")
data class AIChatEntity(
    @PrimaryKey
    val id: String,
    val sessionId: String = "default",
    val sender: String, // "USER" or "AI"
    val text: String,
    val tradeSetupJson: String? = null,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toDomainModel(json: Json): ChatMessageUI {
        val setup = tradeSetupJson?.let {
            try {
                json.decodeFromString<TradeSetup>(it)
            } catch (e: Exception) {
                null
            }
        }
        return ChatMessageUI(
            id = id,
            sessionId = sessionId,
            sender = if (sender == "USER") ChatMessageUI.SenderType.USER else ChatMessageUI.SenderType.AI,
            text = text,
            tradeSetup = setup,
            timestamp = timestamp
        )
    }

    companion object {
        fun fromDomainModel(model: ChatMessageUI, json: Json): AIChatEntity {
            val setupJson = model.tradeSetup?.let {
                try {
                    json.encodeToString(it)
                } catch (e: Exception) {
                    null
                }
            }
            return AIChatEntity(
                id = model.id,
                sessionId = model.sessionId,
                sender = model.sender.name,
                text = model.text,
                tradeSetupJson = setupJson,
                timestamp = model.timestamp
            )
        }
    }
}
