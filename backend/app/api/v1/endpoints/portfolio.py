from decimal import Decimal
from fastapi import APIRouter, Depends
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.database import get_db
from app.core.security import get_current_user, AuthenticatedUser
from app.core.redis import get_quote
from app.models.user import User
from app.models.position import Position
from app.schemas.account import PortfolioSummaryResponse, PositionResponse
from app.services.simulation_engine import simulation_engine

router = APIRouter(prefix="/portfolio", tags=["Portfolio"])


@router.get("", response_model=PortfolioSummaryResponse)
async def get_portfolio(
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """
    Returns full portfolio summary: cash, open positions, unrealized P&L, and net worth.
    """
    user, account = await simulation_engine.get_or_create_user_and_account(db, current_user)

    # Fetch positions
    pos_stmt = select(Position).where(Position.account_id == account.id)
    positions = (await db.execute(pos_stmt)).scalars().all()

    total_equity = Decimal("0.0000")
    position_responses = []

    for pos in positions:
        quote = await get_quote(pos.symbol)
        curr_price = Decimal(str(quote["price"])) if quote and "price" in quote else pos.average_entry_price

        market_val = (pos.shares * curr_price).quantize(Decimal("0.0001"))
        cost_basis = (pos.shares * pos.average_entry_price).quantize(Decimal("0.0001"))
        unrealized_pnl = market_val - cost_basis
        unrealized_pnl_pct = ((unrealized_pnl / cost_basis) * 100).quantize(Decimal("0.01")) if cost_basis > 0 else Decimal("0")

        total_equity += market_val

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

    total_portfolio_value = account.cash_balance + total_equity
    starting_balance = Decimal("100000.0000")
    day_pnl = total_portfolio_value - starting_balance
    day_pnl_pct = ((day_pnl / starting_balance) * 100).quantize(Decimal("0.01"))

    return PortfolioSummaryResponse(
        account_id=account.id,
        cash_balance=account.cash_balance,
        equity_value=total_equity,
        total_portfolio_value=total_portfolio_value,
        day_pnl=day_pnl,
        day_pnl_percent=day_pnl_pct,
        positions=position_responses,
    )
