package com.mit.tradesim.ui.market

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mit.tradesim.core.data.TradeSimRepository
import com.mit.tradesim.core.model.StockQuote
import com.mit.tradesim.ui.components.MiniSparkline
import com.mit.tradesim.ui.components.OrderPlacementSheet
import com.mit.tradesim.ui.components.ServerConfigDialog
import com.mit.tradesim.ui.components.StockPriceBadge
import com.mit.tradesim.ui.theme.TradingGreen
import kotlinx.coroutines.launch

val POPULAR_COMPANIES = mapOf(
    "AAPL" to "Apple Inc.",
    "TSLA" to "Tesla Motors",
    "NVDA" to "NVIDIA Corporation",
    "MSFT" to "Microsoft Corp",
    "GOOGL" to "Alphabet Inc.",
    "AMZN" to "Amazon.com Inc.",
    "META" to "Meta Platforms"
)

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

    var searchQuery by remember { mutableStateOf("") }
    var selectedQuoteForOrder by remember { mutableStateOf<StockQuote?>(null) }
    var showServerConfig by remember { mutableStateOf(false) }
    var showAuthDialog by remember { mutableStateOf(false) }
    val authUser by com.mit.tradesim.core.auth.AuthManager.currentUser.collectAsState()
    val isDevMode by com.mit.tradesim.core.auth.AuthManager.isDevMode.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val availableCash = portfolio?.cash_balance ?: 100000.0

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("TradeSim Market", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = if (isConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                            contentDescription = if (isConnected) "Live" else "Disconnected",
                            tint = if (isConnected) TradingGreen else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showAuthDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = "User Account",
                            tint = if (authUser != null || isDevMode) TradingGreen else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = { showServerConfig = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Server Settings")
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
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search tickers (e.g. AAPL, NVDA)") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )

            // Stock List
            val displaySymbols = POPULAR_COMPANIES.keys.filter {
                it.contains(searchQuery.trim(), ignoreCase = true) ||
                        (POPULAR_COMPANIES[it] ?: "").contains(searchQuery.trim(), ignoreCase = true)
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(displaySymbols) { symbol ->
                    val quote = quotes[symbol] ?: StockQuote(
                        symbol = symbol,
                        price = 195.0,
                        change = 0.0,
                        change_percent = 0.0
                    )
                    val companyName = POPULAR_COMPANIES[symbol] ?: symbol

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onStockClick(symbol) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = symbol,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                                Text(
                                    text = companyName,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp
                                )
                            }

                            MiniSparkline(
                                isPositive = quote.change_percent >= 0,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )

                            StockPriceBadge(
                                price = quote.price,
                                changePercent = quote.change_percent
                            )
                        }
                    }
                }
            }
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
                        snackbarHostState.showSnackbar("Authenticated successfully")
                    }
                }
            )
        }
    }
}
