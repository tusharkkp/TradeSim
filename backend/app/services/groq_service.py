import re
import asyncio
import logging
from typing import Optional, List, Dict, Tuple
from groq import AsyncGroq
from app.core.config import settings
from app.schemas.ai import AIChatResponse, TradeSetup, AIPortfolioContext
from app.services.quant_engine import generate_trade_setup, TICKER_NAMES

logger = logging.getLogger(__name__)

# Extended dictionary of tickers and company names recognized by Trade AI
POPULAR_TICKERS = {
    "AAPL", "MSFT", "GOOGL", "GOOG", "AMZN", "NVDA", "TSLA", "META",
    "NFLX", "AMD", "INTC", "COIN", "SPY", "QQQ", "JPM", "DIS", "BA",
    "UBER", "PYPL", "BABA", "ORCL", "PLTR", "CRM", "WMT", "V", "MA",
    "COST", "NKE", "SBUX", "ADBE", "SPOT", "SNAP", "IBM", "QCOM",
    "CSCO", "TXN", "AVGO", "RIVN", "ARM", "CRWD", "PANW", "SMCI"
}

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
    "coinbase": "COIN",
    "palantir": "PLTR",
    "alibaba": "BABA",
    "uber": "UBER",
    "disney": "DIS",
    "boeing": "BA",
    "oracle": "ORCL",
    "paypal": "PYPL",
    "walmart": "WMT",
    "visa": "V",
    "mastercard": "MA",
    "costco": "COST",
    "nike": "NKE",
    "starbucks": "SBUX",
    "adobe": "ADBE",
    "spotify": "SPOT",
    "snap": "SNAP",
    "snapchat": "SNAP",
    "qualcomm": "QCOM",
    "broadcom": "AVGO",
    "rivian": "RIVN",
    "crowdstrike": "CRWD",
    "salesforce": "CRM",
    "supermicro": "SMCI",
    "cisco": "CSCO",
}

# Stopwords that should never be mistaken for a stock ticker even if capitalized
STOPWORDS = {
    "AI", "CAN", "WHAT", "HOW", "WHY", "WHEN", "WHERE", "WHO", "WHICH",
    "IS", "ARE", "WAS", "WERE", "DO", "DOES", "DID", "WILL", "WOULD",
    "BUY", "SELL", "HOLD", "STOP", "LOSS", "RISK", "TRADE", "TRADING",
    "STOCK", "STOCKS", "SHARE", "SHARES", "MARKET", "PORTFOLIO", "ORDER",
    "ORDERS", "PROFIT", "PNL", "CASH", "CALL", "PUT", "AND", "THE", "FOR",
    "WITH", "FROM", "ABOUT", "TODAY", "YESTERDAY", "TOMORROW", "NEW", "GOOD",
    "BEST", "BAD", "GREAT", "MY", "ME", "YOU", "YOUR", "IT", "ITS", "THIS",
    "THAT", "NOT", "YES", "NO", "HI", "HELLO", "HEY", "THANKS", "THANK"
}


def extract_symbol_from_text(text: str) -> Optional[str]:
    """
    Extracts stock ticker symbol from query only if explicitly present.
    Ignores common English keywords, trading terms, and stopwords.
    """
    # 1. Check for explicit cash tag, e.g. $AAPL, $NVDA, $TSLA
    cash_tags = re.findall(r"\$([A-Za-z]{1,5})\b", text)
    for tag in cash_tags:
        upper_tag = tag.upper()
        if upper_tag not in STOPWORDS:
            return upper_tag

    # 2. Check for company name match (whole word, case-insensitive)
    lower_text = text.lower()
    for name, ticker in NAME_TO_TICKER.items():
        if re.search(rf"\b{re.escape(name)}\b", lower_text):
            return ticker

    # 3. Check for standalone ticker symbol from our catalog
    clean_text = text.upper()
    words = re.findall(r"\b[A-Za-z]{2,5}\b", clean_text)
    for word in words:
        if word in POPULAR_TICKERS and word not in STOPWORDS:
            return word

    return None


def sanitize_ai_text(text: str) -> str:
    """Cleans up non-breaking spaces, unicode quotes/dashes while keeping tables and markdown intact."""
    return (
        text.replace("\u202f", " ")
        .replace("\u00a0", " ")
        .replace("\u2013", "-")
        .replace("\u2014", "-")
        .replace("\u2011", "-")
        .replace("â€“", "-")
        .replace("â€‘", "-")
        .replace("â€¯", " ")
        .strip()
    )


class GroqAdvisorService:
    def __init__(self):
        self.client = AsyncGroq(api_key=settings.GROQ_API_KEY)
        self.model = settings.GROQ_MODEL

    async def get_chat_response(
        self,
        message: str,
        active_symbol: Optional[str] = None,
        history: Optional[List[Dict[str, str]]] = None,
        portfolio_context: Optional[AIPortfolioContext] = None,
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
                logger.error(f"Quant & ML engine error for {target_symbol}: {e}")

        # Construct system instruction based on whether a stock was queried
        if trade_setup:
            system_instruction = (
                "You are Trade AI, an algorithmic trading advisor and senior quantitative analyst for TradeSim. "
                "You provide institutional, highly readable analysis tailored specifically for a mobile app screen.\n"
                "FORMATTING GUIDELINES:\n"
                "1. Decision Table: Always start with a concise Executive Decision Table comparing key factors for instant understanding, for example:\n"
                "   | Factor | Status | Strategic Takeaway |\n"
                "   |---|---|---|\n"
                "   | Trend Structure | Bullish | Above 200 EMA support |\n"
                "   | Momentum (RSI) | Neutral-Bullish | RSI 52 healthy room for upside |\n"
                "   | MACD Alignment | Bullish | Positive histogram expansion |\n"
                "   | Volume Bias | Institutional | Above average 20-day volume |\n"
                f"   | Random Forest ML | {'Favorable' if trade_setup.action == 'BUY' else ('Caution' if trade_setup.action == 'SELL' else 'Neutral')} | {trade_setup.ml_win_probability}% directional win rate |\n"
                "   CRITICAL: Never put asterisks (**) inside table cells or headers.\n"
                "2. Tactical Game Plan: 2-3 concise sentences explaining the entry trigger, stop loss, and profit target strategy.\n"
                "3. Portfolio Tailoring: If user portfolio context is present, recommend specific position sizing or share count based on their available cash balance and risk parameters.\n"
                "4. Invalidation & Risk: 1 sentence on the exact failure level and key risks.\n"
                "5. Be direct, objective, and professional. Never use emojis. Complete all sentences fully."
            )
        else:
            system_instruction = (
                "You are Trade AI, an intelligent trading copilot, financial educator, and quantitative mentor for TradeSim. "
                "You provide clear, objective, and institutional insights tailored for a mobile app screen.\n"
                "GUIDELINES:\n"
                "1. Answer the user's trading concept, risk management, financial theory, or portfolio question directly, thoroughly, and professionally.\n"
                "2. If the user asks about their portfolio, evaluate their current holdings, cash reserve, asset diversification, and risk posture based on their portfolio context.\n"
                "3. Use structured bullet points, clear concise paragraphs, or bold sub-headings for readability on a mobile display.\n"
                "4. Do NOT output a stock decision table or fake trade setup when no specific stock ticker is being analyzed.\n"
                "5. Never use emojis. Maintain an institutional, professional tone."
            )

        messages = [{"role": "system", "content": system_instruction}]

        if history:
            for item in history[-6:]:
                messages.append({"role": item.get("role", "user"), "content": item.get("content", "")})

        user_prompt_content = message

        # Inject portfolio context if available
        portfolio_prompt = ""
        if portfolio_context:
            pos_lines = []
            for p in portfolio_context.positions[:8]:
                pnl_sign = "+" if p.pnl >= 0 else ""
                pos_lines.append(f"  * {p.symbol}: {p.shares:.2f} shares @ avg ${p.average_price:.2f} (LTP: ${p.current_price:.2f}, PnL: {pnl_sign}${p.pnl:.2f})")
            pos_text = "\n".join(pos_lines) if pos_lines else "  * No open equity positions."
            portfolio_prompt = (
                f"\n[User Live Portfolio Context]:\n"
                f"- Available Cash: ${portfolio_context.cash_balance:,.2f}\n"
                f"- Equity Holdings Value: ${portfolio_context.equity_value:,.2f}\n"
                f"- Total Net Worth: ${portfolio_context.total_value:,.2f}\n"
                f"- Day PnL: {portfolio_context.day_pnl:+,.2f} ({portfolio_context.day_pnl_percent:+.2f}%)\n"
                f"- Current Active Positions:\n{pos_text}\n"
                f"TAILORING REQUIREMENT: Ground your trading recommendation in this specific account. "
                f"Specifically recommend an exact position size or share count suitable for their available cash (e.g. risking 2-5% of total capital), "
                f"and advise whether this trade aligns or conflicts with their current portfolio risk exposure."
            )

        if trade_setup:
            quant_context = (
                f"\n[Quantitative & ML Engine Data for {trade_setup.symbol}]:\n"
                f"- Action: {trade_setup.action}\n"
                f"- Current Price: ${trade_setup.current_price:.2f}\n"
                f"- Suggested Entry Zone: ${trade_setup.entry_min:.2f} - ${trade_setup.entry_max:.2f}\n"
                f"- Stop Loss (ATR 1.5): ${trade_setup.stop_loss:.2f}\n"
                f"- Target Price (ATR 3.0): ${trade_setup.target_price:.2f}\n"
                f"- 52-Week Range: ${trade_setup.fifty_two_week_low:.2f} - ${trade_setup.fifty_two_week_high:.2f}\n"
                f"- Volume Surge Ratio: {trade_setup.volume_surge_ratio}x 20-day mean\n"
                f"- Support / Resistance: ${trade_setup.support_level:.2f} / ${trade_setup.resistance_level:.2f}\n"
                f"- Risk-to-Reward Ratio: {trade_setup.risk_reward_ratio}\n"
                f"- ML Directional Win Probability: {trade_setup.ml_win_probability}%\n"
                f"- RSI (14): {trade_setup.rsi}\n"
                f"- MACD Signal: {trade_setup.macd_signal}\n"
                f"- Trend: {trade_setup.trend}\n"
                f"- Indicator Alignment: {trade_setup.bullish_indicator_count}/{trade_setup.total_indicator_count} Bullish\n"
                f"- Key Catalysts: {', '.join(trade_setup.key_catalysts)}\n"
                f"- Key Risks: {', '.join(trade_setup.risk_factors)}\n"
            )
            user_prompt_content = f"{message}\n\n{portfolio_prompt}\n\n{quant_context}\nProvide an executive decision table, personalized position size, and tactical trading plan."
        elif portfolio_prompt:
            user_prompt_content = f"{message}\n\n{portfolio_prompt}\nProvide an institutional analysis considering this portfolio."

        messages.append({"role": "user", "content": user_prompt_content})

        try:
            completion = await self.client.chat.completions.create(
                model=self.model,
                messages=messages,
                max_tokens=1500,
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
