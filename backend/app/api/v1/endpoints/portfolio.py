import time
from decimal import Decimal
from typing import List
from fastapi import APIRouter, Depends
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.database import get_db
from app.core.security import get_current_user, AuthenticatedUser
from app.core.redis import get_quote
from app.models.user import User
from app.models.position import Position
from app.schemas.account import (
    PortfolioSummaryResponse,
    PositionResponse,
    PortfolioHistoryPoint,
    PortfolioHistoryResponse,
)
from app.services.simulation_engine import simulation_engine

router = APIRouter(prefix="/portfolio", tags=["Portfolio"])


@router.get("", response_model=PortfolioSummaryResponse)
async def get_portfolio(
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """
    Returns full portfolio summary: cash, open positions, unrealized P&L, and stock holdings valuation.
    Total portfolio value represents stock holdings value (excluding cash balance).
    """
    user, account = await simulation_engine.get_or_create_user_and_account(db, current_user)

    # Fetch positions
    pos_stmt = select(Position).where(Position.account_id == account.id)
    positions = (await db.execute(pos_stmt)).scalars().all()

    total_equity = Decimal("0.0000")
    total_invested = Decimal("0.0000")
    position_responses = []

    for pos in positions:
        quote = await get_quote(pos.symbol)
        curr_price = Decimal(str(quote["price"])) if quote and "price" in quote else pos.average_entry_price

        market_val = (pos.shares * curr_price).quantize(Decimal("0.0001"))
        cost_basis = (pos.shares * pos.average_entry_price).quantize(Decimal("0.0001"))
        unrealized_pnl = market_val - cost_basis
        unrealized_pnl_pct = ((unrealized_pnl / cost_basis) * 100).quantize(Decimal("0.01")) if cost_basis > 0 else Decimal("0")

        total_equity += market_val
        total_invested += cost_basis

        position_responses.append(
            PositionResponse(
                id=pos.id,
                symbol=pos.symbol,
                shares=pos.shares,
                average_entry_price=pos.average_entry_price,
                current_price=curr_price,
                market_value=market_val,
                unrealized_pnl=unrealized_pnl,
                unrealized_pnl_percent=unrealized_pnl_pct,
                updated_at=pos.updated_at,
            )
        )

    # Total portfolio value represents stock holdings only, excluding cash
    total_portfolio_value = total_equity
    total_pnl = total_equity - total_invested
    total_pnl_pct = ((total_pnl / total_invested) * 100).quantize(Decimal("0.01")) if total_invested > 0 else Decimal("0.00")

    return PortfolioSummaryResponse(
        account_id=account.id,
        cash_balance=account.cash_balance,
        equity_value=total_equity,
        invested_value=total_invested,
        total_portfolio_value=total_portfolio_value,
        day_pnl=total_pnl,
        day_pnl_percent=total_pnl_pct,
        positions=position_responses,
    )


@router.get("/history", response_model=PortfolioHistoryResponse)
async def get_portfolio_history(
    timeframe: str = "1D",
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """
    Returns historical portfolio performance data points across requested timeframe (1D, 1W, 1M, 1Y, ALL).
    Calculates portfolio value curve based on user stock holdings.
    """
    user, account = await simulation_engine.get_or_create_user_and_account(db, current_user)

    pos_stmt = select(Position).where(Position.account_id == account.id)
    positions = (await db.execute(pos_stmt)).scalars().all()

    tf = timeframe.upper()
    timeframe_configs = {
        "1D": {"points": 36, "step_sec": 300},
        "1W": {"points": 35, "step_sec": 3600},
        "1M": {"points": 30, "step_sec": 86400},
        "1Y": {"points": 52, "step_sec": 604800},
        "ALL": {"points": 80, "step_sec": 1209600},
    }
    cfg = timeframe_configs.get(tf, timeframe_configs["1D"])
    num_points = cfg["points"]
    step_sec = cfg["step_sec"]
    now_ts = int(time.time())

    if not positions:
        # Zero stock holdings baseline
        points = [
            PortfolioHistoryPoint(
                timestamp=now_ts - ((num_points - 1 - i) * step_sec),
                equity_value=Decimal("0.00"),
                invested_value=Decimal("0.00"),
                pnl=Decimal("0.00"),
                pnl_percent=Decimal("0.00"),
            )
            for i in range(num_points)
        ]
        return PortfolioHistoryResponse(timeframe=tf, points=points)

    from app.api.v1.endpoints.market import get_candles

    symbol_candles = {}
    pos_meta = []

    for pos in positions:
        candles_resp = await get_candles(pos.symbol, tf)
        symbol_candles[pos.symbol] = candles_resp.candles
        buy_ts = (
            int(pos.created_at.timestamp())
            if pos.created_at
            else now_ts
        )
        pos_meta.append({
            "buy_ts": buy_ts,
            "entry_price": pos.average_entry_price,
            "shares": pos.shares,
            "symbol": pos.symbol,
        })

    def get_price_for_pos_at(sym: str, target_ts: int, entry_price: Decimal) -> Decimal:
        candles = symbol_candles.get(sym, [])
        if not candles:
            return entry_price
        # Find closest candle where candle.timestamp <= target_ts
        cand = None
        for c in candles:
            if c.timestamp <= target_ts:
                cand = c
            else:
                break
        if cand:
            return Decimal(str(cand.close))
        # If target_ts is before the first candle of this timeframe, use entry_price
        return entry_price

    points = []
    for i in range(num_points):
        point_ts = now_ts - ((num_points - 1 - i) * step_sec)
        equity_at_i = Decimal("0.00")
        invested_at_i = Decimal("0.00")

        for meta in pos_meta:
            buy_ts = meta["buy_ts"]
            if point_ts < buy_ts:
                # User did not own this position at this point in time
                continue

            shares = meta["shares"]
            entry_price = meta["entry_price"]
            pos_cost = (shares * entry_price).quantize(Decimal("0.01"))
            invested_at_i += pos_cost

            # Price at this timestamp (only after or at purchase time)
            price = get_price_for_pos_at(meta["symbol"], point_ts, entry_price)
            equity_at_i += (shares * price).quantize(Decimal("0.01"))

        pnl_at_i = equity_at_i - invested_at_i
        pnl_pct_at_i = (
            ((pnl_at_i / invested_at_i) * 100).quantize(Decimal("0.01"))
            if invested_at_i > 0
            else Decimal("0.00")
        )

        points.append(
            PortfolioHistoryPoint(
                timestamp=point_ts,
                equity_value=equity_at_i,
                invested_value=invested_at_i.quantize(Decimal("0.01")),
                pnl=pnl_at_i,
                pnl_percent=pnl_pct_at_i,
            )
        )

    # Ensure last point matches the live equity calculation exactly
    live_equity = Decimal("0.00")
    total_live_invested = Decimal("0.00")
    for pos in positions:
        quote = await get_quote(pos.symbol)
        curr_price = (
            Decimal(str(quote["price"]))
            if quote and "price" in quote
            else pos.average_entry_price
        )
        live_equity += (pos.shares * curr_price).quantize(Decimal("0.01"))
        total_live_invested += (pos.shares * pos.average_entry_price).quantize(Decimal("0.01"))

    live_pnl = live_equity - total_live_invested
    live_pnl_pct = (
        ((live_pnl / total_live_invested) * 100).quantize(Decimal("0.01"))
        if total_live_invested > 0
        else Decimal("0.00")
    )

    if points:
        points[-1].equity_value = live_equity
        points[-1].invested_value = total_live_invested
        points[-1].pnl = live_pnl
        points[-1].pnl_percent = live_pnl_pct

    return PortfolioHistoryResponse(timeframe=tf, points=points)
