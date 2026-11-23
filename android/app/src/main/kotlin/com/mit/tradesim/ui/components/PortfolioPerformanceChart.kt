package com.mit.tradesim.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mit.tradesim.core.model.PortfolioHistoryPoint
import com.mit.tradesim.ui.theme.TradingGreen
import com.mit.tradesim.ui.theme.TradingRed
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun PortfolioPerformanceChart(
    points: List<PortfolioHistoryPoint>,
    selectedTimeframe: String,
    onTimeframeSelected: (String) -> Unit,
    currentEquity: Double,
    currentPnl: Double,
    currentPnlPercent: Double,
    modifier: Modifier = Modifier
) {
    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    val hasHoldings = currentEquity > 0.0 || points.any { it.equity_value > 0.0 }
    val activePoint = selectedIndex?.let { points.getOrNull(it) }

    val isPositiveOverall = if (activePoint != null) activePoint.pnl >= 0 else currentPnl >= 0
    val trendColor = if (isPositiveOverall) TradingGreen else TradingRed

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header / Live Scrubber Display
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (activePoint != null) "Historical Holdings" else "Holdings Performance",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val displayValue = activePoint?.equity_value ?: currentEquity
                    Text(
                        text = String.format(Locale.US, "$%,.2f", displayValue),
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    val pnl = activePoint?.pnl ?: currentPnl
                    val pnlPct = activePoint?.pnl_percent ?: currentPnlPercent
                    val prefix = if (pnl >= 0) "+" else ""
                    val pColor = if (pnl >= 0) TradingGreen else TradingRed

                    Surface(
                        color = pColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, " %s$%,.2f (%s%.2f%%) ", prefix, pnl, prefix, pnlPct),
                            color = pColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }

                    if (activePoint != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        val dateStr = remember(activePoint.timestamp) {
                            SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(activePoint.timestamp * 1000))
                        }
                        Text(
                            text = dateStr,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Canvas Chart Area
            if (!hasHoldings || points.isEmpty() || points.all { it.equity_value <= 0.0 }) {
                // Empty state when user hasn't bought any stocks yet
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Canvas(modifier = Modifier.fillMaxWidth().height(40.dp)) {
                            val w = size.width
                            val h = size.height * 0.5f
                            drawLine(
                                color = Color.Gray.copy(alpha = 0.35f),
                                start = Offset(0f, h),
                                end = Offset(w, h),
                                strokeWidth = 2.dp.toPx()
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No stock holdings yet",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Buy stocks from the Market to track your portfolio curve.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val minVal = points.minOf { it.equity_value }
                val maxVal = points.maxOf { it.equity_value }
                val valRange = (maxVal - minVal).coerceAtLeast(1.0)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .pointerInput(points) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val slotWidth = size.width / points.size
                                    val index = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                                    selectedIndex = index
                                },
                                onDragEnd = { selectedIndex = null },
                                onDragCancel = { selectedIndex = null },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val slotWidth = size.width / points.size
                                    val index = (change.position.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                                    selectedIndex = index
                                }
                            )
                        }
                        .pointerInput(points) {
                            detectTapGestures(
                                onPress = { offset ->
                                    val slotWidth = size.width / points.size
                                    val index = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                                    selectedIndex = index
                                    tryAwaitRelease()
                                    selectedIndex = null
                                }
                            )
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    val n = points.size

                    fun getPointOffset(index: Int): Offset {
                        val x = (index.toFloat() / (n - 1).coerceAtLeast(1)) * w
                        val norm = (points[index].equity_value - minVal) / valRange
                        // Add 10% padding top and bottom so line doesn't hit edge
                        val y = (h * 0.9f) - (norm.toFloat() * (h * 0.8f))
                        return Offset(x, y)
                    }

                    // Build line and fill paths
                    val linePath = Path()
                    val fillPath = Path()

                    val start = getPointOffset(0)
                    linePath.moveTo(start.x, start.y)
                    fillPath.moveTo(start.x, h)
                    fillPath.lineTo(start.x, start.y)

                    for (i in 1 until n) {
                        val prev = getPointOffset(i - 1)
                        val curr = getPointOffset(i)
                        val midX = (prev.x + curr.x) / 2f
                        linePath.cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        fillPath.cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }

                    val last = getPointOffset(n - 1)
                    fillPath.lineTo(last.x, h)
                    fillPath.close()

                    // Draw gradient under curve
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                trendColor.copy(alpha = 0.28f),
                                trendColor.copy(alpha = 0.04f),
                                Color.Transparent
                            )
                        )
                    )

                    // Draw smooth line
                    drawPath(
                        path = linePath,
                        color = trendColor,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Draw crosshair if scrubber active
                    selectedIndex?.let { idx ->
                        val pt = getPointOffset(idx)
                        // Vertical dashed line
                        drawLine(
                            color = Color.White.copy(alpha = 0.4f),
                            start = Offset(pt.x, 0f),
                            end = Offset(pt.x, h),
                            strokeWidth = 1.dp.toPx()
                        )
                        // Outer glowing circle
                        drawCircle(
                            color = trendColor.copy(alpha = 0.35f),
                            radius = 7.dp.toPx(),
                            center = pt
                        )
                        // Inner solid circle
                        drawCircle(
                            color = trendColor,
                            radius = 4.dp.toPx(),
                            center = pt
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Timeframe Segmented Chips (1D, 1W, 1M, 1Y, ALL)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("1D", "1W", "1M", "1Y", "ALL").forEach { tf ->
                    FilterChip(
                        selected = selectedTimeframe == tf,
                        onClick = { onTimeframeSelected(tf) },
                        label = { Text(tf, fontWeight = FontWeight.SemiBold, fontSize = 12.sp) },
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }
        }
    }
}
