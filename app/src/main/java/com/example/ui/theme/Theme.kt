package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

private val NocturneDarkColorScheme = darkColorScheme(
    primary = NocturneAccent,
    onPrimary = NocturneOnAccent,
    primaryContainer = NocturneAccentContainer,
    onPrimaryContainer = NocturneTextPrimary,
    secondary = NocturneTextSecondary,
    onSecondary = NocturneBackground,
    secondaryContainer = NocturneSurfaceVariant,
    onSecondaryContainer = NocturneTextPrimary,
    tertiary = NocturneAccent,
    onTertiary = NocturneOnAccent,
    background = NocturneBackground,
    onBackground = NocturneTextPrimary,
    surface = NocturneSurface,
    onSurface = NocturneTextPrimary,
    surfaceVariant = NocturneSurfaceVariant,
    onSurfaceVariant = NocturneTextSecondary,
    surfaceContainerLowest = NocturneBackground,
    surfaceContainerLow = NocturneDrawer,
    surfaceContainer = NocturneSurface,
    surfaceContainerHigh = NocturneSurfaceVariant,
    surfaceContainerHighest = NocturneBorder,
    outline = NocturneBorder,
    outlineVariant = NocturneBorder,
    error = NocturneError,
    onError = NocturneOnAccent,
    errorContainer = NocturneErrorContainer,
    onErrorContainer = NocturneTextPrimary
)

private val NocturneShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NocturneRPTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        // Barcha tugma ripple animatsiyalarini o'chirish — past RAM li telefonlarda maksimal tezlik
        LocalRippleConfiguration provides null
    ) {
        MaterialTheme(
            colorScheme = NocturneDarkColorScheme,
            typography = AppTypography,
            shapes = NocturneShapes,
            content = content
        )
    }
}
