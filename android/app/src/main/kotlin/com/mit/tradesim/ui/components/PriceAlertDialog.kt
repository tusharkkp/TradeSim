package com.mit.tradesim.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mit.tradesim.core.model.PriceAlert
import java.util.Locale

@Composable
fun PriceAlertDialog(
    symbol: String,
    currentPrice: Double,
    existingAlerts: List<PriceAlert>,
    onDismiss: () -> Unit,
    onCreateAlert: (targetPrice: Double, condition: String) -> Unit,
    onDeleteAlert: (String) -> Unit
) {
    var targetPriceText by remember { mutableStateOf(String.format(Locale.US, "%.2f", currentPrice)) }
    var selectedCondition by remember { mutableStateOf("ABOVE") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = Color(0xFFFFB300),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Price Alert: $symbol", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Current Market Price: $${String.format(Locale.US, "%.2f", currentPrice)}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Condition Toggle (ABOVE vs BELOW)
                Column {
                    Text("Trigger Condition", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCondition == "ABOVE",
                            onClick = { selectedCondition = "ABOVE" },
                            label = { Text("Above (≥)") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = selectedCondition == "BELOW",
                            onClick = { selectedCondition = "BELOW" },
                            label = { Text("Below (≤)") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Target Price Input
                OutlinedTextField(
                    value = targetPriceText,
                    onValueChange = {
                        targetPriceText = it
                        errorText = null
                    },
                    label = { Text("Target Price ($)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = errorText != null,
                    supportingText = errorText?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                    modifier = Modifier.fillMaxWidth()
                )

                // Existing alerts for this symbol
                val symbolAlerts = existingAlerts.filter { it.symbol.equals(symbol, ignoreCase = true) }
                if (symbolAlerts.isNotEmpty()) {
                    Text("Active Alerts (${symbolAlerts.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(symbolAlerts, key = { it.id }) { alert ->
                            Card(
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${alert.condition} $${String.format(Locale.US, "%.2f", alert.target_price)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    IconButton(
                                        onClick = { onDeleteAlert(alert.id) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = targetPriceText.toDoubleOrNull()
                    if (price == null || price <= 0) {
                        errorText = "Enter a valid positive price"
                    } else {
                        onCreateAlert(price, selectedCondition)
                        onDismiss()
                    }
                }
            ) {
                Text("Set Alert")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
