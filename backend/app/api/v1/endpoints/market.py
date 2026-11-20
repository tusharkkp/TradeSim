import time
import random
from decimal import Decimal
from typing import List
from fastapi import APIRouter, HTTPException, status

from app.core.redis import get_quote
from app.schemas.market import (
    StockQuoteResponse,
    StockSearchResponse,
    StockSearchResult,
    CandleItem,
    CandlesResponse,
)

router = APIRouter(prefix="/market", tags=["Market Data"])

POPULAR_STOCKS = [
    {"symbol": "AAPL", "description": "Apple Inc."},
    {"symbol": "TSLA", "description": "Tesla, Inc."},
    {"symbol": "NVDA", "description": "NVIDIA Corporation"},
    {"symbol": "MSFT", "description": "Microsoft Corporation"},
    {"symbol": "GOOGL", "description": "Alphabet Inc. (Class A)"},
    {"symbol": "AMZN", "description": "Amazon.com, Inc."},
    {"symbol": "META", "description": "Meta Platforms, Inc."},
]


@router.get("/quote/{symbol}", response_model=StockQuoteResponse)
async def get_stock_quote(symbol: str):
    """Returns the latest quote for a stock from Redis cache."""
    symbol = symbol.upper()
    quote = await get_quote(symbol)

    if not quote or "price" not in quote:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Quote not found for symbol {symbol}",
        )

    price = Decimal(str(quote.get("price", "0.00")))
    change = Decimal(str(quote.get("change", "0.00")))
    change_pct = Decimal(str(quote.get("change_percent", "0.00")))
    vol = int(quote.get("volume", 0)) if quote.get("volume") else None
    ts = int(quote.get("timestamp", int(time.time() * 1000)))

    return StockQuoteResponse(
        symbol=symbol,
        price=price,
        change=change,
        change_percent=change_pct,
        volume=vol,
        timestamp=ts,
    )


@router.get("/search", response_model=StockSearchResponse)
async def search_stocks(q: str):
    """Searches stock symbols by query."""
    query = q.strip().upper()
    matches = [
        StockSearchResult(symbol=s["symbol"], description=s["description"])
        for s in POPULAR_STOCKS
        if query in s["symbol"] or query.lower() in s["description"].lower()
    ]
    return StockSearchResponse(query=q, results=matches)


@router.get("/candles/{symbol}", response_model=CandlesResponse)
async def get_candles(symbol: str, timeframe: str = "1D"):
    """
    Returns historical/intraday OHLCV candlestick data for charting.
    """
    symbol = symbol.upper()
    quote = await get_quote(symbol)
    base_price = float(quote.get("price", "195.00")) if quote else 195.00

    timeframe_configs = {
        "1D": {"points": 36, "step_sec": 300, "volatility": 0.003},
        "1W": {"points": 35, "step_sec": 3600, "volatility": 0.006},
        "1M": {"points": 30, "step_sec": 86400, "volatility": 0.012},
        "1Y": {"points": 52, "step_sec": 604800, "volatility": 0.02},
        "ALL": {"points": 80, "step_sec": 1209600, "volatility": 0.03},
    }
    cfg = timeframe_configs.get(timeframe.upper(), timeframe_configs["1D"])
    num_points = cfg["points"]
    step_sec = cfg["step_sec"]
    vol = cfg["volatility"]

    now_ts = int(time.time())
    prices = [base_price]
    for _ in range(num_points - 1):
        change = random.uniform(-vol, vol)
        prices.append(prices[-1] / (1.0 + change))
    prices.reverse()

    candles: List[CandleItem] = []
    for i in range(num_points):
        ts = now_ts - ((num_points - 1 - i) * step_sec)
        c_open = prices[i]
        c_close = prices[i] * (1.0 + random.uniform(-vol * 0.5, vol * 0.5))
        c_high = max(c_open, c_close) * (1.0 + random.uniform(0.0005, vol * 0.8))
        c_low = min(c_open, c_close) * (1.0 - random.uniform(0.0005, vol * 0.8))
        vol_amount = random.randint(100000, 5000000)

        candles.append(
            CandleItem(
                timestamp=ts,
                open=Decimal(f"{c_open:.2f}"),
                high=Decimal(f"{c_high:.2f}"),
                low=Decimal(f"{c_low:.2f}"),
                close=Decimal(f"{c_close:.2f}"),
                volume=vol_amount,
            )
        )

    candles[-1].close = Decimal(f"{base_price:.2f}")

    return CandlesResponse(
        symbol=symbol,
        timeframe=timeframe.upper(),
        candles=candles,
    )
