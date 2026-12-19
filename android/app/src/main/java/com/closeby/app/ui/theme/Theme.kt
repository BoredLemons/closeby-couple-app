package com.closeby.app.ui.theme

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
import com.closeby.app.data.model.LightingMode

@Immutable
data class CloseByColors(
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val border: Color,
    val text: Color,
    val subtext: Color,
    val coral: Color,
    val coralDeep: Color,
    val butter: Color,
    val butterDeep: Color,
    val sage: Color,
    val sageDeep: Color,
    val denim: Color,
    val blush: Color,
    val wood: Color,
    val woodDeep: Color,
    val isNight: Boolean
)

val DaylightColors = CloseByColors(
    bg = Color(0xFFF6EFE6),
    surface = Color(0xFFFFFBF5),
    surfaceAlt = Color(0xFFEFE5D8),
    border = Color(0xFFDFD0BE),
    text = Color(0xFF46372E),
    subtext = Color(0xFF857266),
    coral = Color(0xFFD97A64),
    coralDeep = Color(0xFFBE624D),
    butter = Color(0xFFF2D28B),
    butterDeep = Color(0xFFD4B26A),
    sage = Color(0xFF9CB3A6),
    sageDeep = Color(0xFF728C7E),
    denim = Color(0xFF7E9BB2),
    blush = Color(0xFFEAB5B5),
    wood = Color(0xFFB5865E),
    woodDeep = Color(0xFF966B47),
    isNight = false
)

val NightLampColors = CloseByColors(
    bg = Color(0xFF261F1B),
    surface = Color(0xFF352B25),
    surfaceAlt = Color(0xFF443830),
    border = Color(0xFF5A493E),
    text = Color(0xFFF7EDE2),
    subtext = Color(0xFFC5B1A3),
    coral = Color(0xFFE0856F),
    coralDeep = Color(0xFFC46B55),
    butter = Color(0xFFE8C57B),
    butterDeep = Color(0xFFBA9652),
    sage = Color(0xFF6B8578),
    sageDeep = Color(0xFF526A5E),
    denim = Color(0xFF6C869C),
    blush = Color(0xFFD49C9C),
    wood = Color(0xFF7D593D),
    woodDeep = Color(0xFF5E412B),
    isNight = true
)

val LocalCloseByColors = staticCompositionLocalOf { DaylightColors }

object CloseByTheme {
    val colors: CloseByColors
        @Composable get() = LocalCloseByColors.current
}

@Composable
fun CloseByThemeProvider(
    lightingMode: LightingMode,
    content: @Composable () -> Unit
) {
    val colors = if (lightingMode == LightingMode.NIGHT) NightLampColors else DaylightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !colors.isNight
            controller.isAppearanceLightNavigationBars = !colors.isNight
        }
    }

    val m3Scheme = if (colors.isNight) {
        darkColorScheme(
            primary = colors.coral,
            onPrimary = Color(0xFFFFFBF5),
            secondary = colors.sage,
            onSecondary = Color(0xFFFFFBF5),
            background = colors.bg,
            onBackground = colors.text,
            surface = colors.surface,
            onSurface = colors.text,
            surfaceVariant = colors.surfaceAlt,
            onSurfaceVariant = colors.subtext,
            outline = colors.border
        )
    } else {
        lightColorScheme(
            primary = colors.coral,
            onPrimary = Color(0xFFFFFBF5),
            secondary = colors.sage,
            onSecondary = Color(0xFF23362C),
            background = colors.bg,
            onBackground = colors.text,
            surface = colors.surface,
            onSurface = colors.text,
            surfaceVariant = colors.surfaceAlt,
            onSurfaceVariant = colors.subtext,
            outline = colors.border
        )
    }

    CompositionLocalProvider(LocalCloseByColors provides colors) {
        MaterialTheme(colorScheme = m3Scheme, content = content)
    }
}
