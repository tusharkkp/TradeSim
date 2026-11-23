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
    val risk_factors: List<String> = emptyList(),
    val fifty_two_week_low: Double = 0.0,
    val fifty_two_week_high: Double = 0.0,
    val volume_surge_ratio: Double = 1.0,
    val support_level: Double = 0.0,
    val resistance_level: Double = 0.0,
    val bullish_indicator_count: Int = 2,
    val total_indicator_count: Int = 4
)

@Serializable
data class AIPositionContext(
    val symbol: String,
    val shares: Double,
    val average_price: Double,
    val current_price: Double,
    val pnl: Double,
    val pnl_percent: Double
)

@Serializable
data class AIPortfolioContext(
    val cash_balance: Double,
    val equity_value: Double,
    val total_value: Double,
    val day_pnl: Double,
    val day_pnl_percent: Double,
    val positions: List<AIPositionContext> = emptyList()
)

@Serializable
data class AIChatRequest(
    val message: String,
    val active_symbol: String? = null,
    val history: List<AIChatHistoryItem>? = null,
    val portfolio_context: AIPortfolioContext? = null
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
    val sessionId: String = "default",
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
