# TradeSim - System Architecture Document
**Project:** TradeSim — Virtual Stock Trading Simulator  
**Platform:** Android (Client) & Scalable Cloud Backend  
**Version:** 1.0.0-DRAFT  

---

## 1. System Overview & Objectives
TradeSim is a real-time virtual stock trading simulation platform designed to educate users, test trading strategies, and gamify investment without financial risk.

### Core Goals:
- **Server-Authoritative Simulation:** Prevent client-side balance manipulation; all trades, prices, and balances are validated and executed by the backend against actual market feeds.
- **Low-Latency Market Data:** Stream live or low-latency tick/OHLCV data to Android clients using WebSockets.
- **High-Performance Android UI:** Deliver 60/120 FPS charting and live quote rendering using Jetpack Compose with reactive state throttling.
- **Offline & Low-Connectivity Resilience:** Seamless caching of portfolios, watchlists, and order histories via Room Database.

---

## 2. High-Level System Architecture

```mermaid
flowchart TD
    subgraph AndroidClient ["Android Client (Jetpack Compose + Clean Arch)"]
        UI["UI Layer (Screens & Canvas Charts)"]
        VM["Presentation Layer (ViewModels + StateFlow)"]
        Domain["Domain Layer (UseCases & Repositories)"]
        DataLocal["Data Layer: Local (Room & DataStore)"]
        DataRemote["Data Layer: Remote (Ktor REST & WebSockets)"]
    end

    subgraph Edge ["API Gateway & Edge"]
        Gateway["Cloud Gateway / Reverse Proxy (Envoy / Nginx)"]
        WSServer["WebSocket Gateway (Real-Time Pub/Sub)"]
    end

    subgraph BackendServices ["Backend Services (Modular Monolith / Microservices)"]
        AuthSvc["Auth & User Profile Service"]
        MarketIngestion["Market Ingestion & Feed Adapter"]
        SimEngine["Order Simulation & Execution Engine"]
        PortfolioSvc["Portfolio & Ledger Service"]
        LeaderboardSvc["Leaderboard & Gamification Service"]
    end

    subgraph DataStorage ["Data & Cache Layer"]
        PostgreSQL[("PostgreSQL (ACID: Accounts, Orders, Ledger)")]
        RedisCache[("Redis (Pub/Sub, Ticker Cache, Leaderboards)")]
        TimescaleDB[("TimescaleDB (Historical OHLCV Time-Series)")]
    end

    subgraph ExternalFeeds ["External Market Data Providers"]
        MarketProvider["Market Data APIs (Polygon.io / Alpaca / Finnhub)"]
    end

    %% Client internal flow
    UI <--> VM
    VM <--> Domain
    Domain <--> DataLocal
    Domain <--> DataRemote

    %% Client to Edge
    DataRemote <-->|HTTPS REST| Gateway
    DataRemote <-->|WSS (Persistent Bidirectional)| WSServer

    %% Edge to Services
    Gateway --> AuthSvc
    Gateway --> SimEngine
    Gateway --> PortfolioSvc
    Gateway --> LeaderboardSvc
    WSServer <--> RedisCache

    %% Services to Data
    MarketProvider -->|WebSockets / REST| MarketIngestion
    MarketIngestion --> RedisCache
    MarketIngestion --> TimescaleDB
    
    SimEngine <--> PostgreSQL
    SimEngine <--> RedisCache
    PortfolioSvc <--> PostgreSQL
    LeaderboardSvc <--> RedisCache
```

---

## 3. Android Client Architecture

The Android app adheres strictly to **Modern Android Architecture (MAD)**, **Clean Architecture**, and **MVI (Model-View-Intent)** with **Unidirectional Data Flow (UDF)**.

```mermaid
flowchart LR
    subgraph UI ["UI Layer (Jetpack Compose)"]
        Composables["Composables (Screens, Charts, Sheets)"]
    end

    subgraph Presentation ["Presentation Layer"]
        ViewModel["ViewModel (MVI State Machine)"]
        UiState["UiState (StateFlow)"]
        UiIntent["UiIntent (User Actions)"]
    end

    subgraph DomainLayer ["Domain Layer (Pure Kotlin)"]
        UseCases["Use Cases (ExecuteOrder, StreamQuotes, CalcPnL)"]
        DomainModels["Domain Entities (Stock, Order, Portfolio)"]
    end

    subgraph DataLayer ["Data Layer"]
        Repository["Repositories (MarketDataRepo, PortfolioRepo)"]
        RoomDB[("Room Local DB")]
        RemoteAPI["Remote Client (Ktor REST + WebSockets)"]
    end

    Composables -->|Dispatches Intent| UiIntent
    UiIntent --> ViewModel
    ViewModel -->|Calls| UseCases
    UseCases --> DomainModels
    UseCases --> Repository
    Repository --> RoomDB
    Repository --> RemoteAPI
    Repository -->|Emits Data Flow| ViewModel
    ViewModel -->|Updates| UiState
    UiState -->|Re-renders| Composables
```

### 3.1 Layer Breakdown
1. **Presentation Layer (Jetpack Compose + MVI):**
   - **Screens:**
     - `MarketWatchScreen`: Dynamic stock lists, search, trending gainers/losers.
     - `StockDetailScreen`: Interactive Candlestick / Line Chart (custom Canvas or Vico), Depth Chart, Key Stats, Order Book.
     - `OrderPlacementBottomSheet`: Buy/Sell options (Market, Limit, Stop-Loss), purchasing power calculator.
     - `PortfolioScreen`: Net worth, asset allocation pie chart, open positions, realized/unrealized P&L.
     - `OrderHistoryScreen`: Status tracking (Pending, Executed, Cancelled).
     - `LeaderboardScreen`: Global and community tournament rankings.
   - **State Throttling:** High-frequency quote streams are throttled/conflated (e.g., using `Flow.sample(100.milliseconds)` or `conflate()`) to prevent UI frame drops and unnecessary recompositions.

2. **Domain Layer (Pure Kotlin, Framework-Agnostic):**
   - Encapsulates business logic.
   - **Use Cases:**
     - `PlaceOrderUseCase`: Validates parameters, executes order, triggers local cache update.
     - `StreamTickerQuotesUseCase`: Subscribes to real-time quote Flow for a given ticker or watchlist.
     - `GetPortfolioSummaryUseCase`: Computes real-time portfolio net worth and day change.
     - `SearchTickersUseCase`: Searches cached and remote equity symbols.

3. **Data Layer (Offline-First Single Source of Truth):**
   - **Repository Pattern:** Coordinates local Room database and remote Ktor/WebSocket endpoints.
   - **Local Data Source:**
     - `Room Database`: Entities for `PositionEntity`, `OrderEntity`, `WatchlistEntity`, `CachedQuoteEntity`.
     - `Jetpack DataStore (Preferences & Proto)`: User authentication token, app theme, streaming preferences.
   - **Remote Data Source:**
     - `Ktor Client`: REST calls with OkHttp engine for Auth, Profile, Ledger, Tournaments.
     - `WebSocket Client`: Multiplexed real-time stream for tick-by-tick prices and order execution notifications.

---

## 4. Backend & Simulation Engine Architecture

### 4.1 Server-Authoritative Simulation Engine
Virtual trading applications must prevent cheating (e.g. tampering with client cash balances).
- **Virtual Balance Allocation:** On registration, user receives a virtual cash credit (e.g., $100,000 USD).
- **Order Types Supported:**
  - **Market Order:** Matches immediately against the active market Ask (for Buy) or Bid (for Sell).
  - **Limit Order:** Queued in Redis/PostgreSQL; triggered when market price meets or crosses limit threshold.
  - **Stop-Loss / Take-Profit:** Triggered when the stop price is hit, converting into a Market order.
- **Slippage & Realism Simulation:**
  - Configurable simulated latency (100–300ms).
  - Simulated bid-ask spread and volume liquidity checks (prevents filling 1,000,000 shares of illiquid stocks instantly).
- **Double-Entry Ledger:**
  - Every order execution creates a double-entry debit/credit ledger record in PostgreSQL, guaranteeing transaction integrity and auditability.

### 4.2 Real-Time Tick Pipeline & WebSocket Routing
```mermaid
sequenceDiagram
    autonumber
    actor User as Android App
    participant WS as WebSocket Gateway
    participant Redis as Redis Pub/Sub
    participant Sim as Simulation Engine
    participant DB as PostgreSQL

    User->>WS: Connect & Authenticate (JWT)
    User->>WS: Subscribe {"action": "subscribe", "tickers": ["AAPL", "NVDA"]}
    WS->>Redis: Subscribe client connection to channels (ticker:AAPL, ticker:NVDA)
    
    Note over Redis,WS: External Market Feed pushes live tick AAPL = $195.50
    Redis-->>WS: Broadcast tick to subscribers
    WS-->>User: Binary/JSON Tick frame {symbol: "AAPL", price: 195.50, ts: 1732085735}

    User->>WS: Place Order {symbol: "AAPL", qty: 10, type: "MARKET_BUY"}
    WS->>Sim: Route order to Simulation Engine
    Sim->>DB: Check Buying Power ($100,000 available >= $1,955)
    Sim->>DB: Atomic Transaction (Deduct Cash, Upsert AAPL Position, Record Order)
    Sim-->>WS: Emit OrderFilled Event
    WS-->>User: Push Notification / WS Frame: Order Filled @ $195.50
    WS-->>User: Push Updated Portfolio Balance
```

---

## 5. Database Schema & Data Models

### 5.1 Relational Schema (PostgreSQL)
- **`users`**: `id (UUID PK)`, `email`, `username`, `created_at`
- **`accounts`**: `id (UUID PK)`, `user_id (FK)`, `virtual_cash_balance (NUMERIC 18, 4)`, `currency`, `status`
- **`positions`**: `id (UUID PK)`, `account_id (FK)`, `symbol (VARCHAR 10)`, `shares (NUMERIC 18, 6)`, `average_entry_price (NUMERIC 18, 4)`, `updated_at`
- **`orders`**: `id (UUID PK)`, `account_id (FK)`, `symbol`, `order_type (MARKET, LIMIT, STOP)`, `side (BUY, SELL)`, `status (PENDING, FILLED, REJECTED, CANCELLED)`, `quantity`, `target_price`, `executed_price`, `created_at`, `executed_at`
- **`transactions_ledger`**: `id (UUID PK)`, `account_id (FK)`, `order_id (FK)`, `amount (NUMERIC 18, 4)`, `type (CASH_DEBIT, CASH_CREDIT, POSITION_GAIN, POSITION_LOSS)`, `balance_after`, `created_at`

### 5.2 In-Memory & Time Series Storage
- **Redis:**
  - `quote:{symbol}`: Latest bid, ask, last price, volume.
  - `leaderboard:global`: Sorted set (`ZSET`) keyed by portfolio total return % for instantaneous rankings.
  - `client_subs:{connection_id}`: Active subscribed ticker list.
- **TimescaleDB / InfluxDB:**
  - Historical OHLCV hyper-tables partitioned by time (`time`, `symbol`, `open`, `high`, `low`, `close`, `volume`).

---

## 6. Android Implementation Tech Stack

| Component | Library / Framework | Justification |
| :--- | :--- | :--- |
| **Language** | Kotlin 2.x | Modern, null-safe, coroutine-native |
| **UI Toolkit** | Jetpack Compose + Material 3 | Declarative, modern animation, high render performance |
| **Architecture** | MVI + Clean Architecture | Unidirectional Data Flow, deterministic state transitions |
| **Dependency Injection**| Google Hilt / Dagger | Standard Android DI, ViewModel injection support |
| **Async & Concurrency** | Kotlin Coroutines & Flow | High-throughput reactive pipelines and thread scheduling |
| **Local Database** | Room Database | SQLite abstraction, Flow query observing, type-safe migrations |
| **Key-Value Store** | Jetpack DataStore (Preferences) | Replacement for SharedPreferences, asynchronous and transactional |
| **Networking (REST)** | Ktor Client / Retrofit + OkHttp | High performance, multiplatform-ready, interceptor support |
| **WebSockets** | Ktor Client WebSocket or OkHttp WS | Low-latency bi-directional streaming, heartbeat management |
| **Charting** | Custom Compose Canvas / Vico / MPAndroidChart | Highly customizable candlestick, line, and volume charts |
| **Serialization** | `kotlinx.serialization` | Fast, reflection-free JSON & binary serialization |

---

## 7. Non-Functional Requirements & Edge Case Handling

1. **Market Volatility & UI Recomposition Guard:**
   - Flash crashes or heavy market open traffic can produce hundreds of ticks/sec.
   - The Android client applies `Flow.sample(100ms)` or `conflate()` on the quote stream before updating Compose state, guaranteeing that the UI renders at a smooth 60-120 FPS without UI jank.
2. **Offline-First & Network Disconnects:**
   - When the user loses internet connection, the UI seamlessly displays the cached portfolio and orders with a "Reconnecting..." indicator.
   - WebSocket manager automatically attempts exponential backoff reconnection.
3. **Double-Click & Replay Attack Prevention:**
   - Order submission generates an `Idempotency-Key` (UUIDv4) on the Android client.
   - If a request is submitted twice (e.g. flaky network retry), the backend engine detects the duplicate key and rejects duplicate trade executions.
4. **Security & Session Management:**
   - OAuth 2.0 with JWT access tokens stored in Encrypted DataStore.
   - Network Security Config with TLS 1.3 and Certificate Pinning for production endpoints.
