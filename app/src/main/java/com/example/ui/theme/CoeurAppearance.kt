package com.example.ui.theme

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Strict 2-Color Luxury Palette System:
 * Pure White (#FFFFFF) is ALWAYS the primary canvas.
 * Only ONE curated accent family (a deep accent used sparingly + a soft companion highlight)
 * is layered gently over white, selectable live in Settings -> Appearance.
 */
enum class CoeurAccentPalette(
    val displayName: String,
    val deep: Color,
    val soft: Color,
    val outgoingBubble: Color,
    val surfaceTint: Color
) {
    AMBER_GOLD(
        displayName = "Amber Gold",
        deep = Color(0xFFB1740F),
        soft = Color(0xFFFFD07B),
        outgoingBubble = Color(0xFFFFE8BE),
        surfaceTint = Color(0xFFFFFAF0)
    ),
    EMERALD_SILK(
        displayName = "Emerald",
        deep = Color(0xFF0F766E),
        soft = Color(0xFF99F6E4),
        outgoingBubble = Color(0xFFDDFBF4),
        surfaceTint = Color(0xFFF3FDFB)
    ),
    COBALT_INK(
        displayName = "Cobalt",
        deep = Color(0xFF1D4ED8),
        soft = Color(0xFFBFDBFE),
        outgoingBubble = Color(0xFFE5F0FF),
        surfaceTint = Color(0xFFF5F9FF)
    ),
    ROSE_ATELIER(
        displayName = "Rose",
        deep = Color(0xFFBE123C),
        soft = Color(0xFFFECDD3),
        outgoingBubble = Color(0xFFFFE8EC),
        surfaceTint = Color(0xFFFFF5F7)
    ),
    OBSIDIAN_MONO(
        displayName = "Obsidian",
        deep = Color(0xFF1C1917),
        soft = Color(0xFFE7E5E4),
        outgoingBubble = Color(0xFFF1F0EE),
        surfaceTint = Color(0xFFFAF9F8)
    ),
    SAFFRON_CLAY(
        displayName = "Terracotta",
        deep = Color(0xFFC2410C),
        soft = Color(0xFFFED7AA),
        outgoingBubble = Color(0xFFFFECD6),
        surfaceTint = Color(0xFFFFF8F1)
    ),
    ROYAL_PLUM(
        displayName = "Plum",
        deep = Color(0xFF6D28D9),
        soft = Color(0xFFDDD6FE),
        outgoingBubble = Color(0xFFEDE9FE),
        surfaceTint = Color(0xFFF9F7FF)
    ),
    FOREST_SAGE(
        displayName = "Sage",
        deep = Color(0xFF15803D),
        soft = Color(0xFFBBF7D0),
        outgoingBubble = Color(0xFFDCFCE7),
        surfaceTint = Color(0xFFF4FDF7)
    )
}

/** 5 Default Curated Chat Wallpapers designed to harmonize with White + chosen Accent. */
enum class CoeurWallpaper(
    val displayName: String,
    val subtitle: String
) {
    PORCELAIN_PURE("Porcelain", "Warm gallery white"),
    SUNLIT_LINEN("Sunlit Linen", "Soft radial glow"),
    SILK_PARCHMENT("Silk Cream", "Subtle satin sheen"),
    ATELIER_HORIZON("Horizon Mist", "Vertical light wash"),
    IVORY_GALLERY("Pure Ivory", "Crisp studio white")
}

/** 15 Distinct Custom Vector Doodles (plus None) selectable in Settings -> Appearance. */
enum class CoeurDoodle(val displayName: String) {
    CLASSIC_CHAT("Classic"),
    BOTANICAL("Botanical"),
    CELESTIAL("Celestial"),
    ORIGAMI("Origami"),
    PARISIAN("Café"),
    BAUHAUS("Bauhaus"),
    SEIGAIHA("Waves"),
    MONOGRAM_OE("cœur œ"),
    BRUSHSTROKES("Silk Ink"),
    FLORAL_PETALS("Blossom"),
    ARCH_LINEWORK("Atelier"),
    ACOUSTIC("Melody"),
    VOYAGE("Voyage"),
    KINTSUGI("Kintsugi"),
    STARDUST("Sparkle"),
    NONE("Clean")
}

@Immutable
data class CoeurAppearanceConfig(
    val accent: CoeurAccentPalette = CoeurAccentPalette.AMBER_GOLD,
    val wallpaper: CoeurWallpaper = CoeurWallpaper.SUNLIT_LINEN,
    val doodle: CoeurDoodle = CoeurDoodle.CLASSIC_CHAT,
    val doodleIntensity: Float = 0.65f
)

@Immutable
data class CoeurTokens(
    val white: Color = Color(0xFFFFFFFF),
    val canvasGrouped: Color = Color(0xFFF7F6F3),
    val inputFill: Color = Color(0xFFF3F2EE),
    val hairline: Color = Color(0xFFECEAE4),
    val inkPrimary: Color = Color(0xFF141311),
    val inkSecondary: Color = Color(0xFF6E6B65),
    val inkTertiary: Color = Color(0xFF9E9A92),
    val accentDeep: Color = CoeurAccentPalette.AMBER_GOLD.deep,
    val accentSoft: Color = CoeurAccentPalette.AMBER_GOLD.soft,
    val outgoingBubble: Color = CoeurAccentPalette.AMBER_GOLD.outgoingBubble,
    val surfaceTint: Color = CoeurAccentPalette.AMBER_GOLD.surfaceTint,
    val config: CoeurAppearanceConfig = CoeurAppearanceConfig()
)

val LocalCoeurTokens = staticCompositionLocalOf { CoeurTokens() }

class AppearancePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("coeur_appearance_v1", Context.MODE_PRIVATE)

    fun load(): CoeurAppearanceConfig {
        val accent = runCatching {
            CoeurAccentPalette.valueOf(prefs.getString("accent", CoeurAccentPalette.AMBER_GOLD.name) ?: "")
        }.getOrDefault(CoeurAccentPalette.AMBER_GOLD)
        val wallpaper = runCatching {
            CoeurWallpaper.valueOf(prefs.getString("wallpaper", CoeurWallpaper.SUNLIT_LINEN.name) ?: "")
        }.getOrDefault(CoeurWallpaper.SUNLIT_LINEN)
        val doodle = runCatching {
            CoeurDoodle.valueOf(prefs.getString("doodle", CoeurDoodle.CLASSIC_CHAT.name) ?: "")
        }.getOrDefault(CoeurDoodle.CLASSIC_CHAT)
        val intensity = prefs.getFloat("doodle_intensity", 0.65f).coerceIn(0.25f, 1.0f)
        return CoeurAppearanceConfig(
            accent = accent,
            wallpaper = wallpaper,
            doodle = doodle,
            doodleIntensity = intensity
        )
    }

    fun save(config: CoeurAppearanceConfig) {
        prefs.edit()
            .putString("accent", config.accent.name)
            .putString("wallpaper", config.wallpaper.name)
            .putString("doodle", config.doodle.name)
            .putFloat("doodle_intensity", config.doodleIntensity)
            .apply()
    }
}
