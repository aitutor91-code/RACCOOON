package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val CipheraDarkColorScheme = darkColorScheme(
    primary = StudioCoral,
    onPrimary = StudioInk,
    secondary = WarmSand,
    onSecondary = StudioInk,
    tertiary = RelayPhosphorMint,
    onTertiary = StudioInk,
    background = CuttingMatDeep,
    onBackground = ChalkWhite,
    surface = DarkTexturedGrain,
    onSurface = ChalkWhite,
    surfaceVariant = DarkTexturedElevated,
    onSurfaceVariant = SilverMuted,
    outline = CuttingMatGridMajor,
    error = BurnEmber,
    onError = ChalkWhite
)

private val CipheraLightColorScheme = lightColorScheme(
    primary = StudioCoral,
    onPrimary = StudioInk,
    secondary = StudioCobalt,
    onSecondary = CreamPaper,
    tertiary = WarmSand,
    onTertiary = StudioInk,
    background = CreamPaper,
    onBackground = StudioInk,
    surface = EditorialCardCream,
    onSurface = StudioInk,
    surfaceVariant = WarmSand,
    onSurfaceVariant = CreamPaperMuted,
    outline = StudioInk,
    error = BurnEmber,
    onError = CreamPaper
)

@Composable
fun CipheraTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CipheraDarkColorScheme else CipheraLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = CipheraTypography,
        content = content
    )
}
