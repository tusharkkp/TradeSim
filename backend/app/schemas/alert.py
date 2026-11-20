import uuid
from datetime import datetime
from decimal import Decimal
from typing import Optional, List
from pydantic import BaseModel, Field, ConfigDict


class PriceAlertCreateRequest(BaseModel):
    symbol: str = Field(..., min_length=1, max_length=16, description="Stock ticker (e.g. TSLA)")
    target_price: Decimal = Field(..., gt=0, description="Target price trigger")
    condition: str = Field("ABOVE", pattern="^(ABOVE|BELOW)$", description="Trigger when price moves ABOVE or BELOW target")


class PriceAlertResponse(BaseModel):
    id: uuid.UUID
    symbol: str
    target_price: Decimal
    condition: str
    is_triggered: bool
    triggered_at: Optional[datetime] = None
    created_at: datetime

    model_config = ConfigDict(from_attributes=True)


class NotificationResponse(BaseModel):
    id: uuid.UUID
    title: str
    message: str
    notification_type: str
    symbol: Optional[str] = None
    is_read: bool
    created_at: datetime

    model_config = ConfigDict(from_attributes=True)


class NotificationListResponse(BaseModel):
    notifications: List[NotificationResponse]
    unread_count: int
