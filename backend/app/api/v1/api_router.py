from fastapi import APIRouter
from app.api.v1.endpoints import auth, portfolio, orders, market, websocket, watchlist, alerts, notifications, ai

api_router = APIRouter()

api_router.include_router(auth.router)
api_router.include_router(portfolio.router)
api_router.include_router(orders.router)
api_router.include_router(market.router)
api_router.include_router(watchlist.router)
api_router.include_router(alerts.router)
api_router.include_router(notifications.router)
api_router.include_router(ai.router)
api_router.include_router(websocket.router)
