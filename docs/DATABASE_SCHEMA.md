# TradeSim — Database Schema Specification

This document defines the complete database architecture for **TradeSim**, covering:
1. **PostgreSQL Relational Schema** (Cloud Master Source of Truth)
2. **Room Database Schema** (Android Client Offline-First Cache)
3. **Redis Data Structure Design** (In-Memory Hot Cache & Pub/Sub)

---

## 1. Entity-Relationship Diagram (PostgreSQL Master)

```mermaid
erDiagram
    USERS ||--|| ACCOUNTS : "has one"
    USERS ||--o{ WATCHLISTS : "owns"
    USERS ||--o{ PRICE_ALERTS : "sets"
    ACCOUNTS ||--o{ POSITIONS : "holds"
    ACCOUNTS ||--o{ ORDERS : "places"
    ACCOUNTS ||--o{ TRANSACTIONS_LEDGER : "audits"
    ORDERS ||--o| TRANSACTIONS_LEDGER : "generates"
    WATCHLISTS ||--o{ WATCHLIST_ITEMS : "contains"

    USERS {
        uuid id PK
        varchar firebase_uid UK "Indexed"
        varchar email UK
        varchar display_name
        timestamp created_at
        timestamp updated_at
    }

    ACCOUNTS {
        uuid id PK
        uuid user_id FK "Cascade Delete"
        numeric cash_balance "Default 100000.0000"
        varchar currency "USD"
        varchar status "ACTIVE, RESET, SUSPENDED"
        timestamp created_at
        timestamp updated_at
    }

    POSITIONS {
        uuid id PK
        uuid account_id FK
        varchar symbol "e.g. AAPL"
        numeric shares "Precision (18, 6)"
        numeric average_entry_price "Precision (18, 4)"
        timestamp created_at
        timestamp updated_at
    }

    ORDERS {
        uuid id PK
        uuid account_id FK
        varchar symbol
        varchar side "BUY, SELL"
        varchar order_type "MARKET, LIMIT, STOP_LOSS, TAKE_PROFIT"
        varchar status "PENDING, FILLED, CANCELLED, REJECTED"
        numeric quantity "Shares count"
        numeric target_price "Nullable (for Limit/Stop)"
        numeric executed_price "Nullable"
        numeric executed_quantity "Default 0"
        varchar idempotency_key UK
        timestamp created_at
        timestamp executed_at
        timestamp cancelled_at
    }

    TRANSACTIONS_LEDGER {
        uuid id PK
        uuid account_id FK
        uuid order_id FK "Nullable"
        varchar transaction_type "DEPOSIT, STOCK_BUY, STOCK_SELL, RESET"
        numeric amount "Signed credit/debit"
        numeric balance_after "Post-transaction balance"
        text description
        timestamp created_at
    }

    WATCHLISTS {
        uuid id PK
        uuid user_id FK
        varchar name "Default 'My Watchlist'"
        timestamp created_at
    }

    WATCHLIST_ITEMS {
        uuid id PK
        uuid watchlist_id FK
        varchar symbol
        integer display_order
        timestamp added_at
    }

    PRICE_ALERTS {
        uuid id PK
        uuid user_id FK
        varchar symbol
        numeric target_price
        varchar condition "ABOVE, BELOW"
        varchar status "ACTIVE, TRIGGERED, CANCELLED"
        timestamp created_at
        timestamp triggered_at
    }
```

---

## 2. PostgreSQL DDL (Data Definition Language)

```sql
-- Enable UUID generation extension
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- 1. USERS TABLE
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    firebase_uid VARCHAR(128) NOT NULL UNIQUE,
    email VARCHAR(255) NOT NULL UNIQUE,
    display_name VARCHAR(100),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW() NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW() NOT NULL
);

CREATE INDEX idx_users_firebase_uid ON users(firebase_uid);

-- 2. ACCOUNTS TABLE (Virtual Portfolio Cash Balance)
CREATE TABLE accounts (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    cash_balance NUMERIC(18, 4) NOT NULL DEFAULT 100000.0000,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW() NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW() NOT NULL,
    CONSTRAINT chk_cash_balance_non_negative CHECK (cash_balance >= 0)
);

CREATE INDEX idx_accounts_user_id ON accounts(user_id);

-- 3. POSITIONS TABLE (Current Stock Holdings)
CREATE TABLE positions (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    symbol VARCHAR(16) NOT NULL,
    shares NUMERIC(18, 6) NOT NULL DEFAULT 0.000000,
    average_entry_price NUMERIC(18, 4) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW() NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW() NOT NULL,
    CONSTRAINT uq_account_symbol UNIQUE (account_id, symbol),
    CONSTRAINT chk_shares_positive CHECK (shares > 0)
);

CREATE INDEX idx_positions_account_id ON positions(account_id);
CREATE INDEX idx_positions_symbol ON positions(symbol);

-- 4. ORDERS TABLE (All Trade Orders)
CREATE TABLE orders (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    symbol VARCHAR(16) NOT NULL,
    side VARCHAR(4) NOT NULL CHECK (side IN ('BUY', 'SELL')),
    order_type VARCHAR(16) NOT NULL CHECK (order_type IN ('MARKET', 'LIMIT', 'STOP_LOSS', 'TAKE_PROFIT')),
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'FILLED', 'CANCELLED', 'REJECTED', 'EXPIRED')),
    quantity NUMERIC(18, 6) NOT NULL CHECK (quantity > 0),
    target_price NUMERIC(18, 4),               -- Used for LIMIT, STOP_LOSS, TAKE_PROFIT
    executed_price NUMERIC(18, 4),             -- Actual fill price
    executed_quantity NUMERIC(18, 6) DEFAULT 0.000000,
    idempotency_key VARCHAR(64) UNIQUE,        -- Prevents double execution on network retry
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW() NOT NULL,
    executed_at TIMESTAMP WITH TIME ZONE,
    cancelled_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_orders_account_id ON orders(account_id);
CREATE INDEX idx_orders_status ON orders(status);
CREATE INDEX idx_orders_symbol_status ON orders(symbol, status);

-- 5. TRANSACTIONS_LEDGER TABLE (Audit Trail / Double-Entry Bookkeeping)
CREATE TABLE transactions_ledger (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    account_id UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    order_id UUID REFERENCES orders(id) ON DELETE SET NULL,
    transaction_type VARCHAR(32) NOT NULL CHECK (transaction_type IN ('INITIAL_DEPOSIT', 'STOCK_BUY', 'STOCK_SELL', 'ACCOUNT_RESET')),
    amount NUMERIC(18, 4) NOT NULL,            -- Negative for buys/withdrawals, positive for sells/deposits
    balance_after NUMERIC(18, 4) NOT NULL,     -- Snapshot of cash_balance right after transaction
    description TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW() NOT NULL
);

CREATE INDEX idx_ledger_account_id ON transactions_ledger(account_id);
CREATE INDEX idx_ledger_created_at ON transactions_ledger(created_at);

-- 6. WATCHLISTS TABLE
CREATE TABLE watchlists (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(50) NOT NULL DEFAULT 'My Watchlist',
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW() NOT NULL
);

CREATE TABLE watchlist_items (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    watchlist_id UUID NOT NULL REFERENCES watchlists(id) ON DELETE CASCADE,
    symbol VARCHAR(16) NOT NULL,
    display_order INT DEFAULT 0,
    added_at TIMESTAMP WITH TIME ZONE DEFAULT NOW() NOT NULL,
    CONSTRAINT uq_watchlist_symbol UNIQUE (watchlist_id, symbol)
);

-- 7. PRICE_ALERTS TABLE (Phase 2)
CREATE TABLE price_alerts (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    symbol VARCHAR(16) NOT NULL,
    target_price NUMERIC(18, 4) NOT NULL,
    condition VARCHAR(8) NOT NULL CHECK (condition IN ('ABOVE', 'BELOW')),
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'TRIGGERED', 'CANCELLED')),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW() NOT NULL,
    triggered_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_alerts_active ON price_alerts(symbol, status) WHERE status = 'ACTIVE';
```

---

## 3. Redis In-Memory Data Structures (Server RAM)

Redis stores high-velocity hot data that changes multiple times per second:

| Key Pattern | Redis Type | Data / Payload | Purpose |
| :--- | :--- | :--- | :--- |
| `quote:{symbol}` | **Hash** | `price`, `bid`, `ask`, `vol`, `ts` | Instant lookup for order execution checks and latest tick queries |
| `channel:{symbol}` | **Pub/Sub** | `{"s":"AAPL","p":195.50,"t":1732085735}` | Broadcasts Finnhub ticks to active WebSocket connections |
| `active_subscriptions` | **Set** | `["AAPL", "TSLA", "NVDA"]` | Keeps track of tickers active users are currently viewing (saves Finnhub credits) |
| `pending_orders:{symbol}` | **Sorted Set** | Member: `order_id`, Score: `target_price` | Fast evaluation for Limit and Stop-Loss triggers when a tick arrives |

---

## 4. Room Database Schema (Android Client Offline Cache)

In Modern Android Development (MAD), Room acts as the **local offline cache**. It mirrors the necessary subsets of PostgreSQL so the app can start and navigate with **0ms lag**.

### 4.1 Room Entities (Kotlin)

```kotlin
// 1. Account / Balance Entity
@Entity(tableName = "account_table")
data class AccountEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val cashBalance: Double,
    val currency: String = "USD",
    val lastSyncedAt: Long = System.currentTimeMillis()
)

// 2. Position (Portfolio Holdings) Entity
@Entity(
    tableName = "positions_table",
    indices = [Index(value = ["symbol"], unique = true)]
)
data class PositionEntity(
    @PrimaryKey val id: String,
    val symbol: String,
    val shares: Double,
    val averageEntryPrice: Double,
    val lastSyncedAt: Long = System.currentTimeMillis()
)

// 3. Orders Entity
@Entity(
    tableName = "orders_table",
    indices = [Index(value = ["status"]), Index(value = ["symbol"])]
)
data class OrderEntity(
    @PrimaryKey val id: String,
    val symbol: String,
    val side: String,          // "BUY" or "SELL"
    val orderType: String,     // "MARKET", "LIMIT", "STOP_LOSS", "TAKE_PROFIT"
    val status: String,        // "PENDING", "FILLED", "CANCELLED", "REJECTED"
    val quantity: Double,
    val targetPrice: Double?,
    val executedPrice: Double?,
    val createdAt: Long,
    val executedAt: Long?
)

// 4. Watchlist Items Entity
@Entity(
    tableName = "watchlist_table",
    indices = [Index(value = ["symbol"], unique = true)]
)
data class WatchlistItemEntity(
    @PrimaryKey val symbol: String,
    val companyName: String,
    val displayOrder: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

// 5. Cached Market Quotes (Offline & Fast Rendering)
@Entity(tableName = "cached_quotes_table")
data class CachedQuoteEntity(
    @PrimaryKey val symbol: String,
    val lastPrice: Double,
    val change: Double,
    val changePercent: Double,
    val high52: Double,
    val low52: Double,
    val updatedAt: Long = System.currentTimeMillis()
)
```

---

## 5. Architectural Alignment & Integrity Rules

1. **Financial Numeric Precision:**
   - PostgreSQL uses `NUMERIC(18, 4)` for currency/prices and `NUMERIC(18, 6)` for fractional shares.
   - **Never** use floating-point types (`FLOAT` or `REAL`) in the database or backend to prevent rounding drift in balance calculations.
2. **ACID Order Settlement:**
   - When an order fills, the deduction of cash from `accounts`, the creation/updating of a record in `positions`, and the insertion into `transactions_ledger` occur in an **atomic database transaction** (`SERIALIZABLE` or `SELECT FOR UPDATE`).
3. **Idempotency:**
   - The `idempotency_key` on the `orders` table prevents accidental duplicate trades if the mobile user's network reconnects during submission.
