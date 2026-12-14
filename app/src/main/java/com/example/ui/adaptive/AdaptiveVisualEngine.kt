package com.example.ui.adaptive

import androidx.compose.animation.core.Spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.CardTone
import com.example.data.ChatRoom
import com.example.data.DmTone
import com.example.data.RoomMood
import com.example.ui.theme.*

/**
 * Tailored visual & motion system synthesized dynamically by the Adaptive Visual Engine
 * within Ciphera's Cutting-Mat Studio editorial visual language.
 */
data class RoomVisualSystem(
    val id: String,
    val moodBadge: String,
    val isDark: Boolean,
    val background: Color,
    val matCenter: Color,
    val matEdge: Color,
    val matGridMajor: Color,
    val matGridMinor: Color,
    val leafShadowColor: Color,
    val showLeafShadows: Boolean,
    val surface: Color,
    val surfaceElevated: Color,
    val incomingBubble: Color,
    val outgoingBubble: Color,
    val onBackground: Color,
    val onSurface: Color,
    val onOutgoing: Color,
    val mutedText: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val borderColor: Color,
    val borderWidth: Dp,
    val cardCornerRadius: Dp,
    val grainAlpha: Float,
    val showTelemetryGrid: Boolean,
    val springDamping: Float,
    val springStiffness: Float
)

data class EditorialBlockStyle(
    val background: Color,
    val onBackground: Color,
    val secondaryText: Color,
    val borderColor: Color,
    val trackColor: Color,
    val fillColor: Color,
    val tagBackground: Color,
    val tagForeground: Color,
    val isDarkSurface: Boolean = false
)

object AdaptiveVisualEngine {

    fun resolveForLobby(): RoomVisualSystem = RoomVisualSystem(
        id = "lobby_cutting_mat_studio",
        moodBadge = "CUTTING-MAT STUDIO • ZERO GRAPH",
        isDark = true,
        background = CuttingMatDeep,
        matCenter = CuttingMatCenter,
        matEdge = CuttingMatDeep,
        matGridMajor = CuttingMatGridMajor,
        matGridMinor = CuttingMatGridMinor,
        leafShadowColor = LeafShadowCore,
        showLeafShadows = true,
        surface = DarkTexturedGrain,
        surfaceElevated = DarkTexturedElevated,
        incomingBubble = CreamPaper,
        outgoingBubble = StudioCoral,
        onBackground = ChalkWhite,
        onSurface = ChalkWhite,
        onOutgoing = StudioInk,
        mutedText = SilverMuted,
        accentPrimary = StudioCoral,
        accentSecondary = RelayPhosphorMint,
        borderColor = StudioInk,
        borderWidth = 1.5.dp,
        cardCornerRadius = 16.dp,
        grainAlpha = 0.045f,
        showTelemetryGrid = true,
        springDamping = Spring.DampingRatioMediumBouncy,
        springStiffness = Spring.StiffnessMediumLow
    )

    fun resolveForRoom(room: ChatRoom?, isRelayInspector: Boolean): RoomVisualSystem {
        if (room == null) return resolveForLobby()

        if (isRelayInspector) {
            return RoomVisualSystem(
                id = "relay_inspector",
                moodBadge = "NETWORK VIEW • OPAQUE BLOBS",
                isDark = true,
                background = RelayTerminalBg,
                matCenter = Color(0xFF0C241D),
                matEdge = RelayTerminalBg,
                matGridMajor = RelayPhosphorMint.copy(alpha = 0.28f),
                matGridMinor = RelayPhosphorMint.copy(alpha = 0.11f),
                leafShadowColor = Color(0x28020806),
                showLeafShadows = true,
                surface = RelayTerminalCard,
                surfaceElevated = Color(0xFF132922),
                incomingBubble = RelayTerminalCard,
                outgoingBubble = Color(0xFF11261F),
                onBackground = Color(0xFFE3F7EE),
                onSurface = Color(0xFFD5ECE2),
                onOutgoing = RelayPhosphorMint,
                mutedText = RelayMutedText,
                accentPrimary = RelayPhosphorMint,
                accentSecondary = BurnAmber,
                borderColor = RelayPhosphorMint.copy(alpha = 0.35f),
                borderWidth = 1.dp,
                cardCornerRadius = 10.dp,
                grainAlpha = 0.035f,
                showTelemetryGrid = true,
                springDamping = Spring.DampingRatioNoBouncy,
                springStiffness = Spring.StiffnessMedium
            )
        }

        return when (room.mood) {
            RoomMood.PRIVATE_DM -> {
                if (room.dmTone == DmTone.WARM_PAPER) {
                    RoomVisualSystem(
                        id = "dm_warm_paper",
                        moodBadge = "PRIVATE DM • CREAM PAPER",
                        isDark = false,
                        background = CreamPaper,
                        matCenter = Color(0xFFFAF5E9),
                        matEdge = Color(0xFFEDE4D2),
                        matGridMajor = Color(0x26153A2E),
                        matGridMinor = Color(0x11153A2E),
                        leafShadowColor = Color(0x160E2921),
                        showLeafShadows = true,
                        surface = WarmSand,
                        surfaceElevated = Color(0xFFFAF5EA),
                        incomingBubble = Color(0xFFFAF6EC),
                        outgoingBubble = DarkTexturedGrain,
                        onBackground = StudioInk,
                        onSurface = StudioInk,
                        onOutgoing = CreamPaper,
                        mutedText = CreamPaperMuted,
                        accentPrimary = StudioCoral,
                        accentSecondary = StudioCobalt,
                        borderColor = StudioInk,
                        borderWidth = 1.5.dp,
                        cardCornerRadius = 14.dp,
                        grainAlpha = 0.055f,
                        showTelemetryGrid = true,
                        springDamping = Spring.DampingRatioNoBouncy,
                        springStiffness = Spring.StiffnessLow
                    )
                } else {
                    RoomVisualSystem(
                        id = "dm_cutting_mat_slate",
                        moodBadge = "PRIVATE DM • CUTTING MAT",
                        isDark = true,
                        background = DarkSlateBg,
                        matCenter = CuttingMatCenter,
                        matEdge = CuttingMatDeep,
                        matGridMajor = CuttingMatGridMajor,
                        matGridMinor = CuttingMatGridMinor,
                        leafShadowColor = LeafShadowCore,
                        showLeafShadows = true,
                        surface = DarkTexturedGrain,
                        surfaceElevated = DarkTexturedElevated,
                        incomingBubble = CreamPaper,
                        outgoingBubble = StudioCobalt,
                        onBackground = ChalkWhite,
                        onSurface = StudioInk,
                        onOutgoing = CreamPaper,
                        mutedText = SilverMuted,
                        accentPrimary = StudioCoral,
                        accentSecondary = WarmSand,
                        borderColor = StudioInk,
                        borderWidth = 1.5.dp,
                        cardCornerRadius = 14.dp,
                        grainAlpha = 0.045f,
                        showTelemetryGrid = true,
                        springDamping = Spring.DampingRatioNoBouncy,
                        springStiffness = Spring.StiffnessLow
                    )
                }
            }

            RoomMood.GROUP_PLANNING -> RoomVisualSystem(
                id = "group_cutting_mat_editorial",
                moodBadge = "GROUP STUDIO • COLOR BLOCKED",
                isDark = true,
                background = CuttingMatDeep,
                matCenter = CuttingMatCenter,
                matEdge = CuttingMatDeep,
                matGridMajor = CuttingMatGridMajor,
                matGridMinor = CuttingMatGridMinor,
                leafShadowColor = LeafShadowCore,
                showLeafShadows = true,
                surface = CreamPaper,
                surfaceElevated = WarmSand,
                incomingBubble = CreamPaper,
                outgoingBubble = WarmSand,
                onBackground = ChalkWhite,
                onSurface = StudioInk,
                onOutgoing = StudioInk,
                mutedText = CreamPaperMuted,
                accentPrimary = StudioCoral,
                accentSecondary = StudioCobalt,
                borderColor = StudioInk,
                borderWidth = 1.5.dp,
                cardCornerRadius = 14.dp,
                grainAlpha = 0.055f,
                showTelemetryGrid = true,
                springDamping = Spring.DampingRatioMediumBouncy,
                springStiffness = Spring.StiffnessMediumLow
            )

            RoomMood.EPHEMERAL_BURN -> RoomVisualSystem(
                id = "ephemeral_dark_grain",
                moodBadge = "BURN VAULT • AUTO-SHRED",
                isDark = true,
                background = ObsidianVoid,
                matCenter = Color(0xFF171817),
                matEdge = ObsidianVoid,
                matGridMajor = BurnEmber.copy(alpha = 0.22f),
                matGridMinor = BurnEmber.copy(alpha = 0.08f),
                leafShadowColor = Color(0x3D040404),
                showLeafShadows = true,
                surface = DarkTexturedGrain,
                surfaceElevated = Color(0xFF231919),
                incomingBubble = DarkTexturedGrain,
                outgoingBubble = Color(0xFF2B1715),
                onBackground = ChalkWhite,
                onSurface = ChalkWhite,
                onOutgoing = Color(0xFFFFE5DF),
                mutedText = Color(0xFFA09590),
                accentPrimary = BurnEmber,
                accentSecondary = BurnAmber,
                borderColor = Color(0xFF472521),
                borderWidth = 1.5.dp,
                cardCornerRadius = 12.dp,
                grainAlpha = 0.06f,
                showTelemetryGrid = true,
                springDamping = Spring.DampingRatioLowBouncy,
                springStiffness = Spring.StiffnessMedium
            )
        }
    }

    fun resolveCardBlock(tone: CardTone): EditorialBlockStyle = when (tone) {
        CardTone.CORAL -> EditorialBlockStyle(
            background = StudioCoral,
            onBackground = StudioInk,
            secondaryText = Color(0xFF2E120D),
            borderColor = StudioInk,
            trackColor = Color(0x2E111513),
            fillColor = StudioInk,
            tagBackground = StudioInk,
            tagForeground = CreamPaper
        )
        CardTone.OCHRE -> EditorialBlockStyle(
            background = WarmSand,
            onBackground = WarmSandInk,
            secondaryText = WarmSandMuted,
            borderColor = StudioInk,
            trackColor = Color(0x24111513),
            fillColor = StudioCoral,
            tagBackground = StudioInk,
            tagForeground = WarmSand
        )
        CardTone.COBALT -> EditorialBlockStyle(
            background = StudioCobalt,
            onBackground = CreamPaper,
            secondaryText = Color(0xFFD6E4FA),
            borderColor = StudioInk,
            trackColor = Color(0x36FFFFFF),
            fillColor = WarmSand,
            tagBackground = WarmSand,
            tagForeground = StudioInk,
            isDarkSurface = true
        )
        CardTone.CREAM -> EditorialBlockStyle(
            background = CreamPaper,
            onBackground = StudioInk,
            secondaryText = CreamPaperMuted,
            borderColor = StudioInk,
            trackColor = Color(0x1C111513),
            fillColor = StudioCobalt,
            tagBackground = StudioCoral,
            tagForeground = StudioInk
        )
    }
}
