import asyncio
import random
import time
import logging
from typing import Dict
from app.core.redis import set_quote, publish_tick

logger = logging.getLogger("tradesim.mock_market")

# 45+ Pre-seeded major market symbols across all key sectors
MOCK_BASE_PRICES: Dict[str, float] = {
    "AAPL": 195.50,
    "TSLA": 240.20,
    "NVDA": 125.80,
    "MSFT": 448.00,
    "GOOGL": 178.60,
    "AMZN": 186.40,
    "META": 505.30,
    "NFLX": 685.20,
    "AMD": 156.40,
    "INTC": 31.50,
    "COIN": 224.80,
    "SPY": 545.10,
    "QQQ": 482.30,
    "JPM": 198.60,
    "DIS": 102.40,
    "BA": 178.90,
    "UBER": 72.50,
    "PYPL": 64.30,
    "BABA": 76.80,
    "ORCL": 138.20,
    "PLTR": 28.40,
    "CRM": 256.70,
    "WMT": 68.90,
    "V": 274.50,
    "MA": 458.20,
    "COST": 845.00,
    "BRK.B": 412.30,
    "JNJ": 148.60,
    "XOM": 114.50,
    "NKE": 75.80,
    "SBUX": 78.40,
    "ADBE": 524.60,
    "SPOT": 312.80,
    "SNAP": 15.60,
    "IBM": 174.50,
    "QCOM": 204.30,
    "CSCO": 46.80,
    "TXN": 194.20,
    "AVGO": 165.00,
    "RIVN": 14.80,
    "ARM": 142.50,
    "CRWD": 348.00,
    "PANW": 318.50,
    "SMCI": 48.00,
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
            base = get_deterministic_base_price(symbol)
            self.base_prices[symbol] = base
            self.prices[symbol] = base
            payload = {
                "symbol": symbol,
                "price": f"{base:.2f}",
                "change": "0.00",
                "change_percent": "0.00",
                "volume": "1000000",
                "timestamp": str(int(time.time() * 1000)),
            }
            await set_quote(symbol, payload)
        return self.prices[symbol]

    async def start(self):
        self.running = True
        logger.info("Starting Synthetic Mock Market Generator with 45+ securities...")

        # Initialize base quotes in Redis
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

                # Random price walk (-0.4% to +0.4%)
                percent_change = random.uniform(-0.004, 0.004)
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
