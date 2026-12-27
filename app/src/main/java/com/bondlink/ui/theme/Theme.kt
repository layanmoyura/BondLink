package com.bondlink.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BondLinkTeal = Color(0xFF0F4C5C)
val BondLinkTealLight = Color(0xFF6BC2D6)
val BondLinkAmber = Color(0xFFE36414)
val BondLinkGreen = Color(0xFF1E7F5C)
val BondLinkGreenLight = Color(0xFF6AD4A8)

private val LightColors = lightColorScheme(
    primary = BondLinkTeal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEEF6),
    onPrimaryContainer = Color(0xFF052933),
    secondary = BondLinkAmber,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE0CC),
    onSecondaryContainer = Color(0xFF3E1902),
    tertiary = BondLinkGreen,
    background = Color(0xFFF6F9FA),
    surface = Color.White,
    surfaceVariant = Color(0xFFE7EFF1),
    onSurfaceVariant = Color(0xFF42545A),
)

private val DarkColors = darkColorScheme(
    primary = BondLinkTealLight,
    onPrimary = Color(0xFF003542),
    primaryContainer = Color(0xFF0D4655),
    onPrimaryContainer = Color(0xFFCDEEF6),
    secondary = Color(0xFFFFB68B),
    onSecondary = Color(0xFF542200),
    secondaryContainer = Color(0xFF703105),
    onSecondaryContainer = Color(0xFFFFE0CC),
    tertiary = BondLinkGreenLight,
    background = Color(0xFF0E1416),
    surface = Color(0xFF151E21),
    surfaceVariant = Color(0xFF1F2B2F),
    onSurfaceVariant = Color(0xFFB3C5CA),
)

@Composable
fun BondLinkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
