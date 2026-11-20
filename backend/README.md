# TradeSim — FastAPI Backend Service

Asynchronous Python backend powering the **TradeSim** virtual stock trading simulator.

---

## 1. Quick Start

### Option A: Run with Docker Compose (Recommended)
From the project root:
```bash
docker compose up --build
```
This automatically boots:
- **PostgreSQL 16** on `localhost:5432`
- **Redis 7** on `localhost:6379`
- **FastAPI API & WebSockets** on `http://localhost:8000`

### Option B: Run Python Locally
1. Ensure Postgres and Redis are running (`docker compose up -d postgres redis`).
2. Navigate to `backend/`:
   ```bash
   cd backend
   python -m venv venv
   .\venv\Scripts\activate      # Windows
   pip install -r requirements.txt
   uvicorn app.main:app --reload --port 8000
   ```

---

## 2. Interactive API Documentation
- **Swagger UI:** [http://localhost:8000/docs](http://localhost:8000/docs)
- **ReDoc:** [http://localhost:8000/redoc](http://localhost:8000/redoc)

---

## 3. Endpoints Overview

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/health` | Service health status |
| `GET` | `/api/v1/auth/me` | Current user profile, auto-initializes $100k balance |
| `POST`| `/api/v1/auth/reset-account` | Resets account balance to $100k and wipes positions |
| `GET` | `/api/v1/portfolio` | Real-time net worth, cash balance, and open positions |
| `POST`| `/api/v1/orders` | Place a virtual trade (Market or Limit) |
| `GET` | `/api/v1/orders` | User's trade order history |
| `GET` | `/api/v1/market/quote/{symbol}` | Latest cached price from Redis |
| `GET` | `/api/v1/market/search?q={query}` | Search stock symbols |
| `WS`  | `/api/v1/ws/market` | WebSocket stream for live price ticks |

---

## 4. WebSocket Client Usage

Connect to `ws://localhost:8000/api/v1/ws/market`

### Subscribe to Tickers:
```json
{
  "action": "subscribe",
  "symbols": ["AAPL", "TSLA", "NVDA"]
}
```

### Incoming Tick Event:
```json
{
  "symbol": "AAPL",
  "price": "195.84",
  "change": "+0.34",
  "change_percent": "+0.17",
  "volume": "12543000",
  "timestamp": "1732085735123"
}
```
