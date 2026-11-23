package com.mit.tradesim.core.model

import kotlinx.serialization.Serializable

@Serializable
data class TradeSetup(
    val symbol: String,
    val company_name: String = "",
    val action: String, // BUY, SELL, HOLD
    val current_price: Double,
    val entry_min: Double,
    val entry_max: Double,
    val target_price: Double,
    val stop_loss: Double,
    val risk_reward_ratio: String,
    val ml_win_probability: Double,
    val confidence_score: Int = 80,
    val time_horizon: String = "Swing (1-3 Weeks)",
    val rsi: Double = 50.0,
    val macd_signal: String = "Neutral",
    val trend: String = "Neutral",
    val key_catalysts: List<String> = emptyList(),
    val risk_factors: List<String> = emptyList()
)

@Serializable
data class AIChatRequest(
    val message: String,
    val active_symbol: String? = null,
    val history: List<AIChatHistoryItem>? = null
)

@Serializable
data class AIChatHistoryItem(
    val role: String,
    val content: String
)

@Serializable
data class AIChatResponse(
    val reply: String,
    val trade_setup: TradeSetup? = null,
    val suggested_chips: List<String> = emptyList(),
    val timestamp: Long = System.currentTimeMillis()
)

data class ChatMessageUI(
    val id: String = java.util.UUID.randomUUID().toString(),
    val sender: SenderType,
    val text: String,
    val tradeSetup: TradeSetup? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false
) {
    enum class SenderType {
        USER,
        AI
    }
}
