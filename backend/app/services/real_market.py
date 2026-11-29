import asyncio
import json
import logging
import time
from typing import Dict, Any, Optional, List, Tuple
import pandas as pd
import yfinance as yf
from app.core.redis import get_quote, set_quote, get_redis
from app.schemas.market import CandleItem

logger = logging.getLogger("tradesim.real_market")

# In-memory fast cache fallback
_LOCAL_QUOTE_CACHE: Dict[str, Tuple[float, Dict[str, Any]]] = {}
_LOCAL_CANDLE_CACHE: Dict[str, Tuple[float, List[CandleItem]]] = {}

# Timeframe mapping to yfinance parameters
TIMEFRAME_MAP = {
    "1D": ("1d", "5m"),
    "1W": ("5d", "15m"),
    "1M": ("1mo", "1d"),
    "1Y": ("1y", "1wk"),
    "ALL": ("5y", "1mo"),
}


def _fetch_fast_info_sync(symbol: str) -> Optional[Dict[str, Any]]:
    """Synchronous fetch of real quote data using yfinance fast_info."""
    try:
        t = yf.Ticker(symbol)
        fast = t.fast_info
        last_price = float(fast.last_price)
        if not last_price or last_price <= 0:
            return None

        prev_close = float(fast.previous_close) if fast.previous_close else last_price
        change = round(last_price - prev_close, 2)
        change_pct = round((change / prev_close) * 100, 2) if prev_close > 0 else 0.0
        volume = int(fast.last_volume) if fast.last_volume else 1000000

        return {
            "symbol": symbol.upper(),
            "price": f"{last_price:.2f}",
            "change": f"{change:+.2f}",
            "change_percent": f"{change_pct:+.2f}",
            "volume": str(volume),
            "timestamp": str(int(time.time() * 1000)),
            "prev_close": f"{prev_close:.2f}",
        }
    except Exception as e:
        logger.debug(f"yfinance quote fetch failed for {symbol}: {e}")
        return None


async def get_real_quote(symbol: str, force_refresh: bool = False) -> Dict[str, Any]:
    """
    Returns real market quote for a symbol.
    Checks Redis first (with 3-minute freshness), falling back to yfinance.
    """
    symbol = symbol.upper().strip()

    if not force_refresh:
        cached = await get_quote(symbol)
        if cached and "price" in cached:
            # Check timestamp freshness (< 180 seconds old)
            try:
                cached_ts = int(cached.get("timestamp", 0))
                now_ts = int(time.time() * 1000)
                if now_ts - cached_ts < 180_000:
                    return cached
            except Exception:
                pass

    # Fetch fresh real market quote off the async event loop
    fresh_quote = await asyncio.to_thread(_fetch_fast_info_sync, symbol)
    if fresh_quote:
        await set_quote(symbol, fresh_quote)
        try:
            from app.services.mock_market import mock_market_worker
            p = float(fresh_quote["price"])
            pc = float(fresh_quote.get("prev_close", p))
            mock_market_worker.update_price(symbol, p, pc)
        except Exception:
            pass
        return fresh_quote

    # Fallback to existing cached quote if available
    fallback = await get_quote(symbol)
    if fallback and "price" in fallback:
        return fallback

    # Safe emergency baseline
    default_payload = {
        "symbol": symbol,
        "price": "100.00",
        "change": "+0.00",
        "change_percent": "+0.00",
        "volume": "1000000",
        "timestamp": str(int(time.time() * 1000)),
    }
    await set_quote(symbol, default_payload)
    return default_payload


def _fetch_candles_sync(symbol: str, timeframe: str) -> List[CandleItem]:
    """Synchronous fetch of real historical candles using yfinance."""
    period, interval = TIMEFRAME_MAP.get(timeframe.upper(), ("1d", "5m"))
    try:
        t = yf.Ticker(symbol)
        df = t.history(period=period, interval=interval)
        if df.empty or len(df) == 0:
            return []

        candles: List[CandleItem] = []
        for index, row in df.iterrows():
            ts = int(index.timestamp())
            c_open = round(float(row["Open"]), 2)
            c_high = round(float(row["High"]), 2)
            c_low = round(float(row["Low"]), 2)
            c_close = round(float(row["Close"]), 2)
            vol = int(row["Volume"]) if not pd.isna(row["Volume"]) else 0

            candles.append(
                CandleItem(
                    timestamp=ts,
                    open=c_open,
                    high=c_high,
                    low=c_low,
                    close=c_close,
                    volume=vol,
                )
            )
        return candles
    except Exception as e:
        logger.error(f"Error fetching candles for {symbol} ({timeframe}): {e}")
        return []


async def get_real_candles(symbol: str, timeframe: str = "1D") -> List[CandleItem]:
    """
    Returns real historical candles for charts from yfinance.
    Caches in Redis with 10-minute TTL.
    """
    symbol = symbol.upper().strip()
    tf = timeframe.upper()
    cache_key = f"tradesim:candles:{symbol}:{tf}"

    candles: List[CandleItem] = []

    # 1. Try Redis cache
    try:
        redis_client = await get_redis()
        if redis_client:
            cached_json = await redis_client.get(cache_key)
            if cached_json:
                data = json.loads(cached_json)
                candles = [CandleItem(**item) for item in data]
    except Exception:
        pass

    # 2. Fetch real historical candles
    if not candles:
        candles = await asyncio.to_thread(_fetch_candles_sync, symbol, tf)
        if candles and len(candles) > 0:
            try:
                redis_client = await get_redis()
                if redis_client:
                    serialized = json.dumps([c.model_dump() for c in candles])
                    await redis_client.set(cache_key, serialized, ex=600)
            except Exception:
                pass

    # If candles are present, synchronize mock market worker with the last candle close!
    if candles and len(candles) > 0:
        try:
            from app.services.mock_market import mock_market_worker
            from app.core.redis import publish_tick
            last_close = float(candles[-1].close)
            first_open = float(candles[0].open)
            mock_market_worker.update_price(symbol, last_close, first_open)

            now_ms = str(int(time.time() * 1000))
            diff = last_close - first_open
            diff_pct = (diff / first_open) * 100 if first_open > 0 else 0.0
            payload = {
                "symbol": symbol,
                "price": f"{last_close:.2f}",
                "change": f"{diff:+.2f}",
                "change_percent": f"{diff_pct:+.2f}",
                "volume": str(candles[-1].volume or 1000000),
                "timestamp": now_ms,
            }
            await set_quote(symbol, payload)
            await publish_tick(symbol, payload)
        except Exception as sync_err:
            logger.debug(f"Candle sync non-critical: {sync_err}")
        return candles

    # 3. Fallback: If yfinance has no data (e.g. unknown symbol), generate a smooth curve around real current price
    quote = await get_real_quote(symbol)
    base_price = float(quote.get("price", 100.0))
    now_ts = int(time.time())
    points = 36 if tf == "1D" else 30
    step = 300 if tf == "1D" else 86400

    fallback_candles: List[CandleItem] = []
    for i in range(points):
        ts = now_ts - ((points - 1 - i) * step)
        fallback_candles.append(
            CandleItem(
                timestamp=ts,
                open=base_price,
                high=base_price * 1.002,
                low=base_price * 0.998,
                close=base_price,
                volume=1000000,
            )
        )
    return fallback_candles


async def initialize_popular_real_quotes(symbols: List[str]):
    """
    Seeds Redis on server startup with actual real market prices for popular stocks.
    Runs concurrently in chunks to prevent server startup delay.
    """
    logger.info(f"Seeding real market prices for {len(symbols)} popular symbols...")
    chunk_size = 10
    for i in range(0, len(symbols), chunk_size):
        chunk = symbols[i : i + chunk_size]
        tasks = [get_real_quote(s, force_refresh=True) for s in chunk]
        await asyncio.gather(*tasks, return_exceptions=True)
        await asyncio.sleep(0.5)
    logger.info("Real market quotes successfully initialized in Redis.")
