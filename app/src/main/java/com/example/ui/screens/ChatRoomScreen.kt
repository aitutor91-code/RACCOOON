package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.*
import com.example.ui.adaptive.*
import com.example.ui.theme.*
import com.example.viewmodel.ComposerMode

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
    onToggleSplitSettled: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val targetVisual = AdaptiveVisualEngine.resolveForRoom(room, isRelayInspectorActive)
    val animatedMatCenter by animateColorAsState(
        targetValue = targetVisual.matCenter,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "room_mat_center"
    )
    val animatedMatEdge by animateColorAsState(
        targetValue = targetVisual.matEdge,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "room_mat_edge"
    )
    val animatedGridMajor by animateColorAsState(
        targetValue = targetVisual.matGridMajor,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "room_grid_major"
    )
    val animatedGridMinor by animateColorAsState(
        targetValue = targetVisual.matGridMinor,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "room_grid_minor"
    )

    val listState = rememberLazyListState()
    val parallaxOffsetPx by remember {
        derivedStateOf {
            (listState.firstVisibleItemIndex * 160f) + listState.firstVisibleItemScrollOffset.toFloat()
        }
    }

    LaunchedEffect(messages.size, isRelayInspectorActive) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    CuttingMatStudioBackground(
        modifier = modifier,
        matCenter = animatedMatCenter,
        matEdge = animatedMatEdge,
        gridMajorColor = animatedGridMajor,
        gridMinorColor = animatedGridMinor,
        leafShadowColor = targetVisual.leafShadowColor,
        showLeafShadows = targetVisual.showLeafShadows,
        isDark = targetVisual.isDark,
        parallaxOffsetPx = parallaxOffsetPx
    ) {
        // Column layout guarantees 0dp gap between keyboard and bottom composer bar!
        Column(modifier = Modifier.fillMaxSize()) {
            ChatRoomHeader(
                room = room,
                visual = targetVisual,
                isRelayInspectorActive = isRelayInspectorActive,
                onBack = onBack,
                onHeaderPanicTap = onHeaderPanicTap,
                onToggleRelayInspector = onToggleRelayInspector,
                onToggleDmTone = onToggleDmTone,
                onStartAudioCall = onStartAudioCall,
                onStartVideoCall = onStartVideoCall,
                onOpenRoomControls = onOpenRoomControls
            )

            if (transferProgress != null) {
                Surface(
                    color = DarkTexturedGrain,
                    border = BorderStroke(1.dp, RelayPhosphorMint.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${transferProgress.statusLabel}: ${transferProgress.fileName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChalkWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${(transferProgress.fraction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = RelayPhosphorMint
                            )
                        }
                        LinearProgressIndicator(
                            progress = { transferProgress.fraction },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            color = RelayPhosphorMint,
                            trackColor = Color.White.copy(alpha = 0.14f)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                AnimatedContent(
                    targetState = isRelayInspectorActive,
                    transitionSpec = {
                        (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                            scaleIn(initialScale = 0.97f)) togetherWith
                            fadeOut(spring(stiffness = Spring.StiffnessHigh))
                    },
                    label = "device_vs_network_flip"
                ) { inspectingRelay ->
                    if (inspectingRelay) {
                        RelayNetworkInspectorStream(
                            messages = messages,
                            listState = listState
                        )
                    } else {
                        DecryptedDeviceStream(
                            room = room,
                            messages = messages,
                            myHandle = myHandle,
                            visual = targetVisual,
                            currentTimeMs = currentTimeMs,
                            listState = listState,
                            onVotePoll = onVotePoll,
                            onToggleSplitSettled = onToggleSplitSettled,
                            onSaveAttachment = onSaveAttachment
                        )
                    }
                }
            }

            if (!isRelayInspectorActive) {
                AdaptiveComposerBar(
                    visual = targetVisual,
                    mode = composerMode,
                    text = composerText,
                    participantCount = room.members.size.coerceAtLeast(1),
                    onTextChanged = onComposerTextChanged,
                    onModeChanged = onComposerModeChanged,
                    onSendText = onSendText,
                    onOpenCamera = onOpenCamera,
                    onPickAnyFile = onPickAnyFile,
                    onPickMedia = onPickMedia,
                    onPostPoll = onPostPoll,
                    onPostSplit = onPostSplit
                )
            } else {
                RelayInspectorFooterBar(
                    packetCount = messages.size,
                    onReturnToDeviceView = { onToggleRelayInspector(false) }
                )
            }
        }
    }
}

@Composable
private fun ChatRoomHeader(
    room: ChatRoom,
    visual: RoomVisualSystem,
    isRelayInspectorActive: Boolean,
    onBack: () -> Unit,
    onHeaderPanicTap: () -> Unit,
    onToggleRelayInspector: (Boolean) -> Unit,
    onToggleDmTone: () -> Unit,
    onStartAudioCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onOpenRoomControls: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val headerBg = when {
        isRelayInspectorActive -> RelayTerminalCard
        room.mood == RoomMood.GROUP_PLANNING -> CreamPaper
        room.mood == RoomMood.PRIVATE_DM && room.dmTone == DmTone.WARM_PAPER -> WarmSand
        room.mood == RoomMood.EPHEMERAL_BURN -> DarkTexturedGrain
        else -> DarkTexturedGrain
    }
    val headerFg = if (headerBg == CreamPaper || headerBg == WarmSand) StudioInk else ChalkWhite
    val headerMuted = if (headerBg == CreamPaper || headerBg == WarmSand) CreamPaperMuted else SilverMuted

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerBg)
            .editorialSurfaceGrain(grainAlpha = 0.045f, isDark = headerFg == ChalkWhite)
            .statusBarsPadding()
    ) {
        if (room.mood == RoomMood.GROUP_PLANNING && !isRelayInspectorActive) {
            Row(modifier = Modifier.fillMaxWidth().height(4.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight().background(StudioCoral))
                Box(Modifier.weight(1f).fillMaxHeight().background(WarmSand))
                Box(Modifier.weight(1f).fillMaxHeight().background(StudioCobalt))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(44.dp).testTag("chat_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = headerFg
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onHeaderPanicTap)
                        .testTag("chat_header_title"),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = room.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = headerFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = room.inviteCode,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (headerFg == StudioInk) StudioCobalt else RelayPhosphorMint,
                            modifier = Modifier.clickable {
                                clipboard.setText(AnnotatedString(room.inviteCode))
                            }
                        )
                        Text(
                            text = "• EP#${"%02d".format(room.epochNumber)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = headerMuted
                        )
                    }
                }

                IconButton(
                    onClick = onStartAudioCall,
                    modifier = Modifier.size(44.dp).testTag("audio_call_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = stringResource(R.string.cd_audio_call),
                        tint = headerFg,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onStartVideoCall,
                    modifier = Modifier.size(44.dp).testTag("video_call_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = stringResource(R.string.cd_video_call),
                        tint = headerFg,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (room.mood == RoomMood.PRIVATE_DM && !isRelayInspectorActive) {
                    IconButton(
                        onClick = onToggleDmTone,
                        modifier = Modifier.size(40.dp).testTag("dm_tone_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (room.dmTone == DmTone.DARK_SLATE) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = "Theme",
                            tint = StudioCoral,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onOpenRoomControls,
                    modifier = Modifier.size(40.dp).testTag("room_controls_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.cd_room_settings),
                        tint = headerFg,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Editorial telemetry strip: member stamp + dot-matrix + Device/Network view toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StampedStatusPill(
                        text = "${"%02d".format(room.memberUids.size)} ${if (room.memberUids.size == 1) "PEER" else "PEERS"}",
                        accentColor = headerFg,
                        backgroundColor = headerFg.copy(alpha = 0.08f),
                        borderColor = headerFg.copy(alpha = 0.35f)
                    )
                    DotMatrixGraphic(
                        rows = 2,
                        columns = 5,
                        activeColor = if (isRelayInspectorActive) RelayPhosphorMint else StudioCoral,
                        inactiveColor = headerFg.copy(alpha = 0.16f),
                        patternSeed = room.epochNumber * 3,
                        dotSize = 2.6.dp,
                        spacing = 2.dp
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isRelayInspectorActive) RelayTerminalBg else headerFg.copy(alpha = 0.08f),
                    border = BorderStroke(1.2.dp, if (isRelayInspectorActive) RelayPhosphorMint else headerFg.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("relay_inspector_toggle")
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        RelayModeChip(
                            label = stringResource(R.string.device_view_label),
                            selected = !isRelayInspectorActive,
                            activeBg = StudioCoral,
                            activeFg = StudioInk,
                            inactiveFg = headerMuted,
                            onClick = { onToggleRelayInspector(false) },
                            tag = "device_view_chip"
                        )
                        RelayModeChip(
                            label = stringResource(R.string.network_view_label),
                            selected = isRelayInspectorActive,
                            activeBg = RelayPhosphorMint,
                            activeFg = StudioInk,
                            inactiveFg = headerMuted,
                            onClick = { onToggleRelayInspector(true) },
                            tag = "network_view_chip"
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 1.5.dp, color = StudioInk)
    }
}

@Composable
private fun RelayModeChip(
    label: String,
    selected: Boolean,
    activeBg: Color,
    activeFg: Color,
    inactiveFg: Color,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) activeBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (selected) activeFg else inactiveFg
        )
    }
}

@Composable
private fun DecryptedDeviceStream(
    room: ChatRoom,
    messages: List<DecryptedMessage>,
    myHandle: String,
    visual: RoomVisualSystem,
    currentTimeMs: Long,
    listState: LazyListState,
    onVotePoll: (String, String) -> Unit,
    onToggleSplitSettled: (String, String) -> Unit,
    onSaveAttachment: (FileAttachmentData) -> Unit
) {
    if (messages.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            TactileStudioCard(
                backgroundColor = if (room.mood == RoomMood.EPHEMERAL_BURN) DarkTexturedGrain else CreamPaper,
                borderColor = if (room.mood == RoomMood.EPHEMERAL_BURN) BurnEmber else StudioInk,
                shadowOffset = 3.5.dp,
                cornerRadius = 14.dp,
                isDarkSurface = room.mood == RoomMood.EPHEMERAL_BURN,
                modifier = Modifier.widthIn(max = 280.dp)
            ) {
                val fg = if (room.mood == RoomMood.EPHEMERAL_BURN) ChalkWhite else StudioInk
                val muted = if (room.mood == RoomMood.EPHEMERAL_BURN) SilverMuted else CreamPaperMuted
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DotMatrixGraphic(
                        rows = 3,
                        columns = 7,
                        activeColor = if (room.mood == RoomMood.EPHEMERAL_BURN) BurnEmber else StudioCobalt,
                        inactiveColor = fg.copy(alpha = 0.14f),
                        activeFraction = 0.72f,
                        dotSize = 3.dp,
                        spacing = 3.dp
                    )
                    Text(
                        text = "EP#${"%02d".format(room.epochNumber)} • SEALED",
                        style = MaterialTheme.typography.labelSmall,
                        color = muted
                    )
                    Text(
                        text = "NO MESSAGES YET",
                        style = MaterialTheme.typography.headlineMedium,
                        color = fg
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(messages, key = { it.id }) { msg ->
            when (msg.innerPayload?.kind) {
                MessageKind.DECISION_POLL -> {
                    DecisionPollCard(
                        message = msg,
                        myHandle = myHandle,
                        onVote = { optionId -> onVotePoll(msg.id, optionId) }
                    )
                }
                MessageKind.EXPENSE_SPLIT -> {
                    ExpenseSplitCard(
                        message = msg,
                        onToggleSettled = { handle -> onToggleSplitSettled(msg.id, handle) }
                    )
                }
                MessageKind.IMAGE_CAPTURE -> {
                    ImageMessageCard(
                        message = msg,
                        visual = visual,
                        onSaveAttachment = onSaveAttachment
                    )
                }
                MessageKind.FILE_ATTACHMENT -> {
                    FileAttachmentCard(
                        message = msg,
                        visual = visual,
                        onSaveAttachment = onSaveAttachment
                    )
                }
                MessageKind.SYSTEM_EPOCH -> {
                    EpochEventBanner(message = msg, visual = visual)
                }
                else -> {
                    AdaptiveMessageCard(
                        message = msg,
                        visual = visual,
                        currentTimeMs = currentTimeMs,
                        roomBurnTtlSeconds = room.burnTtlSeconds
                    )
                }
            }
        }
    }
}

@Composable
private fun RelayNetworkInspectorStream(
    messages: List<DecryptedMessage>,
    listState: LazyListState
) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
            .testTag("relay_inspector_stream"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(messages, key = { "relay_${it.id}" }) { msg ->
            val outer = msg.outerEnvelope
            TactileStudioCard(
                backgroundColor = RelayTerminalCard,
                borderColor = RelayPhosphorMint.copy(alpha = 0.55f),
                shadowColor = Color.Black,
                shadowOffset = 3.dp,
                cornerRadius = 10.dp,
                isDarkSurface = true
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StampedStatusPill(
                            text = outer.ephemeralRoutingToken,
                            accentColor = RelayPhosphorMint,
                            backgroundColor = RelayPhosphorMint.copy(alpha = 0.12f),
                            borderColor = RelayPhosphorMint.copy(alpha = 0.45f)
                        )
                        Text(
                            text = "${outer.payloadByteCount} B",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = BurnAmber
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "BUCKET ${outer.timestampBucket} • SENDER [SEALED]",
                            style = MaterialTheme.typography.labelSmall,
                            color = BurnEmber
                        )
                        DotMatrixGraphic(
                            rows = 2,
                            columns = 5,
                            activeColor = RelayPhosphorMint,
                            inactiveColor = RelayPhosphorMint.copy(alpha = 0.18f),
                            patternSeed = outer.payloadByteCount,
                            dotSize = 2.5.dp,
                            spacing = 2.dp
                        )
                    }
                    Text(
                        text = outer.ciphertextBase64.take(92) + "…",
                        style = MaterialTheme.typography.labelSmall,
                        color = RelayPhosphorMint.copy(alpha = 0.78f)
                    )
                }
            }
        }
    }
}

@Composable
private fun RelayInspectorFooterBar(
    packetCount: Int,
    onReturnToDeviceView: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
        color = RelayTerminalCard,
        border = BorderStroke(1.2.dp, RelayPhosphorMint.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("SEALED BLOBS", style = MaterialTheme.typography.labelSmall, color = RelayMutedText)
                Text(
                    text = "%02d PACKETS".format(packetCount),
                    style = MaterialTheme.typography.headlineMedium,
                    color = RelayPhosphorMint
                )
            }
            Button(
                onClick = onReturnToDeviceView,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.5.dp, StudioInk),
                colors = ButtonDefaults.buttonColors(containerColor = RelayPhosphorMint, contentColor = StudioInk)
            ) {
                Text("DEVICE VIEW", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
