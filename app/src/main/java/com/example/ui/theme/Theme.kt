package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LlamaZDarkColorScheme = darkColorScheme(
    primary = CrimsonRed,
    onPrimary = PureWhite,
    primaryContainer = CrimsonContainer,
    onPrimaryContainer = PureWhite,
    secondary = PureWhite,
    onSecondary = ObsidianBlack,
    secondaryContainer = ElevatedSurface,
    onSecondaryContainer = CrispWhite,
    tertiary = SignalRed,
    onTertiary = PureWhite,
    background = ObsidianBlack,
    onBackground = PureWhite,
    surface = CharcoalSurface,
    onSurface = CrispWhite,
    surfaceVariant = ElevatedSurface,
    onSurfaceVariant = MutedZinc,
    outline = PanelBorder,
    outlineVariant = SubtleZinc,
    error = SignalRed,
    onError = PureWhite
)

private val LlamaZShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LlamaZTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LlamaZDarkColorScheme,
        typography = Typography,
        shapes = LlamaZShapes,
        content = content
    )
}
