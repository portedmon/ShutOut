package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class ShutoutSemanticColors(
    val protectedAccent: Color,
    val protectedContainer: Color,
    val onProtectedContainer: Color,
    val cooldownAccent: Color,
    val cooldownContainer: Color,
    val onCooldownContainer: Color,
    val relapseAccent: Color,
    val relapseContainer: Color,
    val onRelapseContainer: Color,
)

private val DarkSemanticColors = ShutoutSemanticColors(
    protectedAccent = Teal400,
    protectedContainer = Teal900.copy(alpha = 0.55f),
    onProtectedContainer = Teal400,
    cooldownAccent = Amber400,
    cooldownContainer = Amber950.copy(alpha = 0.75f),
    onCooldownContainer = Amber400,
    relapseAccent = Coral400,
    relapseContainer = Coral950.copy(alpha = 0.75f),
    onRelapseContainer = Coral400,
)

private val LightSemanticColors = ShutoutSemanticColors(
    protectedAccent = Teal700,
    protectedContainer = Teal50,
    onProtectedContainer = Teal700,
    cooldownAccent = Amber700,
    cooldownContainer = Amber50,
    onCooldownContainer = Amber700,
    relapseAccent = Coral700,
    relapseContainer = Coral50,
    onRelapseContainer = Coral700,
)

val LocalShutoutColors = staticCompositionLocalOf { DarkSemanticColors }

private val DarkColorScheme = darkColorScheme(
    primary = Teal400,
    onPrimary = Slate950,
    primaryContainer = Teal900,
    onPrimaryContainer = Teal400,
    secondary = Amber400,
    onSecondary = Slate950,
    secondaryContainer = Amber950,
    onSecondaryContainer = Amber400,
    tertiary = Slate300,
    background = Slate950,
    onBackground = Slate50,
    surface = Slate900,
    onSurface = Slate50,
    surfaceVariant = Slate850,
    onSurfaceVariant = Slate300,
    surfaceContainerLow = Slate900,
    surfaceContainer = Slate850,
    surfaceContainerHigh = Slate800,
    outline = Slate700,
    outlineVariant = Slate800,
    error = Coral400,
    onError = Slate950,
    errorContainer = Coral950,
    onErrorContainer = Coral400,
)

private val LightColorScheme = lightColorScheme(
    primary = Teal700,
    onPrimary = Color.White,
    primaryContainer = Teal50,
    onPrimaryContainer = Teal900,
    secondary = Amber700,
    onSecondary = Color.White,
    secondaryContainer = Amber50,
    onSecondaryContainer = Amber950,
    tertiary = Slate700,
    background = Mineral50,
    onBackground = Slate900,
    surface = Color.White,
    onSurface = Slate900,
    surfaceVariant = Mineral100,
    onSurfaceVariant = Slate700,
    surfaceContainerLow = Color.White,
    surfaceContainer = Mineral100,
    surfaceContainerHigh = Mineral200,
    outline = Slate400,
    outlineVariant = Mineral200,
    error = Coral700,
    onError = Color.White,
    errorContainer = Coral50,
    onErrorContainer = Coral700,
)

private val ShutoutShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ShutoutTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalShutoutColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ShutoutTypography,
            shapes = ShutoutShapes,
            content = content,
        )
    }
}
