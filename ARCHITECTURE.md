# TradeSim: End-to-End System Design, High-Level Design (HLD) & Low-Level Design (LLD)

> **Document Version:** 3.0.0  
> **System Classification:** Real-Time Paper Trading, Algorithmic Simulation & AI Quant Platform  
> **Target Platforms:** Android 7.0+ (API 24 to API 36) | Cloud / Linux Containers (Docker)  
> **Status:** Production-Ready  
> **Last Updated:** November 2026

---

## Master Table of Contents

1. [Executive Summary & System Vision](#1-executive-summary--system-vision)
2. [Complete Tech Stack & Versioning Matrix](#2-complete-tech-stack--versioning-matrix)
3. [System Design: Principles, Capacity Planning & Architecture](#3-system-design-principles-capacity-planning--architecture)
   - [3.1 Requirements Definition (FRs & NFRs)](#31-requirements-definition-frs--nfrs)
   - [3.2 Back-of-the-Envelope Calculations & Capacity Planning](#32-back-of-the-envelope-calculations--capacity-planning)
   - [3.3 High-Level System Block Architecture](#33-high-level-system-block-architecture)
   - [3.4 Data Partitioning, Sharding & Replication Strategy](#34-data-partitioning-sharding--replication-strategy)
   - [3.5 Architectural Decision Records (ADR) & Trade-Off Analysis](#35-architectural-decision-records-adr--trade-off-analysis)
   - [3.6 Failure Modes, Self-Healing & Disaster Recovery](#36-failure-modes-self-healing--disaster-recovery)
   - [3.7 Telemetry, Observability & Rate Limiting](#37-telemetry-observability--rate-limiting)
4. [High-Level Design (HLD)](#4-high-level-design-hld)
   - [4.1 C4 System Context Model (Level 1)](#41-c4-system-context-model-level-1)
   - [4.2 C4 Container Architecture (Level 2)](#42-c4-container-architecture-level-2)
   - [4.3 End-to-End Sequence Diagrams](#43-end-to-end-sequence-diagrams)
     - [Sequence A: Real-Time Market Tick Ingestion & Fan-Out](#sequence-a-real-time-market-tick-ingestion--fan-out)
     - [Sequence B: Server-Authoritative Order Matching & Ledger Accounting](#sequence-b-server-authoritative-order-matching--ledger-accounting)
     - [Sequence C: AI Reasoning & ML Quant Setup Pipeline](#sequence-c-ai-reasoning--ml-quant-setup-pipeline)
     - [Sequence D: Price Alert Ingestion & FCM v1 Push Delivery](#sequence-d-price-alert-ingestion--fcm-v1-push-delivery)
   - [4.4 Scalability & High Availability Architecture](#44-scalability--high-availability-architecture)
   - [4.5 Perimeter Security, Network Boundaries & Access Control](#45-perimeter-security-network-boundaries--access-control)
5. [Low-Level Design (LLD)](#5-low-level-design-lld)
   - [5.1 C4 Component Design (Level 3)](#51-c4-component-design-level-3)
     - [Backend Modular Subsystems](#backend-modular-subsystems)
     - [Android Clean Architecture & Layers](#android-clean-architecture--layers)
   - [5.2 Class & Entity Object Models](#52-class--entity-object-models)
   - [5.3 Finite State Machines (FSM)](#53-finite-state-machines-fsm)
     - [Order Execution State Machine](#order-execution-state-machine)
     - [Price Alert Lifecycle State Machine](#price-alert-lifecycle-state-machine)
   - [5.4 Detailed API Endpoint Specifications & Data Contracts](#54-detailed-api-endpoint-specifications--data-contracts)
   - [5.5 Algorithmic Logic & Mathematical Formulations](#55-algorithmic-logic--mathematical-formulations)
     - [Algorithm 1: Continuous Limit Order Matching & Partial Fill Engine](#algorithm-1-continuous-limit-order-matching--partial-fill-engine)
     - [Algorithm 2: In-Memory Supervised Random Forest Directional Model](#algorithm-2-in-memory-supervised-random-forest-directional-model)
     - [Algorithm 3: High-Performance Canvas Candlestick Rendering & Zoom Transform](#algorithm-3-high-performance-canvas-candlestick-rendering--zoom-transform)
   - [5.6 Concurrency, Threading & Memory Management Model](#56-concurrency-threading--memory-management-model)
6. [AI & Machine Learning Engine Deep-Dive](#6-ai--machine-learning-engine-deep-dive)
   - [Quantitative Technical Indicator Pipeline](#quantitative-technical-indicator-pipeline)
   - [Feature Engineering & Forward Target Labeling](#feature-engineering--forward-target-labeling)
   - [Large Language Model (Groq + Qwen 3.8-27b) Integration](#large-language-model-groq--qwen-38-27b-integration)
   - [Interactive Trade Cards with 1-Click Execution](#interactive-trade-cards-with-1-click-execution)
7. [Core System Architectural Decisions](#7-core-system-architectural-decisions)
   - [Server-Authoritative Simulation Engine](#server-authoritative-simulation-engine)
   - [ACID Double-Entry Ledger Bookkeeping](#acid-double-entry-ledger-bookkeeping)
   - [Idempotent Order Dispatch](#idempotent-order-dispatch)
   - [Dynamic Multi-Environment Network Switching](#dynamic-multi-environment-network-switching)
8. [Database Architecture & Data Modeling](#8-database-architecture--data-modeling)
   - [Relational Storage (PostgreSQL 16)](#relational-storage-postgresql-16)
   - [Database Schemas & Entity-Relationship Diagram](#database-schemas--entity-relationship-diagram)
   - [Client-Side Offline Storage (Android Room 2.8.5 with KSP)](#client-side-offline-storage-android-room-285-with-ksp)
9. [Caching, In-Memory Storage & Pub/Sub (Redis 7)](#9-caching-in-memory-storage--pubsub-redis-7)
10. [Real-Time Market Data Engine & WebSockets](#10-real-time-market-data-engine--websockets)
11. [Yahoo Finance (`yfinance`) Historical Ingestion Engine](#11-yahoo-finance-yfinance-historical-ingestion-engine)
12. [Firebase Cloud Messaging (FCM) & Real-Time Alerts Subsystem](#12-firebase-cloud-messaging-fcm--real-time-alerts-subsystem)
13. [Authentication & Security Architecture](#13-authentication--security-architecture)
14. [Android Native Client Architecture & UI/UX Decisions](#14-android-native-client-architecture--uiux-decisions)
15. [Verification, Testing & Operational Runbook](#15-verification-testing--operational-runbook)

---

## 1. Executive Summary & System Vision

TradeSim is an institutional-grade paper trading and quantitative simulation ecosystem engineered to provide retail and algorithmic traders with authentic market conditions, machine learning directional insights, and sub-second execution without financial risk.

### Core System Pillars

1. **Financial Integrity & Double-Entry Ledger:** Zero client-side monetary authority. All cash balances, portfolio values, margins, and order executions are server-authoritative and recorded in an immutable ACID-compliant transaction ledger.
2. **Deterministic Machine Learning + LLM Synthesis:** Instead of relying on stochastic text responses, TradeSim uses an authentic Supervised Machine Learning model (Random Forest Classifier) trained dynamically on 1-year historical daily bars to derive mathematical win probabilities and feature importances, synthesized through a high-speed Llama-index / Qwen 3.8-27b LLM via Groq.
3. **Sub-Second Real-Time Infrastructure:** A hybrid market data pipeline feeding live Finnhub WebSocket trades or off-hours Geometric Brownian Motion ticks into a Redis 7 Pub/Sub bus, broadcasting to Android clients via non-blocking WebSockets.
4. **Cloud-Native Alerts Subsystem:** Autonomous price threshold evaluation triggering high-priority Firebase Cloud Messaging (FCM v1 REST) push notifications to mobile devices in both foreground and background states.
5. **Modern Android Architecture:** 100% Jetpack Compose with Material 3, Navigation 3, Room local database caching, OkHttp streaming, and custom Canvas-based interactive charting.

---

## 2. Complete Tech Stack & Dependency Matrix

### 2.1 Backend Platform (Python 3.12)

| Component                     | Technology / Library               | Version               | Purpose                                                             |
| ----------------------------- | ---------------------------------- | --------------------- | ------------------------------------------------------------------- |
| **Web Framework**             | FastAPI                            | `^0.111.0`            | Asynchronous high-throughput REST API gateway                       |
| **ASGI Server**               | Uvicorn (standard)                 | `^0.30.0`             | Non-blocking event-loop execution engine (`uvloop`, `httptools`)    |
| **Data Validation**           | Pydantic v2 & Pydantic-Settings    | `^2.7.0`              | Strict schema validation, typed models, `.env` config               |
| **ORM / Driver**              | SQLAlchemy 2.0 (asyncio) + asyncpg | `^2.0.31` / `^0.29.0` | Async non-blocking database queries with PostgreSQL                 |
| **Migrations**                | Alembic                            | `^1.13.2`             | Version-controlled DDL database schema migrations                   |
| **In-Memory Cache & Pub/Sub** | Redis (with hiredis C-parser)      | `^5.0.7`              | Sub-millisecond quote cache and tick pub/sub multiplexing           |
| **WebSockets**                | websockets                         | `^12.0`               | Real-time bi-directional ticker streaming hub                       |
| **HTTP Client**               | HTTPX                              | `^0.28.1`             | Async non-blocking HTTP client for external integrations & FCM v1   |
| **Machine Learning**          | Scikit-Learn                       | `^1.5.0`              | Supervised Random Forest Classifier for directional win probability |
| **Quantitative Math**         | Pandas & NumPy                     | `^2.2.0` / `^1.26.0`  | Time-series indicator extraction, rolling windows, array math       |
| **Historical Market Data**    | yfinance                           | `^0.2.40`             | 1-year OHLCV daily bars ingestion with in-memory TTL caching        |
| **LLM Inference**             | Groq Python SDK                    | `^0.9.0`              | High-speed inference with `qwen/qwen3.8-27b`                        |
| **Push Notifications**        | Google Cloud FCM HTTP v1           | REST API              | Authorized OAuth2 notification dispatch to Android devices          |
| **Containerization**          | Docker & Docker Compose            | Docker 27+            | Multi-service orchestration (Backend, Postgres, Redis)              |

### 2.2 Android Native Client

| Component                 | Technology / Library             | Version               | Purpose                                                 |
| ------------------------- | -------------------------------- | --------------------- | ------------------------------------------------------- |
| **Language & Toolchain**  | Kotlin                           | `2.3.20`              | Native modern Android development                       |
| **Build System**          | Android Gradle Plugin (AGP)      | `9.0.1`               | Project build & compilation                             |
| **SDK Targets**           | Compile: 36, Target: 35, Min: 24 | Android 7.0 to 15     | Broad device compatibility with modern API support      |
| **UI Framework**          | Jetpack Compose (BOM)            | `2026.03.01`          | Declarative reactive UI components                      |
| **Design System**         | Material 3 (`material3`)         | Latest                | Dynamic theme, typography, elevation, tonal pallets     |
| **Navigation**            | Navigation 3 Runtime & UI        | `1.0.1`               | Type-safe declarative Compose navigation                |
| **Local Persistence**     | Android Room Database (KSP)      | `2.8.5`               | SQLite abstraction for offline caching and chat history |
| **Annotation Processing** | KSP (Kotlin Symbol Processing)   | `2.3.14`              | High-speed compile-time Room DAO generation             |
| **Networking**            | OkHttp 4                         | `4.12.0`              | HTTP/2 and WebSocket transport client                   |
| **Serialization**         | Kotlinx Serialization JSON       | `1.7.3`               | High-performance JSON parsing                           |
| **Push Notifications**    | Firebase Cloud Messaging (FCM)   | Firebase BOM `33.9.0` | Heads-up system notifications, background handling      |
| **Authentication**        | Firebase Auth Android SDK        | Firebase BOM `33.9.0` | Secure user authentication and ID token issuance        |
| **Coroutines & Reactive** | Kotlin Coroutines & Flow         | `1.10.2`              | Asynchronous concurrency and reactive StateFlow         |

---

## 3. System Design: Principles, Capacity Planning & Architecture

### 3.1 Requirements Definition (FRs & NFRs)

#### Functional Requirements (FRs)

1. **Real-Time Market Streaming:** Broadcast real-time stock quotes, prices, daily changes, and volume for 40+ liquid equities & ETFs at sub-second intervals.
2. **Server-Authoritative Order Execution:** Support instant Market orders, threshold-based Limit orders, and risk-mitigating Stop-Loss orders with server-authoritative balance checks and double-entry ledger bookkeeping.
3. **Double-Entry Portfolio Accounting:** Maintain an unalterable financial transaction ledger tracking every credit, debit, realized PnL, cash balance, and open position.
4. **Machine Learning Directional Setup:** Train on-the-fly Supervised Random Forest models on 1-year daily bars to predict 5-day forward return directional probability ($P(\text{Up})$) and extract the leading predictive factor.
5. **Conversational Quant Intelligence:** Dual-mode AI system (Groq Qwen 3.8-27b) that distinguishes general trading inquiries from stock queries, appending structured `TradeSetup` cards with 1-click execution hooks.
6. **Cloud-Native Threshold Alerts:** Real-time evaluation of price alerts against live ticks, triggering high-priority Firebase Cloud Messaging (FCM v1 REST) push notifications to Android devices in foreground and background states.
7. **Dynamic Multi-Environment Switching:** Allow physical mobile devices to switch between localhost, emulator, and LAN Wi-Fi host IPs (`10.143.83.226:8000`) at runtime without rebuilding the APK.

#### Non-Functional Requirements (NFRs)

- **Latency:**
  - End-to-end market tick broadcast: $\le 100\text{ ms}$.
  - Server-side order placement & ledger commit: $\le 50\text{ ms}$.
  - Redis L1 quote cache lookup: $\le 2\text{ ms}$.
  - Android Canvas chart rendering frame budget: $\le 16.6\text{ ms}$ (steady 60fps).
- **Throughput:**
  - Capability to fan out 400,000+ messages/sec across 10,000 concurrent connected WebSocket clients via Redis Pub/Sub multiplexing.
- **Availability & Reliability:**
  - Target system availability: $99.9\%$.
  - Automated feed fallback from live Finnhub WebSocket to server-side Geometric Brownian Motion during off-hours or feed outages.
- **Consistency & Financial ACID:**
  - Strict serializability for cash balances and order allocations. Zero double-spending, zero negative balance underflows.
- **Security & Zero-Trust:**
  - Cryptographic token verification using Google's public JWKS certificates. Zero long-lived private service-account secrets inside mobile clients or edge proxies.

---

### 3.2 Back-of-the-Envelope Calculations & Capacity Planning

#### 1. Traffic & Throughput Modeling

- **Target Scale:** 100,000 Daily Active Users (DAU); 10,000 Concurrent Connected Users (CCU) at market open.
- **Market Ingress:** 40 monitored symbols $\times 1\text{ tick/sec} = 40\text{ ticks/sec}$ ingress into backend.
- **WebSocket Fan-Out Egress:**
  $$\text{Peak Fan-Out} = 40\text{ ticks/sec} \times 10,000\text{ concurrent clients} = 400,000\text{ messages/sec}$$
- **Network Bandwidth Consumption:**
  - Average JSON tick size $\approx 150\text{ bytes}$.
  - Ingress bandwidth: $40 \times 150\text{ bytes} = 6\text{ KB/sec}$ (negligible).
  - Egress bandwidth: $400,000 \times 150\text{ bytes} \approx 60\text{ MB/sec} = 480\text{ Mbps}$.
  - Handled cleanly via horizontal FastAPI WebSocket node distribution behind an Application Load Balancer.

#### 2. Storage Capacity Growth (PostgreSQL)

- **Order Ingestion:** Average 5 orders placed per active user per day.
  $$\text{Daily Order Volume} = 100,000\text{ DAU} \times 5\text{ orders} = 500,000\text{ orders/day}$$
- **Row Storage Footprint:**
  - `orders` row size $\approx 250\text{ bytes}$ $\implies 500,000 \times 250\text{ bytes} = 125\text{ MB/day}$.
  - `transactions_ledger` row size $\approx 200\text{ bytes}$ $\implies 500,000 \times 200\text{ bytes} = 100\text{ MB/day}$.
  - Total relational data accumulation $\approx 225\text{ MB/day} \approx 6.75\text{ GB/month} \approx 82\text{ GB/year}$.
  - Standard PostgreSQL 16 instances effortlessly accommodate years of un-sharded trade volume.

#### 3. In-Memory Memory Footprint (Redis 7)

- **L1 Market Quotes:** 100 symbols $\times 1\text{ KB} = 100\text{ KB}$.
- **Active Connections & Pub/Sub Buffers:** 10,000 subscribers $\times 4\text{ KB} \approx 40\text{ MB}$.
- **Total Redis Memory Demand:** $< 512\text{ MB}$, well within standard small container limits.

---

### 3.3 High-Level System Block Architecture

```mermaid
flowchart TD
    subgraph IngressTier ["1. Ingress & Edge Layer"]
        MOBILE["TradeSim Android App<br>(Compose UI / OkHttp)"]
        CLI["Developer Tools / PowerShell / Swagger"]
        LB["Reverse Proxy & SSL Termination<br>(Nginx / Traefik / ALB)"]
    end

    subgraph ServiceTier ["2. Application & Compute Layer (FastAPI Stateless Nodes)"]
        API_GATEWAY["API Gateway Router<br>(/auth, /orders, /portfolio, /alerts, /ai)"]
        WS_HUB["WebSocket Hub<br>(Non-blocking Client Fan-Out)"]
        SIM_CORE["Simulation Engine<br>(Pessimistic Locking & Order Matching)"]
        QUANT_ML["Quant & ML Engine<br>(Random Forest & Technical Indicators)"]
        FCM_SERVICE["FCM v1 Dispatcher<br>(OAuth2 Token Manager & HTTP Client)"]
    end

    subgraph ExternalFeeds ["3. External Cloud Providers"]
        FINNHUB["Finnhub Market WebSocket"]
        YFINANCE["Yahoo Finance API (yfinance)"]
        GROQ_API["Groq Cloud LLM (Qwen 3.8-27b)"]
        FCM_CLOUD["Google Firebase Cloud Messaging"]
        AUTH_JWKS["Google Accounts Public JWKS"]
    end

    subgraph PersistenceTier ["4. Data & State Storage Layer"]
        REDIS[("Redis 7<br>• L1 Quote Cache<br>• Pub/Sub Bus ('market_ticks')")]
        POSTGRES[("PostgreSQL 16 DB<br>• Users & Accounts<br>• Orders & Positions<br>• Double-Entry Ledger")]
    end

    MOBILE <-->|HTTPS REST & WSS| LB
    CLI -->|HTTPS REST| LB
    LB <--> API_GATEWAY
    LB <--> WS_HUB

    API_GATEWAY --> SIM_CORE
    API_GATEWAY --> QUANT_ML
    SIM_CORE <--> POSTGRES
    SIM_CORE <--> REDIS
    SIM_CORE --> FCM_SERVICE

    WS_HUB <--> REDIS
    FINNHUB -->|Live Trades| REDIS
    YFINANCE -->|Historical Bars| QUANT_ML
    QUANT_ML --> GROQ_API
    FCM_SERVICE --> FCM_CLOUD
    API_GATEWAY --> AUTH_JWKS
    FCM_CLOUD -->|Push Delivery| MOBILE
```

---

### 3.4 Data Partitioning, Sharding & Replication Strategy

1. **Relational Scaling (PostgreSQL 16):**
   - **Horizontal Sharding Key:** `account_id` (UUIDv4). Because all financial operations (orders, balances, ledger entries, positions) are scoped strictly to a single account, user-based sharding enables clean horizontal partitioning across database shards without cross-node distributed transactions.
   - **Read-Replica Offloading:** High-volume read queries (e.g., retrieving historical ledger entries, portfolio charts, or market snapshots) are routed to streaming Read Replicas, leaving the Primary Master dedicated to atomic order execution writes.
2. **In-Memory Partitioning (Redis 7):**
   - Market quote keys use deterministic hashing (`quote:{SYMBOL}`), evenly distributing cache load across Redis cluster nodes.
   - Pub/Sub channels operate on a dedicated broadcast bus decoupled from cache key eviction policies.

---

### 3.5 ![alt text](<WhatsApp Image 2026-11-29 at 12.43.34 AM.jpeg>) Records (ADR) & Trade-Off Analysis

#### ADR-01: Asynchronous Modular Monolith vs. Distributed Microservices

- **Decision:** Implement TradeSim backend as an asynchronous **Modular Monolith** using FastAPI, SQLAlchemy 2.0, and Docker Compose rather than breaking into 6+ microservices.
- **Rationale:** In high-frequency order matching and paper trading, distributed transactions (Saga / 2PC) across separated microservices introduce network latency, distributed lock contention, and failure modes. A modular monolith provides sub-millisecond in-process function calls, shared database transactions with ACID guarantees, and drastically simplified deployment.
- **Trade-Off:** Codebase must maintain strict package boundaries (`api/`, `core/`, `models/`, `services/`) to prevent cyclic dependencies.

#### ADR-02: WebSockets vs. Server-Sent Events (SSE) vs. Long Polling

- **Decision:** Utilize **WebSockets (`/ws/market`)** as the primary real-time transport.
- **Rationale:** WebSockets provide full-duplex communication over a single TCP connection with minimal header overhead (2 bytes per frame). While SSE is simplex (server-to-client only), WebSockets allow future client-to-server subscription updates (e.g., subscribing/unsubscribing to specific ticker symbols on the fly) while delivering sub-100ms market updates.
- **Trade-Off:** Requires dedicated connection state management and reconnect handlers on mobile clients.

#### ADR-03: Redis Pub/Sub vs. Apache Kafka vs. RabbitMQ

- **Decision:** Select **Redis 7 Pub/Sub** as the internal real-time event bus.
- **Rationale:** TradeSim requires ephemeral, sub-millisecond distribution of price ticks where the absolute latest tick supersedes prior ticks. Redis in-memory pub/sub delivers near-zero latency without disk persistence overhead. Kafka would introduce operational complexity and disk I/O bottlenecks unnecessary for real-time paper trading ticks.
- **Trade-Off:** Redis Pub/Sub is fire-and-forget; historical trade events are persisted in PostgreSQL, not replayable from Redis.

#### ADR-04: Dynamic In-Memory Random Forest vs. Pre-Trained Static Models

- **Decision:** Fit a dynamic **Random Forest Classifier** in-memory using 1-year historical daily bars on each AI request.
- **Rationale:** Financial markets experience frequent regime shifts (bull runs, rate hikes, volatility spikes). Pre-trained static models suffer from concept drift and become obsolete within weeks. Fitting a 30-tree Random Forest on 250 daily bars takes under 35 milliseconds in Python, ensuring predictions always reflect the latest technical structure.
- **Trade-Off:** Slightly higher compute per query; mitigated via 15-minute in-memory caching of historical DataFrames.

#### ADR-05: Server-Authoritative Matching Engine vs. Client Simulation

- **Decision:** Enforce **100% Server-Authoritative Execution**.
- **Rationale:** Client-side trade simulators are susceptible to clock skew, manipulation of execution prices, and desynchronization between mobile devices. The server executes orders against verified market prices with strict database constraints.
- **Trade-Off:** Offline trading is disabled; users must maintain network connectivity to execute orders.

#### ADR-06: Native Jetpack Compose Canvas vs. Hybrid Webviews

- **Decision:** Develop financial charts using **native Jetpack Compose Canvas**.
- **Rationale:** Webview-based charting libraries (e.g. TradingView lightweight charts in an Android WebView) suffer from high memory footprints, bridge serialization lag, and janky touch gestures. Native Compose Canvas achieves steady 60–120fps gesture-driven pinch-to-zoom, pan, and crosshair overlays with negligible memory overhead.
- **Trade-Off:** Requires implementing manual coordinate mapping, linear scaling projections, and touch gesture mathematical calculations.

---

### 3.6 Failure Modes, Self-Healing & Disaster Recovery

```mermaid
flowchart TD
    subgraph Failures ["Potential Failure Modes"]
        F1["Finnhub WebSocket Disconnect / Rate Limit"]
        F2["Redis Node Crash / Unavailability"]
        F3["Android Cellular / Wi-Fi Network Drop"]
        F4["Google OAuth2 FCM Token Expiry"]
    end

    subgraph Mitigations ["Self-Healing Mitigations"]
        M1["Auto-Fallback to Server-Side Geometric Brownian Drift Worker"]
        M2["Auto-Reconnect Loop with Direct DB Fallback for Market Quotes"]
        M3["Exponential Backoff Reconnect Loop & Room Offline Cache Display"]
        M4["Dynamic In-Flight Token Refresh via Refresh Token Endpoint"]
    end

    F1 --> M1
    F2 --> M2
    F3 --> M3
    F4 --> M4
```

---

### 3.7 Telemetry, Observability & Rate Limiting

1. **Health Probes:** Docker containers expose native health checks (`pg_isready` on Postgres, `redis-cli ping` on Redis, and `/api/v1/market/quote/AAPL` on FastAPI).
2. **Structured Logging:** Standard Python logging format: `%(asctime)s - [%(levelname)s] - %(name)s: %(message)s` enabling automated log aggregation and anomaly tracking.
3. **Idempotency Protection:** Enforced at the gateway level to reject replayed order submissions.

---

## 4. High-Level Design (HLD)

### 4.1 C4 System Context Model (Level 1)

The System Context diagram illustrates how the TradeSim platform interacts with users and external cloud services:

```mermaid
flowchart TD
    User["Retail / Algorithmic Trader<br>[Mobile User]"]

    subgraph TradeSimSystem ["TradeSim Platform System Boundary"]
        App["TradeSim Mobile App<br>[Android 100% Jetpack Compose]"]
        Backend["TradeSim Core Backend & Engine<br>[FastAPI, Redis, Postgres, ML/AI]"]
    end

    Finnhub["Finnhub Market API<br>[External Real-Time Trade Stream]"]
    YahooFin["Yahoo Finance API<br>[External 1Y Historical OHLCV Data]"]
    GroqCloud["Groq Cloud AI<br>[External LLM Inference Qwen 3.8-27b]"]
    GoogleFCM["Google Firebase Cloud Messaging<br>[External Push Infrastructure]"]
    GoogleAuth["Google Identity / Firebase Auth<br>[External Token & JWKS Provider]"]

    User -->|Interacts with UI, places orders, views charts| App
    App -->|HTTPS REST API & WSS WebSockets| Backend
    Backend -->|Consumes Live Trades WebSocket| Finnhub
    Backend -->|Fetches Historical Daily Bars| YahooFin
    Backend -->|Dispatches Quant Prompt & Receives Synthesis| GroqCloud
    Backend -->|Dispatches Price Alert Push Messages v1| GoogleFCM
    GoogleFCM -->|Delivers Push Notification to System Tray| App
    App -->|Authenticates User & Obtains Bearer ID Token| GoogleAuth
    Backend -->|Validates RS256 Tokens via Public JWKS| GoogleAuth
```

---

### 4.2 C4 Container Architecture (Level 2)

The Container diagram breaks down the subsystems running inside the TradeSim ecosystem:

```mermaid
flowchart TD
    subgraph ClientContainer ["Client Tier (Android Native)"]
        UI_LAYER["Compose UI Tier<br>(Screens, Canvas Charts, BottomSheets)"]
        VM_LAYER["State Tier<br>(ViewModels, StateFlow, Coroutines)"]
        LOCAL_DB["Room Database<br>(Encrypted SQLite Cache, DAOs)"]
        NET_LAYER["Network Tier<br>(OkHttp REST Client, WebSocket Manager)"]
        FCM_SVC["FCM Service<br>(Notification Channels, Heads-up Builder)"]

        UI_LAYER <--> VM_LAYER
        VM_LAYER <--> LOCAL_DB
        VM_LAYER <--> NET_LAYER
        FCM_SVC --> UI_LAYER
    end

    subgraph ServerContainer ["Backend Container Tier (Docker)"]
        subgraph AppService ["tradesim_backend (FastAPI / Python 3.12)"]
            ROUTER["API Router & Endpoints<br>(/orders, /portfolio, /market, /alerts, /ai)"]
            WSHUB["WebSocket Hub<br>(/ws/market Connection Manager)"]
            SIM_ENG["Simulation & Matching Engine<br>(ACID Order Processing, Ledger)"]
            QUANT_ENG["Quant & Machine Learning Engine<br>(Feature Extractor, Random Forest)"]
            GROQ_SVC["Groq LLM Client<br>(Prompt Assembler, TradeSetup Builder)"]
            FCM_DISP["FCM v1 Dispatcher<br>(OAuth2 Token Refresher & HTTP v1 Sender)"]
            WORKER_FH["Finnhub Ingest Worker<br>(WebSocket Consumer)"]
            WORKER_MOCK["Mock Brownian Drift Worker<br>(Stochastic Tick Generator)"]
        end

        subgraph DataService ["Infrastructure Containers"]
            REDIS_CONT[("tradesim_redis<br>(Redis 7 Cache & Pub/Sub)")]
            PG_CONT[("tradesim_postgres<br>(PostgreSQL 16 Relational DB)")]
        end
    end

    NET_LAYER <-->|HTTPS REST| ROUTER
    NET_LAYER <-->|WSS Ticks| WSHUB
    WORKER_FH -->|Publish Trades| REDIS_CONT
    WORKER_MOCK -->|Publish Ticks| REDIS_CONT
    REDIS_CONT -->|Subscribe market_ticks| WSHUB
    REDIS_CONT -->|L1 Cache quote:SYMBOL| SIM_ENG
    SIM_ENG <-->|asyncpg SQL Transactions| PG_CONT
    QUANT_ENG --> GROQ_SVC
    SIM_ENG -->|Trigger Alert| FCM_DISP
    FCM_DISP -->|HTTP POST v1| GoogleFCM["Google FCM Servers"]
    GoogleFCM --> FCM_SVC
```

---

### 4.3 End-to-End Sequence Diagrams

#### Sequence A: Real-Time Market Tick Ingestion & Fan-Out

```mermaid
sequenceDiagram
    autonumber
    participant Source as Finnhub / Mock Market Worker
    participant Redis as Redis 7 (Pub/Sub & Cache)
    participant WSHub as FastAPI WebSocket Hub
    participant AndroidWS as Android OkHttp WebSocket
    participant UI as Jetpack Compose Screen

    Source->>Redis: SET quote:NVDA '{"price": 142.50, "change": 2.15}'
    Source->>Redis: PUBLISH market_ticks '{"symbol": "NVDA", "price": 142.50}'
    Redis-->>WSHub: OnMessage (market_ticks)
    loop Fan-out to all connected mobile clients
        WSHub->>AndroidWS: Send JSON Frame (TICK NVDA $142.50)
    end
    AndroidWS->>UI: Emit to StateFlow<StockQuote>
    UI->>UI: Recompose StockPriceBadge & InteractiveCandleChart (60fps)
```

---

#### Sequence B: Server-Authoritative Order Matching & Ledger Accounting

```mermaid
sequenceDiagram
    autonumber
    participant User as Trader (Android UI)
    participant API as FastAPI /api/v1/orders
    participant Sim as SimulationEngine
    participant Redis as Redis Cache (L1 Quotes)
    participant DB as PostgreSQL 16
    participant WS as WebSocket Hub

    User->>API: POST /orders (symbol="TSLA", side="BUY", qty=10, type="LIMIT", target=350.00, key=UUID)
    API->>Sim: create_and_process_order()
    Sim->>DB: Check idempotency_key
    alt Order already exists
        DB-->>Sim: Existing Order Record
        Sim-->>API: Return Existing Order (Idempotent safe)
    else New Order Intent
        Sim->>Redis: GET quote:TSLA
        Redis-->>Sim: Current Market Price ($349.50)
        Sim->>DB: Begin ACID Transaction
        Sim->>DB: SELECT cash_balance FROM accounts WHERE id = ... FOR UPDATE
        Sim->>Sim: Verify Margin & Cash Sufficiency ($3,495.00 <= Cash)
        Sim->>DB: Deduct cash_balance ($100,000 -> $96,505)
        Sim->>DB: INSERT INTO transactions_ledger (type="STOCK_BUY", amount=-3495.00)
        Sim->>DB: UPSERT INTO positions (symbol="TSLA", qty=qty+10, avg_buy_price=...)
        Sim->>DB: INSERT INTO orders (status="FILLED", executed_price=349.50)
        Sim->>DB: Commit Transaction
        Sim->>WS: Broadcast ORDER_FILLED Event
        Sim-->>API: Return Order Confirmation (FILLED)
        API-->>User: HTTP 201 Created (Order Receipt)
    end
```

---

#### Sequence C: AI Reasoning & ML Quant Setup Pipeline

```mermaid
sequenceDiagram
    autonumber
    participant Trader as Trader (Trade AI Screen)
    participant AIEndpoint as POST /api/v1/ai/chat
    participant GroqSvc as GroqService
    participant QuantEng as QuantEngine
    participant YF as Yahoo Finance API
    participant RF as Scikit-Learn RandomForest
    participant GroqAPI as Groq Qwen 3.8-27b API

    Trader->>AIEndpoint: "Give me an analysis and setup for NVDA"
    AIEndpoint->>GroqSvc: generate_ai_response(prompt, user_id)
    GroqSvc->>GroqSvc: extract_symbol_from_text() -> "NVDA"
    GroqSvc->>QuantEng: generate_trade_setup("NVDA")
    QuantEng->>YF: Fetch 1Y Daily OHLCV Bars
    YF-->>QuantEng: 252 Daily Candles
    QuantEng->>QuantEng: Compute Indicators (RSI-14, EMA-20/50/200, ATR-14, BB)
    QuantEng->>QuantEng: Build Feature Matrix (6 Technical Indicators)
    QuantEng->>RF: Train Model on 5-Day Forward Directional Returns
    RF-->>QuantEng: Predict Prob(Up)=68.4%, Top Driver="14-day RSI Momentum (34.2%)"
    QuantEng->>QuantEng: Compute Volatility Brackets (Entry +/-0.4%, SL 1.5*ATR, T1 2.0*ATR, T2 3.5*ATR)
    QuantEng-->>GroqSvc: Return TradeSetup Data Object
    GroqSvc->>GroqAPI: Ingest Institutional Quant Prompt + ML Metrics + User Portfolio
    GroqAPI-->>GroqSvc: Markdown Analytical Commentary
    GroqSvc-->>AIEndpoint: AIChatResponse(reply=Markdown, setup=TradeSetup)
    AIEndpoint-->>Trader: HTTP 200 OK
    Trader->>Trader: Render Interactive Trade Card + "1-Click BUY NVDA" Button
```

---

#### Sequence D: Price Alert Ingestion & FCM v1 Push Delivery

```mermaid
sequenceDiagram
    autonumber
    participant Sim as SimulationEngine (Tick Evaluator)
    participant DB as PostgreSQL 16
    participant FCMSvc as Backend FCM Service
    participant GoogleAuth as Google OAuth2 Token Endpoint
    participant GoogleFCM as Google FCM HTTP v1 REST
    participant Phone as Android Phone (OS Notification Service)

    Sim->>DB: Query active price_alerts for symbol="TSLA"
    DB-->>Sim: Alert: Target $350.00, Condition "ABOVE"
    Sim->>Sim: Tick Price ($352.50) >= Target ($350.00) -> Trigger!
    Sim->>DB: UPDATE price_alerts SET is_active=False
    Sim->>DB: INSERT INTO app_notifications (title="Price Alert: TSLA", ...)
    Sim->>FCMSvc: send_fcm_price_alert("TSLA", "ABOVE", 350.00, 352.50)
    FCMSvc->>GoogleAuth: Refresh OAuth2 Token (if expired)
    GoogleAuth-->>FCMSvc: Bearer Access Token
    FCMSvc->>GoogleFCM: POST /v1/projects/tradesim-platform-71f/messages:send (topic="price_alerts")
    GoogleFCM-->>FCMSvc: HTTP 200 OK (name="projects/.../messages/1680337584182523888")
    GoogleFCM->>Phone: Push Message Delivered
    Phone->>Phone: Display Heads-up Notification in "Stock Price Alerts" Channel
```

---

### 4.4 Scalability & High Availability Architecture

```mermaid
flowchart TD
    subgraph EdgeTier ["Edge & Ingress Tier"]
        LB[Application Load Balancer / Reverse Proxy]
    end

    subgraph AppTier ["Stateless Application Tier"]
        API1["TradeSim API Instance 1<br>(FastAPI / Uvicorn)"]
        API2["TradeSim API Instance 2<br>(FastAPI / Uvicorn)"]
        APIN["TradeSim API Instance N<br>(FastAPI / Uvicorn)"]
    end

    subgraph StateTier ["State & Coordination Layer"]
        REDIS_CLUSTER[("Redis 7 Cluster / Sentinel<br>(Pub/Sub Multiplexer & Quote Cache)")]
        PG_PRIMARY[("PostgreSQL 16 Primary<br>(ACID Write Master)")]
        PG_REPLICA[("PostgreSQL 16 Read Replica<br>(Portfolio & Historical Reads)")]
    end

    LB --> API1
    LB --> API2
    LB --> APIN

    API1 <--> REDIS_CLUSTER
    API2 <--> REDIS_CLUSTER
    APIN <--> REDIS_CLUSTER

    API1 -->|Writes| PG_PRIMARY
    API2 -->|Writes| PG_PRIMARY
    APIN -->|Writes| PG_PRIMARY

    API1 -.->|Reads| PG_REPLICA
    API2 -.->|Reads| PG_REPLICA
    APIN -.->|Reads| PG_REPLICA

    PG_PRIMARY -->|WAL Streaming Replication| PG_REPLICA
```

---

### 4.5 Perimeter Security, Network Boundaries & Access Control

1. **Zero-Trust Token Validation:** All protected endpoints require a cryptographically verified Firebase Bearer token. Tokens are validated via Google's public JWKS certificates using the RS256 algorithm.
2. **Environment Isolation:** Database credentials, Redis URLs, and third-party API keys are injected exclusively via environment variables (`.env`) and parsed using Pydantic Settings.
3. **Container Network Isolation:** PostgreSQL and Redis containers do not expose public ports in production; they communicate exclusively through the internal Docker bridge network (`tradesim-network`).
4. **Input Sanitization & Injection Prevention:** Every incoming payload is validated against strict Pydantic models. SQL operations strictly utilize parameterized queries via SQLAlchemy 2.0 and `asyncpg`, preventing SQL injection.

---

## 5. Low-Level Design (LLD)

### 5.1 C4 Component Design (Level 3)

#### Backend Modular Subsystems

```mermaid
flowchart TD
    subgraph PresentationLayer ["1. Presentation Layer (API Endpoints & Routing)"]
        EP_AUTH["endpoints/auth.py"]
        EP_ORDERS["endpoints/orders.py"]
        EP_PORTFOLIO["endpoints/portfolio.py"]
        EP_MARKET["endpoints/market.py"]
        EP_ALERTS["endpoints/alerts.py"]
        EP_AI["endpoints/ai.py"]
        EP_WS["endpoints/websocket.py"]
    end

    subgraph ServiceLayer ["2. Domain Service Layer (Business Logic)"]
        SIM_SVC["services/simulation_engine.py"]
        QUANT_SVC["services/quant_engine.py"]
        GROQ_SVC["services/groq_service.py"]
        FCM_SVC["services/fcm_service.py"]
        FH_WORKER["services/finnhub_worker.py"]
        MOCK_WORKER["services/mock_market.py"]
    end

    subgraph DataAccessLayer ["3. Data Access & Core Infrastructure"]
        CORE_SEC["core/security.py (JWKS & Auth)"]
        CORE_DB["core/database.py (SQLAlchemy Engine)"]
        CORE_REDIS["core/redis.py (Redis Async Pool)"]
        CORE_CFG["core/config.py (Pydantic Settings)"]
        MODELS["models/*.py (Declarative ORM Entities)"]
    end

    PresentationLayer --> ServiceLayer
    ServiceLayer --> DataAccessLayer
```

#### Android Clean Architecture & Layers

```mermaid
flowchart TD
    subgraph UI_Tier ["UI Presentation Tier (Jetpack Compose)"]
        SCREENS["Screens (HomeScreen, StockDetailScreen, PortfolioScreen, TradeAIScreen)"]
        CANVAS["Canvas Components (InteractiveCandleChart, MiniSparkline, PortfolioChart)"]
        SHEETS["Modal Sheets (OrderPlacementSheet, NotificationCenterSheet)"]
    end

    subgraph ViewModel_Tier ["State & ViewModel Tier"]
        VM["ViewModels (HomeViewModel, DetailViewModel, TradeAIViewModel)"]
        STATE["UiState Models (Immutable Data Classes & Sealed Interfaces)"]
        FLOWS["StateFlow & SharedFlow (Reactive State Streams)"]
    end

    subgraph Domain_Tier ["Domain & Repository Tier"]
        REPO["TradeSimRepository (Single Source of Truth)"]
    end

    subgraph Network_Data_Tier ["Data Tier (Remote & Local Sources)"]
        ROOM_DB["Local Room Database (8 DAOs & SQLite Tables)"]
        OKHTTP_REST["OkHttp / Retrofit (REST Gateway)"]
        WS_MGR["WebSocketManager (Real-Time Tick Ingestion)"]
        FCM_HANDLER["TradeSimFirebaseMessagingService (Push Notifications)"]
    end

    UI_Tier <--> ViewModel_Tier
    ViewModel_Tier <--> Domain_Tier
    Domain_Tier <--> ROOM_DB
    Domain_Tier <--> OKHTTP_REST
    Domain_Tier <--> WS_MGR
    FCM_HANDLER --> Domain_Tier
```

---

### 5.2 Class & Entity Object Models

```mermaid
classDiagram
    class User {
        +UUID id
        +String firebase_uid
        +String email
        +String display_name
        +DateTime created_at
        +List~Account~ accounts
        +List~Watchlist~ watchlist
    }

    class Account {
        +UUID id
        +UUID user_id
        +Decimal cash_balance
        +String currency
        +String status
        +DateTime created_at
        +List~Position~ positions
        +List~Order~ orders
        +List~TransactionsLedger~ ledger
    }

    class Position {
        +UUID id
        +UUID account_id
        +String symbol
        +Decimal quantity
        +Decimal average_buy_price
        +DateTime updated_at
        +calculate_market_value(current_price)
        +calculate_unrealized_pnl(current_price)
    }

    class Order {
        +UUID id
        +UUID account_id
        +String symbol
        +String side
        +String order_type
        +Decimal quantity
        +Decimal target_price
        +Decimal executed_price
        +String status
        +String idempotency_key
        +DateTime created_at
    }

    class TransactionsLedger {
        +UUID id
        +UUID account_id
        +String transaction_type
        +Decimal amount
        +Decimal balance_after
        +String description
        +DateTime created_at
    }

    class PriceAlert {
        +UUID id
        +UUID user_id
        +String symbol
        +Decimal target_price
        +String condition
        +Boolean is_active
        +DateTime created_at
    }

    User "1" --> "*" Account
    Account "1" --> "*" Position
    Account "1" --> "*" Order
    Account "1" --> "*" TransactionsLedger
    User "1" --> "*" PriceAlert
```

---

### 5.3 Finite State Machines (FSM)

#### Order Execution State Machine

```mermaid
stateDiagram-v2
    [*] --> SUBMITTED: User submits order intent
    SUBMITTED --> VALIDATING: Check funds, position & idempotency
    VALIDATING --> REJECTED: Insufficient balance / Negative quantity
    VALIDATING --> PENDING: Validation passed

    state PENDING {
        [*] --> EVALUATING
        EVALUATING --> MATCHED: Market Order (Instant) OR Limit Condition Met
        EVALUATING --> AWAITING_TICK: Limit price not reached
        AWAITING_TICK --> EVALUATING: New market tick arrives
    }

    PENDING --> CANCELLED: User requests cancellation
    PENDING --> EXPIRED: Time-In-Force (GTC/Day) expired
    PENDING --> FILLED: Matching executed & Ledger committed
    FILLED --> [*]
    REJECTED --> [*]
    CANCELLED --> [*]
    EXPIRED --> [*]
```

#### Price Alert Lifecycle State Machine

```mermaid
stateDiagram-v2
    [*] --> CREATED: User sets alert condition
    CREATED --> ACTIVE: Subscribed to topic "price_alerts_{symbol}"

    state ACTIVE {
        [*] --> MONITORING
        MONITORING --> TRIGGER_CONDITION_MET: Current Tick crosses target threshold
        TRIGGER_CONDITION_MET --> DISPATCHING_FCM: Call FCM v1 REST API
    }

    DISPATCHING_FCM --> TRIGGERED: Push dispatched successfully
    ACTIVE --> DELETED: User deletes alert
    TRIGGERED --> [*]
    DELETED --> [*]
```

---

### 5.4 Detailed API Endpoint Specifications & Data Contracts

#### 1. Order Placement (`POST /api/v1/orders/`)

- **Headers:** `Authorization: Bearer <JWT>`, `Content-Type: application/json`
- **Request Body:**
  ```json
  {
    "symbol": "TSLA",
    "side": "BUY",
    "order_type": "LIMIT",
    "quantity": "15.0000",
    "target_price": "350.0000",
    "idempotency_key": "c7a8b9e0-1234-4567-89ab-cdef01234567"
  }
  ```
- **Response (HTTP 201 Created):**
  ```json
  {
    "id": "e4b3c2a1-5678-90ab-cdef-1234567890ab",
    "account_id": "2e1ac5d3-3c62-4eb5-8c3c-ba45feccca4b",
    "symbol": "TSLA",
    "side": "BUY",
    "order_type": "LIMIT",
    "quantity": "15.0000",
    "target_price": "350.0000",
    "executed_price": "349.8000",
    "status": "FILLED",
    "created_at": "2026-11-28T20:15:30Z"
  }
  ```

#### 2. AI Quant Chat & Setup (`POST /api/v1/ai/chat`)

- **Request Body:**
  ```json
  {
    "message": "What is your quantitative setup on NVDA?"
  }
  ```
- **Response (HTTP 200 OK):**
  ```json
  {
    "reply": "### NVDA Technical & Quantitative Breakdown\n\nNVIDIA Corporation displays a confirmed bullish breakout...",
    "setup": {
      "symbol": "NVDA",
      "company_name": "NVIDIA Corporation",
      "action": "BUY",
      "bias": "BULLISH",
      "win_probability": 68.4,
      "confidence": 87,
      "top_driver": "14-day RSI Momentum (34.2% feature importance)",
      "entry_zone": "$141.90 - $143.10",
      "stop_loss": 137.5,
      "target_1": 149.2,
      "target_2": 154.0,
      "reward_risk_ratio": "1.49",
      "position_size": "28 shares (2% account risk)",
      "time_horizon": "Swing (3-7 Days)"
    }
  }
  ```

#### 3. Test FCM Price Alert (`POST /api/v1/alerts/test-fcm`)

- **Query Parameters:** `symbol=TSLA`, `target_price=350.00`, `current_price=352.50`, `condition=ABOVE`
- **Response (HTTP 200 OK):**
  ```json
  {
    "status": "success",
    "symbol": "TSLA",
    "message_id": "projects/tradesim-platform-71f/messages/1680337584182523888",
    "detail": "Price alert notification dispatched for TSLA."
  }
  ```

---

### 5.5 Algorithmic Logic & Mathematical Formulations

#### Algorithm 1: Continuous Limit Order Matching & Partial Fill Engine

```
Input: IncomingTick(symbol, current_price), ActiveLimitOrdersList
Output: ExecutedOrders, LedgerUpdates

For each order in ActiveLimitOrdersList where order.symbol == IncomingTick.symbol:
    Acquire Pessimistic Lock on Account(order.account_id)

    If order.side == "BUY" and IncomingTick.current_price <= order.target_price:
        execution_price = IncomingTick.current_price
        total_cost = execution_price * order.quantity

        If Account.cash_balance >= total_cost:
            Account.cash_balance -= total_cost
            Create LedgerEntry(type="STOCK_BUY", amount=-total_cost)
            Update Position(symbol, +order.quantity, avg_buy_price)
            order.status = "FILLED"
            order.executed_price = execution_price
            Commit Transaction
            Broadcast WebSocket Event ("ORDER_FILLED", order.id)
        Else:
            order.status = "REJECTED"
            Commit Transaction

    Else If order.side == "SELL" and IncomingTick.current_price >= order.target_price:
        execution_price = IncomingTick.current_price
        position = Find Position(order.account_id, symbol)

        If position and position.quantity >= order.quantity:
            proceeds = execution_price * order.quantity
            realized_pnl = (execution_price - position.average_buy_price) * order.quantity
            Account.cash_balance += proceeds
            Create LedgerEntry(type="STOCK_SELL", amount=proceeds, pnl=realized_pnl)
            position.quantity -= order.quantity
            order.status = "FILLED"
            order.executed_price = execution_price
            Commit Transaction
            Broadcast WebSocket Event ("ORDER_FILLED", order.id)
```

---

#### Algorithm 2: In-Memory Supervised Random Forest Directional Model

```
Input: Historical OHLCV DataFrame (252 Daily Bars), Indicators Dictionary
Output: WinProbability (%), Action (BUY/SELL/HOLD), TopPredictiveFactor

1. Construct Feature Matrix X:
   For bar t from 20 to N:
       X[t, 0] = RSI_14[t]
       X[t, 1] = (Close[t] - EMA_20[t]) / Close[t]
       X[t, 2] = (Close[t] - EMA_50[t]) / Close[t]
       X[t, 3] = (Close[t] - EMA_200[t]) / Close[t]
       X[t, 4] = Volume[t] / SMA_20(Volume)[t]
       X[t, 5] = (Close[t] - LowerBand[t]) / (UpperBand[t] - LowerBand[t])

2. Define Forward Directional Target y:
   For bar t from 20 to N - 5:
       y[t] = 1 if Close[t + 5] > Close[t] else 0

3. Fit Ensemble Model:
   model = RandomForestClassifier(n_estimators=30, max_depth=3, random_state=42)
   model.fit(X[0 : N-5], y[0 : N-5])

4. Predict on Latest Bar (Today's Regime):
   prob_distribution = model.predict_proba(X[N])
   win_prob_up = prob_distribution[1] * 100.0
   win_prob_calibrated = Clip(win_prob_up, min=18.0, max=92.0)

5. Determine Feature Importance:
   top_index = ArgMax(model.feature_importances_)
   top_driver_name = FeatureNames[top_index]
   top_driver_weight = model.feature_importances_[top_index] * 100.0

6. Return Formatted Object:
   Action = "BUY" if win_prob >= 58.0 else ("SELL" if win_prob <= 42.0 else "HOLD")
   Return {Action, win_prob_calibrated, TopDriver: f"{top_driver_name} ({top_driver_weight}%)"}
```

---

#### Algorithm 3: High-Performance Canvas Candlestick Rendering & Zoom Transform

```
Input: List<CandleData> candles, CanvasSize(width, height), ViewportOffset, ZoomScale
Output: 60fps Native Visual Frame

1. Determine Visible Candle Window:
   candle_width = BaseWidth * ZoomScale
   visible_count = Min(candles.size, Ceil(width / candle_width))
   start_index = Clamp(ViewportOffset, 0, candles.size - visible_count)
   visible_candles = candles.subList(start_index, start_index + visible_count)

2. Calculate Dynamic Price Bounds:
   min_price = Min(visible_candles.map { it.low })
   max_price = Max(visible_candles.map { it.high })
   price_range = max_price - min_price

3. Linear Projection Transformation:
   Function Y(price):
       return height - ((price - min_price) / price_range * (height * 0.75))

4. Draw Volume Quadrant (Lower 25% of Canvas):
   max_volume = Max(visible_candles.map { it.volume })
   For each candle at index i:
       x_center = i * candle_width + (candle_width / 2)
       vol_height = (candle.volume / max_volume) * (height * 0.25)
       DrawRect(color = if (candle.close >= candle.open) AlphaGreen else AlphaRed,
                rect = (x_center - w/2, height - vol_height, w, vol_height))

5. Draw Candlestick Bodies and Wicks:
   For each candle at index i:
       x_center = i * candle_width + (candle_width / 2)
       wick_color = if (candle.close >= candle.open) InstitutionalGreen else CrimsonRed

       // Draw Upper and Lower Wicks
       DrawLine(start = (x_center, Y(candle.high)), end = (x_center, Y(candle.low)), color = wick_color)

       // Draw Candle Body
       body_top = Y(Max(candle.open, candle.close))
       body_bottom = Y(Min(candle.open, candle.close))
       DrawRoundRect(rect = (x_center - (w*0.8)/2, body_top, w*0.8, Max(2f, body_bottom - body_top)),
                     color = wick_color)
```

---

### 5.6 Concurrency, Threading & Memory Management Model

```mermaid
flowchart LR
    subgraph AndroidConcurrency ["Android Threading Model"]
        MAIN["Dispatchers.Main.immediate<br>(Compose UI Recomposition & Gestures)"]
        DEFAULT["Dispatchers.Default<br>(Canvas Path Computations & JSON Parsing)"]
        IO["Dispatchers.IO<br>(Room SQLite Queries & OkHttp Network Calls)"]
    end

    subgraph BackendConcurrency ["Backend Concurrency Model"]
        UVLOOP["asyncio Event Loop (uvloop)<br>(FastAPI Async Route Handling)"]
        PG_POOL["asyncpg Connection Pool<br>(20 Active DB Connections, Non-blocking)"]
        REDIS_POOL["aioredis Connection Pool<br>(Async Pub/Sub & Key-Value Caching)"]
        BACKGROUND["asyncio.create_task()<br>(Long-Running WebSocket & Market Workers)"]
    end

    MAIN <--> DEFAULT
    DEFAULT <--> IO
    UVLOOP <--> PG_POOL
    UVLOOP <--> REDIS_POOL
    UVLOOP <--> BACKGROUND
```

---

## 6. AI & Machine Learning Engine Deep-Dive

### 6.1 Quantitative Technical Indicator Pipeline

In `backend/app/services/quant_engine.py`:

- **Exponential Moving Averages:** Multi-horizon trend filters ($\text{EMA}_{20}, \text{EMA}_{50}, \text{EMA}_{200}$).
- **Relative Strength Index (RSI-14):** Wilder's smoothed momentum oscillator identifying overbought ($\ge 70$) and oversold ($\le 30$) extremes.
- **Moving Average Convergence Divergence (MACD):** 12-day and 26-day fast/slow exponential spread with 9-day signal line.
- **Average True Range (ATR-14):** Volatility measure for dynamic risk positioning.
- **Bollinger Bands (20, 2):** $2\sigma$ dispersion bands around 20-day simple moving average.

### 6.2 Feature Engineering & Forward Target Labeling

The machine learning pipeline dynamically extracts 6 normalized features from daily candles:

1. `rsi`: 14-day momentum.
2. `dist_ema20`: Normalized percentage distance to 20-day EMA.
3. `dist_ema50`: Medium-term trend divergence.
4. `dist_ema200`: Macro structural alignment.
5. `vol_ratio`: Volume anomaly relative to 20-day rolling average.
6. `bb_pos`: Position within Bollinger envelope ($[0.0, 1.0]$).

The model optimizes for a **5-day forward directional return**:
$$\text{target}_t = \mathbb{I}(\text{Close}_{t+5} > \text{Close}_t)$$

### 6.3 Large Language Model (Groq + Qwen 3.8-27b) Integration

- **Context Injection:** When an inquiry names a stock, the backend injects the real-time quote, technical indicators, ML win probability, feature importance, account cash, and portfolio holdings into the system prompt.
- **Structured Response:** Generates markdown analytical commentary alongside a typed `TradeSetup` card with entry range, stop-loss, targets, and position sizing based on $2\%$ account risk.

### 6.4 Interactive Trade Cards with 1-Click Execution

In `android/.../ui/ai/TradeAIScreen.kt`:

- Displays directional badge (**BUY** / **SELL**), win probability gauge, confidence score, and top predictive driver.
- Includes a **1-Click Action Button** (e.g. _"1-Click BUY TSLA"_). Tapping opens `OrderPlacementSheet` with all parameters pre-populated.

---

## 7. Core System Architectural Decisions

### 7.1 Server-Authoritative Simulation Engine

All executions are performed on the backend inside PostgreSQL transactions. The client cannot forge balances or execute trades without verification.

### 7.2 ACID Double-Entry Ledger Bookkeeping

Every monetary transaction is written to the immutable `transactions_ledger` table. The account's cash balance is always equal to the sum of ledger entries.

### 7.3 Idempotent Order Dispatch

Client-generated UUIDv4 idempotency keys guard against duplicate orders caused by mobile network disconnects or rapid user clicks.

### 7.4 Dynamic Multi-Environment Network Switching

`NetworkConfig.kt` in the Android client uses `SharedPreferences` to allow instant switching between localhost, emulator, and LAN Wi-Fi host IP (`10.143.83.226:8000`) without recompiling.

---

## 8. Database Architecture & Data Modeling

### 8.1 Relational Storage (PostgreSQL 16)

Managed via SQLAlchemy 2.0 with the `asyncpg` driver.

```mermaid
erDiagram
    USERS ||--o{ ACCOUNTS : owns
    ACCOUNTS ||--o{ POSITIONS : holds
    ACCOUNTS ||--o{ ORDERS : places
    ACCOUNTS ||--o{ TRANSACTIONS_LEDGER : records
    ACCOUNTS ||--o{ PRICE_ALERTS : sets
    ACCOUNTS ||--o{ APP_NOTIFICATIONS : receives
    USERS ||--o{ WATCHLISTS : maintains

    USERS {
        uuid id PK
        string firebase_uid UK
        string email
        string display_name
        timestamp created_at
    }

    ACCOUNTS {
        uuid id PK
        uuid user_id FK
        decimal cash_balance
        string currency
        string status
        timestamp created_at
    }

    POSITIONS {
        uuid id PK
        uuid account_id FK
        string symbol
        decimal quantity
        decimal average_buy_price
        timestamp updated_at
    }

    ORDERS {
        uuid id PK
        uuid account_id FK
        string symbol
        string side
        string order_type
        decimal quantity
        decimal target_price
        decimal executed_price
        string status
        string idempotency_key UK
        timestamp created_at
    }

    TRANSACTIONS_LEDGER {
        uuid id PK
        uuid account_id FK
        string transaction_type
        decimal amount
        decimal balance_after
        string description
        timestamp created_at
    }

    PRICE_ALERTS {
        uuid id PK
        uuid user_id FK
        string symbol
        decimal target_price
        string condition
        boolean is_active
        timestamp created_at
    }

    APP_NOTIFICATIONS {
        uuid id PK
        uuid user_id FK
        string title
        string message
        string notification_type
        string symbol
        boolean is_read
        timestamp created_at
    }

    WATCHLISTS {
        uuid id PK
        uuid user_id FK
        string symbol
        timestamp added_at
    }
```

### 8.2 Client-Side Offline Storage (Android Room 2.8.5 with KSP)

- `QuoteDao` / `QuoteEntity`: Market quotes cached locally for instant rendering on app launch.
- `AccountDao` / `AccountEntity`: Cash balances and portfolio metrics.
- `PositionDao` / `PositionEntity`: Offline holdings inspection.
- `OrderDao` / `OrderEntity`: Historical trade execution receipts.
- `AIChatDao` & `AIChatSessionDao`: Multi-turn conversational history with Trade AI.
- `PriceAlertDao` & `NotificationDao`: Active price alert thresholds and notification history.

---

## 9. Caching, In-Memory Storage & Pub/Sub (Redis 7)

- **L1 Market Quote Cache:** Key `quote:{SYMBOL}` stores current price, change, percent change, day high, day low, and timestamp. Sub-millisecond reads shield the database from tick read storms.
- **Pub/Sub Multiplexing:**
  - `market_ticks`: Broadcasts incoming trade ticks from Finnhub / Brownian drift workers to WebSocket server.
  - `order_events`: Order fill events broadcast to connected clients.
  - `price_alerts`: Trigger notifications when tick thresholds are crossed.

---

## 10. Real-Time Market Data Engine & WebSockets

- **Hybrid Ingestion:** Connects to Finnhub Live WebSocket (`wss://ws.finnhub.io`) during active market hours. Falls back automatically to the Geometric Brownian Motion worker (`mock_market.py`) during off-hours, generating realistic volatility drift across 40+ tickers.
- **FastAPI WebSocket Hub (`/ws/market`):** Multiplexes ticks to connected clients with heartbeat ping-pong frames.
- **Android OkHttp Client:** Operates on `Dispatchers.IO`, handling auto-reconnection with exponential backoff and emitting parsed quotes into `SharedFlow<StockQuote>`.

---

## 11. Yahoo Finance (`yfinance`) Historical Ingestion Engine

- Fetches 1-year daily OHLCV bars (`period="1y", interval="1d"`) with fallback to 6 months.
- Implements an **in-memory TTL cache** (15-minute validity) to eliminate redundant outbound requests and avoid API rate limits.

---

## 12. Firebase Cloud Messaging (FCM) & Real-Time Alerts Subsystem

- **FCM HTTP v1 REST Dispatch:** Direct calls to `https://fcm.googleapis.com/v1/projects/tradesim-platform-71f/messages:send`.
- **OAuth2 Token Refresh Lifecycle:** Managed via Google's OAuth2 token endpoint using the provisioned refresh token. In-memory caching refreshes 2 minutes prior to expiration.
- **Android Notifications:**
  - Channel: `"price_alerts"` (Importance: High, Sound, Vibration).
  - Handles foreground messages via `onMessageReceived()` and background messages automatically via system notification payload.
  - Subscribes device to `"price_alerts"` topic on launch.
  - Requests Android 13+ `POST_NOTIFICATIONS` runtime permission on launch.

---

## 13. Authentication & Security Architecture

- **Firebase Auth Android SDK:** Authenticates users and provides RS256 Bearer ID tokens.
- **Server-Side Token Verification:** Fetches and caches Google's public JWKS certificates (`securetoken@system.gserviceaccount.com`), verifying token signatures without needing local service-account secret keys.
- **Dev Mock Auth:** When `ENABLE_MOCK_AUTH=True`, requests lacking auth headers automatically resolve to `mock_user_dev_123` for frictionless testing via Swagger UI and CLI scripts.

---

## 14. Android Native Client Architecture & UI/UX Decisions

- **100% Jetpack Compose:** Material 3 design system with financial dark palette (`#0B0E14` background, `#151922` cards, `#00C076` gains, `#FF3B30` losses).
- **Edge-to-Edge System Layouts:** Configured with `enableEdgeToEdge()`, handling dynamic window insets.
- **Custom Canvas Charts:**
  - `InteractiveCandleChart.kt`: Gesture-driven pinch-to-zoom, drag-to-pan, volume histogram, and long-press crosshair.
  - `MiniSparkline.kt`: Smooth cubic Bezier price trajectory.
  - `PortfolioPerformanceChart.kt`: Smooth gradient-filled equity curves.
- **State Management:** MVI/MVVM with `StateFlow` collected via `collectAsStateWithLifecycle()`.

---

## 15. Verification, Testing & Operational Runbook

### 15.1 Real-Time Push Notification Test

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8000/api/v1/alerts/test-fcm?symbol=TSLA&target_price=350.00&current_price=352.50&condition=ABOVE"
```

**Expected Response:**

```json
{
  "status": "success",
  "symbol": "TSLA",
  "message_id": "projects/tradesim-platform-71f/messages/1680337584182523888",
  "detail": "Price alert notification dispatched for TSLA."
}
```

### 15.2 AI Quant Setup Test

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8000/api/v1/ai/chat" -ContentType "application/json" -Body '{"message": "What is the technical trade setup for NVDA?"}'
```

### 15.3 Build Android Debug APK

```powershell
cd android
.\gradlew.bat assembleDebug
```

Output path: `android/app/build/outputs/apk/debug/app-debug.apk`.
