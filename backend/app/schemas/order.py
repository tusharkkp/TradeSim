import uuid
from decimal import Decimal
from datetime import datetime
from typing import Optional
from pydantic import BaseModel, Field, ConfigDict


class OrderCreateRequest(BaseModel):
    symbol: str = Field(..., min_length=1, max_length=16, description="Stock ticker (e.g. AAPL)")
    side: str = Field(..., pattern="^(BUY|SELL)$", description="BUY or SELL")
    order_type: str = Field(..., pattern="^(MARKET|LIMIT|STOP_LOSS|TAKE_PROFIT)$")
    quantity: Decimal = Field(..., gt=0, description="Number of shares (supports fractional)")
    target_price: Optional[Decimal] = Field(None, gt=0, description="Target price for Limit/Stop orders")
    idempotency_key: Optional[str] = Field(None, max_length=64, description="Unique client request ID")


class OrderResponse(BaseModel):
    id: uuid.UUID
    account_id: uuid.UUID
    symbol: str
    side: str
    order_type: str
    status: str
    quantity: Decimal
    target_price: Optional[Decimal] = None
    executed_price: Optional[Decimal] = None
    executed_quantity: Decimal
    created_at: datetime
    executed_at: Optional[datetime] = None

    model_config = ConfigDict(from_attributes=True)
