import uuid
from decimal import Decimal
from datetime import datetime, timezone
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

    # Immediately check against current price
    from datetime import datetime, timezone
    from decimal import Decimal
    from app.core.redis import get_quote
    from app.models.alert import AppNotification

    quote = await get_quote(symbol)
    if quote and "price" in quote:
        curr_price = Decimal(str(quote["price"]))
        now = datetime.now(timezone.utc)
        is_hit = False
        if request.condition.upper() == "ABOVE" and curr_price >= request.target_price:
            is_hit = True
        elif request.condition.upper() == "BELOW" and curr_price <= request.target_price:
            is_hit = True

        if is_hit:
            alert.is_triggered = True
            alert.triggered_at = now
            notif = AppNotification(
                user_id=user.id,
                title=f"Price Alert: {symbol}",
                message=f"{symbol} reached {alert.condition} ${alert.target_price:.2f}! Current: ${curr_price:.2f}",
                notification_type="PRICE_ALERT",
                symbol=symbol,
            )
            db.add(notif)

            # Dispatch Real-Time Push Notification via Firebase Cloud Messaging (FCM)
            try:
                from app.services.fcm_service import send_fcm_price_alert
                send_fcm_price_alert(
                    symbol=symbol,
                    condition=alert.condition,
                    target_price=alert.target_price,
                    current_price=curr_price
                )
            except Exception:
                pass

    db.add(alert)
    await db.commit()
    await db.refresh(alert)
    return alert


@router.post("/test-fcm")
async def trigger_test_fcm_price_alert(
    symbol: str = "AAPL",
    target_price: Decimal = Decimal("240.00"),
    current_price: Decimal = Decimal("241.50"),
    condition: str = "ABOVE",
):
    """
    Test endpoint to dispatch an immediate real-time price alert push notification via FCM.
    """
    from app.services.fcm_service import send_fcm_price_alert
    message_id = send_fcm_price_alert(
        symbol=symbol,
        condition=condition,
        target_price=target_price,
        current_price=current_price
    )
    return {
        "status": "success" if message_id else "fallback",
        "symbol": symbol,
        "message_id": message_id,
        "detail": f"Price alert notification dispatched for {symbol}."
    }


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
