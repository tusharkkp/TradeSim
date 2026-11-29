package com.mit.tradesim.ui.market

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mit.tradesim.core.data.TradeSimRepository
import com.mit.tradesim.core.model.StockQuote
import com.mit.tradesim.core.network.StockSearchResultItem
import com.mit.tradesim.ui.components.CompanyLogo
import com.mit.tradesim.ui.components.MiniSparkline
import com.mit.tradesim.ui.components.NotificationCenterSheet
import com.mit.tradesim.ui.components.OrderPlacementSheet
import com.mit.tradesim.ui.components.ServerConfigDialog
import com.mit.tradesim.ui.components.StockPriceBadge
import com.mit.tradesim.ui.theme.NeonMintGreen
import com.mit.tradesim.ui.theme.TradingGreen
import com.mit.tradesim.ui.theme.TradingRed
import kotlinx.coroutines.launch
import java.util.Locale

val POPULAR_COMPANIES = mapOf(
    "AAPL" to "Apple Inc.",
    "TSLA" to "Tesla Motors",
    "NVDA" to "NVIDIA Corporation",
    "MSFT" to "Microsoft Corp",
    "GOOGL" to "Alphabet Inc. (Google)",
    "AMZN" to "Amazon.com Inc.",
    "META" to "Meta Platforms",
    "NFLX" to "Netflix Inc.",
    "AMD" to "Advanced Micro Devices",
    "INTC" to "Intel Corporation",
    "COIN" to "Coinbase Global",
    "SPY" to "SPDR S&P 500 ETF",
    "QQQ" to "Invesco QQQ Trust",
    "JPM" to "JPMorgan Chase & Co.",
    "DIS" to "The Walt Disney Company",
    "BA" to "The Boeing Company",
    "UBER" to "Uber Technologies",
    "PYPL" to "PayPal Holdings",
    "BABA" to "Alibaba Group",
    "ORCL" to "Oracle Corporation",
    "PLTR" to "Palantir Technologies",
    "CRM" to "Salesforce Inc.",
    "WMT" to "Walmart Inc.",
    "V" to "Visa Inc.",
    "MA" to "Mastercard Inc.",
    "COST" to "Costco Wholesale",
    "BRK.B" to "Berkshire Hathaway",
    "JNJ" to "Johnson & Johnson",
    "XOM" to "Exxon Mobil Corp",
    "NKE" to "NIKE Inc.",
    "SBUX" to "Starbucks Corp",
    "ADBE" to "Adobe Inc.",
    "SPOT" to "Spotify Technology",
    "SNAP" to "Snap Inc.",
    "IBM" to "IBM Corporation",
    "QCOM" to "QUALCOMM Inc.",
    "CSCO" to "Cisco Systems",
    "TXN" to "Texas Instruments",
    "AVGO" to "Broadcom Inc.",
    "RIVN" to "Rivian Automotive",
    "ARM" to "Arm Holdings plc",
    "CRWD" to "CrowdStrike Holdings",
    "PANW" to "Palo Alto Networks",
    "SMCI" to "Super Micro Computer"
)

val TECH_SYMBOLS = setOf("AAPL", "MSFT", "GOOGL", "NVDA", "META", "AMD", "INTC", "CRM", "ADBE", "ORCL", "ARM", "PLTR", "QCOM", "AVGO", "CRWD", "PANW", "SMCI")
val FINANCE_SYMBOLS = setOf("JPM", "V", "MA", "PYPL", "COIN", "BRK.B")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketScreen(
    repository: TradeSimRepository,
    onStockClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val quotes by repository.quotes.collectAsState()
    val portfolio by repository.portfolio.collectAsState()
    val isConnected by repository.webSocketManager.isConnected.collectAsState()
    val watchlistSymbols by repository.watchlistSymbols.collectAsState()
    val notifications by repository.notifications.collectAsState()
    val unreadCount by repository.unreadNotificationCount.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<StockSearchResultItem>>(emptyList()) }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var selectedQuoteForOrder by remember { mutableStateOf<StockQuote?>(null) }
    var showServerConfig by remember { mutableStateOf(false) }
    var showAuthDialog by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }

    val authUser by com.mit.tradesim.core.auth.AuthManager.currentUser.collectAsState()
    val isDevMode by com.mit.tradesim.core.auth.AuthManager.isDevMode.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val availableCash = portfolio?.cash_balance ?: 100000.0

    // Real-time Notification Banner Collector
    LaunchedEffect(Unit) {
        repository.notificationEvents.collect { notif ->
            snackbarHostState.showSnackbar("${notif.title}: ${notif.message}")
        }
    }

    // Dynamic search querying the backend market catalog
    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim()
        if (q.isNotEmpty()) {
            val results = repository.searchStocks(q)
            searchResults = results
            results.forEach { item ->
                if (!quotes.containsKey(item.symbol.uppercase())) {
                    repository.fetchQuote(item.symbol)
                }
            }
        } else {
            searchResults = emptyList()
        }
    }

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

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
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("TradeSim", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Surface(
                            color = if (isConnected) TradingGreen.copy(alpha = 0.15f) else MaterialTheme.colorScheme.error.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(if (isConnected) TradingGreen else MaterialTheme.colorScheme.error, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isConnected) "LIVE" else "OFFLINE",
                                    color = if (isConnected) TradingGreen else MaterialTheme.colorScheme.error,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                },
                actions = {
                    // Notification Center Bell Icon with Unread Badge
                    IconButton(onClick = {
                        scope.launch { repository.refreshNotifications() }
                        showNotificationsSheet = true
                    }) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = Color.White
                                    ) {
                                        Text("$unreadCount")
                                    }
                                }
                            }
                        ) {
                            Icon(
                                Icons.Default.Notifications,
                                contentDescription = "Notifications",
                                tint = if (unreadCount > 0) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    IconButton(onClick = { showServerConfig = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Server Settings")
                    }
                }
            )
        },
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            // Search Bar (Zerodha Kite & Groww clean style)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search stocks (e.g. AAPL, NVDA, TSLA)...", fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            )

            // Market Screener Filter Chips (Professional financial tags, NO emojis)
            if (searchQuery.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == "ALL",
                        onClick = { selectedCategory = "ALL" },
                        label = { Text("All") }
                    )
                    FilterChip(
                        selected = selectedCategory == "WATCHLIST",
                        onClick = { selectedCategory = "WATCHLIST" },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                tint = Color(0xFFFFD700),
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Watchlist (${watchlistSymbols.size})") }
                    )
                    FilterChip(
                        selected = selectedCategory == "GAINERS",
                        onClick = { selectedCategory = "GAINERS" },
                        label = { Text("Top Gainers") }
                    )
                    FilterChip(
                        selected = selectedCategory == "LOSERS",
                        onClick = { selectedCategory = "LOSERS" },
                        label = { Text("Top Losers") }
                    )
                    FilterChip(
                        selected = selectedCategory == "ACTIVE",
                        onClick = { selectedCategory = "ACTIVE" },
                        label = { Text("Most Active") }
                    )
                    FilterChip(
                        selected = selectedCategory == "TECH",
                        onClick = { selectedCategory = "TECH" },
                        label = { Text("Tech") }
                    )
                    FilterChip(
                        selected = selectedCategory == "FINANCE",
                        onClick = { selectedCategory = "FINANCE" },
                        label = { Text("Finance") }
                    )
                }
            }

            // Stock List resolution
            val displayItems: List<Pair<String, String>> = remember(
                searchQuery,
                searchResults,
                quotes,
                selectedCategory,
                watchlistSymbols
            ) {
                val q = searchQuery.trim()
                if (q.isNotEmpty()) {
                    if (searchResults.isNotEmpty()) {
                        searchResults.map { it.symbol.uppercase() to it.description }
                    } else {
                        val localMatches = POPULAR_COMPANIES.filter { (sym, name) ->
                            sym.contains(q, ignoreCase = true) || name.contains(q, ignoreCase = true)
                        }.map { it.key to it.value }

                        if (localMatches.isEmpty() && q.length <= 6) {
                            listOf(q.uppercase() to "$q Custom Stock")
                        } else {
                            localMatches
                        }
                    }
                } else {
                    val baseList = when (selectedCategory) {
                        "WATCHLIST" -> POPULAR_COMPANIES.filter { watchlistSymbols.contains(it.key) }.toList()
                        "TECH" -> POPULAR_COMPANIES.filter { TECH_SYMBOLS.contains(it.key) }.toList()
                        "FINANCE" -> POPULAR_COMPANIES.filter { FINANCE_SYMBOLS.contains(it.key) }.toList()
                        else -> POPULAR_COMPANIES.toList()
                    }

                    when (selectedCategory) {
                        "GAINERS" -> baseList
                            .filter { (sym, _) -> (quotes[sym]?.change_percent ?: 0.0) > 0.0 }
                            .sortedByDescending { (sym, _) -> quotes[sym]?.change_percent ?: 0.0 }
                        "LOSERS" -> baseList
                            .filter { (sym, _) -> (quotes[sym]?.change_percent ?: 0.0) < 0.0 }
                            .sortedBy { (sym, _) -> quotes[sym]?.change_percent ?: 0.0 }
                        "ACTIVE" -> baseList.sortedByDescending { (sym, _) -> quotes[sym]?.volume ?: 0 }
                        else -> baseList
                    }
                }
            }

            if (displayItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (selectedCategory == "WATCHLIST" && searchQuery.isEmpty()) {
                            Icon(
                                Icons.Default.StarBorder,
                                contentDescription = null,
                                tint = Color(0xFFFFD700),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Your Watchlist is Empty",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tap the star icon on any stock card to add it to your personal watchlist for fast access.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Text(
                                text = when (selectedCategory) {
                                    "GAINERS" -> "No Gainers Available"
                                    "LOSERS" -> "No Losers Available"
                                    else -> "No stocks found"
                                },
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = when (selectedCategory) {
                                    "GAINERS" -> "There are currently no stocks with positive price movement."
                                    "LOSERS" -> "There are currently no stocks with negative price movement."
                                    else -> "Try adjusting your search query or filter."
                                },
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(displayItems, key = { it.first }) { (symbol, companyName) ->
                        val quote = quotes[symbol] ?: StockQuote(
                            symbol = symbol,
                            price = 195.0,
                            change = 0.0,
                            change_percent = 0.0
                        )
                        val isFav = watchlistSymbols.contains(symbol.uppercase())
                        val isPositive = quote.change >= 0

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch { repository.fetchQuote(symbol) }
                                    onStockClick(symbol)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Star Watchlist Button (compact 28dp)
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val added = repository.toggleWatchlist(symbol)
                                            snackbarHostState.showSnackbar(
                                                if (added) "Added $symbol to Watchlist" else "Removed $symbol from Watchlist"
                                            )
                                        }
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                                        contentDescription = "Watchlist",
                                        tint = if (isFav) Color(0xFFFFD700) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(4.dp))

                                // Company Logo & Ticker Info (Proportional weight 1.3f)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1.3f)
                                ) {
                                    CompanyLogo(symbol = symbol, size = 36.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = symbol,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(1.dp))
                                        Text(
                                            text = companyName,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                // Center Mini Sparkline (Proportional weight 0.8f)
                                Box(
                                    modifier = Modifier
                                        .weight(0.8f)
                                        .height(28.dp)
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    MiniSparkline(
                                        isPositive = isPositive,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                // Right Price & Change (Proportional weight 1.0f)
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "$%,.2f", quote.price),
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 14.sp
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (isPositive) "▲" else "▼",
                                            fontSize = 9.sp,
                                            color = if (isPositive) NeonMintGreen else TradingRed
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(
                                            text = String.format(Locale.US, "%+.2f%%", quote.change_percent),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = FontFamily.Monospace,
                                            color = if (isPositive) NeonMintGreen else TradingRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Notification Center Sheet
        if (showNotificationsSheet) {
            NotificationCenterSheet(
                notifications = notifications,
                unreadCount = unreadCount,
                onDismiss = { showNotificationsSheet = false },
                onMarkAsRead = { id ->
                    scope.launch { repository.markNotificationAsRead(id) }
                },
                onMarkAllAsRead = {
                    scope.launch { repository.markAllNotificationsAsRead() }
                },
                onNavigateToStock = { sym ->
                    onStockClick(sym)
                }
            )
        }

        // Order Placement Bottom Sheet
        selectedQuoteForOrder?.let { quote ->
            val ownedShares = portfolio?.positions
                ?.find { it.symbol.equals(quote.symbol, ignoreCase = true) }
                ?.shares ?: 0.0

            OrderPlacementSheet(
                quote = quote,
                availableCash = availableCash,
                currentSharesOwned = ownedShares,
                onDismiss = { selectedQuoteForOrder = null },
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

        // Server Config Dialog
        if (showServerConfig) {
            ServerConfigDialog(
                onDismiss = { showServerConfig = false },
                onSave = { _, _ ->
                    repository.start()
                }
            )
        }

        // Firebase Auth Dialog
        if (showAuthDialog) {
            com.mit.tradesim.ui.auth.AuthDialog(
                onDismiss = { showAuthDialog = false },
                onAuthSuccess = {
                    scope.launch {
                        repository.refreshPortfolio()
                        repository.refreshOrders()
                        repository.refreshWatchlist()
                        repository.refreshNotifications()
                        repository.refreshAlerts()
                        snackbarHostState.showSnackbar("Authenticated successfully")
                    }
                }
            )
        }
    }
}
