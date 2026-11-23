import re
import asyncio
import logging
from typing import Optional, List, Dict, Tuple
from groq import AsyncGroq
from app.core.config import settings
from app.schemas.ai import AIChatResponse, TradeSetup
from app.services.quant_engine import generate_trade_setup, TICKER_NAMES

logger = logging.getLogger(__name__)

# Known ticker symbols to detect in user messages
POPULAR_TICKERS = [
    "AAPL", "MSFT", "GOOGL", "AMZN", "NVDA", "TSLA", "META",
    "NFLX", "AMD", "INTC", "SPY", "QQQ"
]

NAME_TO_TICKER = {
    "apple": "AAPL",
    "microsoft": "MSFT",
    "google": "GOOGL",
    "alphabet": "GOOGL",
    "amazon": "AMZN",
    "nvidia": "NVDA",
    "tesla": "TSLA",
    "meta": "META",
    "facebook": "META",
    "netflix": "NFLX",
    "amd": "AMD",
    "intel": "INTC",
}


def extract_symbol_from_text(text: str) -> Optional[str]:
    """
    Extracts stock ticker symbol from query if present.
    """
    clean_text = text.upper()
    # Check for direct ticker matches ($AAPL or AAPL)
    words = re.findall(r"\b[A-Z]{2,5}\b", clean_text)
    for word in words:
        if word in POPULAR_TICKERS:
            return word

    # Check for company names
    lower_text = text.lower()
    for name, ticker in NAME_TO_TICKER.items():
        if re.search(rf"\b{name}\b", lower_text):
            return ticker

    return None


def sanitize_ai_text(text: str) -> str:
    """Cleans up non-breaking spaces, unicode quotes/dashes, and table markup."""
    cleaned = (
        text.replace("\u202f", " ")
        .replace("\u00a0", " ")
        .replace("\u2013", "-")
        .replace("\u2014", "-")
        .replace("\u2011", "-")
        .replace("â€“", "-")
        .replace("â€‘", "-")
        .replace("â€¯", " ")
    )
    # Filter out raw markdown table lines
    lines = [
        line for line in cleaned.splitlines()
        if not (line.strip().startswith("|") and line.strip().endswith("|"))
        and not line.strip().startswith("---")
        and not line.strip().startswith("===")
    ]
    return "\n".join(lines).strip()


class GroqAdvisorService:
    def __init__(self):
        self.client = AsyncGroq(api_key=settings.GROQ_API_KEY)
        self.model = settings.GROQ_MODEL

    async def get_chat_response(
        self,
        message: str,
        active_symbol: Optional[str] = None,
        history: Optional[List[Dict[str, str]]] = None,
    ) -> AIChatResponse:
        """
        Processes a user trading prompt, runs the Quant & ML pipeline if a stock is referenced,
        and generates an institutional-grade thesis using Groq.
        """
        target_symbol = active_symbol or extract_symbol_from_text(message)
        trade_setup: Optional[TradeSetup] = None

        if target_symbol:
            try:
                trade_setup = await asyncio.to_thread(generate_trade_setup, target_symbol)
            except Exception as e:
                logger.error(f"Quant engine error for {target_symbol}: {e}")

        # Construct messages payload for Groq
        system_instruction = (
            "You are Trade AI, an algorithmic trading advisor and senior quantitative analyst for TradeSim. "
            "You provide institutional, highly readable analysis tailored specifically for a mobile app screen.\n"
            "STRICT FORMATTING RULES:\n"
            "- Never output markdown tables, ASCII borders, or pipe symbols (|).\n"
            "- Never repeat raw tables of numbers (Entry, Target, Stop Loss, Risk-to-Reward) because the mobile screen renders a visual Trade Setup Card right below your response with these exact figures.\n"
            "- Focus your prose on explaining the market thesis in 2 to 3 concise, highly readable paragraphs:\n"
            "  1. Directional Thesis: Explain the bias (Buy/Sell/Hold) based on price action and trend structure.\n"
            "  2. Technical Catalysts: Explain why indicators (EMAs, RSI, MACD, Volume) and the ML win probability support this edge.\n"
            "  3. Risk Assessment: Clearly state the primary risk factor and invalidation level.\n"
            "- Be direct, objective, and professional. Never use emojis."
        )

        messages = [{"role": "system", "content": system_instruction}]

        if history:
            for item in history[-6:]:
                messages.append({"role": item.get("role", "user"), "content": item.get("content", "")})

        user_prompt_content = message
        if trade_setup:
            quant_context = (
                f"\n[Quantitative & ML Engine Data for {trade_setup.symbol}]:\n"
                f"- Action: {trade_setup.action}\n"
                f"- Current Price: ${trade_setup.current_price:.2f}\n"
                f"- Suggested Entry Zone: ${trade_setup.entry_min:.2f} - ${trade_setup.entry_max:.2f}\n"
                f"- Stop Loss (ATR 1.5): ${trade_setup.stop_loss:.2f}\n"
                f"- Target Price (ATR 3.0): ${trade_setup.target_price:.2f}\n"
                f"- Risk-to-Reward Ratio: {trade_setup.risk_reward_ratio}\n"
                f"- ML Directional Win Probability: {trade_setup.ml_win_probability}%\n"
                f"- RSI (14): {trade_setup.rsi}\n"
                f"- MACD Signal: {trade_setup.macd_signal}\n"
                f"- Trend: {trade_setup.trend}\n"
                f"- Key Catalysts: {', '.join(trade_setup.key_catalysts)}\n"
                f"- Key Risks: {', '.join(trade_setup.risk_factors)}\n"
            )
            user_prompt_content = f"{message}\n\n{quant_context}\nExplain this trade setup clearly and concisely."

        messages.append({"role": "user", "content": user_prompt_content})

        try:
            completion = await self.client.chat.completions.create(
                model=self.model,
                messages=messages,
                max_tokens=400,
                temperature=0.3,
            )
            raw_reply = completion.choices[0].message.content or "Analysis could not be generated."
            reply = sanitize_ai_text(raw_reply)
        except Exception as e:
            logger.error(f"Groq completion error: {e}")
            reply = (
                f"Trade AI analysis for {target_symbol or 'market'}: "
                f"The setup shows a {trade_setup.action if trade_setup else 'neutral'} bias with an "
                f"ML win probability of {trade_setup.ml_win_probability if trade_setup else 50.0}%. "
                f"Maintain strict risk parameters."
            )

        # Contextual quick suggestion chips
        if trade_setup:
            suggested_chips = [
                f"Why is {trade_setup.symbol} a {trade_setup.action}?",
                f"Adjust {trade_setup.symbol} Stop Loss",
                f"Compare {trade_setup.symbol} with NVDA",
                "Evaluate Portfolio Risk",
            ]
        else:
            suggested_chips = [
                "Analyze NVDA Setup",
                "AAPL Buy or Sell?",
                "TSLA Stop-Loss & Target",
                "How does ATR calculate Stop Loss?",
            ]

        return AIChatResponse(
            reply=reply.strip(),
            trade_setup=trade_setup,
            suggested_chips=suggested_chips,
        )


groq_advisor = GroqAdvisorService()
