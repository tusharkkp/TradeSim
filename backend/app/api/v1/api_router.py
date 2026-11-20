from fastapi import APIRouter
from app.api.v1.endpoints import auth, portfolio, orders, market, websocket

api_router = APIRouter()

api_router.include_router(auth.router)
api_router.include_router(portfolio.router)
api_router.include_router(orders.router)
api_router.include_router(market.router)
api_router.include_router(websocket.router)
