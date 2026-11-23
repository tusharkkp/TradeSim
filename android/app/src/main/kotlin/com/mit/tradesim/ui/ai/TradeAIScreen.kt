package com.mit.tradesim.ui.ai

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mit.tradesim.core.data.TradeSimRepository
import com.mit.tradesim.core.model.*
import com.mit.tradesim.ui.components.OrderPlacementSheet
import com.mit.tradesim.ui.theme.TradingGreen
import com.mit.tradesim.ui.theme.TradingRed
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TradeAIScreen(
    repository: TradeSimRepository,
    onStockClick: (String) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    // Order Placement Sheet state
    var sheetQuote by remember { mutableStateOf<StockQuote?>(null) }
    var sheetSide by remember { mutableStateOf("BUY") }

    val portfolio by repository.portfolio.collectAsState()
    val availableCash = portfolio?.cash_balance ?: 100000.0

    // Chat messages state with initial greeting
    val messages = remember {
        mutableStateListOf(
            ChatMessageUI(
                sender = ChatMessageUI.SenderType.AI,
                text = "Welcome to Trade AI. I am your quantitative algorithmic advisor powered by high-speed Groq inference and machine learning models.\n\nAsk for trade setups, dynamic Stop Loss & Target Profit levels, risk-to-reward ratios, or overall portfolio risk analysis.",
                timestamp = System.currentTimeMillis()
            )
        )
    }

    // Default quick suggestion chips
    var suggestionChips by remember {
        mutableStateOf(
            listOf(
                "Analyze AAPL Setup",
                "NVDA Buy or Sell?",
                "TSLA Stop-Loss & Target",
                "MSFT Swing Trade",
                "Explain ATR Stop Loss"
            )
        )
    }

    fun sendMessage(query: String) {
        if (query.isBlank() || isLoading) return
        val userQuery = query.trim()
        inputText = ""

        // Add user message
        messages.add(
            ChatMessageUI(
                sender = ChatMessageUI.SenderType.USER,
                text = userQuery,
                timestamp = System.currentTimeMillis()
            )
        )

        isLoading = true
        coroutineScope.launch {
            // Scroll to bottom
            listState.animateScrollToItem(messages.size - 1)

            val historyPayload = messages.takeLast(6).map {
                AIChatHistoryItem(
                    role = if (it.sender == ChatMessageUI.SenderType.USER) "user" else "assistant",
                    content = it.text
                )
            }

            val request = AIChatRequest(
                message = userQuery,
                history = historyPayload
            )

            val result = repository.sendAIChat(request)
            isLoading = false

            result.onSuccess { response ->
                messages.add(
                    ChatMessageUI(
                        sender = ChatMessageUI.SenderType.AI,
                        text = response.reply,
                        tradeSetup = response.trade_setup,
                        timestamp = response.timestamp
                    )
                )
                if (response.suggested_chips.isNotEmpty()) {
                    suggestionChips = response.suggested_chips
                }
                listState.animateScrollToItem(messages.size - 1)
            }.onFailure { error ->
                messages.add(
                    ChatMessageUI(
                        sender = ChatMessageUI.SenderType.AI,
                        text = "Unable to complete quantitative analysis. Ensure backend is running and Groq API is reachable. Error: ${error.localizedMessage ?: "Unknown error"}",
                        timestamp = System.currentTimeMillis()
                    )
                )
                listState.animateScrollToItem(messages.size - 1)
            }
        }
    }

    Scaffold(
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Trade AI Copilot",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Quantitative Engine & ML Signals",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TradingGreen.copy(alpha = 0.12f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, TradingGreen.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(TradingGreen, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Groq + ML",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TradingGreen
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                messages.clear()
                                messages.add(
                                    ChatMessageUI(
                                        sender = ChatMessageUI.SenderType.AI,
                                        text = "Conversation reset. Enter a stock symbol or ask for trading advice to begin new analysis.",
                                        timestamp = System.currentTimeMillis()
                                    )
                                )
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reset Chat",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .imePadding()
            ) {
                // Quick Suggestion Chips Carousel
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(suggestionChips) { chipText ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.clickable { sendMessage(chipText) }
                        ) {
                            Text(
                                text = chipText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                // Input Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                "Ask about any stock, setup, or risk...",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp)),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        singleLine = true,
                        maxLines = 1
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = { sendMessage(inputText) },
                        enabled = inputText.isNotBlank() && !isLoading,
                        modifier = Modifier
                            .size(44.dp)
                            .background(
                                color = if (inputText.isNotBlank() && !isLoading) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                shape = CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = if (inputText.isNotBlank() && !isLoading) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 8.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(messages, key = { it.id }) { msg ->
                if (msg.sender == ChatMessageUI.SenderType.USER) {
                    UserMessageRow(msg)
                } else {
                    AIMessageRow(
                        message = msg,
                        onTradeClick = { setup ->
                            val syntheticQuote = StockQuote(
                                symbol = setup.symbol,
                                price = setup.current_price,
                                change = 0.0,
                                change_percent = 0.0
                            )
                            sheetQuote = syntheticQuote
                            sheetSide = if (setup.action == "SELL") "SELL" else "BUY"
                        },
                        onStockClick = onStockClick
                    )
                }
            }

            if (isLoading) {
                item {
                    LoadingThinkingIndicator()
                }
            }
        }
    }

    // Modal Bottom Sheet for Trade Execution
    sheetQuote?.let { quote ->
        val sharesOwned = portfolio?.positions?.find { it.symbol.equals(quote.symbol, ignoreCase = true) }?.shares ?: 0.0
        OrderPlacementSheet(
            quote = quote,
            availableCash = availableCash,
            currentSharesOwned = sharesOwned,
            initialSide = sheetSide,
            onDismiss = { sheetQuote = null },
            onConfirmOrder = { side, orderType, quantity, targetPrice ->
                coroutineScope.launch {
                    val orderResult = repository.placeOrder(
                        symbol = quote.symbol,
                        side = side,
                        orderType = orderType,
                        quantity = quantity,
                        targetPrice = targetPrice
                    )
                    sheetQuote = null
                    orderResult.onSuccess {
                        repository.refreshPortfolio()
                    }
                }
            }
        )
    }
}

@Composable
private fun UserMessageRow(message: ChatMessageUI) {
    val timeStr = remember(message.timestamp) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(message.timestamp))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = timeStr,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
private fun AIMessageRow(
    message: ChatMessageUI,
    onTradeClick: (TradeSetup) -> Unit,
    onStockClick: (String) -> Unit
) {
    val timeStr = remember(message.timestamp) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(message.timestamp))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        // AI Text bubble
        Surface(
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Trade AI Thesis",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = timeStr,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Render embedded Trade Setup Card if present
        message.tradeSetup?.let { setup ->
            Spacer(modifier = Modifier.height(10.dp))
            TradeSetupCard(
                setup = setup,
                onTradeClick = { onTradeClick(setup) },
                onStockClick = { onStockClick(setup.symbol) }
            )
        }
    }
}

@Composable
private fun TradeSetupCard(
    setup: TradeSetup,
    onTradeClick: () -> Unit,
    onStockClick: () -> Unit
) {
    val isBuy = setup.action == "BUY"
    val isSell = setup.action == "SELL"
    val accentColor = when {
        isBuy -> TradingGreen
        isSell -> TradingRed
        else -> Color(0xFFFF9500) // Amber
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header Row: Symbol, Company & Action Badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onStockClick() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = setup.symbol,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = String.format(Locale.US, "$%,.2f", setup.current_price),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = setup.company_name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accentColor.copy(alpha = 0.15f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isBuy) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${setup.action} SIGNAL",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 4-Box Key Metrics Grid
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MetricItem(
                            label = "Suggested Entry",
                            value = String.format(Locale.US, "$%.2f", setup.entry_min),
                            subValue = String.format(Locale.US, "- $%.2f", setup.entry_max),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        MetricItem(
                            label = "Target (TP)",
                            value = String.format(Locale.US, "$%.2f", setup.target_price),
                            subValue = String.format(
                                Locale.US,
                                "%+.1f%%",
                                ((setup.target_price - setup.current_price) / setup.current_price) * 100
                            ),
                            color = TradingGreen
                        )
                        MetricItem(
                            label = "Stop Loss (SL)",
                            value = String.format(Locale.US, "$%.2f", setup.stop_loss),
                            subValue = String.format(
                                Locale.US,
                                "%+.1f%%",
                                ((setup.stop_loss - setup.current_price) / setup.current_price) * 100
                            ),
                            color = TradingRed
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // ML Score & Risk Reward Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Risk-to-Reward: ${setup.risk_reward_ratio}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "ML Win Prob: ${setup.ml_win_probability}%",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Technical indicators row
            Text(
                text = "RSI: ${setup.rsi} • MACD: ${setup.macd_signal} • ${setup.trend}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Action Button
            Button(
                onClick = onTradeClick,
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
            ) {
                Text(
                    text = "Execute ${setup.action} on ${setup.symbol}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun MetricItem(
    label: String,
    value: String,
    subValue: String,
    color: Color
) {
    Column {
        Text(
            text = label,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = color
        )
        Text(
            text = subValue,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            color = color.copy(alpha = 0.85f)
        )
    }
}

@Composable
private fun LoadingThinkingIndicator() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Evaluating historical candles & computing ML probability...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
