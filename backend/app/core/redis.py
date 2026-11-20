import json
from typing import Optional, Dict, Any
import redis.asyncio as aioredis
from app.core.config import settings

redis_client: Optional[aioredis.Redis] = None


async def init_redis_pool():
    global redis_client
    redis_client = aioredis.from_url(
        settings.REDIS_URL,
        encoding="utf-8",
        decode_responses=True,
    )


async def close_redis_pool():
    global redis_client
    if redis_client:
        await redis_client.close()


async def get_redis() -> aioredis.Redis:
    if redis_client is None:
        await init_redis_pool()
    return redis_client


async def set_quote(symbol: str, quote_data: Dict[str, Any]):
    """Caches the latest quote in Redis."""
    r = await get_redis()
    await r.hset(f"quote:{symbol.upper()}", mapping=quote_data)


async def get_quote(symbol: str) -> Optional[Dict[str, Any]]:
    """Fetches the latest cached quote from Redis."""
    r = await get_redis()
    data = await r.hgetall(f"quote:{symbol.upper()}")
    return data if data else None


async def publish_tick(symbol: str, tick_data: Dict[str, Any]):
    """Publishes a tick to the ticker channel for live WebSocket fan-out."""
    r = await get_redis()
    await r.publish(f"channel:{symbol.upper()}", json.dumps(tick_data))
