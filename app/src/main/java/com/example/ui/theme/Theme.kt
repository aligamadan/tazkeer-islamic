package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = IslamicEmerald,
    onPrimary = Color.White,
    primaryContainer = IslamicEmeraldContainer,
    onPrimaryContainer = IslamicOnEmeraldContainer,
    secondary = IslamicGold,
    onSecondary = Color.White,
    secondaryContainer = IslamicGoldContainer,
    onSecondaryContainer = IslamicOnGoldContainer,
    tertiary = IslamicAmberAccent,
    onTertiary = Color.White,
    background = IslamicAlabaster,
    onBackground = IslamicInkText,
    surface = IslamicParchment,
    onSurface = IslamicInkText,
    surfaceVariant = IslamicSandstone,
    onSurfaceVariant = IslamicMutedText,
    outline = IslamicGoldBorder
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = Color(0xFF04261E),
    primaryContainer = DarkEmeraldPrimaryContainer,
    onPrimaryContainer = Color(0xFFC3F5E8),
    secondary = DarkGoldSecondary,
    onSecondary = Color(0xFF261C06),
    secondaryContainer = DarkGoldSecondaryContainer,
    onSecondaryContainer = Color(0xFFFFE7AE),
    tertiary = IslamicAmberAccent,
    onTertiary = Color.White,
    background = DarkMidnightBg,
    onBackground = DarkIvoryText,
    surface = DarkEmeraldSurface,
    onSurface = DarkIvoryText,
    surfaceVariant = DarkEmeraldSurfaceVariant,
    onSurfaceVariant = DarkMutedSageText,
    outline = DarkEmeraldBorder
)

@Composable
fun TazkeerTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
