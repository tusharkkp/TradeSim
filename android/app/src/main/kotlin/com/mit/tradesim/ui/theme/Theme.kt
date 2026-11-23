package com.mit.tradesim.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = NeonMintGreen,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF00381C),
    onPrimaryContainer = NeonMintGreen,
    secondary = NeonMintGreen,
    onSecondary = Color.Black,
    secondaryContainer = NeonMintGreenLight,
    onSecondaryContainer = NeonMintGreen,
    tertiary = TradingCoralRed,
    onTertiary = Color.White,
    tertiaryContainer = TradingCoralRedLight,
    onTertiaryContainer = TradingCoralRed,
    background = OledBlack,
    onBackground = OledWhite,
    surface = DarkSurfaceOled,
    onSurface = OledWhite,
    surfaceVariant = DarkCardOled,
    onSurfaceVariant = MutedTextOled,
    outline = DarkBorderOled,
    outlineVariant = DarkBorderSubtleOled
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF00875A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD4EEDD),
    onPrimaryContainer = Color(0xFF005236),
    secondary = Color(0xFF00875A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3F7EE),
    onSecondaryContainer = Color(0xFF006644),
    tertiary = Color(0xFFD32F2F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEBEE),
    onTertiaryContainer = Color(0xFFB71C1C),
    background = Color(0xFFF6F8FA),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEDF2F7),
    onSurfaceVariant = Color(0xFF64748B),
    outline = Color(0xFFE2E8F0),
    outlineVariant = Color(0xFFCBD5E1)
)

@Composable
fun TradeSimTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
