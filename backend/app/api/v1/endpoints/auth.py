from decimal import Decimal
from fastapi import APIRouter, Depends
from sqlalchemy import select, delete
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.database import get_db
from app.core.security import get_current_user, AuthenticatedUser
from app.models.user import User
from app.models.account import Account
from app.models.position import Position
from app.models.ledger import TransactionsLedger
from app.schemas.user import UserResponse
from app.schemas.account import AccountResponse
from app.services.simulation_engine import simulation_engine

router = APIRouter(prefix="/auth", tags=["Authentication & Profile"])


@router.get("/me", response_model=UserResponse)
async def get_or_register_me(
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """
    Returns current user info.
    Auto-registers user and initializes $100,000 virtual balance on first sign-in.
    """
    user, _ = await simulation_engine.get_or_create_user_and_account(db, current_user)
    return user


@router.post("/reset-account", response_model=AccountResponse)
async def reset_account(
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """
    Resets user's virtual account balance back to $100,000 and clears all positions.
    """
    user, account = await simulation_engine.get_or_create_user_and_account(db, current_user)

    # 1. Clear all positions
    await db.execute(delete(Position).where(Position.account_id == account.id))

    # 2. Reset balance
    account.cash_balance = Decimal("100000.0000")

    # 3. Add ledger entry
    ledger = TransactionsLedger(
        account_id=account.id,
        transaction_type="ACCOUNT_RESET",
        amount=Decimal("100000.0000"),
        balance_after=account.cash_balance,
        description="Account Reset: Restored $100,000 initial virtual balance",
    )
    db.add(ledger)
    await db.commit()
    await db.refresh(account)

    return account
