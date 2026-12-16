package com.example.passready.ui.theme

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

private val LightColorScheme = lightColorScheme(
    primary = Brown700,
    onPrimary = Color.White,
    primaryContainer = Brown100,
    onPrimaryContainer = Brown900,
    secondary = Caramel,
    onSecondary = Color.White,
    secondaryContainer = CaramelSoft,
    onSecondaryContainer = CaramelDeep,
    tertiary = Caramel,
    background = Cream,
    onBackground = Espresso,
    surface = CreamCard,
    onSurface = Espresso,
    surfaceVariant = Parchment,
    onSurfaceVariant = Mocha,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = CreamCard,
    surfaceContainer = CreamCard,
    surfaceContainerHigh = Parchment,
    surfaceContainerHighest = Parchment,
    inverseSurface = Espresso,
    inverseOnSurface = Cream,
    outline = SandStrong,
    outlineVariant = Sand,
    error = ErrorRed,
    errorContainer = StatusRedSoft,
    onErrorContainer = StatusDarkRed,
)

private val DarkColorScheme = darkColorScheme(
    primary = Brown300,
    onPrimary = Brown900,
    primaryContainer = BrownDeep,
    onPrimaryContainer = Brown100,
    secondary = CaramelLight,
    onSecondary = CaramelDeep,
    secondaryContainer = CaramelDeep,
    onSecondaryContainer = CaramelSoft,
    tertiary = CaramelLight,
    background = Night,
    onBackground = Latte,
    surface = NightSurface,
    onSurface = Latte,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = LatteMuted,
    surfaceContainerLowest = Night,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightSurface,
    surfaceContainerHigh = NightSurfaceHigh,
    surfaceContainerHighest = NightSurfaceHigh,
    inverseSurface = Latte,
    inverseOnSurface = Night,
    outline = NightLineStrong,
    outlineVariant = NightLine,
    error = ErrorRedLight,
)

@Composable
fun PassReadyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Off by default so the brown brand colours are used; set true to try wallpaper colours (Android 12+).
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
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
        shapes = Shapes,
        content = content,
    )
}
