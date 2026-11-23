from typing import List, Optional, Dict
from pydantic import BaseModel, Field
import time


class TradeSetup(BaseModel):
    symbol: str
    company_name: str
    action: str = Field(..., description="BUY, SELL, or HOLD")
    current_price: float
    entry_min: float
    entry_max: float
    target_price: float
    stop_loss: float
    risk_reward_ratio: str
    ml_win_probability: float = Field(..., description="Probability between 0.0 and 100.0%")
    confidence_score: int = Field(..., description="Score out of 100")
    time_horizon: str = "Swing (1-3 Weeks)"
    rsi: float
    macd_signal: str
    trend: str
    fifty_two_week_low: float = 0.0
    fifty_two_week_high: float = 0.0
    volume_surge_ratio: float = 1.0
    support_level: float = 0.0
    resistance_level: float = 0.0
    bullish_indicator_count: int = 2
    total_indicator_count: int = 4
    key_catalysts: List[str] = Field(default_factory=list)
    risk_factors: List[str] = Field(default_factory=list)


class AIPositionContext(BaseModel):
    symbol: str
    shares: float
    average_price: float
    current_price: float
    pnl: float
    pnl_percent: float


class AIPortfolioContext(BaseModel):
    cash_balance: float
    equity_value: float
    total_value: float
    day_pnl: float
    day_pnl_percent: float
    positions: List[AIPositionContext] = Field(default_factory=list)


class AIChatRequest(BaseModel):
    message: str
    active_symbol: Optional[str] = None
    history: Optional[List[Dict[str, str]]] = None
    portfolio_context: Optional[AIPortfolioContext] = None


class AIChatResponse(BaseModel):
    reply: str
    trade_setup: Optional[TradeSetup] = None
    suggested_chips: List[str] = Field(default_factory=list)
    timestamp: int = Field(default_factory=lambda: int(time.time() * 1000))
