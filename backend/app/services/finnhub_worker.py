import asyncio
import json
import logging
from decimal import Decimal
import websockets
from app.core.config import settings
from app.core.redis import set_quote, publish_tick

logger = logging.getLogger("tradesim.finnhub")

DEFAULT_SUBSCRIBED_SYMBOLS = ["AAPL", "TSLA", "NVDA", "MSFT", "GOOGL", "AMZN"]


class FinnhubWorker:
    def __init__(self):
        self.running = False
        self.subscribed_symbols = set(DEFAULT_SUBSCRIBED_SYMBOLS)

    async def start(self):
        if not settings.FINNHUB_API_KEY or settings.FINNHUB_API_KEY == "your_finnhub_api_key_here":
            logger.info("Finnhub API key not configured. Real-time Finnhub stream idle.")
            return

        self.running = True
        logger.info("Starting Finnhub WebSocket Ingestion Worker...")

        while self.running:
            try:
                ws_url = f"{settings.FINNHUB_WS_URL}?token={settings.FINNHUB_API_KEY}"
                async with websockets.connect(ws_url, ping_interval=20, ping_timeout=20) as ws:
                    logger.info("Connected to Finnhub WebSocket!")

                    # Subscribe to default watch symbols
                    for symbol in self.subscribed_symbols:
                        msg = json.dumps({"type": "subscribe", "symbol": symbol})
                        await ws.send(msg)
                        logger.info(f"Subscribed to {symbol} on Finnhub")

                    async for raw_msg in ws:
                        if not self.running:
                            break
                        data = json.loads(raw_msg)
                        if data.get("type") == "trade":
                            for trade in data.get("data", []):
                                symbol = trade["s"]
                                price = trade["p"]
                                timestamp = trade["t"]
                                volume = trade["v"]

                                quote_payload = {
                                    "symbol": symbol,
                                    "price": str(price),
                                    "volume": str(volume),
                                    "timestamp": str(timestamp),
                                }
                                # 1. Cache latest in Redis
                                await set_quote(symbol, quote_payload)
                                # 2. Publish to Redis channel for live phone WebSockets
                                await publish_tick(symbol, quote_payload)

            except (websockets.ConnectionClosed, Exception) as e:
                logger.warning(f"Finnhub connection interrupted: {e}. Reconnecting in 5 seconds...")
                await asyncio.sleep(5)

    def stop(self):
        self.running = False


finnhub_worker = FinnhubWorker()
