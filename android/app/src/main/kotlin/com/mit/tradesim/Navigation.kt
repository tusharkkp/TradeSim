package com.mit.tradesim

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.mit.tradesim.core.data.TradeSimRepository
import com.mit.tradesim.ui.ai.TradeAIScreen
import com.mit.tradesim.ui.detail.StockDetailScreen
import com.mit.tradesim.ui.market.MarketScreen
import com.mit.tradesim.ui.orders.OrdersScreen
import com.mit.tradesim.ui.portfolio.PortfolioScreen

enum class TradeSimTab(val title: String, val icon: ImageVector) {
    MARKET("Market", Icons.Default.TrendingUp),
    PORTFOLIO("Portfolio", Icons.Default.AccountBalanceWallet),
    TRADE_AI("Trade AI", Icons.Default.AutoAwesome),
    ORDERS("Orders", Icons.Default.ReceiptLong)
}

@Composable
fun TradeSimNavApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = remember {
        val db = com.mit.tradesim.core.database.TradeSimDatabase.getInstance(context)
        TradeSimRepository(database = db)
    }
    val isLoggedIn by com.mit.tradesim.core.auth.AuthManager.isLoggedIn.collectAsState()
    var currentTab by remember { mutableStateOf(TradeSimTab.MARKET) }
    var activeDetailSymbol by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) {
            repository.start()
        }
    }

    if (!isLoggedIn) {
        com.mit.tradesim.ui.auth.ProfileOnboardingScreen(
            onProfileCreated = {
                repository.start()
            }
        )
    } else if (activeDetailSymbol != null) {
        BackHandler { activeDetailSymbol = null }
        StockDetailScreen(
            symbol = activeDetailSymbol!!,
            repository = repository,
            onBack = { activeDetailSymbol = null }
        )
    } else {
        Scaffold(
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    TradeSimTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.title) },
                            label = { Text(tab.title, fontWeight = if (currentTab == tab) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        ) { padding ->
            Crossfade(
                targetState = currentTab,
                label = "tabTransition",
                modifier = Modifier.padding(padding)
            ) { tab ->
                when (tab) {
                    TradeSimTab.MARKET -> MarketScreen(
                        repository = repository,
                        onStockClick = { symbol -> activeDetailSymbol = symbol }
                    )
                    TradeSimTab.PORTFOLIO -> PortfolioScreen(
                        repository = repository,
                        onStockClick = { symbol -> activeDetailSymbol = symbol }
                    )
                    TradeSimTab.TRADE_AI -> TradeAIScreen(
                        repository = repository,
                        onStockClick = { symbol -> activeDetailSymbol = symbol }
                    )
                    TradeSimTab.ORDERS -> OrdersScreen(repository = repository)
                }
            }
        }
    }
}
