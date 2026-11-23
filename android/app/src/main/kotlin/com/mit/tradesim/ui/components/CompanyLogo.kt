package com.mit.tradesim.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

@Composable
fun CompanyLogo(
    symbol: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val upper = symbol.uppercase().trim()

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        when (upper) {
            "AAPL" -> AppleLogo(size)
            "TSLA" -> TeslaLogo(size)
            "NVDA" -> NvidiaLogo(size)
            "MSFT" -> MicrosoftLogo(size)
            "GOOGL", "GOOG" -> GoogleLogo(size)
            "AMZN" -> AmazonLogo(size)
            "META" -> MetaLogo(size)
            "NFLX" -> NetflixLogo(size)
            "AMD" -> AmdLogo(size)
            "COIN" -> CoinbaseLogo(size)
            "SPOT" -> SpotifyLogo(size)
            "MA" -> MastercardLogo(size)
            else -> GenericStockLogo(upper, size)
        }
    }
}

@Composable
private fun AppleLogo(size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(Color(0xFF1E2024)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.52f)) {
            val w = this.size.width
            val h = this.size.height

            // Apple body silhouette
            val path = Path().apply {
                moveTo(w * 0.5f, h * 0.22f)
                cubicTo(w * 0.35f, h * 0.18f, w * 0.15f, h * 0.32f, w * 0.15f, h * 0.58f)
                cubicTo(w * 0.15f, h * 0.85f, w * 0.4f, h * 0.98f, w * 0.5f, h * 0.95f)
                cubicTo(w * 0.6f, h * 0.98f, w * 0.85f, h * 0.85f, w * 0.85f, h * 0.58f)
                cubicTo(w * 0.85f, h * 0.32f, w * 0.65f, h * 0.18f, w * 0.5f, h * 0.22f)
                close()
            }
            drawPath(path, color = Color.White)

            // Leaf
            val leafPath = Path().apply {
                moveTo(w * 0.5f, h * 0.18f)
                cubicTo(w * 0.52f, h * 0.05f, w * 0.68f, 0f, w * 0.68f, 0f)
                cubicTo(w * 0.68f, 0f, w * 0.62f, h * 0.15f, w * 0.5f, h * 0.18f)
                close()
            }
            drawPath(leafPath, color = Color.White)
        }
    }
}

@Composable
private fun TeslaLogo(size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(Color(0xFFE82127)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.55f)) {
            val w = this.size.width
            val h = this.size.height

            // Top curved bar of T
            val topBar = Path().apply {
                moveTo(0f, h * 0.18f)
                quadraticTo(w * 0.5f, h * 0.05f, w, h * 0.18f)
                lineTo(w * 0.9f, h * 0.28f)
                quadraticTo(w * 0.5f, h * 0.18f, w * 0.1f, h * 0.28f)
                close()
            }
            drawPath(topBar, color = Color.White)

            // Center stem of T
            val stem = Path().apply {
                moveTo(w * 0.38f, h * 0.34f)
                lineTo(w * 0.62f, h * 0.34f)
                lineTo(w * 0.54f, h * 0.95f)
                lineTo(w * 0.46f, h * 0.95f)
                close()
            }
            drawPath(stem, color = Color.White)
        }
    }
}

@Composable
private fun NvidiaLogo(size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(Color(0xFF76B900)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.55f)) {
            val w = this.size.width
            val h = this.size.height

            drawArc(
                color = Color.White,
                startAngle = 135f,
                sweepAngle = 230f,
                useCenter = false,
                topLeft = Offset(w * 0.1f, h * 0.1f),
                size = Size(w * 0.8f, h * 0.8f),
                style = Stroke(width = w * 0.18f)
            )
            drawCircle(
                color = Color.White,
                radius = w * 0.14f,
                center = Offset(w * 0.5f, h * 0.5f)
            )
        }
    }
}

@Composable
private fun MicrosoftLogo(size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(Color(0xFF222428)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.5f)) {
            val w = this.size.width
            val gap = w * 0.1f
            val s = (w - gap) / 2f

            // Red (top-left)
            drawRect(Color(0xFFF25022), topLeft = Offset(0f, 0f), size = Size(s, s))
            // Green (top-right)
            drawRect(Color(0xFF7FBA00), topLeft = Offset(s + gap, 0f), size = Size(s, s))
            // Blue (bottom-left)
            drawRect(Color(0xFF00A4EF), topLeft = Offset(0f, s + gap), size = Size(s, s))
            // Yellow (bottom-right)
            drawRect(Color(0xFFFFB900), topLeft = Offset(s + gap, s + gap), size = Size(s, s))
        }
    }
}

@Composable
private fun GoogleLogo(size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(Color(0xFF1E2026)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.52f)) {
            val w = this.size.width
            val h = this.size.height
            val strokeW = w * 0.22f

            // Blue arc (Right)
            drawArc(
                color = Color(0xFF4285F4),
                startAngle = -45f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(strokeW / 2, strokeW / 2),
                size = Size(w - strokeW, h - strokeW),
                style = Stroke(width = strokeW)
            )
            // Green arc (Bottom)
            drawArc(
                color = Color(0xFF34A853),
                startAngle = 45f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(strokeW / 2, strokeW / 2),
                size = Size(w - strokeW, h - strokeW),
                style = Stroke(width = strokeW)
            )
            // Yellow arc (Left)
            drawArc(
                color = Color(0xFFFBBC05),
                startAngle = 135f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(strokeW / 2, strokeW / 2),
                size = Size(w - strokeW, h - strokeW),
                style = Stroke(width = strokeW)
            )
            // Red arc (Top)
            drawArc(
                color = Color(0xFFEA4335),
                startAngle = 225f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(strokeW / 2, strokeW / 2),
                size = Size(w - strokeW, h - strokeW),
                style = Stroke(width = strokeW)
            )
            // Center horizontal bar (Blue)
            drawRect(
                color = Color(0xFF4285F4),
                topLeft = Offset(w * 0.45f, h * 0.42f),
                size = Size(w * 0.48f, strokeW * 0.85f)
            )
        }
    }
}

@Composable
private fun AmazonLogo(size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(Color(0xFF131921)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.6f)) {
            val w = this.size.width
            val h = this.size.height

            // Amazon curved orange smile
            val smile = Path().apply {
                moveTo(w * 0.15f, h * 0.65f)
                quadraticTo(w * 0.5f, h * 0.95f, w * 0.85f, h * 0.68f)
            }
            drawPath(
                path = smile,
                color = Color(0xFFFF9900),
                style = Stroke(width = w * 0.12f)
            )

            // Arrow head
            val arrow = Path().apply {
                moveTo(w * 0.78f, h * 0.62f)
                lineTo(w * 0.92f, h * 0.66f)
                lineTo(w * 0.85f, h * 0.78f)
                close()
            }
            drawPath(arrow, color = Color(0xFFFF9900), style = Fill)
        }
    }
}

@Composable
private fun MetaLogo(size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(Color(0xFF0668E1)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.58f)) {
            val w = this.size.width
            val h = this.size.height

            // Infinity loop shape
            val path = Path().apply {
                moveTo(w * 0.5f, h * 0.5f)
                cubicTo(w * 0.35f, h * 0.2f, 0f, h * 0.25f, 0f, h * 0.5f)
                cubicTo(0f, h * 0.75f, w * 0.35f, h * 0.8f, w * 0.5f, h * 0.5f)
                cubicTo(w * 0.65f, h * 0.2f, w, h * 0.25f, w, h * 0.5f)
                cubicTo(w, h * 0.75f, w * 0.65f, h * 0.8f, w * 0.5f, h * 0.5f)
            }
            drawPath(
                path = path,
                color = Color.White,
                style = Stroke(width = w * 0.14f)
            )
        }
    }
}

@Composable
private fun NetflixLogo(size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(Color(0xFF000000)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "N",
            color = Color(0xFFE50914),
            fontSize = (size.value * 0.65f).sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.SansSerif
        )
    }
}

@Composable
private fun AmdLogo(size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(Color(0xFF1B1E22)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.55f)) {
            val w = this.size.width
            val h = this.size.height

            val arrow = Path().apply {
                moveTo(w * 0.2f, h * 0.5f)
                lineTo(w * 0.7f, h * 0.2f)
                lineTo(w * 0.7f, h * 0.4f)
                lineTo(w * 0.4f, h * 0.5f)
                lineTo(w * 0.7f, h * 0.6f)
                lineTo(w * 0.7f, h * 0.8f)
                close()
            }
            drawPath(arrow, color = Color(0xFF00B050))
        }
    }
}

@Composable
private fun CoinbaseLogo(size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(Color(0xFF0052FF)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.52f)) {
            val w = this.size.width
            val strokeW = w * 0.24f

            drawArc(
                color = Color.White,
                startAngle = 45f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(strokeW / 2, strokeW / 2),
                size = Size(w - strokeW, w - strokeW),
                style = Stroke(width = strokeW)
            )
        }
    }
}

@Composable
private fun SpotifyLogo(size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(Color(0xFF1ED760)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.55f)) {
            val w = this.size.width
            val h = this.size.height

            // 3 soundwave arcs
            for (i in 0..2) {
                val yOffset = h * (0.28f + i * 0.18f)
                val curve = Path().apply {
                    moveTo(w * 0.2f, yOffset)
                    quadraticTo(w * 0.5f, yOffset - h * 0.1f, w * 0.8f, yOffset + h * 0.04f)
                }
                drawPath(
                    path = curve,
                    color = Color.Black,
                    style = Stroke(width = w * 0.1f)
                )
            }
        }
    }
}

@Composable
private fun MastercardLogo(size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(Color(0xFF1E2024)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.6f)) {
            val w = this.size.width
            val h = this.size.height
            val r = w * 0.28f

            // Red circle (Left)
            drawCircle(Color(0xFFEB001B), radius = r, center = Offset(w * 0.38f, h * 0.5f))
            // Yellow circle (Right)
            drawCircle(Color(0xFFF79E1B).copy(alpha = 0.9f), radius = r, center = Offset(w * 0.62f, h * 0.5f))
        }
    }
}

@Composable
private fun GenericStockLogo(symbol: String, size: Dp) {
    val hash = abs(symbol.hashCode())
    val hues = listOf(
        Pair(Color(0xFF2563EB), Color(0xFF1D4ED8)), // Blue
        Pair(Color(0xFF7C3AED), Color(0xFF6D28D9)), // Violet
        Pair(Color(0xFF059669), Color(0xFF047857)), // Emerald
        Pair(Color(0xFFD97706), Color(0xFFB45309)), // Amber
        Pair(Color(0xFFDC2626), Color(0xFFB91C1C)), // Red
        Pair(Color(0xFF0891B2), Color(0xFF0E7490)), // Cyan
        Pair(Color(0xFF4F46E5), Color(0xFF4338CA))  // Indigo
    )
    val colorPair = hues[hash % hues.size]

    val displayText = if (symbol.length >= 2) symbol.take(2) else symbol

    Box(
        modifier = Modifier
            .size(size)
            .background(Brush.linearGradient(listOf(colorPair.first, colorPair.second))),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = displayText,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (size.value * 0.36f).sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = (-0.5).sp
        )
    }
}
