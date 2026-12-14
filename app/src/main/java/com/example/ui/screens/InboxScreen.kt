package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.*
import com.example.ui.adaptive.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InboxScreen(
    identity: LocalIdentity?,
    connectedRelays: Int,
    totalRelays: Int,
    rooms: List<ChatRoom>,
    unlockedRoomIds: Set<String>,
    panicReceipt: PanicWipeReceipt?,
    headerPanicTapCount: Int,
    onHeaderPanicTap: () -> Unit,
    onOpenRoom: (ChatRoom) -> Unit,
    onOpenCreateRoom: () -> Unit,
    onOpenConnectDialog: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenIdentitySheet: () -> Unit,
    onOpenSecuritySheet: () -> Unit,
    onDismissPanicReceipt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val parallaxOffsetPx by remember {
        derivedStateOf {
            (listState.firstVisibleItemIndex * 220f) + listState.firstVisibleItemScrollOffset.toFloat()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = CuttingMatDeep,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenCreateRoom,
                containerColor = StudioCoral,
                contentColor = StudioInk,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .navigationBarsPadding()
                    .border(1.5.dp, StudioInk, RoundedCornerShape(14.dp))
                    .testTag("new_room_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "New room")
            }
        }
    ) { innerPadding ->
        CuttingMatStudioBackground(
            modifier = Modifier.padding(innerPadding),
            parallaxOffsetPx = parallaxOffsetPx
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(
                    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 16.dp,
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 92.dp,
                    start = 18.dp,
                    end = 18.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Cream Paper Editorial Masthead Card
                item(key = "masthead") {
                    TactileStudioCard(
                        backgroundColor = CreamPaper,
                        borderColor = StudioInk,
                        shadowOffset = 4.dp,
                        cornerRadius = 16.dp,
                        isDarkSurface = false
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AngledPriorityTag(
                                    label = "STUDIO • ZERO-GRAPH",
                                    backgroundColor = WarmSand,
                                    contentColor = StudioInk,
                                    angleDegrees = -2.2f
                                )
                                StampedStatusPill(
                                    text = if (connectedRelays > 0) "RELAYS LIVE" else "CONNECTING",
                                    accentColor = if (connectedRelays > 0) CuttingMatCenter else StudioCoral,
                                    backgroundColor = if (connectedRelays > 0) {
                                        RelayPhosphorMint.copy(alpha = 0.22f)
                                    } else {
                                        StudioCoral.copy(alpha = 0.16f)
                                    },
                                    borderColor = StudioInk,
                                    pulseDot = true
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(onClick = onHeaderPanicTap)
                                        .testTag("inbox_panic_masthead"),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.inbox_title),
                                            style = TabularHeroNumberStyle,
                                            color = StudioInk
                                        )
                                        if (headerPanicTapCount > 0) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                repeat(3) { i ->
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (i < headerPanicTapCount) BurnEmber else StudioInk.copy(alpha = 0.2f)
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = if (identity != null) "@${identity.ephemeralHandle}" else "LOCAL KEYPAIR",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = StudioCobalt,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${"%02d".format(connectedRelays)}/${"%02d".format(totalRelays)}",
                                        style = MaterialTheme.typography.displayMedium,
                                        color = StudioInk
                                    )
                                    DotMatrixGraphic(
                                        rows = 2,
                                        columns = 8,
                                        activeColor = if (connectedRelays > 0) CuttingMatCenter else StudioCoral,
                                        inactiveColor = StudioInk.copy(alpha = 0.16f),
                                        activeFraction = if (totalRelays > 0) connectedRelays.toFloat() / totalRelays.toFloat() else 0f,
                                        patternSeed = 19,
                                        dotSize = 3.5.dp,
                                        spacing = 2.5.dp
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Color-Blocked 2x2 Tactile Action Grid (Coral, Warm Sand, Cobalt, Dark Grain)
                item(key = "action_grid") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StudioActionTile(
                                microLabel = "01 • PEER",
                                title = "ADD @USER",
                                icon = Icons.Filled.PersonAdd,
                                backgroundColor = StudioCoral,
                                contentColor = StudioInk,
                                microColor = Color(0xFF33140E),
                                isDarkSurface = false,
                                testTagName = "connect_peer_icon_button",
                                onClick = onOpenConnectDialog,
                                modifier = Modifier.weight(1f)
                            )
                            StudioActionTile(
                                microLabel = "02 • OPTIC",
                                title = "SCAN QR",
                                icon = Icons.Filled.QrCodeScanner,
                                backgroundColor = WarmSand,
                                contentColor = WarmSandInk,
                                microColor = WarmSandMuted,
                                isDarkSurface = false,
                                testTagName = "scan_qr_icon_button",
                                onClick = onOpenQrScanner,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StudioActionTile(
                                microLabel = "03 • CARD",
                                title = "MY QR ID",
                                icon = Icons.Filled.QrCode2,
                                backgroundColor = StudioCobalt,
                                contentColor = CreamPaper,
                                microColor = Color(0xFFC8DCF8),
                                isDarkSurface = true,
                                testTagName = "identity_qr_button",
                                onClick = onOpenIdentitySheet,
                                modifier = Modifier.weight(1f)
                            )
                            StudioActionTile(
                                microLabel = "04 • WIPE",
                                title = "VAULT",
                                icon = Icons.Filled.Shield,
                                backgroundColor = DarkTexturedGrain,
                                contentColor = ChalkWhite,
                                microColor = BurnEmber,
                                iconTint = BurnEmber,
                                isDarkSurface = true,
                                testTagName = "vault_security_button",
                                onClick = onOpenSecuritySheet,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (panicReceipt != null) {
                    item(key = "panic_banner") {
                        TactileStudioCard(
                            backgroundColor = DarkTexturedGrain,
                            borderColor = BurnEmber,
                            shadowColor = StudioInk,
                            isDarkSurface = true
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("KEYS WIPED", style = MaterialTheme.typography.headlineMedium, color = BurnEmber)
                                    Text(
                                        text = "NEW HANDLE • @${panicReceipt.newHandle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ChalkWhite
                                    )
                                }
                                IconButton(onClick = onDismissPanicReceipt) {
                                    Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = SilverMuted)
                                }
                            }
                        }
                    }
                }

                // 3. Editorial Grid Section Header on the Cutting Mat
                item(key = "channels_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "ENCRYPTED STREAMS",
                                style = MaterialTheme.typography.labelSmall,
                                color = CuttingMatCrosshair
                            )
                            Text(
                                text = "CHANNELS",
                                style = MaterialTheme.typography.headlineLarge,
                                color = ChalkWhite
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DotMatrixGraphic(
                                rows = 2,
                                columns = 6,
                                activeColor = RelayPhosphorMint,
                                inactiveColor = CuttingMatGridMajor,
                                activeFraction = if (rooms.isNotEmpty()) 1f else 0.35f,
                                dotSize = 3.dp,
                                spacing = 2.5.dp
                            )
                            Text(
                                text = "%02d".format(rooms.size),
                                style = MaterialTheme.typography.displayMedium,
                                color = WarmSand
                            )
                        }
                    }
                }

                if (rooms.isEmpty()) {
                    item(key = "empty_inbox") {
                        TactileStudioCard(
                            backgroundColor = CreamPaper,
                            borderColor = StudioInk,
                            shadowOffset = 4.dp,
                            cornerRadius = 16.dp,
                            isDarkSurface = false
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AngledPriorityTag(
                                        label = "STANDBY",
                                        backgroundColor = WarmSand,
                                        contentColor = StudioInk,
                                        angleDegrees = 2.1f
                                    )
                                    DotMatrixGraphic(
                                        rows = 3,
                                        columns = 7,
                                        activeColor = StudioInk.copy(alpha = 0.65f),
                                        inactiveColor = StudioInk.copy(alpha = 0.14f),
                                        activeFraction = 0.6f,
                                        patternSeed = 7,
                                        dotSize = 3.dp,
                                        spacing = 3.dp
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "EMPTY WORKBENCH",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CreamPaperMuted
                                    )
                                    Text(
                                        text = "NO CHATS YET",
                                        style = MaterialTheme.typography.displayMedium,
                                        color = StudioInk
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = onOpenConnectDialog,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.5.dp, StudioInk),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StudioCoral,
                                            contentColor = StudioInk
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("empty_connect_button")
                                    ) {
                                        Icon(Icons.Filled.AlternateEmail, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("ADD @USER", style = MaterialTheme.typography.labelLarge)
                                    }

                                    Button(
                                        onClick = onOpenCreateRoom,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.5.dp, StudioInk),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = DarkTexturedGrain,
                                            contentColor = ChalkWhite
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("empty_new_room_button")
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("NEW ROOM", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(rooms, key = { _, r -> r.id }) { index, room ->
                        AdaptiveInboxRoomCard(
                            room = room,
                            index = index,
                            isSessionUnlocked = unlockedRoomIds.contains(room.id),
                            onClick = { onOpenRoom(room) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioActionTile(
    microLabel: String,
    title: String,
    icon: ImageVector,
    backgroundColor: Color,
    contentColor: Color,
    microColor: Color,
    isDarkSurface: Boolean,
    testTagName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = contentColor
) {
    TactileStudioCard(
        backgroundColor = backgroundColor,
        borderColor = StudioInk,
        shadowOffset = 3.5.dp,
        cornerRadius = 14.dp,
        isDarkSurface = isDarkSurface,
        onClick = onClick,
        modifier = modifier.testTag(testTagName)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 74.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = microLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = microColor,
                    maxLines = 1
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = contentColor,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(contentColor.copy(alpha = if (isDarkSurface) 0.12f else 0.10f))
                    .border(1.dp, contentColor.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun AdaptiveInboxRoomCard(
    room: ChatRoom,
    index: Int,
    isSessionUnlocked: Boolean,
    onClick: () -> Unit
) {
    val timeLabel = SimpleDateFormat("HH:mm", Locale.US).format(Date(room.lastActivityMs))

    // Color-blocked tactile card palette mapped to room mood & studio variety
    data class RoomCardStock(
        val bg: Color,
        val fg: Color,
        val muted: Color,
        val stickerBg: Color,
        val stickerFg: Color,
        val tag: String,
        val isDark: Boolean,
        val angle: Float
    )

    val stock = when (room.mood) {
        RoomMood.GROUP_PLANNING -> RoomCardStock(
            bg = CreamPaper,
            fg = StudioInk,
            muted = CreamPaperMuted,
            stickerBg = StudioCoral,
            stickerFg = StudioInk,
            tag = "GROUP",
            isDark = false,
            angle = -2.2f
        )
        RoomMood.EPHEMERAL_BURN -> RoomCardStock(
            bg = DarkTexturedGrain,
            fg = ChalkWhite,
            muted = SilverMuted,
            stickerBg = BurnEmber,
            stickerFg = ChalkWhite,
            tag = "BURN",
            isDark = true,
            angle = 2.0f
        )
        RoomMood.PRIVATE_DM -> {
            if (index % 2 == 0) {
                RoomCardStock(
                    bg = WarmSand,
                    fg = WarmSandInk,
                    muted = WarmSandMuted,
                    stickerBg = StudioCobalt,
                    stickerFg = CreamPaper,
                    tag = "DM",
                    isDark = false,
                    angle = -1.8f
                )
            } else {
                RoomCardStock(
                    bg = StudioCobalt,
                    fg = CreamPaper,
                    muted = Color(0xFFD0E1FA),
                    stickerBg = WarmSand,
                    stickerFg = StudioInk,
                    tag = "DM",
                    isDark = true,
                    angle = 1.9f
                )
            }
        }
    }

    TactileStudioCard(
        backgroundColor = stock.bg,
        borderColor = StudioInk,
        shadowOffset = 3.5.dp,
        cornerRadius = 15.dp,
        isDarkSurface = stock.isDark,
        onClick = onClick,
        modifier = Modifier.testTag("room_card_${room.id}")
    ) {
        if (room.mood == RoomMood.GROUP_PLANNING) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            ) {
                Box(Modifier.weight(1f).fillMaxHeight().background(StudioCoral))
                Box(Modifier.weight(1f).fillMaxHeight().background(WarmSand))
                Box(Modifier.weight(1f).fillMaxHeight().background(StudioCobalt))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AngledPriorityTag(
                        label = stock.tag,
                        backgroundColor = stock.stickerBg,
                        contentColor = stock.stickerFg,
                        angleDegrees = stock.angle
                    )
                    Text(
                        text = "EP#${"%02d".format(room.epochNumber)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = stock.muted
                    )
                    if (room.isLocked) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Locked",
                            tint = if (isSessionUnlocked) RelayPhosphorMint else stock.stickerBg,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DotMatrixGraphic(
                        rows = 2,
                        columns = 4,
                        activeColor = stock.fg.copy(alpha = 0.65f),
                        inactiveColor = stock.fg.copy(alpha = 0.16f),
                        patternSeed = room.epochNumber + index,
                        dotSize = 2.8.dp,
                        spacing = 2.dp
                    )
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = stock.fg
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = room.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = stock.fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (room.isLocked && !isSessionUnlocked) "LOCKED • PIN REQUIRED" else room.lastPreview.ifBlank { room.subtitle },
                    style = MaterialTheme.typography.bodyMedium,
                    color = stock.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CreateRoomDialog(
    onCreate: (title: String, mood: RoomMood, burnTtlSeconds: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedMood by remember { mutableStateOf(RoomMood.GROUP_PLANNING) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CreamPaper,
        titleContentColor = StudioInk,
        textContentColor = StudioInk,
        shape = RoundedCornerShape(16.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("NEW ROOM", style = MaterialTheme.typography.headlineLarge, color = StudioInk)
                AngledPriorityTag(
                    label = "E2EE",
                    backgroundColor = WarmSand,
                    contentColor = StudioInk,
                    angleDegrees = -2.5f
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("Room name", color = CreamPaperMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_room_title_input"),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = StudioInk,
                        unfocusedTextColor = StudioInk,
                        focusedContainerColor = EditorialCardCream,
                        unfocusedContainerColor = EditorialCardCream,
                        focusedBorderColor = StudioInk,
                        unfocusedBorderColor = StudioInk.copy(alpha = 0.4f)
                    )
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        Triple(RoomMood.PRIVATE_DM, "DM", WarmSand),
                        Triple(RoomMood.GROUP_PLANNING, "GROUP", StudioCobalt),
                        Triple(RoomMood.EPHEMERAL_BURN, "BURN", StudioCoral)
                    ).forEach { (mood, label, activeColor) ->
                        val selected = selectedMood == mood
                        val fg = if (selected && mood == RoomMood.GROUP_PLANNING) CreamPaper else StudioInk
                        Surface(
                            onClick = { selectedMood = mood },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) activeColor else EditorialCardCream,
                            border = BorderStroke(if (selected) 1.8.dp else 1.dp, StudioInk)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = fg
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, selectedMood, if (selectedMood == RoomMood.EPHEMERAL_BURN) 120 else 0) },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.5.dp, StudioInk),
                colors = ButtonDefaults.buttonColors(containerColor = StudioCoral, contentColor = StudioInk),
                modifier = Modifier.testTag("confirm_create_room_button")
            ) {
                Text("CREATE", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = CreamPaperMuted, style = MaterialTheme.typography.labelLarge) }
        }
    )
}

@Composable
fun ConnectPeerDialog(
    isConnecting: Boolean,
    onConnect: (input: String) -> Unit,
    onScanQr: () -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CreamPaper,
        titleContentColor = StudioInk,
        textContentColor = StudioInk,
        shape = RoundedCornerShape(16.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("CONNECT", style = MaterialTheme.typography.headlineLarge, color = StudioInk)
                AngledPriorityTag(
                    label = "@USER / QR",
                    backgroundColor = StudioCoral,
                    contentColor = StudioInk,
                    angleDegrees = 2.0f
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("@username or CPH-code", color = CreamPaperMuted) },
                    singleLine = true,
                    enabled = !isConnecting,
                    modifier = Modifier.fillMaxWidth().testTag("connect_input"),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = StudioInk,
                        unfocusedTextColor = StudioInk,
                        focusedContainerColor = EditorialCardCream,
                        unfocusedContainerColor = EditorialCardCream,
                        focusedBorderColor = StudioInk,
                        unfocusedBorderColor = StudioInk.copy(alpha = 0.45f)
                    )
                )

                Surface(
                    onClick = onScanQr,
                    enabled = !isConnecting,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dialog_scan_qr_button"),
                    shape = RoundedCornerShape(10.dp),
                    color = WarmSand,
                    border = BorderStroke(1.5.dp, StudioInk)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = StudioInk, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("SCAN QR CODE", style = MaterialTheme.typography.labelLarge, color = StudioInk)
                    }
                }

                if (isConnecting) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = StudioCobalt)
                        Text("SEARCHING RELAYS…", style = MaterialTheme.typography.labelSmall, color = StudioCobalt)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConnect(input) },
                enabled = !isConnecting && input.trim().length >= 3,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.5.dp, StudioInk),
                colors = ButtonDefaults.buttonColors(containerColor = StudioCobalt, contentColor = CreamPaper),
                modifier = Modifier.testTag("confirm_connect_button")
            ) {
                Text("CONNECT", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = CreamPaperMuted, style = MaterialTheme.typography.labelLarge) }
        }
    )
}
