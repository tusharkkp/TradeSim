package com.mit.tradesim.ui.detail

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    val exchangeTag = if (symbol in listOf("SPY", "QQQ")) "ETF" else "NASDAQ"

    var selectedTimeframe by remember { mutableStateOf("1D") }
    var isCandleMode by remember { mutableStateOf(true) }
    var candles by remember { mutableStateOf<List<CandleItem>>(emptyList()) }
    var showOrderSheet by remember { mutableStateOf(false) }
    var orderSheetInitialSide by remember { mutableStateOf("BUY") }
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
            snackbarHostState.showSnackbar("${notif.title}: ${notif.message}")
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = symbol.uppercase(), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(3.dp)
                            ) {
                                Text(
                                    text = exchangeTag,
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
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
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            orderSheetInitialSide = "BUY"
                            showOrderSheet = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TradingGreen),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("BUY", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }

                    Button(
                        onClick = {
                            orderSheetInitialSide = "SELL"
                            showOrderSheet = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TradingRed),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("SELL", fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
            // Live Price Display (Zerodha / Groww Hero Section)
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

                StockPriceBadge(
                    price = quote.price,
                    changePercent = quote.change_percent,
                    changeAmount = quote.change
                )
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
                                label = { Text(tf, fontWeight = FontWeight.SemiBold) },
                                shape = RoundedCornerShape(8.dp)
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
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Your Position", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            val pnlSign = if (pnl >= 0) "+$" else "-$"
                            Text(
                                text = "${pnlSign}${String.format(Locale.US, "%.2f", Math.abs(pnl))} (${String.format(Locale.US, "%+.2f", pnlPct)}%)",
                                color = pnlColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Shares Owned", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(String.format(Locale.US, "%.4f", ownedPosition.shares), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            }
                            Column {
                                Text("Avg Buy Price", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(String.format(Locale.US, "$%.2f", ownedPosition.average_entry_price), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Current Value", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(String.format(Locale.US, "$%.2f", ownedPosition.shares * quote.price), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Groww-style Performance Section (Today Low/High and 52-Week Range Sliders)
            val dayLow = candles.minOfOrNull { it.low } ?: (quote.price * 0.985)
            val dayHigh = candles.maxOfOrNull { it.high } ?: (quote.price * 1.018)
            val week52Low = quote.price * 0.74
            val week52High = quote.price * 1.28

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Performance", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(14.dp))

                    PerformanceRangeSlider(
                        title = "Today's Low / High",
                        low = dayLow,
                        high = dayHigh,
                        current = quote.price
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), thickness = 0.5.dp)
                    Spacer(modifier = Modifier.height(14.dp))

                    PerformanceRangeSlider(
                        title = "52-Week Low / High",
                        low = week52Low,
                        high = week52High,
                        current = quote.price
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Zerodha / Angel One Style Market Depth (Order Book)
            MarketDepthCard(currentPrice = quote.price)

            Spacer(modifier = Modifier.height(16.dp))

            // Key Statistics
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Fundamentals & Statistics", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Open Price", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Text(String.format(Locale.US, "$%.2f", quote.price - quote.change), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Previous Close", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Text(String.format(Locale.US, "$%.2f", quote.price - quote.change), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Volume", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Text(String.format(Locale.US, "%,d", quote.volume ?: 14500200), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Exchange", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Text(exchangeTag, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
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
                initialSide = orderSheetInitialSide,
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

// Groww-style Performance Range Slider
@Composable
private fun PerformanceRangeSlider(
    title: String,
    low: Double,
    high: Double,
    current: Double
) {
    val span = (high - low).coerceAtLeast(0.01)
    val fraction = ((current - low) / span).coerceIn(0.0, 1.0).toFloat()

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "LTP: " + String.format(Locale.US, "$%.2f", current),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(2.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .background(
                        Brush.horizontalGradient(listOf(TradingRed, TradingGreen)),
                        RoundedCornerShape(2.dp)
                    )
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(String.format(Locale.US, "$%.2f", low), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(String.format(Locale.US, "$%.2f", high), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// Zerodha / Angel One Style Market Depth (Order Book)
@Composable
private fun MarketDepthCard(currentPrice: Double) {
    val bids = remember(currentPrice) {
        listOf(
            Triple(120, currentPrice - 0.05, 0.85f),
            Triple(250, currentPrice - 0.10, 0.70f),
            Triple(410, currentPrice - 0.15, 0.55f),
            Triple(180, currentPrice - 0.20, 0.40f),
            Triple(320, currentPrice - 0.25, 0.25f)
        )
    }
    val asks = remember(currentPrice) {
        listOf(
            Triple(currentPrice + 0.05, 150, 0.80f),
            Triple(currentPrice + 0.10, 310, 0.65f),
            Triple(currentPrice + 0.15, 220, 0.50f),
            Triple(currentPrice + 0.20, 480, 0.42f),
            Triple(currentPrice + 0.25, 190, 0.30f)
        )
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Market Depth", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Bid Qty", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text("Bid Price", fontSize = 11.sp, color = TradingGreen, modifier = Modifier.weight(1f))
                Text("Ask Price", fontSize = 11.sp, color = TradingRed, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text("Ask Qty", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), thickness = 0.5.dp)

            for (i in 0..4) {
                val bid = bids[i]
                val ask = asks[i]
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${bid.first}", fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text(String.format(Locale.US, "$%.2f", bid.second), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TradingGreen, modifier = Modifier.weight(1f))
                    Text(String.format(Locale.US, "$%.2f", ask.first), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TradingRed, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text("${ask.second}", fontSize = 12.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                }
            }
        }
    }
}
