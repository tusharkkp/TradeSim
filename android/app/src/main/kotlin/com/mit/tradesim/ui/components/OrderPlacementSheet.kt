package com.mit.tradesim.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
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
    initialSide: String = "BUY",
    onDismiss: () -> Unit,
    onConfirmOrder: (side: String, orderType: String, quantity: Double, targetPrice: Double?) -> Unit
) {
    var side by remember { mutableStateOf(initialSide) }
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
            // Header (Zerodha / Groww clean format)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = quote.symbol,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "NSE/NASDAQ",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = String.format(Locale.US, "Market Price: $%.2f", quote.price),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }

                StockPriceBadge(
                    price = quote.price,
                    changePercent = quote.change_percent,
                    changeAmount = quote.change
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Buy / Sell Selector (Groww green for Buy, Zerodha/Groww red for Sell)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { side = "BUY"; errorMessage = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isBuy) TradingGreen else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (isBuy) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(42.dp)
                ) {
                    Text("BUY", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }

                Button(
                    onClick = { side = "SELL"; errorMessage = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (!isBuy) TradingRed else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (!isBuy) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(42.dp)
                ) {
                    Text("SELL", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Order Type Selector (Market, Limit, Stop Loss)
            Text("Order Type", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("MARKET", "LIMIT", "STOP_LOSS").forEach { type ->
                    val displayName = when (type) {
                        "MARKET" -> "Market"
                        "LIMIT" -> "Limit"
                        "STOP_LOSS" -> "Stop Loss"
                        else -> type
                    }
                    FilterChip(
                        selected = orderType == type,
                        onClick = { orderType = type; errorMessage = null },
                        label = { Text(displayName, fontSize = 13.sp) },
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }

            // Target Price input if Limit or Stop Loss
            if (orderType != "MARKET") {
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = targetPriceText,
                    onValueChange = {
                        targetPriceText = it
                        errorMessage = null
                    },
                    label = { Text(if (orderType == "LIMIT") "Limit Price ($)" else "Trigger Price ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Shares Quantity Input with Stepper Controls
            Text("Quantity (Shares)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedIconButton(
                    onClick = {
                        val currentVal = quantityText.toDoubleOrNull() ?: 1.0
                        if (currentVal > 1) {
                            quantityText = (currentVal - 1).toInt().toString()
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Decrease")
                }

                OutlinedTextField(
                    value = quantityText,
                    onValueChange = {
                        quantityText = it
                        errorMessage = null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )

                OutlinedIconButton(
                    onClick = {
                        val currentVal = quantityText.toDoubleOrNull() ?: 0.0
                        quantityText = (currentVal + 1).toInt().toString()
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Increase")
                }
            }

            // Quick quantity chips (+1, +5, +10, +25, Max)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1, 5, 10, 25).forEach { qty ->
                    FilterChip(
                        selected = quantityText == qty.toString(),
                        onClick = { quantityText = qty.toString() },
                        label = { Text("+$qty", fontSize = 12.sp) }
                    )
                }

                FilterChip(
                    selected = false,
                    onClick = {
                        if (isBuy) {
                            val maxShares = (availableCash / effectivePrice).toInt().coerceAtLeast(1)
                            quantityText = maxShares.toString()
                        } else {
                            quantityText = String.format(Locale.US, "%.0f", currentSharesOwned)
                        }
                    },
                    label = { Text("Max", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Order summary card (Zerodha / Groww Margin format)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Required Margin", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Text(
                            text = String.format(Locale.US, "$%.2f", totalCost),
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = if (isBuy) TradingGreen else TradingRed
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Available Balance", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Text(
                            text = String.format(Locale.US, "$%,.2f", availableCash),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Shares in Portfolio", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Text(
                            text = String.format(Locale.US, "%.4f", currentSharesOwned),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMessage ?: "",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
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
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = if (isBuy) "Place Buy Order" else "Place Sell Order",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }
    }
}
