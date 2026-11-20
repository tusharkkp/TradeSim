# TradeSim — Architecture Decisions & Tech Stack

This document captures all architectural, infrastructure, and technical decisions made for the **TradeSim (Virtual Stock Trading Simulator)** project.

---

## 1. Project Overview

- **Project Name:** TradeSim
- **Description:** Real-time Virtual Stock Trading Simulator mobile application and backend platform.
- **Core Purpose:** Enable users to learn stock trading, test financial strategies, and compete in tournaments with zero financial risk.
- **Key Principles:**
  - **Server-Authoritative Simulation:** Prevent client-side cheating or balance manipulation. All trades, orders, and balances are validated and executed by the backend against actual market prices.
  - **Single Source of Truth:** Offline-first Android architecture using Room database synced with backend PostgreSQL.
  - **Proxy Ingestion Pattern:** Backend ingests market data from provider and fans out to clients via Redis Pub/Sub and WebSockets (protects API keys and rate limits).

---

## 2. Technical Stack Matrix

### 2.1 Android Client (Mobile)

| Layer / Role             | Technology Selected                                  | Rationale                                                  |
| :----------------------- | :--------------------------------------------------- | :--------------------------------------------------------- |
| **Language**             | Kotlin 2.x                                           | Modern, null-safe, official language for Android           |
| **UI Toolkit**           | Jetpack Compose + Material 3                         | Declarative, modern UI development, smooth animations      |
| **Architecture**         | Modern Android Architecture (MAD) + MVI + Clean Arch | Strict Unidirectional Data Flow (UDF), predictable state   |
| **Concurrency**          | Kotlin Coroutines & Flow                             | Asynchronous non-blocking pipelines, native stream support |
| **Local Cache (DB)**     | Room Database (SQLite)                               | Offline persistence for positions, orders, and watchlists  |
| **Key-Value Store**      | Jetpack DataStore (Preferences)                      | Modern, transactional replacement for SharedPreferences    |
| **REST Networking**      | Ktor Client (or Retrofit + OkHttp)                   | Multiplatform-ready, coroutine-native HTTP client          |
| **WebSocket Client**     | Ktor WebSocket / OkHttp WebSocket                    | Persistent, bi-directional connection for streaming ticks  |
| **Dependency Injection** | Google Hilt                                          | Official Android DI standard, lifecycle-aware injection    |
| **Financial Charting**   | Compose Canvas / Vico / MPAndroidChart               | High-performance interactive candlestick & line charts     |
| **Serialization**        | `kotlinx.serialization`                              | Fast, reflection-free JSON serialization                   |

---

### 2.2 Backend (Cloud Server)

| Layer / Role         | Technology Selected                                | Rationale                                                                                    |
| :------------------- | :------------------------------------------------- | :------------------------------------------------------------------------------------------- |
| **Language**         | Python 3.11+                                       | Leading language for financial logic and data processing                                     |
| **Web Framework**    | FastAPI (ASGI on Uvicorn)                          | High performance, native `async`/`await`, built-in WebSockets                                |
| **Authentication**   | **Firebase Authentication** (`firebase-admin` SDK) | Secure JWT ID token verification; Google One-Tap, Email/Password, zero password storage risk |
| **Database ORM**     | SQLAlchemy 2.0 (Async)                             | Non-blocking async ORM with ACID transaction support                                         |
| **DB Driver**        | `asyncpg`                                          | Fastest asynchronous PostgreSQL driver for Python                                            |
| **DB Migrations**    | Alembic                                            | Version-controlled schema migrations                                                         |
| **Cache & Pub/Sub**  | Redis (via `redis.asyncio`)                        | In-memory quote caching, Pub/Sub fan-out, leaderboards                                       |
| **Background Tasks** | `asyncio.create_task` / Celery                     | Continuous market data ingestion and order matching                                          |
| **Validation**       | Pydantic v2                                        | Type validation and automatic OpenAPI/Swagger generation                                     |

---

### 2.3 Data Storage & External Providers

| Layer / Role             | Provider / Tool                  | Purpose                                                               |
| :----------------------- | :------------------------------- | :-------------------------------------------------------------------- |
| **Market Data Provider** | **Finnhub.io**                   | Real-time US stock trade WebSocket stream, company profiles, news     |
| **Relational Database**  | **PostgreSQL 16**                | Core transactional store: users, accounts, balances, orders, ledger   |
| **In-Memory Store**      | **Redis 7**                      | Live ticker cache (`quote:{symbol}`), WebSocket channels, leaderboard |
| **Time-Series Store**    | TimescaleDB (optional extension) | Historical OHLCV candlestick aggregation                              |

---

## 3. Scope & Feature Roadmap

### 3.1 In-Scope: Phase 1 (Core MVP)

- **Virtual Account & Onboarding:**
  - Default virtual starting balance: **$100,000 USD**.
  - Account reset feature to restore initial balance.
- **Market Watch & Discovery:**
  - Live Watchlist with real-time green/red price updates.
  - Market Movers (Top Gainers, Top Losers, Most Active).
  - Ticker & company name search powered by Finnhub API.
- **Stock Detail & Interactive Charting:**
  - Line and Candlestick charts across multiple intervals (`1D`, `1W`, `1M`, `1Y`, `ALL`).
  - Live quote ticker streaming via WebSocket.
  - Key financial metrics (Market Cap, 52W High/Low, P/E ratio, Volume).
  - Company news feed via Finnhub REST API.
- **Order Execution Ticket:**
  - **Market Orders:** Immediate fill against live market price.
  - **Limit Orders:** Triggers automatically when target market price is reached.
  - Order sizing by share count or dollar value (fractional shares supported).
  - Pre-order purchasing power validation (cheat-proof, prevents negative balances).
- **Portfolio & Performance Dashboard:**
  - Total Net Worth card: $\text{Cash} + \sum(\text{Shares} \times \text{Current Price})$.
  - Real-time Day P&L and All-Time P&L ($ and %).
  - Open positions list with unrealized P&L per asset.
  - Full order history (Pending, Executed, Cancelled).

---

### 3.2 In-Scope: Phase 2 (Advanced Realism & Trader Tools)

- **Risk Management Orders:**
  - **Stop-Loss** and **Take-Profit** bracket orders.
- **Technical Chart Indicators:**
  - Moving Averages (SMA 20/50/200, EMA).
  - Relative Strength Index (RSI) and Volume histogram overlays.
- **Execution Realism Simulation:**
  - Bid-Ask spread matching and simulated execution latency (50–200ms) with slippage models.
- **Price Alerts & Notifications:**
  - Push notifications on target price hits and order execution fills.
- **24/7 Off-Hours Simulation:**
  - Weekend/evening simulation engine (synthetic market generator or 24/7 crypto pairs) so users can trade when NYSE/NASDAQ is closed.

---

### 3.3 Deferred: Phase 3 (Future Considerations)

- _Deferred for now:_ Global Leaderboard, Private Tournaments/Leagues, Badges, and Social Trading Feeds.

---

## 4. Key Architectural Decisions (ADRs)

### Decision 1: Market Data Provider — Finnhub.io

- **Decision:** Selected **Finnhub.io** as the primary market data feed.
- **Why:** Offers a free real-time WebSocket for US stock trades, 60 requests/min REST tier, and rich metadata (news, company logos, financials).
- **Off-Hours Handling:** To handle evenings and weekends when stock markets are closed, a synthetic market simulation (Geometric Brownian Motion) or 24/7 crypto ticker feed (Binance/Coinbase) will be supported for continuous testing.

### Decision 2: Ingestion Proxy Pattern (Backend Fan-Out)

- **Decision:** Android clients **never** connect directly to Finnhub.io.
- **Why:**
  1. Prevents exposing the secret Finnhub API key in the Android APK.
  2. Bypasses rate limits: 1,000 Android users would instantly crash Finnhub free quotas.
- **Implementation:** The FastAPI backend opens **one** persistent WebSocket to Finnhub, caches the latest prices in Redis, and broadcasts them down to Android clients via internal WebSockets and Redis Pub/Sub.

### Decision 3: Server-Authoritative Trading & Double-Entry Ledger

- **Decision:** All order execution, balance deduction, and position calculations occur exclusively on the backend.
- **Why:** Ensures the simulator is cheat-proof and fair.
- **Implementation:**
  - Every trade checks purchasing power in an atomic PostgreSQL transaction.
  - Every execution logs a credit/debit record in `transactions_ledger` for auditability.
  - Client-side order submissions include an `Idempotency-Key` (UUIDv4) to prevent double-execution from flaky network retries.

### Decision 4: Offline-First Android Architecture (MAD + Room)

- **Decision:** The Android app uses Room Database as its local single source of truth.
- **Why:** Instant UI loading, zero blank screens on launch, and resilience when users enter offline zones or lose signal.
- **Implementation:**
  - Network responses are written directly to Room.
  - ViewModels observe Room entities using reactive Kotlin `Flow`.
  - High-frequency live quotes bypass Room and update in-memory `UiState` directly with `.conflate()` throttling to preserve 60–120 FPS.

---

## 4. Hosting & Deployment Strategy

### Phase 1: Local Development (Current)

- **Database & Cache:** Docker Compose running on local PC (`postgres:16-alpine` and `redis:7-alpine`).
- **Backend:** FastAPI running locally on `http://localhost:8000`.
- **Android Emulator Access:** Connects to host machine via `http://10.0.2.2:8000`.
- **Physical Phone Access:** Connects over local Wi-Fi (`http://192.168.1.X:8000`) or via **ngrok**.

### Phase 2: Cloud Staging & Testing

- **PostgreSQL:** Managed instance on **Supabase** or **Neon.tech** (Free Tier).
- **Redis:** Serverless Redis on **Upstash** (Free Tier).
- **FastAPI Backend:** Containerized deployment on **Render.com** or **Railway.app** (Free/Hobby Tier).

### Phase 3: Production at Scale

- **AWS / GCP:** Managed PostgreSQL (RDS/Cloud SQL) + Managed Redis (ElastiCache/Memorystore) + Containerized backend (ECS/Cloud Run).

---

## 5. Repository Structure Blueprint

```text
TradeSim/
├── PROJECT_DECISIONS.md        <-- (This Document)
├── docker-compose.yml          <-- Local Postgres & Redis containers
├── docs/
│   └── SYSTEM_ARCHITECTURE.md  <-- Comprehensive architecture & diagrams
├── backend/                    <-- Python FastAPI Backend
│   ├── app/
│   │   ├── main.py             <-- FastAPI app entrypoint
│   │   ├── core/               <-- Config, security, database sessions
│   │   ├── models/             <-- SQLAlchemy DB models
│   │   ├── schemas/            <-- Pydantic request/response schemas
│   │   ├── api/                <-- REST routes & WebSocket router
│   │   ├── services/           <-- Sim engine, Finnhub ingestion worker
│   │   └── db/                 <-- Alembic migrations
│   ├── requirements.txt
│   └── Dockerfile
└── android/                    <-- Android Project (Kotlin + Compose)
    ├── app/                    <-- Application module & DI setup
    ├── core/
    │   ├── model/              <-- Domain models (Stock, Order, Portfolio)
    │   ├── data/               <-- Repositories & Room DB
    │   └── network/            <-- Ktor REST & WebSocket clients
    └── feature/
        ├── market/             <-- Market watch & interactive charts
        ├── portfolio/          <-- Balance, positions, P&L
        └── order/              <-- Order ticket & trade execution
```
