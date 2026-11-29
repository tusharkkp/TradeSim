package com.mit.tradesim.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mit.tradesim.core.model.CandleItem
import com.mit.tradesim.ui.theme.TradingGreen
import com.mit.tradesim.ui.theme.TradingRed
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun InteractiveCandleChart(
    candles: List<CandleItem>,
    isCandleMode: Boolean,
    modifier: Modifier = Modifier
) {
    if (candles.isEmpty()) {
        Box(
            modifier = modifier.fillMaxWidth().height(240.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Loading chart...", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    val activeCandle = selectedIndex?.let { candles.getOrNull(it) } ?: candles.lastOrNull()

    val minPrice = candles.minOf { it.low }
    val maxPrice = candles.maxOf { it.high }
    val priceRange = if (maxPrice - minPrice > 0) maxPrice - minPrice else 1.0

    val maxVol = candles.maxOf { it.volume }.coerceAtLeast(1L).toDouble()

    Column(modifier = modifier.fillMaxWidth()) {
        // Scrubber / Header info
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            activeCandle?.let { c ->
                val isBull = c.close >= c.open
                val candleColor = if (isBull) TradingGreen else TradingRed
                val diff = c.close - c.open
                val diffPct = (diff / c.open) * 100

                Column {
                    Text(
                        text = String.format(Locale.US, "$%.2f", c.close),
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = candleColor
                    )
                    val diffSign = if (diff >= 0) "+$" else "-$"
                    Text(
                        text = "${diffSign}${String.format(Locale.US, "%.2f", Math.abs(diff))} (${String.format(Locale.US, "%+.2f", diffPct)}%)",
                        fontSize = 12.sp,
                        color = candleColor
                    )
                }

                val dateStr = remember(c.timestamp) {
                    SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(c.timestamp * 1000))
                }
                Column(horizontalAlignment = Alignment.End) {
                    val label = if (selectedIndex != null) "Selected Candle" else "Latest Candle Close"
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selectedIndex != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = dateStr,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Canvas Chart
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .pointerInput(candles) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val slotWidth = size.width / candles.size
                            val index = (offset.x / slotWidth).toInt().coerceIn(0, candles.lastIndex)
                            selectedIndex = index
                        },
                        onDragEnd = { selectedIndex = null },
                        onDragCancel = { selectedIndex = null },
                        onDrag = { change, _ ->
                            change.consume()
                            val slotWidth = size.width / candles.size
                            val index = (change.position.x / slotWidth).toInt().coerceIn(0, candles.lastIndex)
                            selectedIndex = index
                        }
                    )
                }
                .pointerInput(candles) {
                    detectTapGestures(
                        onPress = { offset ->
                            val slotWidth = size.width / candles.size
                            val index = (offset.x / slotWidth).toInt().coerceIn(0, candles.lastIndex)
                            selectedIndex = index
                            tryAwaitRelease()
                            selectedIndex = null
                        }
                    )
                }
        ) {
            val w = size.width
            val h = size.height * 0.75f // reserve lower 25% for volume bars
            val volHeight = size.height * 0.22f
            val count = candles.size
            val candleSlotWidth = w / count
            val candleBodyWidth = (candleSlotWidth * 0.65f).coerceAtLeast(2f)

            fun getY(price: Double): Float {
                val norm = (price - minPrice) / priceRange
                return (h - (norm * h)).toFloat()
            }

            if (isCandleMode) {
                // Draw Candlesticks
                candles.forEachIndexed { i, c ->
                    val cx = (i * candleSlotWidth) + (candleSlotWidth / 2)
                    val isBull = c.close >= c.open
                    val color = if (isBull) TradingGreen else TradingRed

                    val highY = getY(c.high)
                    val lowY = getY(c.low)
                    val openY = getY(c.open)
                    val closeY = getY(c.close)

                    // Draw Wick line
                    drawLine(
                        color = color,
                        start = Offset(cx, highY),
                        end = Offset(cx, lowY),
                        strokeWidth = 1.5.dp.toPx()
                    )

                    // Draw Body box
                    val topY = minOf(openY, closeY)
                    val bodyHeight = maxOf(Math.abs(openY - closeY), 2f)
                    drawRect(
                        color = color,
                        topLeft = Offset(cx - (candleBodyWidth / 2), topY),
                        size = Size(candleBodyWidth, bodyHeight)
                    )

                    // Draw Volume bar
                    val vRatio = (c.volume.toDouble() / maxVol).toFloat()
                    val vBarH = vRatio * volHeight
                    drawRect(
                        color = color.copy(alpha = 0.25f),
                        topLeft = Offset(cx - (candleBodyWidth / 2), size.height - vBarH),
                        size = Size(candleBodyWidth, vBarH)
                    )
                }
            } else {
                // Draw Line Chart with Gradient Fill
                val linePath = Path()
                val fillPath = Path()

                candles.forEachIndexed { i, c ->
                    val x = (i * candleSlotWidth) + (candleSlotWidth / 2)
                    val y = getY(c.close)
                    if (i == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, h)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(w, h)
                fillPath.close()

                val isOverallBull = (candles.lastOrNull()?.close ?: 0.0) >= (candles.firstOrNull()?.open ?: 0.0)
                val strokeColor = if (isOverallBull) TradingGreen else TradingRed

                // Draw gradient under line
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(strokeColor.copy(alpha = 0.35f), strokeColor.copy(alpha = 0.0f)),
                        startY = 0f,
                        endY = h
                    )
                )

                // Draw line
                drawPath(
                    path = linePath,
                    color = strokeColor,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Draw Crosshair Scrubber line if touching
            selectedIndex?.let { idx ->
                val x = (idx * candleSlotWidth) + (candleSlotWidth / 2)
                drawLine(
                    color = Color.White.copy(alpha = 0.5f),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
    }
}
