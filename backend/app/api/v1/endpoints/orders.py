import uuid
from typing import List
from fastapi import APIRouter, Depends, status
from sqlalchemy import select, desc
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.database import get_db
from app.core.security import get_current_user, AuthenticatedUser
from app.models.user import User
from app.models.order import Order
from app.schemas.order import OrderCreateRequest, OrderResponse
from app.services.simulation_engine import simulation_engine

router = APIRouter(prefix="/orders", tags=["Orders"])


@router.post("", response_model=OrderResponse, status_code=status.HTTP_201_CREATED)
async def place_order(
    order_req: OrderCreateRequest,
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """
    Submits a virtual trade order (Market, Limit, or Stop Loss).
    Validates purchasing power and executes atomically.
    """
    user, account = await simulation_engine.get_or_create_user_and_account(db, current_user)

    order = await simulation_engine.create_and_process_order(
        session=db,
        account=account,
        symbol=order_req.symbol,
        side=order_req.side,
        order_type=order_req.order_type,
        quantity=order_req.quantity,
        target_price=order_req.target_price,
        idempotency_key=order_req.idempotency_key,
    )
    return order


@router.delete("/{order_id}", response_model=OrderResponse)
async def cancel_order(
    order_id: uuid.UUID,
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """Cancels a pending order."""
    user, account = await simulation_engine.get_or_create_user_and_account(db, current_user)
    return await simulation_engine.cancel_pending_order(db, account, order_id)


@router.get("", response_model=List[OrderResponse])
async def list_orders(
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """Returns order history for the authenticated user."""
    user, account = await simulation_engine.get_or_create_user_and_account(db, current_user)

    order_stmt = (
        select(Order)
        .where(Order.account_id == account.id)
        .order_by(desc(Order.created_at))
        .limit(50)
    )
    orders = (await db.execute(order_stmt)).scalars().all()
    return orders
