package app.pfm.finance.presentation.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val paperScheme = lightColorScheme(
    primary = LedgerPalette.accent,
    onPrimary = LedgerPalette.onAccent,
    background = LedgerPalette.paperBackground,
    onBackground = LedgerPalette.paperInk,
    surface = LedgerPalette.paperSurface,
    onSurface = LedgerPalette.paperInk,
    onSurfaceVariant = LedgerPalette.paperMuted,
    outline = LedgerPalette.paperRule,
)

private val inkScheme = darkColorScheme(
    primary = LedgerPalette.inkAccent,
    onPrimary = LedgerPalette.inkOnAccent,
    background = LedgerPalette.inkBackground,
    onBackground = LedgerPalette.inkForeground,
    surface = LedgerPalette.inkSurface,
    onSurface = LedgerPalette.inkForeground,
    onSurfaceVariant = LedgerPalette.inkMuted,
    outline = LedgerPalette.inkRule,
)

private val carbonScheme = lightColorScheme(
    primary = LedgerPalette.accent,
    onPrimary = LedgerPalette.onAccent,
    background = LedgerPalette.carbonBackground,
    onBackground = LedgerPalette.carbonInk,
    surface = LedgerPalette.carbonSurface,
    onSurface = LedgerPalette.carbonInk,
    onSurfaceVariant = LedgerPalette.carbonMuted,
    outline = LedgerPalette.carbonRule,
)

@Immutable
data class LedgerSemanticColors(
    val chargeRed: Color,
    val incomeGreen: Color,
    val partialOrange: Color,
)

private val lightSemanticColors = LedgerSemanticColors(
    chargeRed = LedgerPalette.lightChargeRed,
    incomeGreen = LedgerPalette.lightIncomeGreen,
    partialOrange = LedgerPalette.lightPartialOrange,
)

private val darkSemanticColors = LedgerSemanticColors(
    chargeRed = LedgerPalette.darkChargeRed,
    incomeGreen = LedgerPalette.darkIncomeGreen,
    partialOrange = LedgerPalette.darkPartialOrange,
)

val LocalLedgerSemanticColors = staticCompositionLocalOf { lightSemanticColors }

@Composable
fun PfmTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val scheme = when (themeMode) {
        ThemeMode.Paper -> paperScheme
        ThemeMode.Ink -> inkScheme
        ThemeMode.Carbon -> carbonScheme
    }
    val semanticColors = if (themeMode == ThemeMode.Ink) {
        darkSemanticColors
    } else {
        lightSemanticColors
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val controller = WindowCompat.getInsetsController(window, view)
            val lightBars = themeMode != ThemeMode.Ink
            controller.isAppearanceLightStatusBars = lightBars
            controller.isAppearanceLightNavigationBars = lightBars
        }
    }
    CompositionLocalProvider(LocalLedgerSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = LedgerType.typography,
            content = content,
        )
    }
}
