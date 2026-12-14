package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ChatRoom
import com.example.data.LocalIdentity
import com.example.data.PanicWipeReceipt
import com.example.ui.theme.CoeurSerifFont
import com.example.ui.theme.LocalCoeurTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ChatFilter(val label: String) {
    ALL("All"),
    FAVORITES("Favorites"),
    LOCKED("Locked")
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    identity: LocalIdentity,
    connectedRelays: Int,
    totalRelays: Int,
    rooms: List<ChatRoom>,
    unlockedRoomIds: Set<String>,
    panicReceipt: PanicWipeReceipt?,
    headerPanicTapCount: Int,
    onHeaderPanicTap: () -> Unit,
    onOpenRoom: (ChatRoom) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onClearRoomHistory: (String) -> Unit,
    onOpenStarredMessages: () -> Unit,
    onOpenCreateRoom: () -> Unit,
    onOpenConnectDialog: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenIdentitySheet: () -> Unit,
    onOpenSecuritySheet: () -> Unit,
    onDismissPanicReceipt: () -> Unit
) {
    val tokens = LocalCoeurTokens.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(ChatFilter.ALL) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var contextMenuRoom by remember { mutableStateOf<ChatRoom?>(null) }

    val filteredRooms = remember(rooms, searchQuery, activeFilter) {
        rooms.filter { room ->
            val matchesFilter = when (activeFilter) {
                ChatFilter.ALL -> true
                ChatFilter.FAVORITES -> room.isFavorite
                ChatFilter.LOCKED -> room.isLocked
            }
            val matchesSearch = if (searchQuery.isBlank()) {
                true
            } else {
                room.title.contains(searchQuery, ignoreCase = true) ||
                    room.lastPreview.contains(searchQuery, ignoreCase = true) ||
                    room.subtitle.contains(searchQuery, ignoreCase = true)
            }
            matchesFilter && matchesSearch
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.white)
            .statusBarsPadding()
            .testTag("inbox_screen")
    ) {
        // iOS WhatsApp Top Bar: Left [...] More Menu | Right [Camera] [+ New]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Surface(
                    onClick = { showOverflowMenu = true },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("inbox_more_menu_button"),
                    shape = CircleShape,
                    color = tokens.inputFill
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.MoreHoriz,
                            contentDescription = "More options",
                            tint = tokens.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false },
                    containerColor = tokens.white,
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 8.dp
                ) {
                    DropdownMenuItem(
                        text = { Text("Add Contact", style = MaterialTheme.typography.bodyLarge, color = tokens.inkPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.PersonAdd, contentDescription = null, tint = tokens.accentDeep) },
                        onClick = {
                            showOverflowMenu = false
                            onOpenConnectDialog()
                        },
                        modifier = Modifier.testTag("menu_add_contact")
                    )
                    DropdownMenuItem(
                        text = { Text("Scan QR Code", style = MaterialTheme.typography.bodyLarge, color = tokens.inkPrimary) },
                        leadingIcon = { Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = tokens.accentDeep) },
                        onClick = {
                            showOverflowMenu = false
                            onOpenQrScanner()
                        },
                        modifier = Modifier.testTag("menu_scan_qr")
                    )
                    DropdownMenuItem(
                        text = { Text("My QR Code", style = MaterialTheme.typography.bodyLarge, color = tokens.inkPrimary) },
                        leadingIcon = { Icon(Icons.Filled.QrCode2, contentDescription = null, tint = tokens.accentDeep) },
                        onClick = {
                            showOverflowMenu = false
                            onOpenIdentitySheet()
                        },
                        modifier = Modifier.testTag("menu_my_qr")
                    )
                    DropdownMenuItem(
                        text = { Text("New Group", style = MaterialTheme.typography.bodyLarge, color = tokens.inkPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.GroupAdd, contentDescription = null, tint = tokens.accentDeep) },
                        onClick = {
                            showOverflowMenu = false
                            onOpenCreateRoom()
                        },
                        modifier = Modifier.testTag("menu_new_group")
                    )
                    HorizontalDivider(color = tokens.hairline, modifier = Modifier.padding(vertical = 4.dp))
                    DropdownMenuItem(
                        text = { Text("Vault & Security", style = MaterialTheme.typography.bodyLarge, color = tokens.inkPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.Shield, contentDescription = null, tint = tokens.accentDeep) },
                        onClick = {
                            showOverflowMenu = false
                            onOpenSecuritySheet()
                        },
                        modifier = Modifier.testTag("menu_vault_security")
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // Quick QR / Camera circle
            Surface(
                onClick = onOpenQrScanner,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("inbox_qr_button"),
                shape = CircleShape,
                color = tokens.inputFill
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = "Scan QR",
                        tint = tokens.inkPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            // Primary Deep Accent "+" circular button (exact iOS WhatsApp signature)
            Surface(
                onClick = onOpenConnectDialog,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("inbox_new_chat_button"),
                shape = CircleShape,
                color = tokens.accentDeep
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "New chat",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        // Large iOS Display Title ("Chats") + minimalist relay status dot
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Chats",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 33.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp
                ),
                color = tokens.inkPrimary,
                modifier = Modifier
                    .combinedClickable(onClick = onHeaderPanicTap)
                    .testTag("inbox_brand_header")
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (connectedRelays > 0) tokens.accentDeep else tokens.hairline)
            )
            if (headerPanicTapCount > 0) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Wipe ${3 - headerPanicTapCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accentDeep
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Rounded iOS Search Bar
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(40.dp),
            shape = RoundedCornerShape(12.dp),
            color = tokens.inputFill
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = tokens.inkTertiary,
                    modifier = Modifier.size(19.dp)
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search",
                            style = MaterialTheme.typography.bodyLarge,
                            color = tokens.inkTertiary
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = tokens.inkPrimary),
                        cursorBrush = SolidColor(tokens.accentDeep),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inbox_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear search",
                            tint = tokens.inkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Horizontal iOS Filter Pills: All • Favorites • Locked • Starred
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChatFilter.entries.forEach { filter ->
                val selected = activeFilter == filter
                Surface(
                    onClick = { activeFilter = filter },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) tokens.accentSoft.copy(alpha = 0.55f) else tokens.inputFill,
                    modifier = Modifier.testTag("filter_pill_${filter.name.lowercase()}")
                ) {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) tokens.accentDeep else tokens.inkSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }

            Surface(
                onClick = onOpenStarredMessages,
                shape = RoundedCornerShape(999.dp),
                color = tokens.inputFill,
                modifier = Modifier.testTag("filter_pill_starred")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.StarOutline,
                        contentDescription = null,
                        tint = tokens.accentDeep,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Starred",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = tokens.inkSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (panicReceipt != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp),
                color = tokens.surfaceTint,
                border = BorderStroke(1.dp, tokens.accentSoft)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Vault cleared · @${panicReceipt.newHandle}",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.inkPrimary
                        )
                        Text(
                            text = "${panicReceipt.purgedEnvelopesCount} messages purged",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.inkSecondary
                        )
                    }
                    TextButton(onClick = onDismissPanicReceipt) {
                        Text("Done", color = tokens.accentDeep)
                    }
                }
            }
        }

        // Chat List or Refined Empty State
        if (filteredRooms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(72.dp),
                        shape = CircleShape,
                        color = tokens.surfaceTint,
                        border = BorderStroke(1.dp, tokens.accentSoft.copy(alpha = 0.7f))
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(16.dp)) {
                            Image(
                                painter = painterResource(id = R.drawable.coeur_logo_mark),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                alpha = 0.75f
                            )
                        }
                    }

                    Text(
                        text = when {
                            searchQuery.isNotBlank() -> "No matching chats"
                            activeFilter == ChatFilter.FAVORITES -> "No favorite chats yet"
                            activeFilter == ChatFilter.LOCKED -> "No locked chats"
                            else -> "Start your first chat"
                        },
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = CoeurSerifFont),
                        color = tokens.inkPrimary
                    )

                    Text(
                        text = when {
                            activeFilter == ChatFilter.FAVORITES -> "Long-press any chat to add it to Favorites."
                            else -> "Add someone by @username, scan their QR, or share @${identity.ephemeralHandle}."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.inkSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )

                    if (activeFilter == ChatFilter.ALL && searchQuery.isBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onOpenConnectDialog,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.accentDeep,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.testTag("empty_connect_button")
                            ) {
                                Text("Add Contact")
                            }
                            Surface(
                                onClick = onOpenIdentitySheet,
                                shape = RoundedCornerShape(999.dp),
                                color = tokens.accentSoft.copy(alpha = 0.45f),
                                modifier = Modifier.testTag("empty_my_qr_button")
                            ) {
                                Text(
                                    text = "My QR",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.accentDeep,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filteredRooms, key = { it.id }) { room ->
                    val isStillLocked = room.isLocked && !unlockedRoomIds.contains(room.id)
                    WhatsAppChatRow(
                        room = room,
                        isStillLocked = isStillLocked,
                        onClick = { onOpenRoom(room) },
                        onLongClick = { contextMenuRoom = room }
                    )
                }
            }
        }
    }

    // Long-press quick action sheet on any chat row
    contextMenuRoom?.let { room ->
        ModalBottomSheet(
            onDismissRequest = { contextMenuRoom = null },
            containerColor = tokens.white,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = room.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.inkPrimary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                HorizontalDivider(color = tokens.hairline)
                ListItem(
                    headlineContent = {
                        Text(if (room.isFavorite) "Remove from Favorites" else "Add to Favorites")
                    },
                    leadingContent = {
                        Icon(
                            if (room.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            tint = tokens.accentDeep
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(onClick = {
                            onToggleFavorite(room.id)
                            contextMenuRoom = null
                        })
                )
                ListItem(
                    headlineContent = { Text("Clear Chat History", color = Color(0xFFC8322B)) },
                    leadingContent = {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = Color(0xFFC8322B))
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(onClick = {
                            onClearRoomHistory(room.id)
                            contextMenuRoom = null
                        })
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WhatsAppChatRow(
    room: ChatRoom,
    isStillLocked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val tokens = LocalCoeurTokens.current
    val initial = room.title.removePrefix("@").firstOrNull()?.uppercaseChar()?.toString() ?: "C"
    val timeLabel = remember(room.lastActivityMs) { formatInboxTime(room.lastActivityMs) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("room_row_${room.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Circular monogram avatar with soft golden accent ring for favorites
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(if (room.isFavorite) tokens.accentSoft.copy(alpha = 0.55f) else tokens.surfaceTint)
                    .border(
                        width = if (room.isFavorite) 1.5.dp else 1.dp,
                        color = if (room.isFavorite) tokens.accentDeep.copy(alpha = 0.55f) else tokens.hairline,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = CoeurSerifFont,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = tokens.accentDeep
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = room.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = tokens.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (room.unreadCount > 0) tokens.accentDeep else tokens.inkTertiary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isStillLocked) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Locked",
                            tint = tokens.accentDeep,
                            modifier = Modifier.size(14.dp)
                        )
                    } else if (room.lastPreview.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Filled.DoneAll,
                            contentDescription = null,
                            tint = tokens.accentDeep,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    Text(
                        text = when {
                            isStillLocked -> "Locked chat · Tap to unlock"
                            room.lastPreview.isNotBlank() -> room.lastPreview
                            else -> "Tap to start messaging"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (room.isFavorite) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = "Favorite",
                            tint = tokens.accentDeep.copy(alpha = 0.7f),
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    if (room.unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                                .clip(CircleShape)
                                .background(tokens.accentDeep)
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = room.unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Classic iOS inset hairline divider (aligned under text column)
        HorizontalDivider(
            modifier = Modifier.padding(start = 84.dp, end = 16.dp),
            thickness = 0.6.dp,
            color = tokens.hairline
        )
    }
}

private fun formatInboxTime(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    val now = System.currentTimeMillis()
    val diffHours = (now - epochMs) / (1000L * 60L * 60L)
    val pattern = if (diffHours < 24L) "h:mm a" else "MMM d"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(epochMs))
}
