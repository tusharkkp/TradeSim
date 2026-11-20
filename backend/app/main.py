import asyncio
import logging
from contextlib import asynccontextmanager
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app.core.config import settings
from app.core.database import engine, Base
from app.core.redis import init_redis_pool, close_redis_pool
from app.api.v1.api_router import api_router
from app.services.finnhub_worker import finnhub_worker
from app.services.mock_market import mock_market_worker

# Configure logging
logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - [%(levelname)s] - %(name)s: %(message)s",
)
logger = logging.getLogger("tradesim.main")


@asynccontextmanager
async def lifespan(app: FastAPI):
    # 1. Startup: Initialize Database Tables
    logger.info("Initializing database tables...")
    try:
        async with engine.begin() as conn:
            await conn.run_sync(Base.metadata.create_all)
        logger.info("Database tables initialized successfully.")
    except Exception as e:
        logger.warning(f"Could not connect to database on startup: {e}. Ensure PostgreSQL is running.")

    # 2. Initialize Redis connection pool
    logger.info("Initializing Redis connection pool...")
    try:
        await init_redis_pool()
        logger.info("Redis connected successfully.")
    except Exception as e:
        logger.warning(f"Could not connect to Redis on startup: {e}. Ensure Redis is running.")

    # 3. Start Ingestion Workers in Background
    worker_tasks = []
    if settings.ENABLE_MOCK_MARKET:
        mock_task = asyncio.create_task(mock_market_worker.start())
        worker_tasks.append(mock_task)

    if settings.FINNHUB_API_KEY and settings.FINNHUB_API_KEY != "your_finnhub_api_key_here":
        finnhub_task = asyncio.create_task(finnhub_worker.start())
        worker_tasks.append(finnhub_task)

    yield

    # 4. Shutdown: Cancel workers & close connections
    logger.info("Shutting down TradeSim API...")
    mock_market_worker.stop()
    finnhub_worker.stop()
    for task in worker_tasks:
        task.cancel()
    await close_redis_pool()
    await engine.dispose()
    logger.info("TradeSim shutdown complete.")


app = FastAPI(
    title=settings.PROJECT_NAME,
    description="Backend API and Real-Time WebSocket Engine for TradeSim Mobile Simulator",
    version="1.0.0",
    lifespan=lifespan,
)

# CORS configuration
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# Mount API v1 router
app.include_router(api_router, prefix=settings.API_V1_PREFIX)


@app.get("/health", tags=["Health"])
async def health_check():
    return {
        "status": "online",
        "project": settings.PROJECT_NAME,
        "environment": settings.ENVIRONMENT,
    }


@app.get("/", tags=["Root"])
async def root():
    return {
        "message": "Welcome to TradeSim API. Visit /docs for Swagger interactive documentation."
    }
