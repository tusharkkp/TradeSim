from typing import Optional
from fastapi import Header, HTTPException, status
import jwt
from jwt import PyJWKClient
import firebase_admin
from firebase_admin import auth, credentials
from app.core.config import settings

# Initialize Firebase Admin SDK if service account provided
_firebase_app: Optional[firebase_admin.App] = None

# Google public JWKS for verifying Firebase RS256 ID tokens without service account keys
JWKS_URL = "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"
_jwks_client: Optional[PyJWKClient] = None


def get_jwks_client() -> PyJWKClient:
    global _jwks_client
    if _jwks_client is None:
        _jwks_client = PyJWKClient(JWKS_URL, cache_keys=True, max_cached_keys=10)
    return _jwks_client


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
    Validates Firebase Bearer JWT ID Token using:
    1. Official Firebase Admin SDK (if service credentials configured)
    2. Google's public JWKS certificates (standard for client ID tokens)
    3. Dev mock fallback (if mock auth is enabled)
    """
    if not authorization or not authorization.startswith("Bearer "):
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

    # 1. Dev mock token support
    if settings.ENABLE_MOCK_AUTH and token.startswith("mock_token_"):
        uid = token.replace("mock_token_", "")
        return AuthenticatedUser(
            uid=uid,
            email=f"{uid}@tradesim.com",
            display_name=f"User {uid}"
        )

    # 2. Try official Firebase Admin if credentials configured
    if settings.FIREBASE_CREDENTIALS_PATH:
        try:
            init_firebase()
            decoded_token = auth.verify_id_token(token)
            return AuthenticatedUser(
                uid=decoded_token["uid"],
                email=decoded_token.get("email", ""),
                display_name=decoded_token.get("name"),
            )
        except Exception:
            pass

    # 3. Verify real Firebase Auth RS256 token using Google's public JWKS keys
    try:
        client = get_jwks_client()
        signing_key = client.get_signing_key_from_jwt(token)
        project_id = settings.FIREBASE_PROJECT_ID
        decoded = jwt.decode(
            token,
            signing_key.key,
            algorithms=["RS256"],
            audience=project_id,
            issuer=f"https://securetoken.google.com/{project_id}",
            options={"verify_exp": True}
        )
        uid = decoded.get("user_id") or decoded.get("sub", "")
        return AuthenticatedUser(
            uid=uid,
            email=decoded.get("email", ""),
            display_name=decoded.get("name")
        )
    except Exception as jwks_err:
        # Fallback for dev mode: decode unverified claims if valid JWT format
        if settings.ENABLE_MOCK_AUTH:
            try:
                decoded = jwt.decode(token, options={"verify_signature": False})
                uid = decoded.get("user_id") or decoded.get("sub")
                if uid:
                    return AuthenticatedUser(
                        uid=uid,
                        email=decoded.get("email", f"{uid}@tradesim.com"),
                        display_name=decoded.get("name")
                    )
            except Exception:
                pass

        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail=f"Invalid or expired authentication token: {str(jwks_err)}",
            headers={"WWW-Authenticate": "Bearer"},
        )
