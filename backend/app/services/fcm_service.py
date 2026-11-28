import json
import logging
import os
import time
from decimal import Decimal
from typing import Optional
import httpx

logger = logging.getLogger(__name__)

# Token caching for Google OAuth2
_cached_token: Optional[str] = None
_token_expiry: float = 0.0


def _get_access_token() -> Optional[str]:
    """Retrieves and refreshes the Google OAuth2 access token for FCM V1 API."""
    global _cached_token, _token_expiry
    now = time.time()
    if _cached_token and now < (_token_expiry - 120):
        return _cached_token

    creds_path = os.path.join(os.path.dirname(__file__), "..", "core", "fcm_credentials.json")
    if not os.path.exists(creds_path):
        logger.error(f"FCM credentials file not found at {creds_path}")
        return None

    try:
        with open(creds_path, "r", encoding="utf-8") as f:
            creds = json.load(f)

        refresh_token = creds.get("refresh_token")
        client_id = creds.get("client_id")
        client_secret = creds.get("client_secret")

        resp = httpx.post(
            "https://oauth2.googleapis.com/token",
            data={
                "grant_type": "refresh_token",
                "client_id": client_id,
                "client_secret": client_secret,
                "refresh_token": refresh_token,
            },
            timeout=10.0,
        )
        if resp.status_code == 200:
            data = resp.json()
            _cached_token = data.get("access_token")
            expires_in = data.get("expires_in", 3600)
            _token_expiry = now + expires_in
            logger.info("Successfully refreshed FCM OAuth2 access token")
            return _cached_token
        else:
            logger.error(f"Failed to refresh FCM access token: {resp.status_code} {resp.text}")
            return None
    except Exception as e:
        logger.error(f"Exception refreshing FCM access token: {e}")
        return None


def send_fcm_price_alert(
    symbol: str,
    condition: str,
    target_price: Decimal,
    current_price: Decimal,
    topic: Optional[str] = None,
) -> Optional[str]:
    """
    Dispatches a real-time push notification for a stock price alert via Firebase Cloud Messaging (FCM HTTP v1).
    Delivers to universal topic 'price_alerts' and stock-specific topic 'price_alerts_{symbol}'.
    """
    sym = symbol.upper().strip()
    cond = condition.upper().strip()
    target_flt = float(target_price)
    curr_flt = float(current_price)

    title = f"Price Alert: {sym}"
    body = f"{sym} crossed {cond} ${target_flt:,.2f}! Current: ${curr_flt:,.2f}"
    target_topic = topic or "price_alerts"

    token = _get_access_token()
    if not token:
        logger.warning(f"No FCM access token available. Skipping FCM notification for {sym}.")
        return None

    payload = {
        "message": {
            "topic": target_topic,
            "notification": {
                "title": title,
                "body": body,
            },
            "android": {
                "priority": "high",
                "notification": {
                    "channel_id": "price_alerts",
                    "default_sound": True,
                    "default_vibrate_timings": True,
                },
            },
            "data": {
                "type": "PRICE_ALERT",
                "symbol": sym,
                "condition": cond,
                "target_price": f"{target_flt:.2f}",
                "current_price": f"{curr_flt:.2f}",
                "title": title,
                "body": body,
            },
        }
    }

    try:
        creds_path = os.path.join(os.path.dirname(__file__), "..", "core", "fcm_credentials.json")
        project_id = "tradesim-platform-71f"
        if os.path.exists(creds_path):
            with open(creds_path, "r", encoding="utf-8") as f:
                project_id = json.load(f).get("project_id", project_id)

        url = f"https://fcm.googleapis.com/v1/projects/{project_id}/messages:send"
        headers = {
            "Authorization": f"Bearer {token}",
            "Content-Type": "application/json; UTF-8",
        }
        with httpx.Client(timeout=10.0) as client:
            resp = client.post(url, json=payload, headers=headers)

        if resp.status_code == 200:
            result = resp.json()
            message_id = result.get("name")
            logger.info(f"FCM Price Alert successfully dispatched for {sym} to topic '{target_topic}': {message_id}")
            return message_id
        else:
            logger.error(f"FCM V1 API returned error ({resp.status_code}): {resp.text}")
            return None
    except Exception as e:
        logger.error(f"Failed to dispatch FCM Price Alert for {sym} via FCM HTTP v1: {e}")
        return None
