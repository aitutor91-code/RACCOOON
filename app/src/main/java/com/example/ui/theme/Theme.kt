package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

@Composable
fun CipheraTheme(
    darkTheme: Boolean = false,
    appearance: CoeurAppearanceConfig = CoeurAppearanceConfig(),
    content: @Composable () -> Unit
) {
    val palette = appearance.accent
    val tokens = CoeurTokens(
        accentDeep = palette.deep,
        accentSoft = palette.soft,
        outgoingBubble = palette.outgoingBubble,
        surfaceTint = palette.surfaceTint,
        config = appearance
    )

    val colorScheme = lightColorScheme(
        primary = palette.deep,
        onPrimary = Color.White,
        primaryContainer = palette.soft,
        onPrimaryContainer = tokens.inkPrimary,
        secondary = palette.deep,
        onSecondary = Color.White,
        secondaryContainer = palette.outgoingBubble,
        onSecondaryContainer = tokens.inkPrimary,
        tertiary = palette.soft,
        onTertiary = tokens.inkPrimary,
        background = tokens.white,
        onBackground = tokens.inkPrimary,
        surface = tokens.white,
        onSurface = tokens.inkPrimary,
        surfaceVariant = tokens.canvasGrouped,
        onSurfaceVariant = tokens.inkSecondary,
        outline = tokens.hairline,
        error = Color(0xFFC8322B),
        onError = Color.White
    )

    CompositionLocalProvider(LocalCoeurTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CipheraTypography,
            content = content
        )
    }
}
