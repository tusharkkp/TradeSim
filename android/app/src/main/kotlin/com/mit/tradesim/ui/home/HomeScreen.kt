package com.mit.tradesim.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mit.tradesim.TradeSimTab
import com.mit.tradesim.core.auth.AuthManager
import com.mit.tradesim.core.data.TradeSimRepository
import com.mit.tradesim.core.model.StockQuote
import com.mit.tradesim.ui.components.CompanyLogo
import com.mit.tradesim.ui.components.MiniSparkline
import com.mit.tradesim.ui.market.POPULAR_COMPANIES
import com.mit.tradesim.ui.theme.NeonMintGreen
import com.mit.tradesim.ui.theme.TradingRed
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: TradeSimRepository,
    onNavigateTab: (TradeSimTab) -> Unit,
    onStockClick: (String) -> Unit,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val quotes by repository.quotes.collectAsState()
    val portfolio by repository.portfolio.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    var isBalanceHidden by remember { mutableStateOf(false) }
    var selectedTimeframe by remember { mutableStateOf("1D") }
    var selectedMarketFilter by remember { mutableStateOf("Top Gainers") }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    val userName by AuthManager.userName.collectAsState()
    val userEmail by AuthManager.userEmail.collectAsState()

    // Calculations
    val cash = portfolio?.cash_balance ?: 100000.0
    val equity = portfolio?.equity_value ?: 0.0
    val invested = portfolio?.invested_value ?: 0.0
    val totalNetWorth = cash + equity
    val dayPnl = portfolio?.day_pnl ?: 0.0
    val dayPnlPct = portfolio?.day_pnl_percent ?: 0.0
    val isPositiveDay = dayPnl >= 0

    // Filter stocks for Market Overview - strictly positive for Gainers, strictly negative for Losers
    val allQuotes = remember(quotes) { quotes.values.toList() }
    val filteredQuotes = remember(allQuotes, selectedMarketFilter) {
        when (selectedMarketFilter) {
            "Top Gainers" -> allQuotes
                .filter { it.change_percent > 0.0 }
                .sortedByDescending { it.change_percent }
                .take(6)
            "Top Losers" -> allQuotes
                .filter { it.change_percent < 0.0 }
                .sortedBy { it.change_percent }
                .take(6)
            else -> allQuotes.take(6) // Popular
        }
    }

    // Dynamic greeting based on current local hour
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 4..11 -> "Good morning!"
            in 12..16 -> "Good afternoon!"
            else -> "Good evening!"
        }
    }

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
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
                        Canvas(modifier = Modifier.size(28.dp)) {
                            val w = size.width
                            val h = size.height
                            val deltaPath = Path().apply {
                                moveTo(w * 0.5f, 0f)
                                lineTo(w, h * 0.95f)
                                lineTo(w * 0.5f, h * 0.68f)
                                lineTo(0f, h * 0.95f)
                                close()
                            }
                            drawPath(deltaPath, color = NeonMintGreen)
                        }
                    }
                },
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        // Sun / Moon Switch Pill
                        ThemeToggleSwitch(
                            isDarkMode = isDarkMode,
                            onToggle = onToggleTheme
                        )

                        // Profile Icon Button
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .size(36.dp)
                                .clickable { showProfileSheet = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = userName.take(1).uppercase().ifEmpty { "U" },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = NeonMintGreen
                                )
                            }
                        }
                    }
                }
            )
        },
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                top = 4.dp,
                bottom = 88.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Greeting
            item {
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Smarter trades. Bigger possibilities.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 2. Stock Holdings Value Card with Area Glow
            item {
                PortfolioValueCard(
                    stockHoldingsValue = equity,
                    investedValue = invested,
                    totalNetWorth = totalNetWorth,
                    availableCash = cash,
                    dayPnl = dayPnl,
                    dayPnlPct = dayPnlPct,
                    isPositive = isPositiveDay,
                    isBalanceHidden = isBalanceHidden,
                    selectedTimeframe = selectedTimeframe,
                    onToggleBalanceHide = { isBalanceHidden = !isBalanceHidden },
                    onSelectTimeframe = { selectedTimeframe = it }
                )
            }

            // 3. Bento Grid (2x2)
            item {
                BentoGrid(onNavigateTab = onNavigateTab)
            }

            // 4. Market Overview Section
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Market Overview",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onNavigateTab(TradeSimTab.MARKET) }
                        ) {
                            Text(
                                text = "See all",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Filter Pills (Top Gainers, Top Losers, Popular)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Top Gainers", "Top Losers", "Popular").forEach { filter ->
                            val isSelected = selectedMarketFilter == filter
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (isSelected) NeonMintGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isSelected) NeonMintGreen else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier.clickable { selectedMarketFilter = filter }
                            ) {
                                Text(
                                    text = filter,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) NeonMintGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Stock Items for Market Overview
            if (filteredQuotes.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (selectedMarketFilter) {
                                    "Top Gainers" -> "No stocks with positive gains right now"
                                    "Top Losers" -> "No stocks with negative loss right now"
                                    else -> "No stocks available"
                                },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredQuotes, key = { it.symbol }) { quote ->
                    StockRowItem(
                        quote = quote,
                        onClick = { onStockClick(quote.symbol) }
                    )
                }
            }

            // 5. "Smarter with Trade AI" Promo Banner
            item {
                TradeAIPromoBanner(
                    onTryNowClick = { onNavigateTab(TradeSimTab.TRADE_AI) }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    // Profile & Sign Out Bottom Sheet
    if (showProfileSheet) {
        ModalBottomSheet(
            onDismissRequest = { showProfileSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = NeonMintGreen.copy(alpha = 0.15f),
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = userName.take(1).uppercase().ifEmpty { "U" },
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = NeonMintGreen
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = userName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                Spacer(modifier = Modifier.height(16.dp))

                // Account stats
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Stock Holdings Value", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Text(
                                String.format(Locale.US, "$%,.2f", equity),
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Available Cash", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Text(
                                String.format(Locale.US, "$%,.2f", cash),
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total Net Worth", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Text(
                                String.format(Locale.US, "$%,.2f", totalNetWorth),
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                color = NeonMintGreen
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Reset Virtual Cash Button
                OutlinedButton(
                    onClick = {
                        coroutineScope.launch {
                            repository.resetAccount()
                            repository.refreshPortfolio()
                            showProfileSheet = false
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Reset Virtual Cash to $100,000", fontWeight = FontWeight.SemiBold)
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Sign Out Button
                Button(
                    onClick = {
                        showProfileSheet = false
                        showSignOutConfirm = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TradingRed),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out", fontWeight = FontWeight.Bold, color = Color.White)
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Sign Out Confirmation Dialog
    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Sign Out", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to sign out of TradeSim?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        AuthManager.signOut()
                    }
                ) {
                    Text("Sign Out", color = TradingRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ThemeToggleSwitch(
    isDarkMode: Boolean,
    onToggle: () -> Unit
) {
    val transitionPosition by animateFloatAsState(
        targetValue = if (isDarkMode) 1f else 0f,
        animationSpec = tween(durationMillis = 250),
        label = "thumbAnimation"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier
            .size(width = 56.dp, height = 30.dp)
            .clickable { onToggle() }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
        ) {
            val thumbSize = maxHeight
            val travelDistance = maxWidth - thumbSize

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.WbSunny,
                    contentDescription = "Light Mode",
                    tint = if (!isDarkMode) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(13.dp)
                )
                Icon(
                    imageVector = Icons.Default.DarkMode,
                    contentDescription = "Dark Mode",
                    tint = if (isDarkMode) NeonMintGreen else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(13.dp)
                )
            }

            // Sliding thumb
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .size(thumbSize)
                    .offset(x = travelDistance * transitionPosition)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isDarkMode) Icons.Default.DarkMode else Icons.Default.WbSunny,
                        contentDescription = null,
                        tint = if (isDarkMode) NeonMintGreen else Color(0xFFFFB300),
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PortfolioValueCard(
    stockHoldingsValue: Double,
    investedValue: Double,
    totalNetWorth: Double,
    availableCash: Double,
    dayPnl: Double,
    dayPnlPct: Double,
    isPositive: Boolean,
    isBalanceHidden: Boolean,
    selectedTimeframe: String,
    onToggleBalanceHide: () -> Unit,
    onSelectTimeframe: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header Row: Label + Eye Icon, Timeframes
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onToggleBalanceHide() }
                ) {
                    Text(
                        text = "Stock Holdings Value",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (isBalanceHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Toggle Balance",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }

                // Timeframe Selectors
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("1D", "1W", "1M", "1Y").forEach { tf ->
                        val isSelected = selectedTimeframe == tf
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isSelected) NeonMintGreen.copy(alpha = 0.2f) else Color.Transparent,
                            modifier = Modifier.clickable { onSelectTimeframe(tf) }
                        ) {
                            Text(
                                text = tf,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) NeonMintGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Large Balance - Stock Holdings Value (Current Valuation of Purchased Stocks)
            Text(
                text = if (isBalanceHidden) "$ ••••••" else String.format(Locale.US, "$%,.2f", stockHoldingsValue),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.SansSerif,
                letterSpacing = (-0.5).sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Day Return Chip
            val pnlColor = if (isPositive) NeonMintGreen else TradingRed
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isPositive) "▲" else "▼",
                    fontSize = 11.sp,
                    color = pnlColor
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = String.format(
                        Locale.US,
                        "%+.2f%% (%+,.2f) Returns",
                        dayPnlPct,
                        dayPnl
                    ),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = pnlColor
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Mini statistics bar: Invested valuation of purchased stocks, Cash, and Net Worth
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Invested Cost", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = if (isBalanceHidden) "••••" else String.format(Locale.US, "$%,.2f", investedValue),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Available Cash", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = if (isBalanceHidden) "••••" else String.format(Locale.US, "$%,.2f", availableCash),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Total Net Worth", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = if (isBalanceHidden) "••••" else String.format(Locale.US, "$%,.2f", totalNetWorth),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = NeonMintGreen
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Glowing Smooth Area Sparkline at bottom of card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    val linePath = Path().apply {
                        moveTo(0f, h * 0.75f)
                        cubicTo(w * 0.25f, h * 0.85f, w * 0.35f, h * 0.45f, w * 0.55f, h * 0.5f)
                        cubicTo(w * 0.7f, h * 0.55f, w * 0.8f, h * 0.15f, w, h * 0.1f)
                    }

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }

                    val gradientBrush = Brush.verticalGradient(
                        colors = listOf(
                            NeonMintGreen.copy(alpha = 0.35f),
                            Color.Transparent
                        )
                    )

                    drawPath(fillPath, brush = gradientBrush)
                    drawPath(
                        path = linePath,
                        color = NeonMintGreen,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoGrid(
    onNavigateTab: (TradeSimTab) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Row 1: Market & Trade AI
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Bento Card 1: Market
            BentoCard(
                modifier = Modifier.weight(1f),
                title = "Market",
                subtitle = "Explore trends & discover opportunities",
                icon = {
                    Icon(
                        imageVector = Icons.Default.BarChart,
                        contentDescription = null,
                        tint = NeonMintGreen,
                        modifier = Modifier.size(20.dp)
                    )
                },
                onClick = { onNavigateTab(TradeSimTab.MARKET) },
                backgroundIllustration = {
                    // Green wave sparkline neatly placed at bottom-right
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(52.dp)
                        ) {
                            val w = size.width
                            val h = size.height
                            val wave = Path().apply {
                                moveTo(0f, h * 0.9f)
                                cubicTo(w * 0.35f, h * 0.95f, w * 0.65f, h * 0.45f, w, h * 0.2f)
                            }
                            val waveFill = Path().apply {
                                addPath(wave)
                                lineTo(w, h)
                                lineTo(0f, h)
                                close()
                            }
                            drawPath(waveFill, Brush.verticalGradient(listOf(NeonMintGreen.copy(alpha = 0.22f), Color.Transparent)))
                            drawPath(wave, NeonMintGreen, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                        }
                    }
                }
            )

            // Bento Card 2: Trade AI
            BentoCard(
                modifier = Modifier.weight(1f),
                title = "Trade AI",
                subtitle = "Get AI-powered insights",
                icon = {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFF8B5CF6), // Purple
                        modifier = Modifier.size(20.dp)
                    )
                },
                onClick = { onNavigateTab(TradeSimTab.TRADE_AI) },
                backgroundIllustration = {
                    // Modern 3D AI Orbit Graphic strictly at bottom-right
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 8.dp, end = 8.dp),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        Canvas(modifier = Modifier.size(48.dp)) {
                            val w = size.width
                            val h = size.height

                            // Outer glowing rings
                            drawOval(
                                color = Color(0xFF6366F1).copy(alpha = 0.4f),
                                topLeft = Offset(0f, h * 0.25f),
                                size = Size(w, h * 0.5f),
                                style = Stroke(width = 1.5.dp.toPx())
                            )

                            // Robot sphere head
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(Color(0xFF818CF8), Color(0xFF312E81)),
                                    center = Offset(w * 0.5f, h * 0.45f),
                                    radius = w * 0.28f
                                ),
                                radius = w * 0.26f,
                                center = Offset(w * 0.5f, h * 0.45f)
                            )

                            // Cyan glowing visor
                            drawRoundRect(
                                color = Color(0xFF38BDF8),
                                topLeft = Offset(w * 0.36f, h * 0.40f),
                                size = Size(w * 0.28f, h * 0.10f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }
                    }
                }
            )
        }

        // Row 2: Orders & Portfolio
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Bento Card 3: Orders
            BentoCard(
                modifier = Modifier.weight(1f),
                title = "Orders",
                subtitle = "Track your open orders",
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8), // Sky Blue
                        modifier = Modifier.size(20.dp)
                    )
                },
                onClick = { onNavigateTab(TradeSimTab.ORDERS) },
                backgroundIllustration = {
                    // Mini glowing candlesticks strictly at bottom-right
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 10.dp, end = 8.dp),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        Canvas(modifier = Modifier.size(width = 46.dp, height = 38.dp)) {
                            val w = size.width
                            val h = size.height
                            val startX = 6.dp.toPx()
                            val gap = 13.dp.toPx()
                            val candleW = 5.dp.toPx()

                            // Candle 1 (Green)
                            drawLine(NeonMintGreen, Offset(startX, h * 0.35f), Offset(startX, h * 0.95f), strokeWidth = 1.5.dp.toPx())
                            drawRect(NeonMintGreen, topLeft = Offset(startX - candleW / 2, h * 0.45f), size = Size(candleW, h * 0.35f))

                            // Candle 2 (Red)
                            drawLine(TradingRed, Offset(startX + gap, h * 0.25f), Offset(startX + gap, h * 0.85f), strokeWidth = 1.5.dp.toPx())
                            drawRect(TradingRed, topLeft = Offset(startX + gap - candleW / 2, h * 0.32f), size = Size(candleW, h * 0.35f))

                            // Candle 3 (Green tall)
                            drawLine(NeonMintGreen, Offset(startX + gap * 2, h * 0.1f), Offset(startX + gap * 2, h * 0.80f), strokeWidth = 1.5.dp.toPx())
                            drawRect(NeonMintGreen, topLeft = Offset(startX + gap * 2 - candleW / 2, h * 0.2f), size = Size(candleW, h * 0.45f))
                        }
                    }
                }
            )

            // Bento Card 4: Portfolio
            BentoCard(
                modifier = Modifier.weight(1f),
                title = "Portfolio",
                subtitle = "View and manage your holdings",
                icon = {
                    Icon(
                        imageVector = Icons.Default.PieChart,
                        contentDescription = null,
                        tint = Color(0xFFA855F7), // Purple
                        modifier = Modifier.size(20.dp)
                    )
                },
                onClick = { onNavigateTab(TradeSimTab.PORTFOLIO) },
                backgroundIllustration = {
                    // Vibrant segmented donut ring strictly at bottom-right
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 8.dp, end = 8.dp),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        Canvas(modifier = Modifier.size(46.dp)) {
                            val w = size.width
                            val h = size.height
                            val radius = 17.dp.toPx()
                            val stroke = 5.5.dp.toPx()
                            val center = Offset(w * 0.5f, h * 0.5f)

                            // Mint green segment
                            drawArc(
                                color = NeonMintGreen,
                                startAngle = 0f,
                                sweepAngle = 140f,
                                useCenter = false,
                                topLeft = Offset(center.x - radius, center.y - radius),
                                size = Size(radius * 2, radius * 2),
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            // Cyan segment
                            drawArc(
                                color = Color(0xFF06B6D4),
                                startAngle = 150f,
                                sweepAngle = 110f,
                                useCenter = false,
                                topLeft = Offset(center.x - radius, center.y - radius),
                                size = Size(radius * 2, radius * 2),
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            // Purple segment
                            drawArc(
                                color = Color(0xFFA855F7),
                                startAngle = 270f,
                                sweepAngle = 80f,
                                useCenter = false,
                                topLeft = Offset(center.x - radius, center.y - radius),
                                size = Size(radius * 2, radius * 2),
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun BentoCard(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundIllustration: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)),
        modifier = modifier
            .height(152.dp)
            .clickable { onClick() }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Background illustration / chart
            backgroundIllustration()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Row: Icon + Arrow Circle Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    icon()

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                        modifier = Modifier.size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }

                // Bottom Content: Title & Subtitle (bounded to 68% width to never overlap the right-aligned illustration)
                Column(modifier = Modifier.fillMaxWidth(0.68f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StockRowItem(
    quote: StockQuote,
    onClick: () -> Unit
) {
    val isPositive = quote.change >= 0
    val companyName = POPULAR_COMPANIES[quote.symbol] ?: quote.symbol

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Stock Logo & Info
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1.3f)
            ) {
                CompanyLogo(symbol = quote.symbol, size = 36.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = companyName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = quote.symbol,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Center Mini Sparkline
            Box(
                modifier = Modifier
                    .weight(0.9f)
                    .height(30.dp),
                contentAlignment = Alignment.Center
            ) {
                MiniSparkline(
                    isPositive = isPositive,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Right Price & Change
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

@Composable
private fun TradeAIPromoBanner(
    onTryNowClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Background diagonal glowing arrow line
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val arrowPath = Path().apply {
                    moveTo(w * 0.55f, h)
                    cubicTo(w * 0.65f, h * 0.8f, w * 0.7f, h * 0.5f, w * 0.8f, h * 0.2f)
                }
                drawPath(arrowPath, NeonMintGreen.copy(alpha = 0.45f), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFF8B5CF6),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Smarter with Trade AI",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Get personalized insights and trade smarter.",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = onTryNowClick,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonMintGreen,
                        contentColor = Color.Black
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(
                        text = "Try Now →",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
