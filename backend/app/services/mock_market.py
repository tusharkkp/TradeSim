import asyncio
import random
import time
import logging
from typing import Dict
from app.core.redis import set_quote, publish_tick

logger = logging.getLogger("tradesim.mock_market")

# Current real-world baseline prices
MOCK_BASE_PRICES: Dict[str, float] = {
    "AAPL": 342.56,
    "TSLA": 345.82,
    "NVDA": 125.53,
    "MSFT": 484.52,
    "GOOGL": 265.29,
    "AMZN": 246.82,
    "META": 560.84,
    "NFLX": 56.73,
    "AMD": 424.39,
    "INTC": 51.28,
    "COIN": 224.80,
    "SPY": 595.20,
    "QQQ": 518.40,
    "JPM": 248.60,
    "DIS": 114.40,
    "BA": 182.90,
    "UBER": 78.50,
    "PYPL": 84.30,
    "BABA": 86.80,
    "ORCL": 188.20,
    "PLTR": 143.49,
    "CRM": 326.70,
    "WMT": 92.90,
    "V": 312.50,
    "MA": 518.20,
    "COST": 965.00,
    "BRK.B": 472.30,
    "JNJ": 158.60,
    "XOM": 118.50,
    "NKE": 78.80,
    "SBUX": 98.40,
    "ADBE": 544.60,
    "SPOT": 462.80,
    "SNAP": 12.60,
    "IBM": 234.50,
    "QCOM": 174.30,
    "CSCO": 58.80,
    "TXN": 214.20,
    "AVGO": 185.00,
    "RIVN": 11.80,
    "ARM": 152.50,
    "CRWD": 368.00,
    "PANW": 388.50,
    "SMCI": 42.00,
}


def get_deterministic_base_price(symbol: str) -> float:
    """Generates a stable baseline price for any custom user ticker."""
    h = sum(ord(c) * (i + 1) for i, c in enumerate(symbol.upper()))
    return round(20.0 + (h % 280) + ((h % 99) / 100.0), 2)


class MockMarketWorker:
    """
    Generates realistic synthetic market ticks using Geometric Brownian Motion.
    Ensures developers have live moving data even when real-world stock exchanges are closed.
    """
    def __init__(self):
        self.running = False
        self.prices: Dict[str, float] = {s: p for s, p in MOCK_BASE_PRICES.items()}
        self.base_prices: Dict[str, float] = {s: p for s, p in MOCK_BASE_PRICES.items()}

    async def register_symbol(self, symbol: str) -> float:
        symbol = symbol.upper()
        if symbol not in self.prices:
            from app.services.real_market import get_real_quote
            real_q = await get_real_quote(symbol)
            base = float(real_q.get("price", 100.0))
            self.base_prices[symbol] = base
            self.prices[symbol] = base
        return self.prices[symbol]

    async def start(self):
        self.running = True
        logger.info("Starting Market Ticker Engine anchored to authentic real-world prices...")

        # Initialize base quotes in Redis and spawn real quote sync
        from app.services.real_market import initialize_popular_real_quotes
        asyncio.create_task(initialize_popular_real_quotes(list(self.prices.keys())))

        for symbol, price in self.prices.items():
            payload = {
                "symbol": symbol,
                "price": f"{price:.2f}",
                "change": "0.00",
                "change_percent": "0.00",
                "volume": "1000000",
                "timestamp": str(int(time.time() * 1000)),
            }
            await set_quote(symbol, payload)

        tick_count = 0
        cached_trigger_symbols = set()

        while self.running:
            try:
                tick_count += 1
                # Periodically refresh symbols with active alerts or pending orders to prioritize
                if tick_count % 15 == 0:
                    try:
                        from app.core.database import async_session_maker
                        from sqlalchemy import select
                        from app.models.alert import PriceAlert
                        from app.models.order import Order
                        async with async_session_maker() as session:
                            a_syms = (await session.execute(select(PriceAlert.symbol).where(PriceAlert.is_triggered == False))).scalars().all()
                            o_syms = (await session.execute(select(Order.symbol).where(Order.status == "PENDING"))).scalars().all()
                            cached_trigger_symbols = set(a_syms) | set(o_syms)
                    except Exception:
                        pass

                # Pick ticker to fluctuate (prioritize active alert/order symbols 50% of the time)
                if cached_trigger_symbols and random.random() < 0.5:
                    symbol = random.choice(list(cached_trigger_symbols))
                else:
                    symbol = random.choice(list(self.prices.keys()))

                curr_price = self.prices.get(symbol, 100.0)

                # Micro price tick (-0.05% to +0.05%) anchored to authentic market price
                percent_change = random.uniform(-0.0005, 0.0005)
                new_price = round(curr_price * (1.0 + percent_change), 2)
                self.prices[symbol] = new_price

                base_price = self.base_prices.get(symbol, curr_price)
                diff = new_price - base_price
                diff_pct = (diff / base_price) * 100 if base_price > 0 else 0.0

                payload = {
                    "symbol": symbol,
                    "price": f"{new_price:.2f}",
                    "change": f"{diff:+.2f}",
                    "change_percent": f"{diff_pct:+.2f}",
                    "volume": str(random.randint(500000, 50000000)),
                    "timestamp": str(int(time.time() * 1000)),
                }

                # Update Redis cache and broadcast to clients
                await set_quote(symbol, payload)
                await publish_tick(symbol, payload)

                # Evaluate active price alerts and pending limit orders against current tick
                try:
                    from decimal import Decimal
                    from app.core.database import async_session_maker
                    from app.services.simulation_engine import SimulationEngine
                    async with async_session_maker() as session:
                        await SimulationEngine.evaluate_market_triggers(session, symbol, Decimal(f"{new_price:.2f}"))
                except Exception as trigger_err:
                    logger.debug(f"Trigger check non-critical notice: {trigger_err}")

                # Simulate active market ticks (100ms - 350ms)
                await asyncio.sleep(random.uniform(0.1, 0.35))

            except asyncio.CancelledError:
                break
            except Exception as e:
                logger.error(f"Error in mock market generator: {e}")
                await asyncio.sleep(1)

    def stop(self):
        self.running = False


mock_market_worker = MockMarketWorker()
