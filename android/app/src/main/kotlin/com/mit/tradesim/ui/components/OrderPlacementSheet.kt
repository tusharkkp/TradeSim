package com.mit.tradesim.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mit.tradesim.core.model.StockQuote
import com.mit.tradesim.ui.theme.TradingGreen
import com.mit.tradesim.ui.theme.TradingRed
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderPlacementSheet(
    quote: StockQuote,
    availableCash: Double,
    currentSharesOwned: Double,
    onDismiss: () -> Unit,
    onConfirmOrder: (side: String, orderType: String, quantity: Double, targetPrice: Double?) -> Unit
) {
    var side by remember { mutableStateOf("BUY") }
    var orderType by remember { mutableStateOf("MARKET") } // MARKET, LIMIT, STOP_LOSS
    var quantityText by remember { mutableStateOf("1") }
    var targetPriceText by remember { mutableStateOf(String.format(Locale.US, "%.2f", quote.price)) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val quantity = quantityText.toDoubleOrNull() ?: 0.0
    val targetPrice = if (orderType != "MARKET") targetPriceText.toDoubleOrNull() else null
    val effectivePrice = targetPrice ?: quote.price
    val totalCost = quantity * effectivePrice
    val isBuy = side == "BUY"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = quote.symbol,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp
                    )
                    Text(
                        text = String.format(Locale.US, "Market Price: $%.2f", quote.price),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }

                StockPriceBadge(price = quote.price, changePercent = quote.change_percent)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Buy / Sell Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { side = "BUY"; errorMessage = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isBuy) TradingGreen else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (isBuy) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("BUY", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { side = "SELL"; errorMessage = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (!isBuy) TradingRed else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (!isBuy) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("SELL", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Order Type Selector (Market, Limit, Stop Loss)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("MARKET", "LIMIT", "STOP_LOSS").forEach { type ->
                    FilterChip(
                        selected = orderType == type,
                        onClick = { orderType = type; errorMessage = null },
                        label = { Text(if (type == "STOP_LOSS") "Stop Loss" else type.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            // Target Price input if Limit or Stop Loss
            if (orderType != "MARKET") {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = targetPriceText,
                    onValueChange = {
                        targetPriceText = it
                        errorMessage = null
                    },
                    label = { Text(if (orderType == "LIMIT") "Limit Target Price ($)" else "Stop Trigger Price ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Shares Quantity Input
            OutlinedTextField(
                value = quantityText,
                onValueChange = {
                    quantityText = it
                    errorMessage = null
                },
                label = { Text("Number of Shares") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Quick quantity chips
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1, 5, 10, 25, 100).forEach { qty ->
                    FilterChip(
                        selected = quantityText == qty.toString(),
                        onClick = { quantityText = qty.toString() },
                        label = { Text("$qty") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Order summary card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Estimated Total:")
                        Text(
                            text = String.format(Locale.US, "$%.2f", totalCost),
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = if (isBuy) TradingGreen else TradingRed
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Available Cash:")
                        Text(String.format(Locale.US, "$%.2f", availableCash))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Shares Owned:")
                        Text(String.format(Locale.US, "%.4f", currentSharesOwned))
                    }
                }
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMessage ?: "",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Submit Button
            Button(
                onClick = {
                    if (quantity <= 0) {
                        errorMessage = "Please enter a valid quantity"
                        return@Button
                    }
                    if (orderType != "MARKET" && (targetPrice == null || targetPrice <= 0)) {
                        errorMessage = "Please enter a valid target price"
                        return@Button
                    }
                    if (isBuy && totalCost > availableCash) {
                        errorMessage = "Insufficient cash balance"
                        return@Button
                    }
                    if (!isBuy && quantity > currentSharesOwned) {
                        errorMessage = "You only own ${String.format(Locale.US, "%.4f", currentSharesOwned)} shares"
                        return@Button
                    }
                    onConfirmOrder(side, orderType, quantity, targetPrice)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isBuy) TradingGreen else TradingRed
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = "Confirm $side Order",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }
    }
}
