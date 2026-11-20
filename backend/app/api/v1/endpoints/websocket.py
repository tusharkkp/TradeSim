import asyncio
import json
import logging
from typing import Set
from fastapi import APIRouter, WebSocket, WebSocketDisconnect
from app.core.redis import get_redis, get_quote

router = APIRouter(tags=["WebSocket Market Feed"])
logger = logging.getLogger("tradesim.ws")


@router.websocket("/ws/market")
async def websocket_market_feed(websocket: WebSocket):
    """
    Bi-directional WebSocket for Android clients.
    Clients can subscribe/unsubscribe to ticker symbols in real-time.
    Pipes price ticks directly from Redis Pub/Sub channels.
    """
    await websocket.accept()
    redis = await get_redis()
    pubsub = redis.pubsub()
    subscribed_symbols: Set[str] = set()
    is_active = True

    # Background task to stream ticks from Redis Pub/Sub to the WebSocket client
    async def listen_redis_and_send():
        while is_active:
            try:
                message = await pubsub.get_message(ignore_subscribe_messages=True, timeout=0.2)
                if message and message.get("type") == "message":
                    data = message["data"]
                    await websocket.send_text(data)
                await asyncio.sleep(0.02)
            except asyncio.CancelledError:
                break
            except Exception as e:
                logger.debug(f"Redis listener error: {e}")
                await asyncio.sleep(0.1)

    listener_task = asyncio.create_task(listen_redis_and_send())

    try:
        while True:
            raw_text = await websocket.receive_text()
            try:
                command = json.loads(raw_text)
                action = command.get("action")
                symbols = [s.upper() for s in command.get("symbols", [])]

                if action == "subscribe":
                    for sym in symbols:
                        if sym not in subscribed_symbols:
                            await pubsub.subscribe(f"channel:{sym}")
                            subscribed_symbols.add(sym)
                            # Immediately push current cached quote as initial state
                            quote = await get_quote(sym)
                            if quote:
                                await websocket.send_text(json.dumps(quote))

                    await websocket.send_text(
                        json.dumps({"status": "subscribed", "symbols": list(subscribed_symbols)})
                    )

                elif action == "unsubscribe":
                    for sym in symbols:
                        if sym in subscribed_symbols:
                            await pubsub.unsubscribe(f"channel:{sym}")
                            subscribed_symbols.remove(sym)
                    await websocket.send_text(
                        json.dumps({"status": "unsubscribed", "symbols": symbols})
                    )

                elif action == "ping":
                    await websocket.send_text(json.dumps({"action": "pong"}))

            except json.JSONDecodeError:
                await websocket.send_text(json.dumps({"error": "Invalid JSON format"}))

    except WebSocketDisconnect:
        logger.info("Client disconnected from /ws/market")
    finally:
        is_active = False
        listener_task.cancel()
        await pubsub.close()
