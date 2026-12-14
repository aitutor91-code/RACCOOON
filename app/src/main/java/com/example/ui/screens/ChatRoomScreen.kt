package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.adaptive.AdaptiveVisualEngine
import com.example.ui.theme.CoeurChatBackdrop
import com.example.ui.theme.CoeurSerifFont
import com.example.ui.theme.LocalCoeurTokens
import com.example.viewmodel.ComposerMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatRoomScreen(
    room: ChatRoom,
    messages: List<DecryptedMessage>,
    myHandle: String,
    isRelayInspectorActive: Boolean,
    composerMode: ComposerMode,
    composerText: String,
    transferProgress: TransferProgressState?,
    currentTimeMs: Long,
    onBack: () -> Unit,
    onHeaderPanicTap: () -> Unit,
    onToggleRelayInspector: (Boolean) -> Unit,
    onToggleDmTone: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleMessageStarred: (String) -> Unit,
    onClearRoomHistory: () -> Unit,
    onOpenWallpaperSettings: () -> Unit,
    onStartAudioCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onOpenCamera: () -> Unit,
    onPickAnyFile: () -> Unit,
    onPickMedia: () -> Unit,
    onSaveAttachment: (FileAttachmentData) -> Unit,
    onOpenRoomControls: () -> Unit,
    onComposerTextChanged: (String) -> Unit,
    onComposerModeChanged: (ComposerMode) -> Unit,
    onSendText: () -> Unit,
    onPostPoll: (String, List<String>, CardTone) -> Unit,
    onPostSplit: (String, Double, CardTone) -> Unit,
    onVotePoll: (String, String) -> Unit,
    onToggleSplitSettled: (String, String) -> Unit
) {
    BackHandler(onBack = onBack)

    val tokens = LocalCoeurTokens.current
    val visual = AdaptiveVisualEngine.resolveForRoom(room, isRelayInspectorActive)
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    var showRoomMenu by remember { mutableStateOf(false) }
    var selectedMessageForMenu by remember { mutableStateOf<DecryptedMessage?>(null) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.white)
            .testTag("chat_room_screen")
    ) {
        // iOS WhatsApp Translucent White Top Navigation Bar
        Surface(
            color = tokens.white,
            shadowElevation = 0.5.dp
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = tokens.accentDeep,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Circular Contact Avatar
                    val initial = room.title.removePrefix("@").firstOrNull()?.uppercaseChar()?.toString() ?: "C"
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(tokens.surfaceTint)
                            .border(1.dp, tokens.accentSoft, CircleShape)
                            .combinedClickable(onClick = onOpenRoomControls),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = CoeurSerifFont),
                            color = tokens.accentDeep
                        )
                    }

                    Spacer(Modifier.width(10.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .combinedClickable(onClick = onOpenRoomControls)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = room.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = tokens.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (room.isFavorite) {
                                Icon(
                                    Icons.Filled.Favorite,
                                    contentDescription = "Favorite",
                                    tint = tokens.accentDeep,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isRelayInspectorActive) "Encrypted Envelope View" else "End-to-end encrypted",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.inkSecondary,
                            maxLines = 1
                        )
                    }

                    // Video Call button
                    IconButton(
                        onClick = onStartVideoCall,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("chat_video_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Videocam,
                            contentDescription = "Video call",
                            tint = tokens.accentDeep,
                            modifier = Modifier.size(23.dp)
                        )
                    }

                    // Voice Call button
                    IconButton(
                        onClick = onStartAudioCall,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("chat_audio_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Call,
                            contentDescription = "Voice call",
                            tint = tokens.accentDeep,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    // Three-dot Room Menu
                    Box {
                        IconButton(
                            onClick = { showRoomMenu = true },
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("chat_more_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Chat options",
                                tint = tokens.inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showRoomMenu,
                            onDismissRequest = { showRoomMenu = false },
                            containerColor = tokens.white,
                            shape = RoundedCornerShape(16.dp),
                            shadowElevation = 8.dp
                        ) {
                            DropdownMenuItem(
                                text = { Text("Wallpaper & Doodle", color = tokens.inkPrimary) },
                                leadingIcon = { Icon(Icons.Outlined.Wallpaper, contentDescription = null, tint = tokens.accentDeep) },
                                onClick = {
                                    showRoomMenu = false
                                    onOpenWallpaperSettings()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (room.isFavorite) "Remove Favorite" else "Add to Favorites", color = tokens.inkPrimary) },
                                leadingIcon = {
                                    Icon(
                                        if (room.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = null,
                                        tint = tokens.accentDeep
                                    )
                                },
                                onClick = {
                                    showRoomMenu = false
                                    onToggleFavorite()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Room Info & QR", color = tokens.inkPrimary) },
                                leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null, tint = tokens.accentDeep) },
                                onClick = {
                                    showRoomMenu = false
                                    onOpenRoomControls()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isRelayInspectorActive) "Show Messages" else "Inspect Ciphertext", color = tokens.inkPrimary) },
                                leadingIcon = { Icon(Icons.Outlined.Code, contentDescription = null, tint = tokens.accentDeep) },
                                onClick = {
                                    showRoomMenu = false
                                    onToggleRelayInspector(!isRelayInspectorActive)
                                }
                            )
                            HorizontalDivider(color = tokens.hairline)
                            DropdownMenuItem(
                                text = { Text("Clear Chat History", color = Color(0xFFC8322B)) },
                                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = Color(0xFFC8322B)) },
                                onClick = {
                                    showRoomMenu = false
                                    onClearRoomHistory()
                                }
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.6.dp, color = tokens.hairline)
            }
        }

        // File Transfer Progress Banner
        transferProgress?.let { progress ->
            Surface(
                color = tokens.surfaceTint,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${progress.statusLabel} · ${progress.fileName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${(progress.fraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.accentDeep
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { progress.fraction },
                        color = tokens.accentDeep,
                        trackColor = tokens.accentSoft.copy(alpha = 0.4f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }
        }

        // Message Feed over Selected Wallpaper + 15 Vector Doodles Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            CoeurChatBackdrop(config = tokens.config)

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // Classic WhatsApp centered E2EE notice pill at top of conversation
                item(key = "e2ee_notice_pill") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = tokens.surfaceTint.copy(alpha = 0.94f),
                            border = BorderStroke(0.75.dp, tokens.accentSoft.copy(alpha = 0.8f)),
                            shadowElevation = 0.5.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = tokens.accentDeep,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Messages and calls are end-to-end encrypted.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.inkSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    if (isRelayInspectorActive) {
                        RelayCipherEnvelopeCard(message = msg)
                    } else {
                        val payload = msg.innerPayload
                        if (payload == null) {
                            EpochEventBanner(message = msg, visual = visual)
                        } else {
                            when (payload.kind) {
                                MessageKind.TEXT -> WhatsAppTextBubble(
                                    message = msg,
                                    onLongClick = { selectedMessageForMenu = msg }
                                )
                                MessageKind.DECISION_POLL -> DecisionPollCard(
                                    message = msg,
                                    myHandle = myHandle,
                                    visual = visual,
                                    onVote = { optId -> onVotePoll(msg.id, optId) }
                                )
                                MessageKind.EXPENSE_SPLIT -> ExpenseSplitCard(
                                    message = msg,
                                    visual = visual,
                                    onToggleSettled = { handle -> onToggleSplitSettled(msg.id, handle) }
                                )
                                MessageKind.IMAGE_CAPTURE -> CapturedPhotoCard(
                                    message = msg,
                                    visual = visual,
                                    onSaveAttachment = onSaveAttachment
                                )
                                MessageKind.FILE_ATTACHMENT -> FileAttachmentCard(
                                    message = msg,
                                    visual = visual,
                                    onSaveAttachment = onSaveAttachment
                                )
                                MessageKind.SYSTEM_EPOCH -> EpochEventBanner(message = msg, visual = visual)
                            }
                        }
                    }
                }
            }
        }

        // Flush Zero-Gap iOS WhatsApp Bottom Composer
        AdaptiveComposerBar(
            composerMode = composerMode,
            text = composerText,
            onTextChanged = onComposerTextChanged,
            onModeChanged = onComposerModeChanged,
            onSendText = onSendText,
            onPostPoll = onPostPoll,
            onPostSplit = onPostSplit,
            onOpenCamera = onOpenCamera,
            onPickAnyFile = onPickAnyFile,
            onPickMedia = onPickMedia
        )
    }

    // Long-press Message Action Sheet (Star / Unstar & Copy)
    selectedMessageForMenu?.let { msg ->
        val body = msg.innerPayload?.body.orEmpty()
        AlertDialog(
            onDismissRequest = { selectedMessageForMenu = null },
            containerColor = tokens.white,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = if (body.length > 44) body.take(44) + "…" else body.ifBlank { "Message" },
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.inkPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ListItem(
                        headlineContent = {
                            Text(if (msg.isStarred) "Unstar Message" else "Star Message", color = tokens.inkPrimary)
                        },
                        leadingContent = {
                            Icon(
                                if (msg.isStarred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = null,
                                tint = tokens.accentDeep
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .combinedClickable(onClick = {
                                onToggleMessageStarred(msg.id)
                                selectedMessageForMenu = null
                            })
                    )
                    if (body.isNotBlank()) {
                        ListItem(
                            headlineContent = { Text("Copy Text", color = tokens.inkPrimary) },
                            leadingContent = {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = tokens.accentDeep)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(onClick = {
                                    clipboard.setText(AnnotatedString(body))
                                    selectedMessageForMenu = null
                                })
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedMessageForMenu = null }) {
                    Text("Close", color = tokens.accentDeep)
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WhatsAppTextBubble(
    message: DecryptedMessage,
    onLongClick: () -> Unit
) {
    val tokens = LocalCoeurTokens.current
    val payload = message.innerPayload ?: return
    val isFromMe = payload.isFromMe
    val timeLabel = remember(message.createdAtMs) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(message.createdAtMs))
    }

    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isFromMe) 18.dp else 4.dp,
        bottomEnd = if (isFromMe) 4.dp else 18.dp
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isFromMe) Alignment.End else Alignment.Start
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 78.dp, max = 304.dp)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {},
                    onLongClick = onLongClick
                )
                .testTag("message_bubble_${message.id}"),
            shape = bubbleShape,
            color = if (isFromMe) tokens.outgoingBubble else tokens.white,
            border = BorderStroke(
                width = 0.65.dp,
                color = if (isFromMe) tokens.accentSoft.copy(alpha = 0.85f) else tokens.hairline
            ),
            shadowElevation = if (isFromMe) 0.5.dp else 1.2.dp
        ) {
            Column(
                modifier = Modifier.padding(start = 13.dp, end = 11.dp, top = 8.dp, bottom = 7.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (!isFromMe && payload.trueSenderHandle.isNotBlank()) {
                    Text(
                        text = "@${payload.trueSenderHandle}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.accentDeep
                    )
                }

                Text(
                    text = payload.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.inkPrimary
                )

                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.isStarred) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Starred",
                            tint = tokens.accentDeep,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = tokens.inkSecondary.copy(alpha = 0.85f)
                    )
                    if (isFromMe) {
                        Icon(
                            imageVector = Icons.Filled.DoneAll,
                            contentDescription = "Delivered",
                            tint = tokens.accentDeep,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
