import uuid
from datetime import datetime
from typing import List, Optional
from pydantic import BaseModel, ConfigDict


class WatchlistToggleResponse(BaseModel):
    symbol: str
    is_favorite: bool
    message: str


class WatchlistStatusResponse(BaseModel):
    symbol: str
    is_favorite: bool


class WatchlistResponse(BaseModel):
    symbols: List[str]
