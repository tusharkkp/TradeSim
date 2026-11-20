import uuid
from typing import List
from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy import select, delete

from app.core.database import get_db
from app.core.security import get_current_user, AuthenticatedUser
from app.models.alert import PriceAlert
from app.schemas.alert import PriceAlertCreateRequest, PriceAlertResponse
from app.services.simulation_engine import SimulationEngine

router = APIRouter(prefix="/alerts", tags=["Price Alerts"])


@router.get("", response_model=List[PriceAlertResponse])
async def list_user_alerts(
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """Returns active and triggered price alerts for the authenticated user."""
    user, _ = await SimulationEngine.get_or_create_user_and_account(db, current_user)
    stmt = (
        select(PriceAlert)
        .where(PriceAlert.user_id == user.id)
        .order_by(PriceAlert.created_at.desc())
    )
    result = await db.execute(stmt)
    return result.scalars().all()


@router.post("", response_model=PriceAlertResponse, status_code=status.HTTP_201_CREATED)
async def create_price_alert(
    request: PriceAlertCreateRequest,
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """Creates a new price trigger alert (e.g. notify when TSLA crosses ABOVE $250.00)."""
    user, _ = await SimulationEngine.get_or_create_user_and_account(db, current_user)
    symbol = request.symbol.upper()

    alert = PriceAlert(
        user_id=user.id,
        symbol=symbol,
        target_price=request.target_price,
        condition=request.condition.upper(),
        is_triggered=False,
    )
    db.add(alert)
    await db.commit()
    await db.refresh(alert)
    return alert


@router.delete("/{alert_id}")
async def delete_price_alert(
    alert_id: uuid.UUID,
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """Deletes an active price alert."""
    user, _ = await SimulationEngine.get_or_create_user_and_account(db, current_user)
    stmt = select(PriceAlert).where(
        PriceAlert.id == alert_id, PriceAlert.user_id == user.id
    )
    alert = (await db.execute(stmt)).scalar_one_or_none()
    if not alert:
        raise HTTPException(status_code=404, detail="Alert not found")

    await db.delete(alert)
    await db.commit()
    return {"message": "Alert deleted successfully"}
