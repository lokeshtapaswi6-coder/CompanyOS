package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

val LocalCompanyOsDarkMode = staticCompositionLocalOf { false }

private val CompanyOSLightColorScheme = lightColorScheme(
    primary = RoyalBlue600,
    onPrimary = PureWhite,
    primaryContainer = SkyBlue100,
    onPrimaryContainer = RoyalBlue700,
    secondary = Cyan700,
    onSecondary = PureWhite,
    secondaryContainer = Cyan50,
    onSecondaryContainer = Cyan700,
    tertiary = Emerald700,
    onTertiary = PureWhite,
    tertiaryContainer = Emerald50,
    onTertiaryContainer = Emerald700,
    background = SkyCanvas,
    onBackground = Slate900,
    surface = PureWhite,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate600,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = SkyCanvas,
    surfaceContainer = Slate100,
    surfaceContainerHigh = Slate200,
    surfaceContainerHighest = Slate300,
    outline = Slate300,
    outlineVariant = Slate200,
    error = Crimson700,
    onError = PureWhite,
    errorContainer = Crimson50,
    onErrorContainer = Crimson700
)

private val CompanyOSDarkColorScheme = darkColorScheme(
    primary = RoyalBlue500,
    onPrimary = PureWhite,
    primaryContainer = Navy800,
    onPrimaryContainer = SkyBlue200,
    secondary = Cyan500,
    onSecondary = Navy950,
    secondaryContainer = DarkSurfaceHigh,
    onSecondaryContainer = SkyBlue200,
    tertiary = Emerald500,
    onTertiary = Navy950,
    tertiaryContainer = DarkSurfaceHigh,
    onTertiaryContainer = Emerald200,
    background = DarkCanvas,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = Navy950,
    surfaceContainerLow = DarkCanvas,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkBorder,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = Crimson500,
    onError = PureWhite,
    errorContainer = Crimson700.copy(alpha = 0.25f),
    onErrorContainer = Crimson200
)

val CompanyOSShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun CompanyOSTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) CompanyOSDarkColorScheme else CompanyOSLightColorScheme
    CompositionLocalProvider(LocalCompanyOsDarkMode provides darkTheme) {
        MaterialTheme(
            colorScheme = scheme,
            typography = CompanyOSTypography,
            shapes = CompanyOSShapes,
            content = content
        )
    }
}
