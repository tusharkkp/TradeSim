package com.mit.tradesim.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mit.tradesim.ui.theme.TradingGreen
import com.mit.tradesim.ui.theme.TradingRed
import java.util.Locale

@Composable
fun StockPriceBadge(
    price: Double,
    changePercent: Double,
    changeAmount: Double? = null,
    modifier: Modifier = Modifier
) {
    val isPositive = changePercent >= 0
    val trendColor = if (isPositive) TradingGreen else TradingRed

    var flashTrigger by remember { mutableStateOf(false) }
    var prevPrice by remember { mutableDoubleStateOf(price) }

    LaunchedEffect(price) {
        if (price != prevPrice) {
            prevPrice = price
            flashTrigger = true
        }
    }

    val animatedBg by animateColorAsState(
        targetValue = if (flashTrigger) trendColor.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = tween(durationMillis = 350),
        finishedListener = { flashTrigger = false },
        label = "priceFlash"
    )

    Column(
        horizontalAlignment = Alignment.End,
        modifier = modifier
            .background(animatedBg, RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Text(
            text = String.format(Locale.US, "$%.2f", price),
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
        Spacer(modifier = Modifier.height(2.dp))
        val prefix = if (isPositive) "+" else ""
        val changeStr = if (changeAmount != null) {
            String.format(Locale.US, "%s%.2f (%s%.2f%%)", prefix, changeAmount, prefix, changePercent)
        } else {
            String.format(Locale.US, "%s%.2f%%", prefix, changePercent)
        }
        Text(
            text = changeStr,
            color = trendColor,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp
        )
    }
}
