package com.practicum.golddigger.presentation.theme.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryGold,
    onPrimary = BackgroundDark,
    secondaryContainer = SelectedSegment,
    onSecondaryContainer = PrimaryGold,
    background = BackgroundDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = SheetBlack,
    surfaceContainerHigh = DialogDark,
    surfaceContainerHighest = SurfaceDark,
    inverseSurface = SelectedSegment,
    inverseOnSurface = TextPrimary,
    inversePrimary = PrimaryGold,
    error = LossRed,
    outline = OutlineLight,
    outlineVariant = OutlineDark,
)

@Composable
fun GoldDiggerTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
    }

    CompositionLocalProvider(LocalGoldDiggerColors provides DarkGoldDiggerColors) {
        MaterialTheme(
            colorScheme = DarkColorScheme,
            typography = Typography,
            content = content,
        )
    }
}

object GoldDiggerTheme {
    val colors: GoldDiggerColors
        @Composable
        @ReadOnlyComposable
        get() = LocalGoldDiggerColors.current
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
