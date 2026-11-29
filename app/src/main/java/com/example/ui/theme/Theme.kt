package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val ColorBorderSubtle = androidx.compose.ui.graphics.Color(0xFF1A2332)

private val GoalZoneDarkColorScheme = darkColorScheme(
    primary = EmeraldPitch,
    onPrimary = PitchObsidian,
    primaryContainer = EmeraldGlow,
    onPrimaryContainer = EmeraldPitch,
    secondary = ElectricBlue,
    onSecondary = CrispWhite,
    secondaryContainer = ElevatedSlate,
    onSecondaryContainer = SkyCyan,
    tertiary = AmberGold,
    onTertiary = PitchObsidian,
    background = PitchObsidian,
    onBackground = CrispWhite,
    surface = StadiumSlate,
    onSurface = CrispWhite,
    surfaceVariant = CardCharcoal,
    onSurfaceVariant = MutedSilver,
    surfaceContainerLowest = PitchObsidian,
    surfaceContainerLow = StadiumSlate,
    surfaceContainer = CardCharcoal,
    surfaceContainerHigh = ElevatedSlate,
    outline = PitchBorder,
    outlineVariant = ColorBorderSubtle,
    error = LiveCrimson,
    onError = CrispWhite,
    errorContainer = LiveCrimsonSurface,
    onErrorContainer = LiveCrimson
)

private val GoalZoneLightColorScheme = lightColorScheme(
    primary = LightEmerald,
    onPrimary = CrispWhite,
    primaryContainer = androidx.compose.ui.graphics.Color(0xFFD7F8E5),
    onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF00391B),
    secondary = ElectricBlue,
    onSecondary = CrispWhite,
    secondaryContainer = LightElevated,
    onSecondaryContainer = ElectricBlue,
    tertiary = AmberGold,
    onTertiary = LightInk,
    background = LightCanvas,
    onBackground = LightInk,
    surface = LightCard,
    onSurface = LightInk,
    surfaceVariant = LightElevated,
    onSurfaceVariant = LightMuted,
    outline = androidx.compose.ui.graphics.Color(0xFFD2DCE8),
    error = LiveCrimson,
    onError = CrispWhite
)

val GoalZoneShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GoalZoneTheme(
    darkTheme: Boolean = true,
    isArabic: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) GoalZoneDarkColorScheme else GoalZoneLightColorScheme
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    val strings = if (isArabic) ArabicStrings else EnglishStrings

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = goalZoneTypography(isArabic),
            shapes = GoalZoneShapes,
            content = content
        )
    }
}
