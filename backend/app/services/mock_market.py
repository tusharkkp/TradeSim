import asyncio
import random
import time
import logging
from decimal import Decimal
from app.core.redis import set_quote, publish_tick

logger = logging.getLogger("tradesim.mock_market")

# Seed initial stock prices
MOCK_BASE_PRICES = {
    "AAPL": 195.50,
    "TSLA": 240.20,
    "NVDA": 125.80,
    "MSFT": 448.00,
    "GOOGL": 178.60,
    "AMZN": 186.40,
    "META": 505.30,
}


class MockMarketWorker:
    """
    Generates realistic synthetic market ticks using Geometric Brownian Motion.
    Ensures developers have live moving data even when real-world stock exchanges are closed.
    """
    def __init__(self):
        self.running = False
        self.prices = {s: p for s, p in MOCK_BASE_PRICES.items()}

    async def start(self):
        self.running = True
        logger.info("Starting Synthetic Mock Market Generator (24/7 Off-Hours Simulation)...")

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

        while self.running:
            try:
                # Pick a random ticker to fluctuate
                symbol = random.choice(list(self.prices.keys()))
                curr_price = self.prices[symbol]

                # Random price walk (-0.3% to +0.3%)
                percent_change = random.uniform(-0.003, 0.003)
                new_price = round(curr_price * (1.0 + percent_change), 2)
                self.prices[symbol] = new_price

                base_price = MOCK_BASE_PRICES[symbol]
                diff = new_price - base_price
                diff_pct = (diff / base_price) * 100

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

                # Simulate market cadence (tick every 100ms - 500ms)
                await asyncio.sleep(random.uniform(0.1, 0.4))

            except asyncio.CancelledError:
                break
            except Exception as e:
                logger.error(f"Error in mock market generator: {e}")
                await asyncio.sleep(1)

    def stop(self):
        self.running = False


mock_market_worker = MockMarketWorker()
