package com.mit.tradesim.ui.portfolio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mit.tradesim.core.auth.AuthManager
import com.mit.tradesim.core.data.TradeSimRepository
import com.mit.tradesim.core.model.PortfolioHistoryPoint
import com.mit.tradesim.ui.components.CompanyLogo
import com.mit.tradesim.ui.components.PortfolioPerformanceChart
import com.mit.tradesim.ui.theme.NeonMintGreen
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

    var selectedTimeframe by remember { mutableStateOf("1D") }
    var historyPoints by remember { mutableStateOf<List<PortfolioHistoryPoint>>(emptyList()) }

    val userName by AuthManager.userName.collectAsState()
    val userEmail by AuthManager.userEmail.collectAsState()

    // Refresh portfolio and notification listener
    LaunchedEffect(Unit) {
        repository.refreshPortfolio()
        repository.notificationEvents.collect { notif ->
            snackbarHostState.showSnackbar("${notif.title}: ${notif.message}")
        }
    }

    // Refresh portfolio performance history whenever positions or timeframe changes
    LaunchedEffect(portfolio?.positions, selectedTimeframe) {
        historyPoints = repository.getPortfolioHistory(selectedTimeframe)
    }

    // Total portfolio value strictly reflects stock holdings bought, excluding cash
    val equity = portfolio?.equity_value ?: 0.0
    val cash = portfolio?.cash_balance ?: 100000.0
    val invested = portfolio?.invested_value ?: 0.0
    val dayPnl = portfolio?.day_pnl ?: 0.0
    val dayPnlPct = portfolio?.day_pnl_percent ?: 0.0
    val isPositive = dayPnl >= 0
    val totalNetWorth = cash + equity

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                windowInsets = WindowInsets.statusBars,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                ),
                title = { Text("Portfolio & Performance", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            repository.refreshPortfolio()
                            historyPoints = repository.getPortfolioHistory(selectedTimeframe)
                        }
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        },
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp)
        ) {
            // 1. User Profile Header Row (Clean, no redundant Sign Out button)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = NeonMintGreen,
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
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 2. Stock Holdings Hero Bento Card (matching HomeScreen PortfolioValueCard with area glow)
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Stock Holdings Value",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = String.format(Locale.US, "$%,.2f", equity),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        // Stock Holdings Returns Pill
                        val prefix = if (isPositive) "+" else ""
                        val pnlColor = if (isPositive) NeonMintGreen else TradingRed
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = pnlColor.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, pnlColor.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = String.format(Locale.US, " Returns: %s$%,.2f (%s%.2f%%) ", prefix, dayPnl, prefix, dayPnlPct),
                                    color = pnlColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }

                        // Glowing Area Sparkline underneath
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height

                                val linePath = Path().apply {
                                    moveTo(0f, h * 0.75f)
                                    cubicTo(w * 0.25f, h * 0.85f, w * 0.45f, h * 0.45f, w * 0.65f, h * 0.5f)
                                    cubicTo(w * 0.8f, h * 0.55f, w * 0.9f, h * 0.15f, w, h * 0.1f)
                                }
                                val fillPath = Path().apply {
                                    addPath(linePath)
                                    lineTo(w, h)
                                    lineTo(0f, h)
                                    close()
                                }
                                drawPath(
                                    fillPath,
                                    Brush.verticalGradient(
                                        listOf(pnlColor.copy(alpha = 0.3f), Color.Transparent)
                                    )
                                )
                                drawPath(
                                    linePath,
                                    color = pnlColor,
                                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }
                    }
                }
            }

            // 2b. 2-Column Bento Mini-Grid: Invested Capital & Available Cash
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Bento Card Left: Total Invested
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(115.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    tint = NeonMintGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("IN", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = NeonMintGreen)
                                    }
                                }
                            }
                            Column {
                                Text("Invested Capital", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = String.format(Locale.US, "$%,.2f", invested),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Bento Card Right: Available Cash
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(115.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(20.dp)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("USD", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8))
                                    }
                                }
                            }
                            Column {
                                Text("Available Cash", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = String.format(Locale.US, "$%,.2f", cash),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // 2c. Total Net Worth Capsule
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Net Worth (Cash + Stocks)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format(Locale.US, "$%,.2f", totalNetWorth),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeonMintGreen
                        )
                    }
                }
            }

            // 3. Portfolio Performance Graph
            item {
                Spacer(modifier = Modifier.height(6.dp))
                PortfolioPerformanceChart(
                    points = historyPoints,
                    selectedTimeframe = selectedTimeframe,
                    onTimeframeSelected = { tf -> selectedTimeframe = tf },
                    currentEquity = equity,
                    currentPnl = dayPnl,
                    currentPnlPercent = dayPnlPct
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // 4. Holdings Section Header & Reset Account
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Holdings (${portfolio?.positions?.size ?: 0})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )

                    TextButton(
                        onClick = { showResetDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Reset Account", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
            }

            // 5. Holdings List (Zerodha / Groww Tabular format)
            val positions = portfolio?.positions ?: emptyList()
            if (positions.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No open stock positions.\nBuy stocks from the Market tab to start building your portfolio.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(positions, key = { it.symbol }) { pos ->
                    val pnl = pos.unrealized_pnl ?: 0.0
                    val pnlPct = pos.unrealized_pnl_percent ?: 0.0
                    val posPositive = pnl >= 0
                    val pnlTextColor = if (posPositive) TradingGreen else TradingRed
                    val currPrice = pos.current_price ?: pos.average_entry_price

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { onStockClick(pos.symbol) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompanyLogo(symbol = pos.symbol, size = 38.dp)

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1.2f)) {
                                Text(
                                    text = pos.symbol,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${String.format(Locale.US, "%.2f", pos.shares)} qty • Avg. $${String.format(Locale.US, "%.2f", pos.average_entry_price)}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "$%,.2f", pos.shares * currPrice),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val posPrefix = if (posPositive) "+" else ""
                                Text(
                                    text = String.format(Locale.US, "%s$%.2f (%s%.2f%%)", posPrefix, pnl, posPrefix, pnlPct),
                                    color = pnlTextColor,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            OutlinedButton(
                                onClick = {
                                    val q = quotes[pos.symbol.uppercase()] ?: com.mit.tradesim.core.model.StockQuote(
                                        symbol = pos.symbol,
                                        price = pos.current_price ?: pos.average_entry_price
                                    )
                                    selectedQuoteForSell = Pair(q, pos.shares)
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = TradingRed),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("SELL", fontWeight = FontWeight.Bold, fontSize = 11.sp)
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
                text = { Text("This will wipe all current positions, reset stock holdings to $0, and restore your available cash back to $100,000 USD.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showResetDialog = false
                            scope.launch {
                                repository.resetAccount()
                                historyPoints = repository.getPortfolioHistory(selectedTimeframe)
                            }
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
                initialSide = "SELL",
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
                            historyPoints = repository.getPortfolioHistory(selectedTimeframe)
                        } else {
                            snackbarHostState.showSnackbar("Order failed: ${res.exceptionOrNull()?.message ?: "Error"}")
                        }
                    }
                }
            )
        }
    }
}
