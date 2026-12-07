package com.example.moneymanager.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF26A69A),
    onPrimary = Color(0xFF00251F),
    primaryContainer = Color(0xFF0D3B32),
    onPrimaryContainer = Color(0xFF80CBC4),
    secondary = Color(0xFF4DB6AC),
    onSecondary = Color(0xFF00201C),
    secondaryContainer = Color(0xFF143531),
    onSecondaryContainer = Color(0xFFA7FFEB),
    tertiary = Color(0xFF80CBC4),
    background = Color(0xFF0D1110),
    onBackground = Color(0xFFE8ECEB),
    surface = Color(0xFF161B1A),
    onSurface = Color(0xFFE8ECEB),
    surfaceVariant = Color(0xFF1F2624),
    onSurfaceVariant = Color(0xFF9AA7A4),
    surfaceContainerLowest = Color(0xFF0A0D0C),
    surfaceContainerLow = Color(0xFF131817),
    surfaceContainer = Color(0xFF1A201E),
    surfaceContainerHigh = Color(0xFF212926),
    surfaceContainerHighest = Color(0xFF2A3431),
    outline = Color(0xFF394440),
    outlineVariant = Color(0xFF252D2A),
    error = Color(0xFFEF5350),
    onError = Color(0xFF3B0909),
    errorContainer = Color(0xFF441818),
    onErrorContainer = Color(0xFFFFB4AB)
)

private val LightColorScheme = lightColorScheme(
    primary = MediumGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2F1),
    onPrimaryContainer = DarkGreen,
    secondary = LightGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F7FA),
    onSecondaryContainer = DarkGreen,
    tertiary = DarkGreen,
    background = BackgroundGray,
    onBackground = TextPrimary,
    surface = Color.White,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFFF6F8FA),
    onSurfaceVariant = TextGray,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8F9FA),
    surfaceContainer = Color(0xFFF3F5F7),
    surfaceContainerHigh = Color(0xFFE9ECEF),
    surfaceContainerHighest = Color(0xFFE0E5E9),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE6ECEA),
    error = Error,
    onError = Color.White,
    errorContainer = LightRed,
    onErrorContainer = Color(0xFFB71C1C)
)

@Immutable
data class ExtendedColors(
    val isDark: Boolean,
    val headerBackground: Color,
    val subtleSurface: Color,
    val subtleBorder: Color,
    val divider: Color,
    val incomeColor: Color,
    val incomeContainer: Color,
    val expenseColor: Color,
    val expenseContainer: Color,
    val warningColor: Color,
    val warningContainer: Color,
    val infoContainer: Color,
    val infoContent: Color,
    val neutralChipBg: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

private val LightExtendedColors = ExtendedColors(
    isDark = false,
    headerBackground = MediumGreen,
    subtleSurface = Color(0xFFF8F9FA),
    subtleBorder = Color(0xFFE6ECEA),
    divider = Color(0xFFECEFF1),
    incomeColor = Color(0xFF4CAF50),
    incomeContainer = Color(0xFFE8F5E9),
    expenseColor = Color(0xFFF44336),
    expenseContainer = Color(0xFFFFEBEE),
    warningColor = Color(0xFFF57F17),
    warningContainer = Color(0xFFFFF8E1),
    infoContainer = Color(0xFFE0F7FA),
    infoContent = Color(0xFF00838F),
    neutralChipBg = Color(0xFFF5F7F8),
    textPrimary = TextPrimary,
    textSecondary = TextGray
)

private val DarkExtendedColors = ExtendedColors(
    isDark = true,
    headerBackground = Color(0xFF0B3D34),
    subtleSurface = Color(0xFF1D2422),
    subtleBorder = Color(0xFF2A3330),
    divider = Color(0xFF262E2B),
    incomeColor = Color(0xFF66BB6A),
    incomeContainer = Color(0xFF143322),
    expenseColor = Color(0xFFEF5350),
    expenseContainer = Color(0xFF38191B),
    warningColor = Color(0xFFFFB74D),
    warningContainer = Color(0xFF332814),
    infoContainer = Color(0xFF123036),
    infoContent = Color(0xFF4DD0E1),
    neutralChipBg = Color(0xFF222A27),
    textPrimary = Color(0xFFE8ECEB),
    textSecondary = Color(0xFF9AA7A4)
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

object MoneyTheme {
    val colors: ExtendedColors
        @Composable
        get() = LocalExtendedColors.current
}

@Composable
fun MoneyManagerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    customAccentColor: Color? = null,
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

    val resolvedAccent = if (customAccentColor != null && darkTheme) {
        lerp(customAccentColor, Color.White, 0.2f)
    } else {
        customAccentColor
    }

    val finalColorScheme = if (resolvedAccent != null) {
        colorScheme.copy(
            primary = resolvedAccent,
            primaryContainer = resolvedAccent.copy(alpha = if (darkTheme) 0.24f else 0.16f),
            onPrimaryContainer = resolvedAccent
        )
    } else {
        colorScheme
    }

    val baseExtended = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val extendedColors = if (customAccentColor != null) {
        baseExtended.copy(
            headerBackground = if (darkTheme) lerp(customAccentColor, Color.Black, 0.45f) else customAccentColor
        )
    } else {
        baseExtended
    }

    CompositionLocalProvider(LocalExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = finalColorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content
        )
    }
}
