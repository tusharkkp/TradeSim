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
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mit.tradesim.core.data.TradeSimRepository
import com.mit.tradesim.core.database.entity.AIChatSessionEntity
import com.mit.tradesim.core.model.*
import com.mit.tradesim.ui.components.CompanyLogo
import com.mit.tradesim.ui.components.FormattedMarkdownText
import com.mit.tradesim.ui.components.OrderPlacementSheet
import com.mit.tradesim.ui.theme.NeonMintGreen
import com.mit.tradesim.ui.theme.TradingGreen
import com.mit.tradesim.ui.theme.TradingRed
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TradeAIScreen(
    repository: TradeSimRepository,
    onStockClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    // Session Switcher Bottom Sheet state
    var showSessionSheet by remember { mutableStateOf(false) }
    val sessions by repository.aiSessions.collectAsState()
    val currentSessionId by repository.currentSessionId.collectAsState()

    val currentSession = remember(sessions, currentSessionId) {
        sessions.find { it.id == currentSessionId }
    }

    // Order Placement Sheet state
    var sheetQuote by remember { mutableStateOf<StockQuote?>(null) }
    var sheetSide by remember { mutableStateOf("BUY") }

    val portfolio by repository.portfolio.collectAsState()
    val availableCash = portfolio?.cash_balance ?: 100000.0

    // Persistent Chat messages & chips from Repository and Room DB
    val messages by repository.aiChatMessages.collectAsState()
    val suggestionChips by repository.aiSuggestionChips.collectAsState()

    // Warning disclaimer is active until the user submits their first prompt in this session
    val isFirstPromptPending = remember(messages) {
        messages.none { it.sender == ChatMessageUI.SenderType.USER }
    }

    fun sendMessage(query: String) {
        if (query.isBlank() || isLoading) return
        val userQuery = query.trim()
        inputText = ""

        // Add user message to persistent repository
        val userMsg = ChatMessageUI(
            sessionId = currentSessionId,
            sender = ChatMessageUI.SenderType.USER,
            text = userQuery,
            timestamp = System.currentTimeMillis()
        )
        repository.addAIChatMessage(userMsg)

        isLoading = true
        coroutineScope.launch {
            if (messages.isNotEmpty()) {
                listState.animateScrollToItem(messages.size - 1)
            }

            val historyPayload = messages.takeLast(6).map {
                AIChatHistoryItem(
                    role = if (it.sender == ChatMessageUI.SenderType.USER) "user" else "assistant",
                    content = it.text
                )
            }

            val portfolioContext = portfolio?.let { p ->
                val posList = p.positions.map { pos ->
                    val cp = pos.current_price ?: pos.average_entry_price
                    val upnl = pos.unrealized_pnl ?: 0.0
                    val upnlPct = pos.unrealized_pnl_percent ?: 0.0
                    AIPositionContext(
                        symbol = pos.symbol,
                        shares = pos.shares,
                        average_price = pos.average_entry_price,
                        current_price = cp,
                        pnl = upnl,
                        pnl_percent = upnlPct
                    )
                }
                val eq = p.equity_value
                val cash = p.cash_balance
                AIPortfolioContext(
                    cash_balance = cash,
                    equity_value = eq,
                    total_value = cash + eq,
                    day_pnl = p.day_pnl ?: 0.0,
                    day_pnl_percent = p.day_pnl_percent ?: 0.0,
                    positions = posList
                )
            }

            val request = AIChatRequest(
                message = userQuery,
                history = historyPayload,
                portfolio_context = portfolioContext
            )

            val result = repository.sendAIChat(request)
            isLoading = false

            result.onSuccess { response ->
                val aiMsg = ChatMessageUI(
                    sessionId = currentSessionId,
                    sender = ChatMessageUI.SenderType.AI,
                    text = response.reply,
                    tradeSetup = response.trade_setup,
                    timestamp = response.timestamp
                )
                repository.addAIChatMessage(aiMsg)
                if (response.suggested_chips.isNotEmpty()) {
                    repository.setAISuggestionChips(response.suggested_chips)
                }
                if (messages.isNotEmpty()) {
                    listState.animateScrollToItem(messages.size - 1)
                }
            }.onFailure { error ->
                val errorMsg = ChatMessageUI(
                    sessionId = currentSessionId,
                    sender = ChatMessageUI.SenderType.AI,
                    text = "Unable to complete quantitative analysis. Ensure backend is running and Groq API is reachable. Error: ${error.localizedMessage ?: "Unknown error"}",
                    timestamp = System.currentTimeMillis()
                )
                repository.addAIChatMessage(errorMsg)
                if (messages.isNotEmpty()) {
                    listState.animateScrollToItem(messages.size - 1)
                }
            }
        }
    }

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    // Automatically scroll to bottom when keyboard opens or message arrives
    val isImeVisible = WindowInsets.isImeVisible
    LaunchedEffect(isImeVisible) {
        if (isImeVisible && messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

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
                    Column {
                        Text(
                            text = currentSession?.title ?: "Trade AI Copilot",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Quantitative Engine & ML Signals",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { showSessionSheet = true }) {
                        Icon(
                            imageVector = Icons.Default.Forum,
                            contentDescription = "Chat Sessions",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            repository.createNewChatSession()
                            coroutineScope.launch {
                                if (messages.isNotEmpty()) listState.scrollToItem(0)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New Chat",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            repository.clearAIChatHistory()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset Chat",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            )
        },
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.statusBars
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .consumeWindowInsets(WindowInsets.statusBars)
                .imePadding()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 8.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Initial Warning Disclaimer Banner (Visible on new chat until first prompt is sent)
                if (isFirstPromptPending) {
                    item(key = "initial_disclaimer_card") {
                        DisclaimerBannerCard()
                    }
                }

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

            // Quick Suggestion Chips Carousel
            if (suggestionChips.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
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
            }

            // Input Bar Docked cleanly at the bottom
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp
            ) {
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
    }

    // Modal Bottom Sheet for Chat Sessions
    if (showSessionSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSessionSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Chat Sessions",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Switch or manage your analysis history",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    FilledIconButton(
                        onClick = {
                            repository.createNewChatSession()
                            showSessionSheet = false
                            coroutineScope.launch {
                                if (messages.isNotEmpty()) listState.scrollToItem(0)
                            }
                        },
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = NeonMintGreen,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New Chat",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sessions, key = { it.id }) { session ->
                        val isSelected = session.id == currentSessionId
                        val dateStr = remember(session.updatedAt) {
                            SimpleDateFormat("MMM d, hh:mm a", Locale.getDefault()).format(Date(session.updatedAt))
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    repository.switchChatSession(session.id)
                                    showSessionSheet = false
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = session.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isSelected) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = TradingGreen.copy(alpha = 0.15f)
                                            ) {
                                                Text(
                                                    text = "Active",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TradingGreen,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = dateStr,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        repository.deleteChatSession(session.id)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete Session",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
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
private fun DisclaimerBannerCard() {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFFF9500).copy(alpha = 0.08f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF9500).copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = Color(0xFFFF9500),
                modifier = Modifier
                    .size(18.dp)
                    .padding(top = 2.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Algorithmic Simulation & Risk Notice",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = Color(0xFFFF9500)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Trade AI computes quantitative indicators, ATR stop losses, and ML win probabilities for educational paper trading. Signals are model-generated and do not constitute financial advice. Notice disappears on your first prompt.",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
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

                FormattedMarkdownText(
                    text = message.text,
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    CompanyLogo(symbol = setup.symbol, size = 36.dp)
                    Spacer(modifier = Modifier.width(10.dp))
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
                            imageVector = if (isBuy) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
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

            // 3-Box Key Metrics Grid (Proportionally balanced equal weights)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        MetricItem(
                            label = "Suggested Entry",
                            value = String.format(Locale.US, "$%.2f", setup.entry_min),
                            subValue = String.format(Locale.US, "- $%.2f", setup.entry_max),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        MetricItem(
                            label = "Target (TP)",
                            value = String.format(Locale.US, "$%.2f", setup.target_price),
                            subValue = String.format(
                                Locale.US,
                                "%+.1f%%",
                                if (setup.current_price > 0) ((setup.target_price - setup.current_price) / setup.current_price) * 100 else 0.0
                            ),
                            color = TradingGreen
                        )
                    }
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        MetricItem(
                            label = "Stop Loss (SL)",
                            value = String.format(Locale.US, "$%.2f", setup.stop_loss),
                            subValue = String.format(
                                Locale.US,
                                "%+.1f%%",
                                if (setup.current_price > 0) ((setup.stop_loss - setup.current_price) / setup.current_price) * 100 else 0.0
                            ),
                            color = TradingRed
                        )
                    }
                }
            }

            // 52-Week Range Bar (Cleanly centered indicator, no edge clipping)
            if (setup.fifty_two_week_high > setup.fifty_two_week_low && setup.fifty_two_week_low > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                val range = setup.fifty_two_week_high - setup.fifty_two_week_low
                val fraction = ((setup.current_price - setup.fifty_two_week_low) / range).coerceIn(0.0, 1.0).toFloat()

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = String.format(Locale.US, "52W L: $%.2f", setup.fifty_two_week_low),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "52-Week Range",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format(Locale.US, "52W H: $%.2f", setup.fifty_two_week_high),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        // Background track
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fraction)
                                    .background(accentColor.copy(alpha = 0.5f))
                            )
                        }
                        // Indicator dot thumb
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val dotOffset = (maxWidth - 8.dp) * fraction
                            Box(
                                modifier = Modifier
                                    .offset(x = dotOffset)
                                    .size(8.dp)
                                    .background(accentColor, CircleShape)
                                    .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape)
                            )
                        }
                    }
                }
            }

            // Key Support, Resistance & Volume Surge Badge Row
            if (setup.support_level > 0 || setup.resistance_level > 0 || setup.volume_surge_ratio > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (setup.support_level > 0 && setup.resistance_level > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = String.format(Locale.US, "Support: $%.2f", setup.support_level),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TradingGreen
                                )
                                Text(
                                    text = String.format(Locale.US, "Resist: $%.2f", setup.resistance_level),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TradingRed
                                )
                            }
                        }
                    }

                    if (setup.volume_surge_ratio > 0) {
                        val isHighVol = setup.volume_surge_ratio >= 1.2
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isHighVol) TradingGreen.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = if (isHighVol) androidx.compose.foundation.BorderStroke(1.dp, TradingGreen.copy(alpha = 0.35f)) else null
                        ) {
                            Text(
                                text = String.format(Locale.US, "Vol: %.1fx 20D", setup.volume_surge_ratio),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isHighVol) TradingGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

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

            // Indicator Alignment Gauge Row
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${setup.bullish_indicator_count} of ${setup.total_indicator_count} Indicators Bullish (RSI: ${setup.rsi.toInt()} • ${setup.trend})",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(setup.total_indicator_count) { index ->
                        val isBullish = index < setup.bullish_indicator_count
                        Box(
                            modifier = Modifier
                                .size(width = 12.dp, height = 5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (isBullish) TradingGreen else MaterialTheme.colorScheme.surfaceVariant)
                        )
                    }
                }
            }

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
