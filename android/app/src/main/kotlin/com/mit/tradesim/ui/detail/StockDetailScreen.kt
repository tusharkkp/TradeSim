package com.mit.tradesim.ui.detail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mit.tradesim.core.data.TradeSimRepository
import com.mit.tradesim.core.model.CandleItem
import com.mit.tradesim.core.model.StockQuote
import com.mit.tradesim.ui.components.InteractiveCandleChart
import com.mit.tradesim.ui.components.OrderPlacementSheet
import com.mit.tradesim.ui.components.PriceAlertDialog
import com.mit.tradesim.ui.components.StockPriceBadge
import com.mit.tradesim.ui.market.POPULAR_COMPANIES
import com.mit.tradesim.ui.theme.TradingGreen
import com.mit.tradesim.ui.theme.TradingRed
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockDetailScreen(
    symbol: String,
    repository: TradeSimRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val quotes by repository.quotes.collectAsState()
    val portfolio by repository.portfolio.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val quote = quotes[symbol.uppercase()] ?: StockQuote(
        symbol = symbol.uppercase(),
        price = 195.0,
        change = 0.0,
        change_percent = 0.0
    )
    val companyName = POPULAR_COMPANIES[symbol.uppercase()] ?: symbol.uppercase()

    var selectedTimeframe by remember { mutableStateOf("1D") }
    var isCandleMode by remember { mutableStateOf(true) }
    var candles by remember { mutableStateOf<List<CandleItem>>(emptyList()) }
    var showOrderSheet by remember { mutableStateOf(false) }
    var showPriceAlertDialog by remember { mutableStateOf(false) }

    val watchlistSymbols by repository.watchlistSymbols.collectAsState()
    val alerts by repository.alerts.collectAsState()
    val isWatchlisted = watchlistSymbols.contains(symbol.uppercase())

    // Load candles when timeframe or symbol changes
    LaunchedEffect(symbol, selectedTimeframe) {
        candles = repository.getCandles(symbol, selectedTimeframe)
    }

    // Real-time Notification Banner Collector
    LaunchedEffect(Unit) {
        repository.notificationEvents.collect { notif ->
            snackbarHostState.showSnackbar("🔔 ${notif.title}: ${notif.message}")
        }
    }

    val ownedPosition = portfolio?.positions?.find { it.symbol.equals(symbol, ignoreCase = true) }
    val availableCash = portfolio?.cash_balance ?: 100000.0

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(text = symbol.uppercase(), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(text = companyName, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            val added = repository.toggleWatchlist(symbol)
                            snackbarHostState.showSnackbar(if (added) "Added $symbol to Watchlist" else "Removed $symbol from Watchlist")
                        }
                    }) {
                        Icon(
                            imageVector = if (isWatchlisted) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "Watchlist",
                            tint = if (isWatchlisted) Color(0xFFFFD700) else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = { showPriceAlertDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Set Price Alert",
                            tint = Color(0xFFFFB300)
                        )
                    }
                    IconButton(onClick = { isCandleMode = !isCandleMode }) {
                        Icon(
                            imageVector = if (isCandleMode) Icons.Default.ShowChart else Icons.Default.BarChart,
                            contentDescription = "Toggle Chart Mode"
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { showOrderSheet = true },
                        colors = ButtonDefaults.buttonColors(containerColor = TradingGreen),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Trade / Buy", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }

                    if (ownedPosition != null && ownedPosition.shares > 0) {
                        Button(
                            onClick = { showOrderSheet = true },
                            colors = ButtonDefaults.buttonColors(containerColor = TradingRed),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Sell", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
            }
        },
        modifier = modifier
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            // Live Price Display
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = String.format(Locale.US, "$%.2f", quote.price),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 32.sp
                    )
                    val isPos = quote.change_percent >= 0
                    val pnlColor = if (isPos) TradingGreen else TradingRed
                    val changeSign = if (quote.change >= 0) "+$" else "-$"
                    Text(
                        text = "${changeSign}${String.format(Locale.US, "%.2f", Math.abs(quote.change))} (${String.format(Locale.US, "%+.2f", quote.change_percent)}%) Today",
                        color = pnlColor,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }

                StockPriceBadge(price = quote.price, changePercent = quote.change_percent)
            }

            // Interactive Chart
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    InteractiveCandleChart(
                        candles = candles,
                        isCandleMode = isCandleMode
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Timeframe Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        listOf("1D", "1W", "1M", "1Y", "ALL").forEach { tf ->
                            FilterChip(
                                selected = selectedTimeframe == tf,
                                onClick = { selectedTimeframe = tf },
                                label = { Text(tf, fontWeight = FontWeight.SemiBold) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Your Position Card (if owned)
            if (ownedPosition != null && ownedPosition.shares > 0) {
                val pnl = ownedPosition.unrealized_pnl ?: 0.0
                val pnlPct = ownedPosition.unrealized_pnl_percent ?: 0.0
                val posPositive = pnl >= 0
                val pnlColor = if (posPositive) TradingGreen else TradingRed

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Your Position", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Shares", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(String.format(Locale.US, "%.4f", ownedPosition.shares), fontWeight = FontWeight.SemiBold)
                            }
                            Column {
                                Text("Avg Cost", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(String.format(Locale.US, "$%.2f", ownedPosition.average_entry_price), fontWeight = FontWeight.SemiBold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Unrealized P&L", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val pnlSign = if (pnl >= 0) "+$" else "-$"
                                Text(
                                    text = "${pnlSign}${String.format(Locale.US, "%.2f", Math.abs(pnl))} (${String.format(Locale.US, "%+.2f", pnlPct)}%)",
                                    color = pnlColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Key Statistics
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                ),
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Key Statistics", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(12.dp))

                    val dayLow = candles.minOfOrNull { it.low } ?: (quote.price * 0.98)
                    val dayHigh = candles.maxOfOrNull { it.high } ?: (quote.price * 1.02)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Day Low / High", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Text(String.format(Locale.US, "$%.2f - $%.2f", dayLow, dayHigh), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    Divider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("52-Week Range", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Text(String.format(Locale.US, "$%.2f - $%.2f", quote.price * 0.72, quote.price * 1.25), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    Divider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Volume", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Text(String.format(Locale.US, "%,d", quote.volume ?: 14500200), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }

        // Order Placement Sheet
        if (showOrderSheet) {
            OrderPlacementSheet(
                quote = quote,
                availableCash = availableCash,
                currentSharesOwned = ownedPosition?.shares ?: 0.0,
                onDismiss = { showOrderSheet = false },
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

        // Price Alert Dialog
        if (showPriceAlertDialog) {
            PriceAlertDialog(
                symbol = symbol.uppercase(),
                currentPrice = quote.price,
                existingAlerts = alerts,
                onDismiss = { showPriceAlertDialog = false },
                onCreateAlert = { targetPrice, condition ->
                    scope.launch {
                        val res = repository.createPriceAlert(symbol, targetPrice, condition)
                        if (res.isSuccess) {
                            snackbarHostState.showSnackbar("Alert set: $symbol $condition $$targetPrice")
                        } else {
                            snackbarHostState.showSnackbar("Failed to set alert")
                        }
                    }
                },
                onDeleteAlert = { alertId ->
                    scope.launch {
                        repository.deletePriceAlert(alertId)
                        snackbarHostState.showSnackbar("Alert deleted")
                    }
                }
            )
        }
    }
}
