import uuid
from typing import List
from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy import select, update, delete

from app.core.database import get_db
from app.core.security import get_current_user, AuthenticatedUser
from app.models.alert import AppNotification
from app.schemas.alert import NotificationResponse, NotificationListResponse
from app.services.simulation_engine import SimulationEngine

router = APIRouter(prefix="/notifications", tags=["Notifications"])


@router.get("", response_model=NotificationListResponse)
async def get_user_notifications(
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """Returns all notifications for the current user and unread count."""
    user, _ = await SimulationEngine.get_or_create_user_and_account(db, current_user)
    stmt = (
        select(AppNotification)
        .where(AppNotification.user_id == user.id)
        .order_by(AppNotification.created_at.desc())
        .limit(50)
    )
    result = await db.execute(stmt)
    notifications = result.scalars().all()

    unread_count = sum(1 for n in notifications if not n.is_read)
    return NotificationListResponse(
        notifications=notifications,
        unread_count=unread_count,
    )


@router.post("/{notification_id}/read")
async def mark_notification_as_read(
    notification_id: uuid.UUID,
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """Marks a single notification as read."""
    user, _ = await SimulationEngine.get_or_create_user_and_account(db, current_user)
    stmt = select(AppNotification).where(
        AppNotification.id == notification_id, AppNotification.user_id == user.id
    )
    notif = (await db.execute(stmt)).scalar_one_or_none()
    if not notif:
        raise HTTPException(status_code=404, detail="Notification not found")

    notif.is_read = True
    await db.commit()
    return {"message": "Marked as read"}


@router.post("/read-all")
async def mark_all_notifications_as_read(
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """Marks all user notifications as read."""
    user, _ = await SimulationEngine.get_or_create_user_and_account(db, current_user)
    stmt = (
        update(AppNotification)
        .where(AppNotification.user_id == user.id, AppNotification.is_read == False)
        .values(is_read=True)
    )
    await db.execute(stmt)
    await db.commit()
    return {"message": "All marked as read"}


@router.delete("/{notification_id}")
async def delete_notification(
    notification_id: uuid.UUID,
    current_user: AuthenticatedUser = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """Deletes a notification."""
    user, _ = await SimulationEngine.get_or_create_user_and_account(db, current_user)
    stmt = select(AppNotification).where(
        AppNotification.id == notification_id, AppNotification.user_id == user.id
    )
    notif = (await db.execute(stmt)).scalar_one_or_none()
    if not notif:
        raise HTTPException(status_code=404, detail="Notification not found")

    await db.delete(notif)
    await db.commit()
    return {"message": "Notification deleted"}
