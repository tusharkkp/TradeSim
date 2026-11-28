import logging
from decimal import Decimal
from typing import Optional
from firebase_admin import messaging
from app.core.config import settings

logger = logging.getLogger(__name__)


def send_fcm_price_alert(
    symbol: str,
    condition: str,
    target_price: Decimal,
    current_price: Decimal,
    topic: Optional[str] = None
) -> Optional[str]:
    """
    Dispatches a real-time push notification for a stock price alert via Firebase Cloud Messaging (FCM).
    Delivers to universal topic 'price_alerts' and stock-specific topic 'price_alerts_{symbol}'.
    """
    sym = symbol.upper().strip()
    cond = condition.upper().strip()
    target_flt = float(target_price)
    curr_flt = float(current_price)

    title = f"Price Alert: {sym}"
    body = f"{sym} crossed {cond} ${target_flt:,.2f}! Current: ${curr_flt:,.2f}"
    target_topic = topic or "price_alerts"

    try:
        # Build FCM Message payload with high Android priority and notification channel
        message = messaging.Message(
            notification=messaging.Notification(
                title=title,
                body=body,
            ),
            data={
                "type": "PRICE_ALERT",
                "symbol": sym,
                "condition": cond,
                "target_price": f"{target_flt:.2f}",
                "current_price": f"{curr_flt:.2f}",
                "title": title,
                "body": body,
            },
            android=messaging.AndroidConfig(
                priority="high",
                notification=messaging.AndroidNotification(
                    channel_id="price_alerts",
                    default_sound=True,
                    default_vibrate_timings=True,
                ),
            ),
            topic=target_topic,
        )

        response = messaging.send(message)
        logger.info(f"FCM Price Alert successfully dispatched for {sym} to topic '{target_topic}': {response}")
        return response
    except Exception as e:
        logger.error(f"Failed to dispatch FCM Price Alert for {sym} via Firebase Admin SDK: {e}")
        return None
