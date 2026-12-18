package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VanguardDarkScheme = darkColorScheme(
    primary = ChampagneBrass,
    onPrimary = DeepObsidian,
    primaryContainer = SlateElevated,
    onPrimaryContainer = ChampagneBrass,
    secondary = EmeraldVerified,
    onSecondary = DeepObsidian,
    secondaryContainer = ColorTokens.DarkEmeraldContainer,
    onSecondaryContainer = EmeraldVerified,
    tertiary = SkyInfo,
    background = DeepObsidian,
    onBackground = IvoryText,
    surface = MidnightNavy,
    onSurface = IvoryText,
    surfaceVariant = SlateSurface,
    onSurfaceVariant = MutedSlateText,
    outline = ColorTokens.DarkOutline,
    error = RoseAlert,
    onError = IvoryText
)

private val VanguardLightScheme = lightColorScheme(
    primary = MidnightNavy,
    onPrimary = LightCard,
    primaryContainer = LightContainer,
    onPrimaryContainer = MidnightNavy,
    secondary = BrassDarkAccent,
    onSecondary = LightCard,
    secondaryContainer = ColorTokens.LightBrassContainer,
    onSecondaryContainer = BrassDarkAccent,
    tertiary = SkyInfo,
    background = LightCanvas,
    onBackground = DeepNavyText,
    surface = LightCard,
    onSurface = DeepNavyText,
    surfaceVariant = LightContainer,
    onSurfaceVariant = ColorTokens.LightMuted,
    outline = ColorTokens.LightOutline,
    error = RoseAlert,
    onError = LightCard
)

private object ColorTokens {
    val DarkEmeraldContainer = androidx.compose.ui.graphics.Color(0xFF0A2E25)
    val DarkOutline = androidx.compose.ui.graphics.Color(0xFF283558)
    val LightBrassContainer = androidx.compose.ui.graphics.Color(0xFFFEF3C7)
    val LightMuted = androidx.compose.ui.graphics.Color(0xFF475569)
    val LightOutline = androidx.compose.ui.graphics.Color(0xFFCBD5E1)
}

val VanguardShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun VanguardStayTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) VanguardDarkScheme else VanguardLightScheme
    MaterialTheme(
        colorScheme = scheme,
        typography = VanguardTypography,
        shapes = VanguardShapes,
        content = content
    )
}
