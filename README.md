<div align="center">

# TradeSim

### AI-Powered Real-Time Paper Trading Simulator & Quantitative Analytics Platform

*Practice risk-free equity trading with real-time WebSocket market streaming, an ACID double-entry financial ledger, custom Compose Canvas candlestick charting, and a sub-second Groq AI + Random Forest quantitative copilot — 24/7.*

<br />

<!-- Project & Community Badges -->
[![GitHub Stars](https://img.shields.io/github/stars/tusharkkp/TradeSim?style=for-the-badge&logo=github&color=00E676)](https://github.com/tusharkkp/TradeSim/stargazers)
[![GitHub Forks](https://img.shields.io/github/forks/tusharkkp/TradeSim?style=for-the-badge&logo=git&color=1E88E5)](https://github.com/tusharkkp/TradeSim/network/members)
[![GitHub Issues](https://img.shields.io/github/issues/tusharkkp/TradeSim?style=for-the-badge&color=FF9800)](https://github.com/tusharkkp/TradeSim/issues)
[![License: MIT](https://img.shields.io/badge/License-MIT-00E676?style=for-the-badge)](LICENSE)

<!-- Tech Stack Badges -->
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3.20-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Android](https://img.shields.io/badge/Android-API_24--36-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)
[![FastAPI](https://img.shields.io/badge/FastAPI-0.111+-009688?style=for-the-badge&logo=fastapi&logoColor=white)](https://fastapi.tiangolo.com/)
[![Python](https://img.shields.io/badge/Python-3.12-3776AB?style=for-the-badge&logo=python&logoColor=white)](https://www.python.org/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Redis](https://img.shields.io/badge/Redis-7_Pub/Sub-DC382D?style=for-the-badge&logo=redis&logoColor=white)](https://redis.io/)
[![Groq AI](https://img.shields.io/badge/Groq_LPU-Qwen_3.8_27B-F55036?style=for-the-badge)](https://groq.com/)
[![Scikit-Learn](https://img.shields.io/badge/Scikit--Learn-Random_Forest-F7931E?style=for-the-badge&logo=scikitlearn&logoColor=white)](https://scikit-learn.org/)
[![Firebase](https://img.shields.io/badge/Firebase-Auth_%26_FCM_v1-FFCA28?style=for-the-badge&logo=firebase&logoColor=black)](https://firebase.google.com/)
[![Docker](https://img.shields.io/badge/Docker-Compose_Ready-2496ED?style=for-the-badge&logo=docker&logoColor=white)](https://www.docker.com/)

<br />

[Features](#-features) •
[Screenshots](#-screenshots) •
[Architecture](#-architecture--workflow) •
[Tech Stack](#-tech-stack) •
[Installation](#-installation-guide) •
[API Docs](#-api-documentation) •
[Roadmap](#-future-scope) •
[Contributing](#-contribution-guide)

</div>

---

## Overview

**TradeSim** is a full-stack, institutional-grade **Android paper trading app and algorithmic simulation engine** engineered to bridge the gap between beginner retail trading simulators and professional quantitative trading terminals.

Starting with a **$100,000.00 virtual trading account**, users can explore live US equities, inspect multi-timeframe candlestick charts rendered natively on **Jetpack Compose Canvas**, execute Market, Limit, Stop-Loss, and Take-Profit orders backed by a **PostgreSQL double-entry ledger**, receive real-time **Firebase Cloud Messaging (FCM v1)** price alerts, and consult **Trade AI** — a hybrid **Scikit-Learn Random Forest + Groq LPU (`qwen/qwen3.8-27b`)** quantitative copilot featuring **1-click trade execution**.

---

## Problem Statement

Most retail traders enter live equity markets without a structured testing environment, quantitative discipline, or proper risk management — leading to preventable capital losses. Existing mobile stock market simulators leave critical pain points unsolved:

- **Weekend & Off-Hours Data Freeze:** Real stock exchanges (NASDAQ/NYSE) operate limited hours. Traditional paper trading apps go completely static on evenings and weekends, making continuous strategy testing and live demos impossible.
- **Ledger Drift & Balance Inconsistency:** Naive simulators update a single `balance` field client-side or without row locking, causing race conditions, negative balances, or balance desync during rapid order execution.
- **Laggy Charts & High-Latency Polling:** Polling REST APIs for quotes drains battery and introduces multi-second latency, while heavy third-party charting views drop frames under frequent tick updates.
- **Paywalled or Non-Actionable AI Analysis:** Generic LLM chatbots hallucinate prices without real-time market context or technical indicators and provide no seamless path to act on a setup.

### How TradeSim Solves These Pain Points

1. **Dual-Mode 24/7 Market Pipeline:** Streams authentic trades from **Finnhub WebSockets** and **Yahoo Finance (`yfinance`)** candles, while seamlessly anchoring a **Geometric Brownian Motion (GBM)** stochastic tick worker to Friday's closing prices during off-market hours.
2. **Server-Authoritative Double-Entry Bookkeeping:** Every deposit, buy, sell, and account reset writes immutable audit records into PostgreSQL (`transactions_ledger`) under atomic async transactions.
3. **Sub-Millisecond Redis Pub/Sub Fan-Out:** Market ticks bypass disk databases, flowing through **Redis 7** in-memory hashes and Pub/Sub channels directly to Android clients via persistent **OkHttp WebSockets**.
4. **Grounded Quant + ML Copilot:** Computes real historical indicators (`EMA 20/50/200`, `RSI 14`, `MACD`, `ATR 14`, `Bollinger Bands`) and trains an in-memory **Random Forest Classifier** before synthesizing an actionable thesis via **Groq LPUs** with **1-Click Buy/Sell** execution.

---

## Features

### User-Facing Features
- **Zero-Risk Virtual Portfolio ($100,000 Starting Capital):** Track live stock holdings valuation, invested cost basis, available cash, total net worth, and unrealized day P&L in real time, with 1-tap account reset.
- **Real-Time Market Screener & Watchlist:** Search equities across 40+ major US tickers (plus dynamic ticker lookup), filter strictly by **Top Gainers** (`> 0%`), **Top Losers** (`< 0%`), **Most Active**, **Tech**, **Finance**, and save favorites to a synced watchlist.
- **Interactive Native Candlestick & Area Charts:** Custom **Jetpack Compose Canvas** charts supporting candlestick & gradient line modes, volume histograms, `1D` / `1W` / `1M` / `1Y` / `ALL` timeframes, and touch-drag candlestick scrubbing.
- **Multi-Type Order Ticket:** Execute **Market**, **Limit**, **Stop Loss**, and **Take Profit** orders with fractional share support, preset quantity chips (`+1`, `+5`, `+10`, `+25`, `Max`), and live required-margin validation.
- **Trade AI Quantitative Copilot:** Multi-session persistent AI chat that renders structured **Trade AI Thesis** tables, 52-week range bars, Support/Resistance levels, ATR Stop Loss & Target Profit zones, Random Forest `ML Win Prob`, portfolio-aware sizing advice, and **1-Click Trade Execution** buttons.
- **Real-Time Price Alerts & Push Notifications:** Create `ABOVE` / `BELOW` target triggers on any ticker and receive instant heads-up notifications via **FCM HTTP v1** even when the app is backgrounded or closed, alongside an in-app Notification Center.
- **OLED Minimalist Dark & Light Themes:** Smooth animated theme toggle, edge-to-edge Material 3 UI, collapsible `enterAlways` top bars, and offline-first local Room database persistence.

### Technical & Engineering Features
- **Server-Authoritative Matching Engine (`SimulationEngine`):** Evaluates open `LIMIT`, `STOP_LOSS`, and `TAKE_PROFIT` orders asynchronously against every incoming market tick.
- **Idempotent Order Processing:** Supports `idempotency_key` deduplication to prevent duplicate trades on flaky mobile networks.
- **Multi-Layer Authentication:** Supports Google **Firebase Auth** Bearer JWT validation via Firebase Admin SDK or Google's public **RS256 JWKS** endpoint, plus local dev mock mode (`ENABLE_MOCK_AUTH`).
- **Offline-First Local Persistence:** Android **Room 2.8.5 (KSP)** caches 9 entity tables (`quotes`, `positions`, `orders`, `accounts`, `watchlists`, `price_alerts`, `notifications`, `ai_chats`, `ai_chat_sessions`) for instant cold-start rendering.
- **Dynamic Server IP Switcher:** Built-in `ServerConfigDialog` lets developers switch backend LAN IP and port directly inside the app without recompiling the APK.

---

## Screenshots

<table align="center">
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/tradesim-home-dashboard-portfolio-bento-ui.jpeg" width="230" alt="TradeSim Home Dashboard OLED Dark UI with Portfolio Value Card and Bento Grid" />
      <br />
      <strong>1. Home Dashboard & Bento Grid</strong>
      <br />
      <sub>Live portfolio valuation, area sparkline, OLED theme toggle & quick navigation</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/tradesim-live-market-screener-watchlist.jpeg" width="230" alt="TradeSim Live Market Screener with Sparklines and Top Gainers Filter" />
      <br />
      <strong>2. Live Market Screener</strong>
      <br />
      <sub>Real-time WebSocket stream, inline sparklines, sector & gainers/losers filters</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/tradesim-stock-detail-candlestick-chart-aapl.jpeg" width="230" alt="TradeSim AAPL Interactive Candlestick Chart built with Jetpack Compose Canvas" />
      <br />
      <strong>3. Compose Canvas Candlestick Chart</strong>
      <br />
      <sub>Multi-timeframe OHLCV candles, volume histogram & touch scrubber</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/tradesim-order-execution-market-limit-stop-loss.jpeg" width="230" alt="TradeSim Order Placement Sheet supporting Market, Limit, and Stop Loss Orders" />
      <br />
      <strong>4. Order Execution Ticket</strong>
      <br />
      <sub>Market, Limit & Stop Loss orders with required margin & balance checks</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/tradesim-trade-ai-quantitative-thesis-table.jpeg" width="230" alt="TradeSim Trade AI Quantitative Thesis Table powered by Groq LPU" />
      <br />
      <strong>5. Trade AI Quantitative Thesis</strong>
      <br />
      <sub>Structured factor breakdown (200 EMA, RSI, MACD) & follow-up chips</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/tradesim-trade-ai-ml-signal-one-click-trade.jpeg" width="230" alt="TradeSim AI Signal Card with Random Forest Win Probability and 1-Click Trade Button" />
      <br />
      <strong>6. ML Signal & 1-Click Execution</strong>
      <br />
      <sub>ATR entry/TP/SL levels, 52W range, ML win probability & instant trade CTA</sub>
    </td>
  </tr>
</table>

---

## Architecture & Workflow

TradeSim follows a **Clean Architecture + Unidirectional Data Flow (MVI)** pattern on Android communicating with an **asynchronous FastAPI microservice backend**, backed by **Redis 7** for real-time state/PubSub and **PostgreSQL 16** for transactional ledger persistence.

### High-Level System Architecture

```mermaid
flowchart TB
    subgraph Client["Android Client (Kotlin + Jetpack Compose)"]
        UI["UI Screens & Custom Canvas Charts"]
        Repo["TradeSimRepository (Single Source of Truth)"]
        Room[("Room SQLite Cache\n9 Entities")]
        WSClient["OkHttp WebSocketManager\n(Auto-Reconnect)"]
        FCMClient["FirebaseMessagingService"]
    end

    subgraph Backend["FastAPI Backend (Python 3.12 Async ASGI)"]
        API["REST API v1 Routers\n(/auth, /portfolio, /orders, /market, /ai, /alerts)"]
        WSServer["WebSocket Server\n(/api/v1/ws/market)"]
        SimEngine["SimulationEngine\n(Order Matcher + Double-Entry Ledger)"]
        QuantML["QuantEngine + GroqAdvisor\n(Random Forest + Qwen 3.8-27b)"]
        FCMService["FCM HTTP v1 OAuth2 Dispatcher"]
    end

    subgraph Ingestion["Market Ingestion Workers"]
        Finnhub["Finnhub WebSocket Worker\n(Live Trades)"]
        MockGBM["Stochastic GBM Worker\n(24/7 Off-Hours Simulation)"]
        YFinance["Yahoo Finance Loader\n(Historical OHLCV & Quotes)"]
    end

    subgraph DataLayer["Data & Messaging Infrastructure"]
        Redis[("Redis 7\nQuote Cache + Candle TTL + Pub/Sub")]
        Postgres[("PostgreSQL 16\nUsers, Accounts, Orders, Positions, Ledger")]
    end

    UI <--> Repo
    Repo <--> Room
    Repo -->|HTTPS REST + Bearer JWT| API
    WSClient <-->|Live Price Ticks JSON| WSServer
    WSClient --> Repo
    FCMService -->|Push Notification| FCMClient

    API --> SimEngine
    API --> QuantML
    API <--> Redis
    SimEngine <--> Postgres
    SimEngine --> FCMService

    Finnhub -->|SET + PUBLISH channel:SYM| Redis
    MockGBM -->|SET + PUBLISH channel:SYM| Redis
    MockGBM -->|Evaluate Limit & Alert Triggers| SimEngine
    YFinance -->|1Y Historical Candles| QuantML
    YFinance -->|Synced Baseline Quotes & Candles| Redis
    Redis -->|Pub/Sub Stream| WSServer
```

### AI & Quantitative ML Pipeline (`Trade AI`)

```mermaid
flowchart LR
    Prompt["User Prompt\n(e.g. 'Analyze NFLX')"] --> Parser["Symbol & Context Extractor\n(Regex + Portfolio State)"]
    Parser --> History["yfinance 1Y Daily OHLCV\n(15-min Memory Cache)"]
    History --> Indicators["Technical Feature Engineering\nEMA 20/50/200 • RSI 14 • MACD • ATR 14 • BB(20,2)"]
    Indicators --> RF["Scikit-Learn RandomForestClassifier\n(30 Trees, Depth 3, 5-Day Forward Target)"]
    RF --> Setup["TradeSetup Contract\nEntry Zone • ATR 1.5x SL • ATR 3.0x TP • P(Up)"]
    Setup --> Groq["Groq LPU Inference\n(qwen/qwen3.8-27b, Temp 0.3)"]
    Groq --> Card["Android Signal Card + Thesis Table\n+ 1-Click BUY/SELL Execution"]
```

### Real-Time Tick, Trigger & Order Settlement Flow

```mermaid
sequenceDiagram
    autonumber
    participant Worker as Finnhub / Mock GBM Worker
    participant Redis as Redis 7 (Cache & Pub/Sub)
    participant WS as FastAPI /ws/market
    participant Engine as SimulationEngine
    participant DB as PostgreSQL 16 Ledger
    participant FCM as FCM HTTP v1
    participant App as Android Client

    Worker->>Redis: HSET tradesim:quote:TSLA & PUBLISH channel:TSLA
    Redis-->>WS: Broadcast tick event
    WS-->>App: Stream JSON tick -> StateFlow UI & live portfolio valuation update
    Worker->>Engine: evaluate_market_triggers(TSLA, new_price)
    alt Pending Limit / Stop Order Price Crossed
        Engine->>DB: Atomic Transaction (Update Order, Position, Account & Ledger)
        Engine->>DB: Insert AppNotification
    end
    alt Active Price Alert Crossed (ABOVE / BELOW)
        Engine->>DB: Mark PriceAlert triggered & create AppNotification
        Engine->>FCM: POST /v1/projects/{id}/messages:send (High Priority)
        FCM-->>App: Heads-up background push notification
    end
```

> For comprehensive **High-Level Design (HLD)**, **Low-Level Design (LLD)**, **Capacity Planning**, and **Architectural Decision Records (ADRs)**, read [ARCHITECTURE.md](ARCHITECTURE.md), [PROJECT_DECISIONS.md](PROJECT_DECISIONS.md), [docs/SYSTEM_ARCHITECTURE.md](docs/SYSTEM_ARCHITECTURE.md), and [docs/DATABASE_SCHEMA.md](docs/DATABASE_SCHEMA.md).

---

## Tech Stack

### Frontend (Android Mobile Client)
| Technology | Version / Library | Why It Was Used |
| :--- | :--- | :--- |
| **Kotlin** | `2.3.20` (JVM 21) | Null-safe, concise modern Android language with first-class coroutines & `Flow` support for reactive streaming. |
| **Jetpack Compose + Material 3** | BOM `2026.03.01` | Declarative UI minimizes layout passes by recomposing only changed price nodes during high-frequency WebSocket ticks. |
| **Compose Canvas** | Native `androidx.compose.ui` | Custom hardware-accelerated candlestick, volume, sparkline, and portfolio performance charts without third-party view bloat. |
| **Navigation 3** | `1.0.1` + ViewModel integration | Type-safe modern Compose navigation across Home, Market, Trade AI, Orders, Portfolio, and Stock Detail screens. |
| **OkHttp + WebSockets** | `4.12.0` | Persistent full-duplex WebSocket streaming with 15s heartbeat pings, exponential backoff reconnect, and clean REST transport. |
| **Kotlinx Serialization** | `1.7.3` | Compile-time JSON serialization without reflection overhead for fast quote parsing. |
| **Room Database + KSP** | `2.8.5` | Local SQLite persistence across 9 entities enabling instant offline cache hydration and multi-session AI chat history. |
| **Firebase Auth & Messaging** | BOM `33.9.0` | Secure authentication (Email/Google) and reliable high-priority background push alerts via `FirebaseMessagingService`. |

### Backend & Real-Time Engine
| Technology | Version / Library | Why It Was Used |
| :--- | :--- | :--- |
| **Python & FastAPI** | Python `3.12`, FastAPI `0.111+` | Native `async`/`await` ASGI concurrency handles WebSockets, DB I/O, and ML pipelines cleanly in one ecosystem. |
| **Uvicorn (Standard)** | `0.30+` | High-performance ASGI server with WebSocket and reload support for low-latency streaming. |
| **Pydantic v2** | `2.7+` & `pydantic-settings` | Strict schema validation for financial decimals (`Numeric(18, 4)`), order constraints, and typed configuration loading. |
| **HTTPX & WebSockets** | `0.27+` / `12.0+` | Non-blocking HTTP/2 dispatch to FCM v1 OAuth2 APIs and upstream Finnhub trade WebSockets. |

### Database, Cache & Messaging
| Technology | Version / Library | Why It Was Used |
| :--- | :--- | :--- |
| **PostgreSQL** | `16-alpine` (SQLAlchemy `2.0` + `asyncpg`) | ACID transactions, strict `CHECK`/FK constraints, and immutable double-entry ledger records prevent balance drift or race conditions. |
| **Redis** | `7-alpine` (`redis[hiredis]`) | Sub-millisecond quote hash storage, 10-minute OHLCV candle TTL caching, and Pub/Sub decoupling ingestion from WebSocket delivery. |

### AI, Machine Learning & Market Feeds
| Technology | Version / Library | Why It Was Used |
| :--- | :--- | :--- |
| **Groq Cloud API** | `groq 0.9+` (`qwen/qwen3.8-27b`) | LPU inference delivers sub-second Time-To-First-Token so Trade AI feels instantaneous on mobile. |
| **Scikit-Learn + Pandas/NumPy** | `1.5+` | Trains an in-memory `RandomForestClassifier` on 6 quantitative features to produce calibrated 5-day directional win probabilities. |
| **yfinance** | `0.2.40+` | Supplies authentic historical daily/intraday OHLCV candles (`1D`–`ALL`) and anchors mock market baselines to real closing prices. |
| **Finnhub.io + GBM Simulator** | `wss://ws.finnhub.io` | Streams real-time US equity trades when open and falls back to Geometric Brownian Motion (`mock_market.py`) 24/7. |

### DevOps & Tooling
| Technology | Version / Purpose | Why It Was Used |
| :--- | :--- | :--- |
| **Docker & Docker Compose** | Multi-container orchestration | Spins up PostgreSQL 16, Redis 7, and FastAPI backend identically across developer machines with healthchecks. |
| **Gradle & AGP** | Gradle `9.1`, AGP `9.0.1` | Version-catalog dependency management (`libs.versions.toml`) and KSP annotation processing for Room. |
| **Pytest & JUnit/Espresso** | Backend & Android verification | Validates async endpoints, order math, and Android UI components. |

---

## Folder Structure

```text
TradeSim/
├── android/                                      # Native Android Application (Kotlin + Compose)
│   ├── app/
│   │   ├── build.gradle.kts                      # App dependencies, Compose BOM, Room KSP, Firebase
│   │   ├── google-services.json                  # (User-supplied) Firebase client config
│   │   └── src/main/
│   │       ├── AndroidManifest.xml               # Permissions (INTERNET, POST_NOTIFICATIONS) & FCM Service
│   │       ├── kotlin/com/mit/tradesim/
│   │       │   ├── MainActivity.kt               # Edge-to-edge host, NetworkConfig & FCM initialization
│   │       │   ├── Navigation.kt                 # Navigation bar, Tab routing & Trade AI IME inset logic
│   │       │   ├── core/
│   │       │   │   ├── auth/                     # Firebase Auth + local Dev Mode fallback manager
│   │       │   │   ├── data/                     # TradeSimRepository (REST + WS + Room sync & live PnL)
│   │       │   │   ├── database/                 # Room Database v5 (9 Entities + 9 DAOs)
│   │       │   │   ├── model/                    # Kotlinx Serializable API/domain models
│   │       │   │   ├── network/                  # ApiClient, WebSocketManager, dynamic NetworkConfig
│   │       │   │   └── notifications/            # TradeSimFirebaseMessagingService (Heads-up alerts)
│   │       │   └── ui/
│   │       │       ├── ai/                       # TradeAIScreen (Multi-session chat + 1-Click trade cards)
│   │       │       ├── auth/                     # ProfileOnboardingScreen & AuthDialog
│   │       │       ├── components/               # InteractiveCandleChart, OrderPlacementSheet, Logos, Alerts
│   │       │       ├── detail/                   # StockDetailScreen (Charts, indicators, Buy/Sell actions)
│   │       │       ├── home/                     # HomeScreen (Holdings Card, Bento Grid, Market Overview)
│   │       │       ├── market/                   # MarketScreen (Search, Watchlist, Gainers/Losers/Sectors)
│   │       │       ├── orders/                   # OrdersScreen (Pending/Filled/Cancelled orders)
│   │       │       ├── portfolio/                # PortfolioScreen (Holdings, Invested, Cash, Performance Chart)
│   │       │       └── theme/                    # OLED Dark/Light color palette & Material 3 typography
│   └── gradle/libs.versions.toml                 # Centralized Gradle Version Catalog
│
├── backend/                                      # FastAPI Python Backend & Simulation Engine
│   ├── Dockerfile                                # Python 3.12-slim container image
│   ├── requirements.txt                          # FastAPI, SQLAlchemy, asyncpg, redis, groq, scikit-learn
│   ├── .env.example                              # Backend environment template
│   └── app/
│       ├── main.py                               # App lifespan, DB init, Redis pool & ingestion workers
│       ├── api/v1/
│       │   ├── api_router.py                     # Aggregates all v1 REST & WebSocket routers
│       │   └── endpoints/                        # ai, alerts, auth, market, notifications, orders, portfolio, watchlist, websocket
│       ├── core/                                 # config.py, database.py, redis.py, security.py (JWT/JWKS)
│       ├── models/                               # SQLAlchemy ORM models (8 PostgreSQL tables)
│       ├── schemas/                              # Pydantic v2 request/response contracts
│       └── services/                             # simulation_engine, quant_engine, groq_service, finnhub_worker, mock_market, real_market, fcm_service
│
├── docs/                                         # Technical Documentation & App Visuals
│   ├── DATABASE_SCHEMA.md                        # PostgreSQL ERD & Redis keyspace schema
│   ├── SYSTEM_ARCHITECTURE.md                    # High-level distributed pipeline notes
│   └── screenshots/                              # Renamed, SEO-organized UI screenshots
│
├── .env.example                                  # Root Docker Compose environment template
├── docker-compose.yml                            # Orchestrates postgres:16-alpine, redis:7-alpine & backend
├── ARCHITECTURE.md                               # Full System Design, HLD, LLD & ADRs (v3.0.0)
├── PROJECT_DECISIONS.md                          # Core engineering trade-offs & decisions log
├── LICENSE                                       # MIT Open-Source License
└── README.md                                     # You are here
```

---

## Installation Guide

### Prerequisites
- **Git**
- **Docker & Docker Compose** (recommended for running Backend + PostgreSQL 16 + Redis 7 in one command)
- **Android Studio** (Ladybug / Meerkat or newer) with **JDK 21** and **Android SDK 36**
- *(Optional)* **Python 3.12+** if running the FastAPI backend outside Docker
- *(Optional)* Free API keys from [Groq Console](https://console.groq.com/) (for Trade AI) and [Finnhub.io](https://finnhub.io/) (for live exchange WebSockets)

---

### Step 1: Clone the Repository

```bash
git clone https://github.com/tusharkkp/TradeSim.git
cd TradeSim
```

---

### Step 2: Configure Environment Variables

For **Docker Compose** (root directory):
```bash
cp .env.example .env
```

For **local Python execution** (`backend/` directory):
```bash
cp backend/.env.example backend/.env
```
Open `.env` / `backend/.env` and add your `GROQ_API_KEY` (and optional `FINNHUB_API_KEY`).

---

### Step 3: Start the Backend Stack

#### Option A: Docker Compose (Recommended)
```bash
docker compose up --build
```
This automatically provisions:
- **PostgreSQL 16** on `localhost:5432`
- **Redis 7** on `localhost:6379`
- **FastAPI API & WebSocket Server** on `http://localhost:8000` (with hot reload enabled)

Verify the server is online:
```bash
curl http://localhost:8000/health
```

#### Option B: Local Python Virtual Environment
1. Start PostgreSQL and Redis containers only:
   ```bash
   docker compose up -d postgres redis
   ```
2. Set up Python environment and run Uvicorn:
   ```bash
   cd backend
   python -m venv venv
   # Windows:
   .\venv\Scripts\activate
   # macOS / Linux:
   # source venv/bin/activate

   pip install -r requirements.txt
   uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
   ```

---

### Step 4: Build & Run the Android App

> [!IMPORTANT]
> When opening the project in **Android Studio**, open the **`TradeSim/android`** folder (where `settings.gradle.kts` lives) rather than the repository root so Gradle sync and run configurations load cleanly.

1. *(Firebase Setup — Optional for Mock Auth)*:
   - If using your own Firebase project, place your `google-services.json` inside `android/app/` and configure `backend/app/core/fcm_credentials.json` for FCM HTTP v1 push notifications.
   - To run immediately without Firebase Admin credentials, keep `ENABLE_MOCK_AUTH=True` in `.env` and use **Dev Mode** sign-in in the app.
2. **Configure Backend Host Address:**
   - **Android Emulator:** Connects to host via `10.0.2.2:8000`.
   - **Physical Device (Same Wi-Fi):** Update `DEFAULT_HOST` in [`NetworkConfig.kt`](android/app/src/main/kotlin/com/mit/tradesim/core/network/NetworkConfig.kt) **or** configure your laptop's LAN IP directly inside the app via the **Settings / Server Config dialog** (gear icon on Market screen).
3. **Build & Install Debug APK via CLI:**
   ```bash
   cd android
   ./gradlew assembleDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
   Or click **Run (`app`)** inside Android Studio.

---

## Environment Variables

| Variable | Location | Default | Description |
| :--- | :--- | :--- | :--- |
| `DATABASE_URL` | `backend/.env` / Compose | `postgresql+asyncpg://tradesim_user:secretpassword@postgres:5432/tradesim_db` | Async PostgreSQL connection string (`asyncpg` driver) |
| `REDIS_URL` | `backend/.env` / Compose | `redis://redis:6379/0` | Redis endpoint for quote cache, candle cache, and Pub/Sub |
| `GROQ_API_KEY` | `.env` / `backend/.env` | `your_groq_api_key_here` | Groq Cloud API key powering Trade AI LLM responses |
| `GROQ_MODEL` | `.env` / `backend/.env` | `qwen/qwen3.8-27b` | Groq inference model ID |
| `FINNHUB_API_KEY` | `.env` / `backend/.env` | `""` (empty) | Finnhub WebSocket API token for live US equity trades |
| `FINNHUB_WS_URL` | `backend/.env` | `wss://ws.finnhub.io` | Finnhub upstream WebSocket URL |
| `ENABLE_MOCK_MARKET` | `.env` / `backend/.env` | `True` | Runs 24/7 Geometric Brownian Motion tick engine synced to `yfinance` prices |
| `ENABLE_MOCK_AUTH` | `.env` / `backend/.env` | `True` | Allows `mock_token_*` headers for local testing without Firebase credentials |
| `FIREBASE_PROJECT_ID` | `backend/.env` | `tradesim-platform-71f` | Firebase project ID for RS256 JWKS verification & FCM v1 |
| `FIREBASE_CREDENTIALS_PATH` | `backend/.env` | `None` | Optional path to Firebase Admin service account JSON |
| `STARTING_VIRTUAL_BALANCE` | `backend/.env` | `100000.0` | Initial USD paper-trading credit granted on account creation/reset |

---

## Usage Guide

1. **Sign In & Account Initialization:** Launch TradeSim and sign in with Firebase Auth or Dev Mode. The backend automatically creates your user profile, provisions a **$100,000.00** USD virtual account, and logs an `INITIAL_DEPOSIT` entry in `transactions_ledger`.
2. **Track Holdings & Market Overview (Home Tab):** Monitor your **Stock Holdings Value**, **Invested Cost**, **Available Cash**, and **Total Net Worth** alongside strict **Top Gainers** / **Top Losers** / **Popular** movers.
3. **Analyze Charts (Market -> Stock Detail):** Tap any ticker (e.g., `AAPL`, `TSLA`, `NVDA`) to open interactive Compose Canvas candlesticks, switch timeframes (`1D`–`ALL`), toggle area/candle mode, and drag across bars to inspect historical timestamps.
4. **Execute Orders:** Tap **BUY** or **SELL** to open the `OrderPlacementSheet`. Place instant **Market** orders or asynchronous **Limit / Stop Loss / Take Profit** orders that fill automatically when live ticks cross your price.
5. **Use Trade AI Copilot (Trade AI Tab):** Ask questions like *"Analyze NVDA setup"* or *"Evaluate my portfolio risk"*. Inspect the structured thesis table and Random Forest `ML Win Prob`, then tap **Execute BUY/SELL** directly on the card to pre-fill and dispatch an order.
6. **Set Price Alerts & Test Push Notifications:** Tap the yellow bell icon on any stock detail page to set an `ABOVE` or `BELOW` price alert. To verify FCM HTTP v1 background delivery immediately from your workstation:
   ```powershell
   Invoke-RestMethod -Method Post -Uri "http://localhost:8000/api/v1/alerts/test-fcm?symbol=TSLA&target_price=350.00&current_price=352.50&condition=ABOVE"
   ```

---

## API Documentation

Once the backend is running, explore interactive docs at:
- **Swagger UI:** `http://localhost:8000/docs`
- **ReDoc:** `http://localhost:8000/redoc`

### REST & WebSocket Endpoints

*All endpoints below are prefixed with `/api/v1` unless marked as root.*

| Category | Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :---: | :--- |
| **System** | `GET` | `/health` | No | Service health & environment check |
| **Auth** | `GET` | `/api/v1/auth/me` | Yes | Fetch user profile; auto-provisions $100k account |
| **Auth** | `POST` | `/api/v1/auth/reset-account` | Yes | Wipes positions and restores $100,000 balance |
| **Portfolio** | `GET` | `/api/v1/portfolio` | Yes | Cash, stock holdings value, invested cost, unrealized P&L |
| **Portfolio** | `GET` | `/api/v1/portfolio/history?timeframe=1D` | Yes | Historical portfolio equity curve points |
| **Orders** | `POST` | `/api/v1/orders` | Yes | Submit `MARKET`, `LIMIT`, `STOP_LOSS`, or `TAKE_PROFIT` order |
| **Orders** | `GET` | `/api/v1/orders` | Yes | Retrieve last 50 user orders |
| **Orders** | `DELETE` | `/api/v1/orders/{order_id}` | Yes | Cancel a `PENDING` order |
| **Market** | `GET` | `/api/v1/market/screener?category=ALL` | No | Filter stocks (`ALL`, `GAINERS`, `LOSERS`, `ACTIVE`, `TECH`, `FINANCE`) |
| **Market** | `GET` | `/api/v1/market/quote/{symbol}` | No | Latest quote from Redis cache / `yfinance` |
| **Market** | `GET` | `/api/v1/market/search?q={query}` | No | Search ticker catalog or resolve custom symbols |
| **Market** | `GET` | `/api/v1/market/candles/{symbol}?timeframe=1D` | No | Historical/intraday OHLCV candles (`1D`, `1W`, `1M`, `1Y`, `ALL`) |
| **Watchlist** | `GET` | `/api/v1/watchlist` | Yes | Get user's saved ticker symbols |
| **Watchlist** | `POST` | `/api/v1/watchlist/{symbol}` | Yes | Toggle symbol in/out of watchlist |
| **Watchlist** | `DELETE` | `/api/v1/watchlist/{symbol}` | Yes | Remove symbol from watchlist |
| **Watchlist** | `GET` | `/api/v1/watchlist/check/{symbol}` | Yes | Check if a symbol is watchlisted |
| **Alerts** | `GET` | `/api/v1/alerts` | Yes | List active and triggered price alerts |
| **Alerts** | `POST` | `/api/v1/alerts` | Yes | Create target price trigger (`ABOVE` / `BELOW`) |
| **Alerts** | `DELETE` | `/api/v1/alerts/{alert_id}` | Yes | Delete a price alert |
| **Alerts** | `POST` | `/api/v1/alerts/test-fcm` | No | Dispatch test FCM HTTP v1 notification |
| **Notifications** | `GET` | `/api/v1/notifications` | Yes | List user alerts/fills and unread count |
| **Notifications** | `POST` | `/api/v1/notifications/{id}/read` | Yes | Mark single notification as read |
| **Notifications** | `POST` | `/api/v1/notifications/read-all` | Yes | Mark all notifications as read |
| **Notifications** | `DELETE` | `/api/v1/notifications/{id}` | Yes | Delete a notification |
| **Trade AI** | `POST` | `/api/v1/ai/chat` | No | Conversational Quant + Groq thesis with portfolio context |
| **Trade AI** | `GET` | `/api/v1/ai/analyze/{symbol}` | No | Direct ML + Technical `TradeSetup` JSON for a ticker |
| **WebSocket** | `WS` | `/api/v1/ws/market` | No | Bi-directional live tick stream via Redis Pub/Sub |

### Example Payloads

<details>
<summary><strong>1. Place a Market or Limit Order (<code>POST /api/v1/orders</code>)</strong></summary>

**Request:**
```json
{
  "symbol": "AAPL",
  "side": "BUY",
  "order_type": "MARKET",
  "quantity": 5,
  "target_price": null,
  "idempotency_key": "550e8400-e29b-41d4-a716-446655440000"
}
```

**Response (`201 Created`):**
```json
{
  "id": "9f8c7d6e-5b4a-4321-8901-abcdef123456",
  "account_id": "2e1ac5d3-3c62-4eb5-8c3c-ba45feccca4b",
  "symbol": "AAPL",
  "side": "BUY",
  "order_type": "MARKET",
  "status": "FILLED",
  "quantity": "5.0000",
  "target_price": null,
  "executed_price": "358.5400",
  "executed_quantity": "5.0000",
  "created_at": "2026-11-29T13:30:12.405Z",
  "executed_at": "2026-11-29T13:30:12.410Z"
}
```
</details>

<details>
<summary><strong>2. Trade AI Quantitative Analysis (<code>POST /api/v1/ai/chat</code>)</strong></summary>

**Request:**
```json
{
  "message": "Analyze NFLX setup",
  "active_symbol": "NFLX",
  "history": [],
  "portfolio_context": {
    "cash_balance": 100054.16,
    "equity_value": 0.0,
    "total_value": 100054.16,
    "day_pnl": 0.0,
    "day_pnl_percent": 0.0,
    "positions": []
  }
}
```

**Response (`200 OK`):**
```json
{
  "reply": "| Factor | Status | Strategic Takeaway |\n|---|---|---|\n| Trend Structure | Bearish | Price trading below 200 EMA with lower highs |\n...",
  "trade_setup": {
    "symbol": "NFLX",
    "company_name": "Netflix Inc.",
    "action": "SELL",
    "current_price": 60.93,
    "entry_min": 60.69,
    "entry_max": 61.17,
    "target_price": 55.21,
    "stop_loss": 63.79,
    "risk_reward_ratio": "1 : 2.0",
    "ml_win_probability": 32.7,
    "confidence_score": 84,
    "rsi": 44.6,
    "macd_signal": "Mixed",
    "trend": "Bearish"
  },
  "suggested_chips": [
    "Why is NFLX a SELL?",
    "Adjust NFLX Stop Loss",
    "Compare NFLX with NVDA",
    "Evaluate Portfolio Risk"
  ],
  "timestamp": 1795941800000
}
```
</details>

<details>
<summary><strong>3. Live WebSocket Tick Streaming (<code>WS /api/v1/ws/market</code>)</strong></summary>

**Client Subscribe Message:**
```json
{
  "action": "subscribe",
  "symbols": ["AAPL", "TSLA", "NVDA"]
}
```

**Server Tick Broadcast:**
```json
{
  "symbol": "TSLA",
  "price": "400.36",
  "change": "+19.58",
  "change_percent": "+5.14",
  "volume": "26634600",
  "timestamp": "1795933194051"
}
```
</details>

---

## Performance & Scalability

- **Zero-DB-Hit Streaming Path:** Live quotes stay strictly in **Redis (`hiredis` C-parser)** and broadcast via Pub/Sub channels (`channel:{SYMBOL}`), protecting PostgreSQL from hundreds of tick writes per second.
- **Non-Blocking Event Loop Offloading:** Synchronous `yfinance` HTTP calls and Scikit-Learn `RandomForestClassifier` training run inside `asyncio.to_thread()` worker threads with 15-minute in-memory DataFrame caching and 600-second Redis candle TTL caching.
- **Smart Weekend Trigger Prioritization:** `MockMarketWorker` tracks symbols with pending orders or untriggered alerts every 15 cycles and prioritizes ticking those tickers 50% of the time for responsive simulation.
- **Hardware-Accelerated Android Rendering:** Custom Compose `Canvas` charting avoids bridge overhead and restricts recompositions strictly to active state tokens via Kotlin `StateFlow`.
- **Horizontal Scaling Path:** Stateless FastAPI WebSocket workers scale horizontally behind an L7 load balancer using Redis Pub/Sub as the shared backplane, alongside PostgreSQL read replicas for analytics queries.

---

## Future Scope

- [ ] **Options & Futures Paper Trading:** Calls/puts chain simulation with Black-Scholes Greeks (`Delta`, `Gamma`, `Theta`, `Vega`)
- [ ] **Visual Strategy Backtester:** Run custom EMA/RSI/MACD crossover rules across multi-year `yfinance` datasets with Sharpe ratio and max drawdown reports
- [ ] **Social Leaderboards & Copy Trading:** Weekly paper-trading competitions, verified public portfolios, and anonymized strategy sharing
- [ ] **Additional Chart Overlays:** On-chart EMA 20/50/200 ribbons, Bollinger Bands, RSI sub-pane, and Fibonacci retracement tools
- [ ] **Brokerage Adapter Layer:** Pluggable execution adapters for Alpaca Paper/Live APIs while keeping the double-entry audit ledger intact

---

## Contribution Guide

Contributions, feature suggestions, and bug reports are welcome!

1. **Fork the Repository** and clone your fork locally.
2. **Create a Feature Branch:**
   ```bash
   git checkout -b feat/your-feature-name
   ```
3. **Follow Code Conventions:**
   - Backend: Async SQLAlchemy 2.0 patterns, typed Pydantic v2 schemas, pass `pytest` checks.
   - Android: Kotlin + Jetpack Compose MVI conventions, pass `./gradlew test` and `./gradlew assembleDebug`.
4. **Commit Using Clear Messages:** e.g., `feat(ai): add RSI divergence detection` or `fix(ws): handle reconnect backoff edge case`.
5. **Open a Pull Request:** Describe *what* changed, *why*, and attach screenshots or test output for UI/API changes.
6. **Reporting Issues:** Open a GitHub Issue with reproduction steps, device/OS version, and backend/Logcat logs.

---

## License

This project is licensed under the **MIT License** — see the [LICENSE](LICENSE) file for details.

---

## Author & Credits

<div align="center">

Built with precision by **Tushar Kaldate**

[![GitHub](https://img.shields.io/badge/GitHub-tusharkkp-181717?style=for-the-badge&logo=github)](https://github.com/tusharkkp)
[![LinkedIn](https://img.shields.io/badge/LinkedIn-Tushar_Kaldate-0A66C2?style=for-the-badge&logo=linkedin&logoColor=white)](https://www.linkedin.com/in/tushar-kaldate-2b5276262/)

*If you find TradeSim helpful for learning quantitative systems, Kotlin Jetpack Compose, or FastAPI real-time architecture, consider giving the repository a star!*

</div>
