from typing import Optional
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    ENVIRONMENT: str = "development"
    PROJECT_NAME: str = "TradeSim API"
    DEBUG: bool = True
    API_V1_PREFIX: str = "/api/v1"

    # Database
    DATABASE_URL: str = (
        "postgresql+asyncpg://tradesim_user:secretpassword@localhost:5432/tradesim_db"
    )

    # Redis
    REDIS_URL: str = "redis://localhost:6379/0"

    # Finnhub
    FINNHUB_API_KEY: str = ""
    FINNHUB_WS_URL: str = "wss://ws.finnhub.io"

    # Groq AI
    GROQ_API_KEY: str = "your_groq_api_key_here"
    GROQ_MODEL: str = "openai/gpt-oss-120b"

    # Firebase Auth
    FIREBASE_PROJECT_ID: str = "tradesim-platform-71f"
    FIREBASE_CREDENTIALS_PATH: Optional[str] = None
    ENABLE_MOCK_AUTH: bool = True

    # Market Simulation
    ENABLE_MOCK_MARKET: bool = True

    # Default starting balance for new virtual accounts
    STARTING_VIRTUAL_BALANCE: float = 100000.0

    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore"
    )


settings = Settings()
