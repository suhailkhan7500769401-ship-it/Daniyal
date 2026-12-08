package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DukaanDarkColorScheme = darkColorScheme(
    primary = BurnishedGold,
    onPrimary = ObsidianBg,
    primaryContainer = GoldContainerDark,
    onPrimaryContainer = ChampagneGold,
    secondary = ChampagneGold,
    onSecondary = ObsidianBg,
    secondaryContainer = NavySurfaceVariant,
    onSecondaryContainer = IvoryText,
    tertiary = ProfitEmerald,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = IvoryText,
    surface = DeepNavySurface,
    onSurface = IvoryText,
    surfaceVariant = ElevatedNavyCard,
    onSurfaceVariant = SlateMutedText,
    surfaceContainerLow = DeepNavySurface,
    surfaceContainer = ElevatedNavyCard,
    surfaceContainerHigh = NavySurfaceVariant,
    outline = NavyOutline,
    error = LossCrimson,
    onError = ObsidianBg,
)

private val DukaanLightColorScheme = lightColorScheme(
    primary = RoyalNavyPrimary,
    onPrimary = Color.White,
    primaryContainer = GoldContainerLight,
    onPrimaryContainer = RoyalNavyPrimary,
    secondary = AntiqueGoldLight,
    onSecondary = Color.White,
    secondaryContainer = SoftNavyLightSurface,
    onSecondaryContainer = RoyalNavyPrimary,
    tertiary = ProfitEmerald,
    onTertiary = Color.White,
    background = IvoryLightBg,
    onBackground = CharcoalLightText,
    surface = WhiteLightSurface,
    onSurface = CharcoalLightText,
    surfaceVariant = SoftNavyLightSurface,
    onSurfaceVariant = SlateLightMuted,
    surfaceContainerLow = WhiteLightSurface,
    surfaceContainer = SoftNavyLightSurface,
    surfaceContainerHigh = Color(0xFFE0E8F5),
    outline = LightOutline,
    error = Color(0xFFDC2626),
    onError = Color.White,
)

private val DukaanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DukaanGrowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DukaanDarkColorScheme else DukaanLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = DukaanTypography,
        shapes = DukaanShapes,
        content = content
    )
}
