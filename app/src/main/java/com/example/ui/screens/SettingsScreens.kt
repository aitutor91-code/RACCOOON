package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChatRoom
import com.example.data.LocalIdentity
import com.example.data.StarredMessageItem
import com.example.ui.theme.*
import com.example.viewmodel.SettingsSubPage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsRootScreen(
    identity: LocalIdentity,
    appearance: CoeurAppearanceConfig,
    favoriteCount: Int,
    starredCount: Int,
    totalMessageCount: Int,
    connectedRelays: Int,
    totalRelays: Int,
    onOpenSubPage: (SettingsSubPage) -> Unit,
    onOpenIdentitySheet: () -> Unit,
    onOpenSecuritySheet: () -> Unit,
    onReconnectRelays: () -> Unit
) {
    val tokens = LocalCoeurTokens.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasGrouped)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_root_screen"),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.displayMedium.copy(
                fontSize = 33.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp
            ),
            color = tokens.inkPrimary,
            modifier = Modifier.padding(start = 2.dp, top = 4.dp)
        )

        // iOS WhatsApp Profile Card + QR shortcut
        Surface(
            onClick = onOpenIdentitySheet,
            shape = RoundedCornerShape(16.dp),
            color = tokens.white,
            border = BorderStroke(0.6.dp, tokens.hairline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_profile_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(tokens.accentSoft.copy(alpha = 0.55f))
                        .border(1.dp, tokens.accentDeep.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = identity.ephemeralHandle.firstOrNull()?.uppercaseChar()?.toString() ?: "Œ",
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = CoeurSerifFont),
                        color = tokens.accentDeep
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "@${identity.ephemeralHandle}",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.inkPrimary
                    )
                    Text(
                        text = "ID · ${identity.uniqueId}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.inkSecondary
                    )
                }
                Surface(
                    onClick = onOpenIdentitySheet,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("settings_my_qr_button"),
                    shape = CircleShape,
                    color = tokens.surfaceTint
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.QrCode2,
                            contentDescription = "My QR Code",
                            tint = tokens.accentDeep,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Group 1: Appearance & Wallpaper
        SettingsGroupedCard {
            SettingsNavRow(
                icon = Icons.Outlined.Palette,
                title = "Appearance",
                trailingText = "${appearance.accent.displayName} · ${appearance.doodle.displayName}",
                testTag = "settings_row_appearance",
                onClick = { onOpenSubPage(SettingsSubPage.APPEARANCE) }
            )
            SettingsInsetDivider()
            SettingsNavRow(
                icon = Icons.Outlined.Wallpaper,
                title = "Wallpaper",
                trailingText = appearance.wallpaper.displayName,
                testTag = "settings_row_wallpaper",
                onClick = { onOpenSubPage(SettingsSubPage.WALLPAPER) }
            )
        }

        // Group 2: Favorites, Starred, Chat History
        SettingsGroupedCard {
            SettingsNavRow(
                icon = Icons.Outlined.FavoriteBorder,
                title = "Favorites",
                trailingText = if (favoriteCount > 0) "$favoriteCount" else null,
                testTag = "settings_row_favorites",
                onClick = { onOpenSubPage(SettingsSubPage.FAVORITES) }
            )
            SettingsInsetDivider()
            SettingsNavRow(
                icon = Icons.Outlined.StarOutline,
                title = "Starred Messages",
                trailingText = if (starredCount > 0) "$starredCount" else null,
                testTag = "settings_row_starred",
                onClick = { onOpenSubPage(SettingsSubPage.STARRED) }
            )
            SettingsInsetDivider()
            SettingsNavRow(
                icon = Icons.Outlined.History,
                title = "Chat History",
                trailingText = "$totalMessageCount msgs",
                testTag = "settings_row_chat_history",
                onClick = { onOpenSubPage(SettingsSubPage.CHAT_HISTORY) }
            )
        }

        // Group 3: Vault & Global Relays
        SettingsGroupedCard {
            SettingsNavRow(
                icon = Icons.Outlined.Shield,
                title = "Vault & Security",
                trailingText = "E2EE",
                testTag = "settings_row_vault",
                onClick = onOpenSecuritySheet
            )
            SettingsInsetDivider()
            SettingsNavRow(
                icon = Icons.Outlined.Public,
                title = "Global Relays",
                trailingText = "$connectedRelays/$totalRelays live",
                testTag = "settings_row_relays",
                onClick = onReconnectRelays
            )
        }

        Text(
            text = "cœur · End-to-end encrypted · Zero accounts",
            style = MaterialTheme.typography.labelMedium,
            color = tokens.inkTertiary,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 6.dp, bottom = 20.dp)
        )
    }
}

@Composable
fun AppearanceSettingsScreen(
    config: CoeurAppearanceConfig,
    onSelectAccent: (CoeurAccentPalette) -> Unit,
    onSelectDoodle: (CoeurDoodle) -> Unit,
    onDoodleIntensityChanged: (Float) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val tokens = LocalCoeurTokens.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasGrouped)
            .statusBarsPadding()
            .testTag("appearance_settings_screen")
    ) {
        SettingsSubHeader(title = "Appearance", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Live Mini Chat Preview
            LiveChatThemePreview(config = config, heightDp = 176)

            // 2-Color Palette Selector (White + 1 Accent)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ACCENT COLOR (PAIRED WITH PURE WHITE)",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.inkSecondary,
                    modifier = Modifier.padding(start = 6.dp)
                )
                SettingsGroupedCard {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CoeurAccentPalette.entries.chunked(4).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                rowItems.forEach { palette ->
                                    val selected = config.accent == palette
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onSelectAccent(palette) }
                                            .padding(vertical = 4.dp)
                                            .testTag("accent_swatch_${palette.name.lowercase()}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .border(
                                                    width = if (selected) 2.5.dp else 1.dp,
                                                    color = if (selected) palette.deep else tokens.hairline,
                                                    shape = CircleShape
                                                )
                                                .padding(3.dp)
                                        ) {
                                            // Split circle showing deep accent + soft companion over white
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(CircleShape)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .background(palette.deep)
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .background(palette.soft)
                                                )
                                            }
                                            if (selected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .align(Alignment.Center)
                                                        .clip(CircleShape)
                                                        .background(Color.White),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Filled.Check,
                                                        contentDescription = "Selected",
                                                        tint = palette.deep,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = palette.displayName,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (selected) palette.deep else tokens.inkSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 15 Custom Vector Doodles Picker + Clean
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "CHAT DOODLE PATTERN (15 DESIGNS)",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.inkSecondary,
                    modifier = Modifier.padding(start = 6.dp)
                )
                SettingsGroupedCard {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CoeurDoodle.entries.chunked(4).forEach { rowDoodles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowDoodles.forEach { doodle ->
                                    val selected = config.doodle == doodle
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onSelectDoodle(doodle) }
                                            .testTag("doodle_tile_${doodle.name.lowercase()}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(62.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .border(
                                                    width = if (selected) 2.dp else 0.8.dp,
                                                    color = if (selected) tokens.accentDeep else tokens.hairline,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                        ) {
                                            CoeurChatBackdrop(
                                                config = config.copy(doodle = doodle, doodleIntensity = 0.95f),
                                                tileScale = 0.52f
                                            )
                                            if (selected) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(4.dp)
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(tokens.accentDeep),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Filled.Check,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(10.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = doodle.displayName,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = if (selected) tokens.accentDeep else tokens.inkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Doodle Intensity Slider
            if (config.doodle != CoeurDoodle.NONE) {
                SettingsGroupedCard {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Doodle Opacity", style = MaterialTheme.typography.titleMedium, color = tokens.inkPrimary)
                            Spacer(Modifier.weight(1f))
                            Text(
                                "${(config.doodleIntensity * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.accentDeep
                            )
                        }
                        Slider(
                            value = config.doodleIntensity,
                            onValueChange = onDoodleIntensityChanged,
                            valueRange = 0.25f..1.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = tokens.accentDeep,
                                activeTrackColor = tokens.accentDeep,
                                inactiveTrackColor = tokens.accentSoft.copy(alpha = 0.5f)
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun WallpaperSettingsScreen(
    config: CoeurAppearanceConfig,
    onSelectWallpaper: (CoeurWallpaper) -> Unit,
    onSelectDoodle: (CoeurDoodle) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val tokens = LocalCoeurTokens.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasGrouped)
            .statusBarsPadding()
            .testTag("wallpaper_settings_screen")
    ) {
        SettingsSubHeader(title = "Wallpaper", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            LiveChatThemePreview(config = config, heightDp = 210)

            Text(
                text = "5 DEFAULT WALLPAPERS",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.inkSecondary,
                modifier = Modifier.padding(start = 6.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CoeurWallpaper.entries.forEach { wp ->
                    val selected = config.wallpaper == wp
                    Surface(
                        onClick = { onSelectWallpaper(wp) },
                        shape = RoundedCornerShape(16.dp),
                        color = tokens.white,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 0.75.dp,
                            color = if (selected) tokens.accentDeep else tokens.hairline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wallpaper_option_${wp.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 64.dp, height = 52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(0.75.dp, tokens.hairline, RoundedCornerShape(10.dp))
                            ) {
                                CoeurChatBackdrop(
                                    config = config.copy(wallpaper = wp),
                                    tileScale = 0.5f
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = wp.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.inkPrimary
                                )
                                Text(
                                    text = wp.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.inkSecondary
                                )
                            }
                            if (selected) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = "Active",
                                    tint = tokens.accentDeep
                                )
                            }
                        }
                    }
                }
            }

            // Quick doodle strip
            Text(
                text = "PAIR WITH DOODLE",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.inkSecondary,
                modifier = Modifier.padding(start = 6.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CoeurDoodle.entries.forEach { doodle ->
                    val selected = config.doodle == doodle
                    Surface(
                        onClick = { onSelectDoodle(doodle) },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) tokens.accentDeep else tokens.white,
                        border = BorderStroke(0.8.dp, if (selected) tokens.accentDeep else tokens.hairline)
                    ) {
                        Text(
                            text = doodle.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else tokens.inkPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun FavoritesSettingsScreen(
    rooms: List<ChatRoom>,
    onToggleFavorite: (String) -> Unit,
    onOpenRoom: (ChatRoom) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val tokens = LocalCoeurTokens.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasGrouped)
            .statusBarsPadding()
            .testTag("favorites_settings_screen")
    ) {
        SettingsSubHeader(title = "Favorites", onBack = onBack)

        if (rooms.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Add contacts to mark Favorites.", style = MaterialTheme.typography.bodyLarge, color = tokens.inkSecondary)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(rooms, key = { it.id }) { room ->
                    Surface(
                        onClick = { onOpenRoom(room) },
                        shape = RoundedCornerShape(16.dp),
                        color = tokens.white,
                        border = BorderStroke(0.6.dp, tokens.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(room.title, style = MaterialTheme.typography.titleMedium, color = tokens.inkPrimary)
                                Text(
                                    room.lastPreview.ifBlank { "Encrypted chat" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onToggleFavorite(room.id) },
                                modifier = Modifier.testTag("favorite_toggle_${room.id}")
                            ) {
                                Icon(
                                    imageVector = if (room.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Toggle favorite",
                                    tint = if (room.isFavorite) tokens.accentDeep else tokens.inkTertiary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StarredMessagesScreen(
    starredMessages: List<StarredMessageItem>,
    onUnstar: (String) -> Unit,
    onOpenRoomById: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val tokens = LocalCoeurTokens.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasGrouped)
            .statusBarsPadding()
            .testTag("starred_messages_screen")
    ) {
        SettingsSubHeader(title = "Starred Messages", onBack = onBack)

        if (starredMessages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Outlined.StarOutline,
                        contentDescription = null,
                        tint = tokens.accentDeep,
                        modifier = Modifier.size(40.dp)
                    )
                    Text("No starred messages", style = MaterialTheme.typography.titleLarge, color = tokens.inkPrimary)
                    Text(
                        "Long-press any message in a chat to star it here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.inkSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(starredMessages, key = { it.message.id }) { item ->
                    val payload = item.message.innerPayload
                    val dateStr = remember(item.message.createdAtMs) {
                        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(item.message.createdAtMs))
                    }
                    Surface(
                        onClick = { onOpenRoomById(item.message.roomId) },
                        shape = RoundedCornerShape(16.dp),
                        color = tokens.white,
                        border = BorderStroke(0.6.dp, tokens.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = item.roomTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.accentDeep,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(dateStr, style = MaterialTheme.typography.labelSmall, color = tokens.inkTertiary)
                                IconButton(
                                    onClick = { onUnstar(item.message.id) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Filled.Star, contentDescription = "Unstar", tint = tokens.accentDeep, modifier = Modifier.size(18.dp))
                                }
                            }
                            Text(
                                text = payload?.body?.ifBlank { "Encrypted attachment" } ?: "Encrypted message",
                                style = MaterialTheme.typography.bodyLarge,
                                color = tokens.inkPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatHistoryScreen(
    rooms: List<ChatRoom>,
    totalMessageCount: Int,
    onClearRoomHistory: (String) -> Unit,
    onClearAllHistory: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val tokens = LocalCoeurTokens.current
    var confirmClearAll by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasGrouped)
            .statusBarsPadding()
            .testTag("chat_history_screen")
    ) {
        SettingsSubHeader(title = "Chat History", onBack = onBack)

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SettingsGroupedCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Encrypted Chats", style = MaterialTheme.typography.labelMedium, color = tokens.inkSecondary)
                            Text(
                                rooms.size.toString(),
                                style = MaterialTheme.typography.displayMedium.copy(fontFamily = CoeurSerifFont),
                                color = tokens.inkPrimary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Stored Messages", style = MaterialTheme.typography.labelMedium, color = tokens.inkSecondary)
                            Text(
                                totalMessageCount.toString(),
                                style = MaterialTheme.typography.displayMedium.copy(fontFamily = CoeurSerifFont),
                                color = tokens.accentDeep
                            )
                        }
                    }
                }
            }

            if (rooms.isNotEmpty()) {
                item {
                    Text(
                        text = "CLEAR BY CHAT",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.inkSecondary,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }

                items(rooms, key = { it.id }) { room ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.white,
                        border = BorderStroke(0.6.dp, tokens.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(room.title, style = MaterialTheme.typography.titleMedium, color = tokens.inkPrimary)
                                Text(
                                    room.lastPreview.ifBlank { "No messages" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = { onClearRoomHistory(room.id) }) {
                                Text("Clear", color = tokens.accentDeep)
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { confirmClearAll = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("clear_all_history_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFFC8322B).copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = tokens.white,
                        contentColor = Color(0xFFC8322B)
                    )
                ) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Clear All Chat History")
                }
            }
        }
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            containerColor = tokens.white,
            title = { Text("Clear all chat history?", color = tokens.inkPrimary) },
            text = {
                Text(
                    "All locally stored messages across every chat will be permanently removed. Your contacts and identity stay intact.",
                    color = tokens.inkSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearAll = false
                        onClearAllHistory()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC8322B), contentColor = Color.White)
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text("Cancel", color = tokens.inkPrimary)
                }
            }
        )
    }
}

@Composable
private fun LiveChatThemePreview(
    config: CoeurAppearanceConfig,
    heightDp: Int
) {
    val tokens = LocalCoeurTokens.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, tokens.hairline, RoundedCornerShape(20.dp))
    ) {
        CoeurChatBackdrop(config = config)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 4.dp),
                color = tokens.white,
                border = BorderStroke(0.6.dp, tokens.hairline),
                shadowElevation = 1.dp
            ) {
                Text(
                    text = "Hey! This looks so clean ✨",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.inkPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            Surface(
                modifier = Modifier.align(Alignment.End),
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp),
                color = config.accent.outgoingBubble,
                border = BorderStroke(0.6.dp, config.accent.soft),
                shadowElevation = 0.5.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${config.accent.displayName} + ${config.doodle.displayName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.inkPrimary
                    )
                    Icon(
                        Icons.Filled.DoneAll,
                        contentDescription = null,
                        tint = config.accent.deep,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSubHeader(title: String, onBack: () -> Unit) {
    val tokens = LocalCoeurTokens.current
    Surface(color = tokens.white, shadowElevation = 0.5.dp) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_sub_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = tokens.accentDeep)
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.inkPrimary
                )
            }
            HorizontalDivider(thickness = 0.6.dp, color = tokens.hairline)
        }
    }
}

@Composable
private fun SettingsGroupedCard(content: @Composable ColumnScope.() -> Unit) {
    val tokens = LocalCoeurTokens.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = tokens.white,
        border = BorderStroke(0.6.dp, tokens.hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(content = content)
    }
}

@Composable
private fun SettingsInsetDivider() {
    val tokens = LocalCoeurTokens.current
    HorizontalDivider(
        modifier = Modifier.padding(start = 54.dp, end = 16.dp),
        thickness = 0.6.dp,
        color = tokens.hairline
    )
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    trailingText: String? = null,
    testTag: String,
    onClick: () -> Unit
) {
    val tokens = LocalCoeurTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(tokens.accentSoft.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.accentDeep,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = tokens.inkPrimary,
            modifier = Modifier.weight(1f)
        )
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = tokens.inkTertiary,
            modifier = Modifier.size(20.dp)
        )
    }
}
