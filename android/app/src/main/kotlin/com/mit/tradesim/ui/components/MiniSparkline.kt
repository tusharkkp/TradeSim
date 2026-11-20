package com.mit.tradesim.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.mit.tradesim.ui.theme.TradingGreen
import com.mit.tradesim.ui.theme.TradingRed

@Composable
fun MiniSparkline(
    isPositive: Boolean,
    modifier: Modifier = Modifier
        .width(60.dp)
        .height(28.dp)
) {
    val lineColor = if (isPositive) TradingGreen else TradingRed

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val path = Path().apply {
            if (isPositive) {
                moveTo(0f, h * 0.8f)
                cubicTo(w * 0.25f, h * 0.65f, w * 0.5f, h * 0.7f, w * 0.75f, h * 0.3f)
                lineTo(w, h * 0.15f)
            } else {
                moveTo(0f, h * 0.2f)
                cubicTo(w * 0.25f, h * 0.35f, w * 0.5f, h * 0.3f, w * 0.75f, h * 0.7f)
                lineTo(w, h * 0.85f)
            }
        }

        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
