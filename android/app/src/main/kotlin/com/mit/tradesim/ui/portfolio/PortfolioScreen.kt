package com.mit.tradesim.ui.portfolio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mit.tradesim.core.auth.AuthManager
import com.mit.tradesim.core.data.TradeSimRepository
import com.mit.tradesim.ui.theme.TradingGreen
import com.mit.tradesim.ui.theme.TradingRed
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortfolioScreen(
    repository: TradeSimRepository,
    onStockClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val quotes by repository.quotes.collectAsState()
    val portfolio by repository.portfolio.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showResetDialog by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var selectedQuoteForSell by remember { mutableStateOf<Pair<com.mit.tradesim.core.model.StockQuote, Double>?>(null) }

    val userName by AuthManager.userName.collectAsState()
    val userEmail by AuthManager.userEmail.collectAsState()

    LaunchedEffect(Unit) {
        repository.refreshPortfolio()
        repository.notificationEvents.collect { notif ->
            snackbarHostState.showSnackbar("🔔 ${notif.title}: ${notif.message}")
        }
    }

    val netWorth = portfolio?.total_portfolio_value ?: 100000.0
    val cash = portfolio?.cash_balance ?: 100000.0
    val equity = portfolio?.equity_value ?: 0.0
    val dayPnl = portfolio?.day_pnl ?: 0.0
    val dayPnlPct = portfolio?.day_pnl_percent ?: 0.0
    val isPositive = dayPnl >= 0

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("My Portfolio", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { scope.launch { repository.refreshPortfolio() } }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                    IconButton(onClick = { showSignOutConfirm = true }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "Sign Out",
                            tint = TradingRed
                        )
                    }
                }
            )
        },
        modifier = modifier
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            // User Profile Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = TradingGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = userName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "• $userEmail",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }

                TextButton(
                    onClick = { showSignOutConfirm = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Sign Out", color = TradingRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Net Worth Hero Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Total Portfolio Value",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = String.format(Locale.US, "$%,.2f", netWorth),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 32.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // Day PnL Pill
                    val prefix = if (isPositive) "+" else ""
                    val pnlColor = if (isPositive) TradingGreen else TradingRed
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = String.format(Locale.US, "%s$%,.2f (%s%.2f%%)", prefix, dayPnl, prefix, dayPnlPct),
                            color = pnlColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }

                    Divider(modifier = Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)

                    // Breakdown
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Cash Balance", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(String.format(Locale.US, "$%,.2f", cash), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Stock Holdings", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(String.format(Locale.US, "$%,.2f", equity), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        }
                    }
                }
            }

            // Positions Header & Reset Account
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Open Positions (${portfolio?.positions?.size ?: 0})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )

                TextButton(onClick = { showResetDialog = true }) {
                    Text("Reset Account", color = MaterialTheme.colorScheme.error)
                }
            }

            // Positions List
            val positions = portfolio?.positions ?: emptyList()
            if (positions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No open positions.\nBuy stocks from the Market tab to start building your portfolio!",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(positions) { pos ->
                        val pnl = pos.unrealized_pnl ?: 0.0
                        val pnlPct = pos.unrealized_pnl_percent ?: 0.0
                        val posPositive = pnl >= 0
                        val pnlTextColor = if (posPositive) TradingGreen else TradingRed

                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onStockClick(pos.symbol) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = pos.symbol, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                    Text(
                                        text = "${String.format(Locale.US, "%.2f", pos.shares)} shares @ $${String.format(Locale.US, "%.2f", pos.average_entry_price)}",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 13.sp
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    val currPrice = pos.current_price ?: pos.average_entry_price
                                    Text(
                                        text = String.format(Locale.US, "$%,.2f", pos.shares * currPrice),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    val posPrefix = if (posPositive) "+" else ""
                                    Text(
                                        text = String.format(Locale.US, "%s$%.2f (%s%.2f%%)", posPrefix, pnl, posPrefix, pnlPct),
                                        color = pnlTextColor,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                OutlinedButton(
                                    onClick = {
                                        val q = quotes[pos.symbol.uppercase()] ?: com.mit.tradesim.core.model.StockQuote(
                                            symbol = pos.symbol,
                                            price = pos.current_price ?: pos.average_entry_price
                                        )
                                        selectedQuoteForSell = Pair(q, pos.shares)
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TradingRed),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Text("SELL", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Reset Account Confirmation Dialog
        if (showResetDialog) {
            AlertDialog(
                onDismissRequest = { showResetDialog = false },
                title = { Text("Reset Virtual Account?") },
                text = { Text("This will wipe all current positions and restore your cash balance back to $100,000 USD.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showResetDialog = false
                            scope.launch { repository.resetAccount() }
                        }
                    ) {
                        Text("Confirm Reset", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Sign Out Confirmation Dialog
        if (showSignOutConfirm) {
            AlertDialog(
                onDismissRequest = { showSignOutConfirm = false },
                title = { Text("Sign Out of TradeSim?") },
                text = { Text("You are signed in as $userName ($userEmail). Signing out will end your session and return to profile setup.") },
                confirmButton = {
                    Button(
                        onClick = {
                            showSignOutConfirm = false
                            AuthManager.signOut(repository.database)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TradingRed)
                    ) {
                        Text("Sign Out")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSignOutConfirm = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // One-Tap Sell Sheet
        selectedQuoteForSell?.let { (quote, sharesOwned) ->
            com.mit.tradesim.ui.components.OrderPlacementSheet(
                quote = quote,
                availableCash = cash,
                currentSharesOwned = sharesOwned,
                onDismiss = { selectedQuoteForSell = null },
                onConfirmOrder = { side, orderType, qty, targetPrice ->
                    scope.launch {
                        val res = repository.placeOrder(quote.symbol, side, orderType, qty, targetPrice)
                        if (res.isSuccess) {
                            val order = res.getOrNull()
                            if (order?.status == "PENDING") {
                                snackbarHostState.showSnackbar("Order PLACED ($orderType): $side $qty ${quote.symbol} @ $${targetPrice ?: quote.price}")
                            } else {
                                val fillPrice = order?.executed_price ?: quote.price
                                snackbarHostState.showSnackbar("Order FILLED: $side $qty ${quote.symbol} @ $$fillPrice")
                            }
                        } else {
                            snackbarHostState.showSnackbar("Order failed: ${res.exceptionOrNull()?.message ?: "Error"}")
                        }
                    }
                }
            )
        }
    }
}
