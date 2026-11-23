import uuid
from decimal import Decimal
from datetime import datetime
from typing import List, Optional
from pydantic import BaseModel, ConfigDict


class PositionResponse(BaseModel):
    id: uuid.UUID
    symbol: str
    shares: Decimal
    average_entry_price: Decimal
    current_price: Optional[Decimal] = None
    market_value: Optional[Decimal] = None
    unrealized_pnl: Optional[Decimal] = None
    unrealized_pnl_percent: Optional[Decimal] = None
    updated_at: datetime

    model_config = ConfigDict(from_attributes=True)


class AccountResponse(BaseModel):
    id: uuid.UUID
    cash_balance: Decimal
    currency: str
    status: str
    created_at: datetime

    model_config = ConfigDict(from_attributes=True)


class PortfolioSummaryResponse(BaseModel):
    account_id: uuid.UUID
    cash_balance: Decimal
    equity_value: Decimal
    invested_value: Decimal = Decimal("0.0000")
    total_portfolio_value: Decimal
    day_pnl: Decimal
    day_pnl_percent: Decimal
    positions: List[PositionResponse]


class PortfolioHistoryPoint(BaseModel):
    timestamp: int
    equity_value: Decimal
    invested_value: Decimal
    pnl: Decimal
    pnl_percent: Decimal


class PortfolioHistoryResponse(BaseModel):
    timeframe: str
    points: List[PortfolioHistoryPoint]
