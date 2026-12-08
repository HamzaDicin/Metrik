package com.metrik.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.metrik.domain.model.ThemeMode

private val LightColors = lightColorScheme(
    primary = LightPrimary, onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer, onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary, onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer, onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary, onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer, onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground, onBackground = LightOnBackground,
    surface = LightSurface, onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant, onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainer = LightSurfaceContainer, surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerLow = LightSurfaceContainerLow,
    outline = LightOutline, error = LightError,
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary, onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer, onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary, onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer, onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary, onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer, onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground, onBackground = DarkOnBackground,
    surface = DarkSurface, onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant, onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainer = DarkSurfaceContainer, surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerLow = DarkSurfaceContainerLow,
    outline = DarkOutline, error = DarkError,
)

/** High-contrast scheme for direct sunlight: no greys, no tinted surfaces. */
private val SunlightColors = lightColorScheme(
    primary = SunPrimary, onPrimary = SunOnPrimary,
    primaryContainer = SunPrimary, onPrimaryContainer = SunOnPrimary,
    secondary = SunSecondary, onSecondary = SunOnPrimary,
    secondaryContainer = SunSecondary, onSecondaryContainer = SunOnPrimary,
    tertiary = SunSecondary, onTertiary = SunOnPrimary,
    tertiaryContainer = SunBackground, onTertiaryContainer = SunOnBackground,
    background = SunBackground, onBackground = SunOnBackground,
    surface = SunBackground, onSurface = SunOnBackground,
    surfaceVariant = SunBackground, onSurfaceVariant = SunOnBackground,
    surfaceContainerLowest = SunBackground, surfaceContainerLow = SunBackground,
    surfaceContainer = SunBackground, surfaceContainerHigh = SunBackground,
    surfaceContainerHighest = SunBackground,
    outline = SunOutline, outlineVariant = SunOutline,
    error = SunError, onError = SunOnPrimary,
)

private val MetrikShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/** Extra information screens need beyond the colour scheme (e.g. thicker borders). */
data class MetrikExtras(val highContrast: Boolean, val borderWidth: Float)

val LocalMetrikExtras = staticCompositionLocalOf { MetrikExtras(highContrast = false, borderWidth = 1f) }

@Composable
fun MetrikTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT, ThemeMode.SUNLIGHT -> false
    }
    val sunlight = themeMode == ThemeMode.SUNLIGHT
    val context = LocalContext.current
    val colors: ColorScheme = when {
        sunlight -> SunlightColors
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    CompositionLocalProvider(
        LocalMetrikExtras provides MetrikExtras(highContrast = sunlight, borderWidth = if (sunlight) 2f else 1f),
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = if (sunlight) SunlightTypography else MetrikTypography,
            shapes = MetrikShapes,
            content = content,
        )
    }
}
