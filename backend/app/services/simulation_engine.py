from decimal import Decimal
from datetime import datetime, timezone
from typing import Optional, Tuple, Any
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession
from fastapi import HTTPException, status

from app.models.account import Account
from app.models.position import Position
from app.models.order import Order
from app.models.ledger import TransactionsLedger
from app.models.alert import AppNotification
from app.core.redis import get_quote


class SimulationEngine:
    """
    Server-authoritative trade simulation engine.
    Executes trades with ACID transactional guarantees and double-entry ledger bookkeeping.
    """

    @staticmethod
    async def get_or_create_user_and_account(session: AsyncSession, current_user) -> Tuple[Any, Account]:
        """Finds or auto-registers the user and their virtual $100k account."""
        from app.models.user import User
        stmt = select(User).where(User.firebase_uid == current_user.uid)
        result = await session.execute(stmt)
        user = result.scalar_one_or_none()

        if not user:
            user = User(
                firebase_uid=current_user.uid,
                email=current_user.email,
                display_name=current_user.display_name,
            )
            session.add(user)
            await session.commit()
            await session.refresh(user)

        account = await SimulationEngine.get_or_create_account(session, user.id)
        return user, account

    @staticmethod
    async def get_or_create_account(session: AsyncSession, user_id) -> Account:
        """Finds or initializes a virtual account with default $100k balance."""
        stmt = select(Account).where(Account.user_id == user_id)
        result = await session.execute(stmt)
        account = result.scalar_one_or_none()

        if not account:
            account = Account(
                user_id=user_id,
                cash_balance=Decimal("100000.0000"),
                currency="USD",
                status="ACTIVE",
            )
            session.add(account)
            await session.flush()

            # Record initial deposit in ledger
            ledger_entry = TransactionsLedger(
                account_id=account.id,
                transaction_type="INITIAL_DEPOSIT",
                amount=Decimal("100000.0000"),
                balance_after=Decimal("100000.0000"),
                description="Welcome Bonus: Initial Virtual Trading Credit",
            )
            session.add(ledger_entry)
            await session.commit()
            await session.refresh(account)

        return account

    @staticmethod
    async def create_and_process_order(
        session: AsyncSession,
        account: Account,
        symbol: str,
        side: str,
        order_type: str,
        quantity: Decimal,
        target_price: Optional[Decimal] = None,
        idempotency_key: Optional[str] = None,
    ) -> Order:
        symbol = symbol.upper()
        order_type = order_type.upper()
        side = side.upper()

        if idempotency_key:
            stmt = select(Order).where(Order.idempotency_key == idempotency_key)
            existing_order = (await session.execute(stmt)).scalar_one_or_none()
            if existing_order:
                return existing_order

        quote = await get_quote(symbol)
        if not quote or "price" not in quote:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f"Unable to retrieve current market price for {symbol}",
            )

        current_price = Decimal(str(quote["price"]))
        now = datetime.now(timezone.utc)

        # Check if Limit order should trigger immediately
        should_fill_immediately = False
        if order_type == "MARKET":
            should_fill_immediately = True
        elif order_type == "LIMIT":
            if not target_price:
                raise HTTPException(status_code=400, detail="Target price is required for Limit orders")
            if side == "BUY" and current_price <= target_price:
                should_fill_immediately = True
            elif side == "SELL" and current_price >= target_price:
                should_fill_immediately = True
        elif order_type == "STOP_LOSS":
            if not target_price:
                raise HTTPException(status_code=400, detail="Target price is required for Stop Loss orders")
            if side == "SELL" and current_price <= target_price:
                should_fill_immediately = True

        if should_fill_immediately:
            fill_price = current_price
            return await SimulationEngine._fill_order_in_tx(
                session=session,
                account=account,
                symbol=symbol,
                side=side,
                order_type=order_type,
                quantity=quantity,
                fill_price=fill_price,
                target_price=target_price,
                idempotency_key=idempotency_key,
                now=now,
            )
        else:
            # Create PENDING order
            # Verify purchasing power or shares owned
            if side == "BUY":
                est_cost = (target_price * quantity).quantize(Decimal("0.0001"))
                if account.cash_balance < est_cost:
                    raise HTTPException(
                        status_code=400,
                        detail=f"Insufficient virtual cash for Limit Buy. Needed: ${est_cost}, Available: ${account.cash_balance}",
                    )
            elif side == "SELL":
                pos_stmt = select(Position).where(
                    Position.account_id == account.id, Position.symbol == symbol
                )
                pos = (await session.execute(pos_stmt)).scalar_one_or_none()
                if not pos or pos.shares < quantity:
                    raise HTTPException(status_code=400, detail="Insufficient shares owned for this order")

            order = Order(
                account_id=account.id,
                symbol=symbol,
                side=side,
                order_type=order_type,
                status="PENDING",
                quantity=quantity,
                target_price=target_price,
                idempotency_key=idempotency_key,
                created_at=now,
            )
            session.add(order)
            await session.commit()
            await session.refresh(order)
            return order

    @staticmethod
    async def _fill_order_in_tx(
        session: AsyncSession,
        account: Account,
        symbol: str,
        side: str,
        order_type: str,
        quantity: Decimal,
        fill_price: Decimal,
        target_price: Optional[Decimal],
        idempotency_key: Optional[str],
        now: datetime,
    ) -> Order:
        total_cost = (fill_price * quantity).quantize(Decimal("0.0001"))
        stmt = select(Account).where(Account.id == account.id).with_for_update()
        account_locked = (await session.execute(stmt)).scalar_one()

        if side == "BUY":
            if account_locked.cash_balance < total_cost:
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail=f"Insufficient virtual cash. Needed: ${total_cost}, Available: ${account_locked.cash_balance}",
                )
            account_locked.cash_balance -= total_cost

            pos_stmt = select(Position).where(
                Position.account_id == account_locked.id, Position.symbol == symbol
            ).with_for_update()
            position = (await session.execute(pos_stmt)).scalar_one_or_none()

            if position:
                total_existing_cost = position.shares * position.average_entry_price
                new_shares = position.shares + quantity
                new_avg_price = (total_existing_cost + total_cost) / new_shares
                position.shares = new_shares
                position.average_entry_price = new_avg_price.quantize(Decimal("0.0001"))
            else:
                position = Position(
                    account_id=account_locked.id,
                    symbol=symbol,
                    shares=quantity,
                    average_entry_price=fill_price,
                )
                session.add(position)

            order = Order(
                account_id=account_locked.id,
                symbol=symbol,
                side="BUY",
                order_type=order_type,
                status="FILLED",
                quantity=quantity,
                target_price=target_price,
                executed_price=fill_price,
                executed_quantity=quantity,
                idempotency_key=idempotency_key,
                executed_at=now,
            )
            session.add(order)
            await session.flush()

            ledger = TransactionsLedger(
                account_id=account_locked.id,
                order_id=order.id,
                transaction_type="STOCK_BUY",
                amount=-total_cost,
                balance_after=account_locked.cash_balance,
                description=f"Bought {quantity} shares of {symbol} @ ${fill_price} ({order_type})",
            )
            session.add(ledger)

            notif = AppNotification(
                user_id=account_locked.user_id,
                title=f"Order Filled: BUY {symbol}",
                message=f"Bought {quantity} shares of {symbol} @ ${fill_price} ({order_type})",
                notification_type="ORDER_FILL",
                symbol=symbol,
            )
            session.add(notif)

        elif side == "SELL":
            pos_stmt = select(Position).where(
                Position.account_id == account_locked.id, Position.symbol == symbol
            ).with_for_update()
            position = (await session.execute(pos_stmt)).scalar_one_or_none()

            if not position or position.shares < quantity:
                available = position.shares if position else Decimal("0")
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail=f"Insufficient shares to sell. Requested: {quantity}, Owned: {available}",
                )

            account_locked.cash_balance += total_cost
            position.shares -= quantity
            if position.shares == Decimal("0"):
                await session.delete(position)

            order = Order(
                account_id=account_locked.id,
                symbol=symbol,
                side="SELL",
                order_type=order_type,
                status="FILLED",
                quantity=quantity,
                target_price=target_price,
                executed_price=fill_price,
                executed_quantity=quantity,
                idempotency_key=idempotency_key,
                executed_at=now,
            )
            session.add(order)
            await session.flush()

            ledger = TransactionsLedger(
                account_id=account_locked.id,
                order_id=order.id,
                transaction_type="STOCK_SELL",
                amount=total_cost,
                balance_after=account_locked.cash_balance,
                description=f"Sold {quantity} shares of {symbol} @ ${fill_price} ({order_type})",
            )
            session.add(ledger)

            notif = AppNotification(
                user_id=account_locked.user_id,
                title=f"Order Filled: SELL {symbol}",
                message=f"Sold {quantity} shares of {symbol} @ ${fill_price} ({order_type})",
                notification_type="ORDER_FILL",
                symbol=symbol,
            )
            session.add(notif)

        await session.commit()
        await session.refresh(order)
        return order

    @staticmethod
    async def cancel_pending_order(session: AsyncSession, account: Account, order_id) -> Order:
        stmt = select(Order).where(Order.id == order_id, Order.account_id == account.id)
        order = (await session.execute(stmt)).scalar_one_or_none()
        if not order:
            raise HTTPException(status_code=404, detail="Order not found")
        if order.status != "PENDING":
            raise HTTPException(status_code=400, detail="Only pending orders can be cancelled")

        order.status = "CANCELLED"
        order.cancelled_at = datetime.now(timezone.utc)
        notif = AppNotification(
            user_id=account.user_id,
            title=f"Order Cancelled: {order.symbol}",
            message=f"Cancelled {order.order_type} {order.side} for {order.quantity} shares of {order.symbol}",
            notification_type="ORDER_CANCEL",
            symbol=order.symbol,
        )
        session.add(notif)
        await session.commit()
        await session.refresh(order)
        return order

    @staticmethod
    async def execute_market_order(
        session: AsyncSession,
        account: Account,
        symbol: str,
        side: str,
        quantity: Decimal,
        idempotency_key: Optional[str] = None,
    ) -> Order:
        symbol = symbol.upper()

        # Check idempotency
        if idempotency_key:
            stmt = select(Order).where(Order.idempotency_key == idempotency_key)
            existing_order = (await session.execute(stmt)).scalar_one_or_none()
            if existing_order:
                return existing_order

        # 1. Fetch current price from Redis cache
        quote = await get_quote(symbol)
        if not quote or "price" not in quote:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f"Unable to retrieve current market price for {symbol}",
            )

        execution_price = Decimal(str(quote["price"]))
        total_cost = (execution_price * quantity).quantize(Decimal("0.0001"))

        # Lock the account row for update (prevents race conditions)
        stmt = select(Account).where(Account.id == account.id).with_for_update()
        account_locked = (await session.execute(stmt)).scalar_one()

        now = datetime.now(timezone.utc)

        if side == "BUY":
            # Verify purchasing power
            if account_locked.cash_balance < total_cost:
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail=f"Insufficient virtual cash. Needed: ${total_cost}, Available: ${account_locked.cash_balance}",
                )

            # Deduct cash
            account_locked.cash_balance -= total_cost

            # Upsert Position
            pos_stmt = select(Position).where(
                Position.account_id == account_locked.id, Position.symbol == symbol
            ).with_for_update()
            position = (await session.execute(pos_stmt)).scalar_one_or_none()

            if position:
                total_existing_cost = position.shares * position.average_entry_price
                new_shares = position.shares + quantity
                new_avg_price = (total_existing_cost + total_cost) / new_shares
                position.shares = new_shares
                position.average_entry_price = new_avg_price.quantize(Decimal("0.0001"))
            else:
                position = Position(
                    account_id=account_locked.id,
                    symbol=symbol,
                    shares=quantity,
                    average_entry_price=execution_price,
                )
                session.add(position)

            # Create Order record
            order = Order(
                account_id=account_locked.id,
                symbol=symbol,
                side="BUY",
                order_type="MARKET",
                status="FILLED",
                quantity=quantity,
                executed_price=execution_price,
                executed_quantity=quantity,
                idempotency_key=idempotency_key,
                executed_at=now,
            )
            session.add(order)
            await session.flush()

            # Record Ledger Entry
            ledger = TransactionsLedger(
                account_id=account_locked.id,
                order_id=order.id,
                transaction_type="STOCK_BUY",
                amount=-total_cost,
                balance_after=account_locked.cash_balance,
                description=f"Bought {quantity} shares of {symbol} @ ${execution_price}",
            )
            session.add(ledger)

            notif = AppNotification(
                user_id=account_locked.user_id,
                title=f"Order Filled: BUY {symbol}",
                message=f"Bought {quantity} shares of {symbol} @ ${fill_price} ({order_type})",
                notification_type="ORDER_FILL",
                symbol=symbol,
            )
            session.add(notif)

        elif side == "SELL":
            # Verify user has enough shares
            pos_stmt = select(Position).where(
                Position.account_id == account_locked.id, Position.symbol == symbol
            ).with_for_update()
            position = (await session.execute(pos_stmt)).scalar_one_or_none()

            if not position or position.shares < quantity:
                available = position.shares if position else Decimal("0")
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail=f"Insufficient shares to sell. Requested: {quantity}, Owned: {available}",
                )

            # Credit cash
            account_locked.cash_balance += total_cost

            # Reduce or delete position
            position.shares -= quantity
            if position.shares == Decimal("0"):
                await session.delete(position)

            # Create Order record
            order = Order(
                account_id=account_locked.id,
                symbol=symbol,
                side="SELL",
                order_type="MARKET",
                status="FILLED",
                quantity=quantity,
                executed_price=execution_price,
                executed_quantity=quantity,
                idempotency_key=idempotency_key,
                executed_at=now,
            )
            session.add(order)
            await session.flush()

            # Record Ledger Entry
            ledger = TransactionsLedger(
                account_id=account_locked.id,
                order_id=order.id,
                transaction_type="STOCK_SELL",
                amount=total_cost,
                balance_after=account_locked.cash_balance,
                description=f"Sold {quantity} shares of {symbol} @ ${execution_price}",
            )
            session.add(ledger)

            notif = AppNotification(
                user_id=account_locked.user_id,
                title=f"Order Filled: SELL {symbol}",
                message=f"Sold {quantity} shares of {symbol} @ ${fill_price} ({order_type})",
                notification_type="ORDER_FILL",
                symbol=symbol,
            )
            session.add(notif)

        await session.commit()
        await session.refresh(order)
        return order

    @staticmethod
    async def evaluate_market_triggers(session: AsyncSession, symbol: str, current_price: Decimal):
        """
        Evaluates active price alerts and pending limit/stop-loss orders for symbol against current_price.
        Generates app notifications for executed orders and triggered alerts.
        """
        from app.models.alert import PriceAlert, AppNotification
        now = datetime.now(timezone.utc)

        # 1. Evaluate Price Alerts
        alert_stmt = select(PriceAlert).where(
            PriceAlert.symbol == symbol,
            PriceAlert.is_triggered == False,
        )
        alerts = (await session.execute(alert_stmt)).scalars().all()
        for alert in alerts:
            is_hit = False
            if alert.condition == "ABOVE" and current_price >= alert.target_price:
                is_hit = True
            elif alert.condition == "BELOW" and current_price <= alert.target_price:
                is_hit = True

            if is_hit:
                alert.is_triggered = True
                alert.triggered_at = now
                notif = AppNotification(
                    user_id=alert.user_id,
                    title=f"Price Alert: {symbol}",
                    message=f"{symbol} crossed {alert.condition} ${alert.target_price:.2f}! (Current: ${current_price:.2f})",
                    notification_type="PRICE_ALERT",
                    symbol=symbol,
                )
                session.add(notif)

                # Dispatch Real-Time Push Notification via Firebase Cloud Messaging (FCM)
                try:
                    from app.services.fcm_service import send_fcm_price_alert
                    send_fcm_price_alert(
                        symbol=symbol,
                        condition=alert.condition,
                        target_price=alert.target_price,
                        current_price=current_price
                    )
                except Exception:
                    pass

        # 2. Evaluate Pending Limit & Stop-Loss Orders
        order_stmt = select(Order).where(
            Order.symbol == symbol,
            Order.status == "PENDING",
        )
        pending_orders = (await session.execute(order_stmt)).scalars().all()
        for order in pending_orders:
            should_fill = False
            if order.order_type == "LIMIT":
                if order.side == "BUY" and current_price <= order.target_price:
                    should_fill = True
                elif order.side == "SELL" and current_price >= order.target_price:
                    should_fill = True
            elif order.order_type == "STOP_LOSS":
                if order.side == "SELL" and current_price <= order.target_price:
                    should_fill = True

            if should_fill:
                acct_stmt = select(Account).where(Account.id == order.account_id).with_for_update()
                account_locked = (await session.execute(acct_stmt)).scalar_one_or_none()
                if not account_locked:
                    continue

                total_cost = (current_price * order.quantity).quantize(Decimal("0.0001"))
                if order.side == "BUY":
                    if account_locked.cash_balance < total_cost:
                        continue
                    account_locked.cash_balance -= total_cost
                    pos_stmt = select(Position).where(
                        Position.account_id == account_locked.id, Position.symbol == symbol
                    ).with_for_update()
                    pos = (await session.execute(pos_stmt)).scalar_one_or_none()
                    if pos:
                        total_existing = pos.shares * pos.average_entry_price
                        new_shares = pos.shares + order.quantity
                        pos.average_entry_price = ((total_existing + total_cost) / new_shares).quantize(Decimal("0.0001"))
                        pos.shares = new_shares
                    else:
                        pos = Position(
                            account_id=account_locked.id,
                            symbol=symbol,
                            shares=order.quantity,
                            average_entry_price=current_price,
                        )
                        session.add(pos)

                    order.status = "FILLED"
                    order.executed_price = current_price
                    order.executed_quantity = order.quantity
                    order.executed_at = now

                    ledger = TransactionsLedger(
                        account_id=account_locked.id,
                        order_id=order.id,
                        transaction_type="STOCK_BUY",
                        amount=-total_cost,
                        balance_after=account_locked.cash_balance,
                        description=f"Limit Buy filled: {order.quantity} shares of {symbol} @ ${current_price}",
                    )
                    session.add(ledger)

                    notif = AppNotification(
                        user_id=account_locked.user_id,
                        title=f"Order Filled: BUY {symbol}",
                        message=f"Your {order.order_type} order to buy {order.quantity} {symbol} filled @ ${current_price:.2f}",
                        notification_type="ORDER_FILL",
                        symbol=symbol,
                    )
                    session.add(notif)

                elif order.side == "SELL":
                    pos_stmt = select(Position).where(
                        Position.account_id == account_locked.id, Position.symbol == symbol
                    ).with_for_update()
                    pos = (await session.execute(pos_stmt)).scalar_one_or_none()
                    if not pos or pos.shares < order.quantity:
                        continue
                    account_locked.cash_balance += total_cost
                    pos.shares -= order.quantity
                    if pos.shares == Decimal("0"):
                        await session.delete(pos)

                    order.status = "FILLED"
                    order.executed_price = current_price
                    order.executed_quantity = order.quantity
                    order.executed_at = now

                    ledger = TransactionsLedger(
                        account_id=account_locked.id,
                        order_id=order.id,
                        transaction_type="STOCK_SELL",
                        amount=total_cost,
                        balance_after=account_locked.cash_balance,
                        description=f"{order.order_type} filled: Sold {order.quantity} shares of {symbol} @ ${current_price}",
                    )
                    session.add(ledger)

                    notif = AppNotification(
                        user_id=account_locked.user_id,
                        title=f"Order Filled: SELL {symbol}",
                        message=f"Your {order.order_type} order to sell {order.quantity} {symbol} filled @ ${current_price:.2f}",
                        notification_type="ORDER_FILL",
                        symbol=symbol,
                    )
                    session.add(notif)

        await session.commit()


simulation_engine = SimulationEngine()

