package com.mit.tradesim.ui.orders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mit.tradesim.core.data.TradeSimRepository
import com.mit.tradesim.ui.components.CompanyLogo
import com.mit.tradesim.ui.theme.TradingGreen
import com.mit.tradesim.ui.theme.TradingRed
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(
    repository: TradeSimRepository,
    modifier: Modifier = Modifier
) {
    val orders by repository.orders.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedFilter by remember { mutableStateOf("ALL") }

    LaunchedEffect(Unit) {
        repository.refreshOrders()
    }

    val filteredOrders = remember(orders, selectedFilter) {
        when (selectedFilter) {
            "FILLED" -> orders.filter { it.status == "FILLED" }
            "PENDING" -> orders.filter { it.status == "PENDING" }
            "CANCELLED" -> orders.filter { it.status == "CANCELLED" }
            else -> orders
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
                title = { Text("Order Book & History", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { scope.launch { repository.refreshOrders() } }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Orders")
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
        ) {
            // Filter Tabs (Slidable horizontally so Cancelled never wraps)
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filterList = listOf(
                    "ALL" to "All (${orders.size})",
                    "FILLED" to "Executed",
                    "PENDING" to "Open",
                    "CANCELLED" to "Cancelled"
                )
                items(filterList) { (filterKey, label) ->
                    FilterChip(
                        selected = selectedFilter == filterKey,
                        onClick = { selectedFilter = filterKey },
                        label = { Text(label, fontSize = 13.sp) },
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }

            if (filteredOrders.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (orders.isEmpty()) {
                            "No orders placed yet.\nYour executed & pending trades will appear here."
                        } else {
                            "No $selectedFilter orders found."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 88.dp)
                ) {
                    items(filteredOrders, key = { it.id }) { order ->
                        val isBuy = order.side == "BUY"
                        val sideColor = if (isBuy) TradingGreen else TradingRed
                        val isPending = order.status == "PENDING"
                        val isFilled = order.status == "FILLED"
                        val isCancelled = order.status == "CANCELLED"

                        val statusColor = when {
                            isFilled -> TradingGreen
                            isPending -> Color(0xFFFFA000) // Amber
                            isCancelled -> Color.Gray
                            else -> TradingRed
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CompanyLogo(symbol = order.symbol, size = 32.dp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = order.symbol,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 17.sp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        // Side badge
                                        Box(
                                            modifier = Modifier
                                                .background(sideColor.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = order.side,
                                                color = sideColor,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        // Type badge (Market, Limit, Stop Loss)
                                        Box(
                                            modifier = Modifier
                                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = when (order.order_type) {
                                                    "STOP_LOSS" -> "STOP"
                                                    else -> order.order_type
                                                },
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }

                                    // Status badge
                                    Box(
                                        modifier = Modifier
                                            .background(statusColor.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = order.status,
                                            color = statusColor,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "${String.format(Locale.US, "%.4f", order.quantity)} shares",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        if (order.target_price != null) {
                                            Text(
                                                text = "Target Price: $${String.format(Locale.US, "%.2f", order.target_price)}",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 12.sp
                                            )
                                        }
                                        if (order.executed_price != null) {
                                            Text(
                                                text = "Executed @ $${String.format(Locale.US, "%.2f", order.executed_price)}",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }

                                    if (isPending) {
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    val res = repository.cancelOrder(order.id)
                                                    if (res.isSuccess) {
                                                        snackbarHostState.showSnackbar("Order cancelled")
                                                    } else {
                                                        snackbarHostState.showSnackbar("Failed to cancel: ${res.exceptionOrNull()?.message ?: "Error"}")
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TradingRed),
                                            shape = RoundedCornerShape(6.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                            modifier = Modifier.height(32.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Cancel", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }
                                    } else {
                                        val totalVal = (order.executed_price ?: order.target_price ?: 0.0) * order.quantity
                                        Text(
                                            text = String.format(Locale.US, "$%,.2f", totalVal),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
