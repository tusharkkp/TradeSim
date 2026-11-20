from decimal import Decimal
from typing import Optional, List
from pydantic import BaseModel


class StockQuoteResponse(BaseModel):
    symbol: str
    price: Decimal
    change: Decimal
    change_percent: Decimal
    high: Optional[Decimal] = None
    low: Optional[Decimal] = None
    volume: Optional[int] = None
    timestamp: int


class StockSearchResult(BaseModel):
    symbol: str
    description: str
    type: str = "Common Stock"


class StockSearchResponse(BaseModel):
    query: str
    results: List[StockSearchResult]


class CandleItem(BaseModel):
    timestamp: int
    open: Decimal
    high: Decimal
    low: Decimal
    close: Decimal
    volume: int


class CandlesResponse(BaseModel):
    symbol: str
    timeframe: str
    candles: List[CandleItem]
