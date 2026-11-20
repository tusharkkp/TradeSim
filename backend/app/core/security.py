from typing import Optional
from fastapi import Header, HTTPException, status, Depends
import firebase_admin
from firebase_admin import auth, credentials
from app.core.config import settings

# Initialize Firebase Admin SDK
_firebase_app: Optional[firebase_admin.App] = None


def init_firebase():
    global _firebase_app
    if _firebase_app is None:
        try:
            if settings.FIREBASE_CREDENTIALS_PATH:
                cred = credentials.Certificate(settings.FIREBASE_CREDENTIALS_PATH)
                _firebase_app = firebase_admin.initialize_app(cred)
            elif settings.FIREBASE_PROJECT_ID:
                _firebase_app = firebase_admin.initialize_app(options={"projectId": settings.FIREBASE_PROJECT_ID})
            else:
                _firebase_app = firebase_admin.initialize_app()
        except Exception:
            # In local development without credentials, fallback smoothly
            pass


class AuthenticatedUser:
    def __init__(self, uid: str, email: str, display_name: Optional[str] = None):
        self.uid = uid
        self.email = email
        self.display_name = display_name or email.split("@")[0]


async def get_current_user(
    authorization: Optional[str] = Header(None)
) -> AuthenticatedUser:
    """
    Validates Firebase Bearer JWT ID Token.
    Supports a mock token in development mode if enabled.
    """
    if not authorization or not authorization.startswith("Bearer "):
        # Dev fallback: allow test user if mock auth enabled
        if settings.ENABLE_MOCK_AUTH:
            return AuthenticatedUser(
                uid="mock_user_dev_123",
                email="dev_trader@tradesim.com",
                display_name="Dev Trader"
            )
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Missing or invalid Authorization header",
            headers={"WWW-Authenticate": "Bearer"},
        )

    token = authorization.split("Bearer ")[-1].strip()

    # Mock token support for local development and test automation
    if settings.ENABLE_MOCK_AUTH and token.startswith("mock_token_"):
        uid = token.replace("mock_token_", "")
        return AuthenticatedUser(
            uid=uid,
            email=f"{uid}@tradesim.com",
            display_name=f"User {uid}"
        )

    try:
        init_firebase()
        decoded_token = auth.verify_id_token(token)
        return AuthenticatedUser(
            uid=decoded_token["uid"],
            email=decoded_token.get("email", ""),
            display_name=decoded_token.get("name"),
        )
    except Exception as e:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail=f"Invalid or expired authentication token: {str(e)}",
            headers={"WWW-Authenticate": "Bearer"},
        )
