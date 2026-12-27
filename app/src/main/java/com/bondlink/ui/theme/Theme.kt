package com.bondlink.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BondLinkTeal = Color(0xFF0F4C5C)
private val BondLinkTealLight = Color(0xFF5FB0C4)
private val BondLinkAmber = Color(0xFFE36414)

private val LightColors = lightColorScheme(
    primary = BondLinkTeal,
    secondary = BondLinkAmber,
)

private val DarkColors = darkColorScheme(
    primary = BondLinkTealLight,
    secondary = BondLinkAmber,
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
