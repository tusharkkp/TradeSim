import time
import random
from decimal import Decimal
from typing import List
from fastapi import APIRouter, HTTPException, status

from app.core.redis import get_quote, set_quote
from app.services.real_market import get_real_quote, get_real_candles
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
    {"symbol": "GOOGL", "description": "Alphabet Inc. (Google)"},
    {"symbol": "AMZN", "description": "Amazon.com, Inc."},
    {"symbol": "META", "description": "Meta Platforms, Inc."},
    {"symbol": "NFLX", "description": "Netflix, Inc."},
    {"symbol": "AMD", "description": "Advanced Micro Devices"},
    {"symbol": "INTC", "description": "Intel Corporation"},
    {"symbol": "COIN", "description": "Coinbase Global, Inc."},
    {"symbol": "SPY", "description": "SPDR S&P 500 ETF Trust"},
    {"symbol": "QQQ", "description": "Invesco QQQ Trust (Nasdaq 100)"},
    {"symbol": "JPM", "description": "JPMorgan Chase & Co."},
    {"symbol": "DIS", "description": "The Walt Disney Company"},
    {"symbol": "BA", "description": "The Boeing Company"},
    {"symbol": "UBER", "description": "Uber Technologies, Inc."},
    {"symbol": "PYPL", "description": "PayPal Holdings, Inc."},
    {"symbol": "BABA", "description": "Alibaba Group Holding"},
    {"symbol": "ORCL", "description": "Oracle Corporation"},
    {"symbol": "PLTR", "description": "Palantir Technologies Inc."},
    {"symbol": "CRM", "description": "Salesforce, Inc."},
    {"symbol": "WMT", "description": "Walmart Inc."},
    {"symbol": "V", "description": "Visa Inc."},
    {"symbol": "MA", "description": "Mastercard Incorporated"},
    {"symbol": "COST", "description": "Costco Wholesale Corp"},
    {"symbol": "BRK.B", "description": "Berkshire Hathaway Inc."},
    {"symbol": "JNJ", "description": "Johnson & Johnson"},
    {"symbol": "XOM", "description": "Exxon Mobil Corporation"},
    {"symbol": "NKE", "description": "NIKE, Inc."},
    {"symbol": "SBUX", "description": "Starbucks Corporation"},
    {"symbol": "ADBE", "description": "Adobe Inc."},
    {"symbol": "SPOT", "description": "Spotify Technology S.A."},
    {"symbol": "SNAP", "description": "Snap Inc."},
    {"symbol": "IBM", "description": "International Business Machines"},
    {"symbol": "QCOM", "description": "QUALCOMM Incorporated"},
    {"symbol": "CSCO", "description": "Cisco Systems, Inc."},
    {"symbol": "TXN", "description": "Texas Instruments Inc."},
    {"symbol": "AVGO", "description": "Broadcom Inc."},
    {"symbol": "RIVN", "description": "Rivian Automotive, Inc."},
    {"symbol": "ARM", "description": "Arm Holdings plc"},
    {"symbol": "CRWD", "description": "CrowdStrike Holdings"},
    {"symbol": "PANW", "description": "Palo Alto Networks"},
    {"symbol": "SMCI", "description": "Super Micro Computer"},
]


SECTOR_MAP = {
    "TECH": {"AAPL", "MSFT", "GOOGL", "NVDA", "META", "AMD", "INTC", "CRM", "ADBE", "ORCL", "ARM", "PLTR", "QCOM", "AVGO", "CRWD"},
    "FINANCE": {"JPM", "V", "MA", "PYPL", "COIN", "BRK.B"},
    "CONSUMER": {"AMZN", "TSLA", "NFLX", "DIS", "WMT", "COST", "NKE", "SBUX", "UBER", "SPOT"},
}


@router.get("/screener", response_model=List[StockQuoteResponse])
async def get_market_screener(category: str = "ALL"):
    """
    Returns market quotes sorted and filtered by screener category:
    ALL, GAINERS, LOSERS, ACTIVE, TECH, FINANCE, CONSUMER
    """
    cat = category.upper()
    quotes: List[StockQuoteResponse] = []

    for item in POPULAR_STOCKS:
        sym = item["symbol"]
        if cat in SECTOR_MAP and sym not in SECTOR_MAP[cat]:
            continue

        raw = await get_real_quote(sym)
        p = Decimal(str(raw.get("price", "100.00")))
        ch = Decimal(str(raw.get("change", "0.00")))
        ch_pct = Decimal(str(raw.get("change_percent", "0.00")))
        v = int(raw.get("volume", 1000000))
        ts = int(raw.get("timestamp", int(time.time() * 1000)))

        quotes.append(
            StockQuoteResponse(
                symbol=sym,
                price=p,
                change=ch,
                change_percent=ch_pct,
                volume=v,
                timestamp=ts,
            )
        )

    if cat == "GAINERS":
        quotes = [q for q in quotes if q.change_percent > Decimal("0.00")]
        quotes.sort(key=lambda q: q.change_percent, reverse=True)
    elif cat == "LOSERS":
        quotes = [q for q in quotes if q.change_percent < Decimal("0.00")]
        quotes.sort(key=lambda q: q.change_percent)
    elif cat == "ACTIVE":
        quotes.sort(key=lambda q: q.volume or 0, reverse=True)

    return quotes


@router.get("/quote/{symbol}", response_model=StockQuoteResponse)
async def get_stock_quote(symbol: str):
    """
    Returns the latest real-world quote for a stock.
    """
    symbol = symbol.upper().strip()
    quote = await get_real_quote(symbol)

    price = Decimal(str(quote.get("price", "100.00")))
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
    """
    Searches stock symbols by query across the full catalog.
    If an unlisted ticker symbol is typed, allows selecting it as a dynamic stock!
    """
    query = q.strip().upper()
    if not query:
        matches = [
            StockSearchResult(symbol=s["symbol"], description=s["description"])
            for s in POPULAR_STOCKS[:15]
        ]
        return StockSearchResponse(query="", results=matches)

    matches = [
        StockSearchResult(symbol=s["symbol"], description=s["description"])
        for s in POPULAR_STOCKS
        if query in s["symbol"] or query.lower() in s["description"].lower()
    ]

    # If the user typed a ticker not in the catalog, allow them to trade it dynamically!
    if not any(m.symbol == query for m in matches) and 1 <= len(query) <= 6 and query.isalnum():
        matches.insert(0, StockSearchResult(symbol=query, description=f"{query} Stock"))

    return StockSearchResponse(query=q, results=matches)


@router.get("/candles/{symbol}", response_model=CandlesResponse)
async def get_candles(symbol: str, timeframe: str = "1D"):
    """
    Returns authentic historical/intraday OHLCV candlestick data for charting via yfinance.
    """
    symbol = symbol.upper().strip()
    candles = await get_real_candles(symbol, timeframe)

    return CandlesResponse(
        symbol=symbol,
        timeframe=timeframe.upper(),
        candles=candles,
    )
