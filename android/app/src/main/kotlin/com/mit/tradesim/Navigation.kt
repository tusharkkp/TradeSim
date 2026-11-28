package com.mit.tradesim

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mit.tradesim.core.data.TradeSimRepository
import com.mit.tradesim.ui.ai.TradeAIScreen
import com.mit.tradesim.ui.detail.StockDetailScreen
import com.mit.tradesim.ui.home.HomeScreen
import com.mit.tradesim.ui.market.MarketScreen
import com.mit.tradesim.ui.orders.OrdersScreen
import com.mit.tradesim.ui.portfolio.PortfolioScreen
import com.mit.tradesim.ui.theme.NeonMintGreen

enum class TradeSimTab(val title: String) {
    HOME("Home"),
    MARKET("Market"),
    TRADE_AI("Trade AI"),
    ORDERS("Orders"),
    PORTFOLIO("Portfolio")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TradeSimNavApp(
    isDarkMode: Boolean = true,
    onToggleTheme: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = remember {
        val db = com.mit.tradesim.core.database.TradeSimDatabase.getInstance(context)
        TradeSimRepository(database = db)
    }
    val isLoggedIn by com.mit.tradesim.core.auth.AuthManager.isLoggedIn.collectAsState()
    var currentTab by remember { mutableStateOf(TradeSimTab.HOME) }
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
        val isImeVisible = WindowInsets.isImeVisible
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (currentTab != TradeSimTab.TRADE_AI || !isImeVisible) {
                    TradeSimBottomBar(
                        currentTab = currentTab,
                        onTabSelected = { currentTab = it }
                    )
                }
            }
        ) { padding ->
            Crossfade(
                targetState = currentTab,
                label = "tabTransition",
                modifier = Modifier.padding(bottom = padding.calculateBottomPadding())
            ) { tab ->
                when (tab) {
                    TradeSimTab.HOME -> HomeScreen(
                        repository = repository,
                        onNavigateTab = { currentTab = it },
                        onStockClick = { symbol -> activeDetailSymbol = symbol },
                        isDarkMode = isDarkMode,
                        onToggleTheme = onToggleTheme
                    )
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

@Composable
fun TradeSimBottomBar(
    currentTab: TradeSimTab,
    onTabSelected: (TradeSimTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        tonalElevation = 8.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            // 1. Home
            BottomNavItem(
                title = "Home",
                icon = Icons.Default.Home,
                selected = currentTab == TradeSimTab.HOME,
                onClick = { onTabSelected(TradeSimTab.HOME) }
            )

            // 2. Market
            BottomNavItem(
                title = "Market",
                icon = Icons.Default.BarChart,
                selected = currentTab == TradeSimTab.MARKET,
                onClick = { onTabSelected(TradeSimTab.MARKET) }
            )

            // 3. Trade AI (Center Circular Button - fully contained, no clipping)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clickable { onTabSelected(TradeSimTab.TRADE_AI) }
                    .padding(horizontal = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(NeonMintGreen, Color(0xFF00C853))
                            )
                        )
                        .border(
                            2.dp,
                            if (currentTab == TradeSimTab.TRADE_AI) Color.White else NeonMintGreen.copy(alpha = 0.6f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Trade AI",
                        tint = Color.Black,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Trade AI",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (currentTab == TradeSimTab.TRADE_AI) NeonMintGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 4. Orders
            BottomNavItem(
                title = "Orders",
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                selected = currentTab == TradeSimTab.ORDERS,
                onClick = { onTabSelected(TradeSimTab.ORDERS) }
            )

            // 5. Portfolio
            BottomNavItem(
                title = "Portfolio",
                icon = Icons.Default.PieChart,
                selected = currentTab == TradeSimTab.PORTFOLIO,
                onClick = { onTabSelected(TradeSimTab.PORTFOLIO) }
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (selected) NeonMintGreen else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) NeonMintGreen else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
    }
}
