from typing import List
from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy import select, delete

from app.core.database import get_db
from app.core.security import get_current_user, AuthenticatedUser
from app.models.user import User
from app.models.watchlist import Watchlist, WatchlistItem
from app.schemas.watchlist import WatchlistResponse, WatchlistToggleResponse, WatchlistStatusResponse
from app.services.simulation_engine import SimulationEngine

router = APIRouter(prefix="/watchlist", tags=["Watchlist"])


async def _get_or_create_default_watchlist(session: AsyncSession, user_id) -> Watchlist:
    stmt = select(Watchlist).where(Watchlist.user_id == user_id)
    watchlist = (await session.execute(stmt)).scalar_one_or_none()
    if not watchlist:
        watchlist = Watchlist(user_id=user_id, name="My Watchlist")
        session.add(watchlist)
        await session.commit()
        await session.refresh(watchlist)
    return watchlist


@router.get("", response_model=WatchlistResponse)
async def get_user_watchlist(
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """Returns the list of stock symbols saved in the user's watchlist."""
    user, _ = await SimulationEngine.get_or_create_user_and_account(db, current_user)
    watchlist = await _get_or_create_default_watchlist(db, user.id)

    stmt = select(WatchlistItem.symbol).where(WatchlistItem.watchlist_id == watchlist.id).order_by(WatchlistItem.added_at.desc())
    result = await db.execute(stmt)
    symbols = result.scalars().all()
    return WatchlistResponse(symbols=list(symbols))


@router.post("/{symbol}", response_model=WatchlistToggleResponse)
async def toggle_watchlist_symbol(
    symbol: str,
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """Toggles a stock symbol in the user's watchlist (adds if not present, removes if present)."""
    symbol = symbol.upper()
    user, _ = await SimulationEngine.get_or_create_user_and_account(db, current_user)
    watchlist = await _get_or_create_default_watchlist(db, user.id)

    stmt = select(WatchlistItem).where(
        WatchlistItem.watchlist_id == watchlist.id,
        WatchlistItem.symbol == symbol,
    )
    existing = (await db.execute(stmt)).scalar_one_or_none()

    if existing:
        await db.delete(existing)
        await db.commit()
        return WatchlistToggleResponse(
            symbol=symbol,
            is_favorite=False,
            message=f"Removed {symbol} from watchlist",
        )
    else:
        new_item = WatchlistItem(watchlist_id=watchlist.id, symbol=symbol)
        db.add(new_item)
        await db.commit()
        return WatchlistToggleResponse(
            symbol=symbol,
            is_favorite=True,
            message=f"Added {symbol} to watchlist",
        )


@router.delete("/{symbol}", response_model=WatchlistToggleResponse)
async def remove_from_watchlist(
    symbol: str,
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """Explicitly removes a stock symbol from the user's watchlist."""
    symbol = symbol.upper()
    user, _ = await SimulationEngine.get_or_create_user_and_account(db, current_user)
    watchlist = await _get_or_create_default_watchlist(db, user.id)

    stmt = select(WatchlistItem).where(
        WatchlistItem.watchlist_id == watchlist.id,
        WatchlistItem.symbol == symbol,
    )
    existing = (await db.execute(stmt)).scalar_one_or_none()
    if existing:
        await db.delete(existing)
        await db.commit()

    return WatchlistToggleResponse(
        symbol=symbol,
        is_favorite=False,
        message=f"Removed {symbol} from watchlist",
    )


@router.get("/check/{symbol}", response_model=WatchlistStatusResponse)
async def check_watchlist_status(
    symbol: str,
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """Checks if a given symbol is currently favorited by the user."""
    symbol = symbol.upper()
    user, _ = await SimulationEngine.get_or_create_user_and_account(db, current_user)
    watchlist = await _get_or_create_default_watchlist(db, user.id)

    stmt = select(WatchlistItem).where(
        WatchlistItem.watchlist_id == watchlist.id,
        WatchlistItem.symbol == symbol,
    )
    existing = (await db.execute(stmt)).scalar_one_or_none()
    return WatchlistStatusResponse(symbol=symbol, is_favorite=existing is not None)
