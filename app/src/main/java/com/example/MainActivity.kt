package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.crypto.KeystoreCryptoManager
import com.example.crypto.SealedEnvelopeCodec
import com.example.data.CallType
import com.example.data.CipheraDatabase
import com.example.data.DecentralizedRelayRepository
import com.example.data.FileAttachmentData
import com.example.network.CipheraNotificationHelper
import com.example.network.EncryptedBlobTransferEngine
import com.example.network.NostrRelayEngine
import com.example.network.WebRtcCallManager
import com.example.ui.adaptive.ShockwavePanicOverlay
import com.example.ui.screens.*
import com.example.ui.theme.AppearancePreferences
import com.example.ui.theme.CipheraTheme
import com.example.ui.theme.LocalCoeurTokens
import com.example.viewmodel.CipheraViewModel
import com.example.viewmodel.MainTab
import com.example.viewmodel.SettingsSubPage
import kotlin.math.sqrt

class MainActivity : ComponentActivity(), SensorEventListener {

    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var lastShakeTimeMs = 0L
    private var onShakeCallback: (() -> Unit)? = null
    private var onResumeReconnectCallback: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        setContent {
            CoeurApp(
                onRegisterShakeHandler = { handler -> onShakeCallback = handler },
                onRegisterResumeReconnect = { handler -> onResumeReconnectCallback = handler }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        onResumeReconnectCallback?.invoke()
    }

    override fun onPause() {
        super.onPause()
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
        val gx = event.values[0] / SensorManager.GRAVITY_EARTH
        val gy = event.values[1] / SensorManager.GRAVITY_EARTH
        val gz = event.values[2] / SensorManager.GRAVITY_EARTH
        val gForce = sqrt(gx * gx + gy * gy + gz * gz)
        if (gForce > 2.85f) {
            val now = System.currentTimeMillis()
            if (now - lastShakeTimeMs > 2500L) {
                lastShakeTimeMs = now
                onShakeCallback?.invoke()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

@Composable
private fun CoeurApp(
    onRegisterShakeHandler: ((() -> Unit)?) -> Unit,
    onRegisterResumeReconnect: ((() -> Unit)?) -> Unit
) {
    val context = LocalContext.current

    val viewModel: CipheraViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val localDb = CipheraDatabase.getInstance(app)
                val crypto = KeystoreCryptoManager()
                val codec = SealedEnvelopeCodec(crypto)
                val relayEngine = NostrRelayEngine()
                val webRtcCallManager = WebRtcCallManager(app)
                val blobTransferEngine = EncryptedBlobTransferEngine(app.cacheDir, app.contentResolver)
                val notificationHelper = CipheraNotificationHelper(app)
                val appearancePrefs = AppearancePreferences(app)
                val repo = DecentralizedRelayRepository(
                    dao = localDb.cipheraDao(),
                    crypto = crypto,
                    codec = codec,
                    relayEngine = relayEngine,
                    contentResolver = app.contentResolver,
                    webRtcCallManager = webRtcCallManager,
                    blobTransferEngine = blobTransferEngine,
                    notificationHelper = notificationHelper
                )
                CipheraViewModel(repo, appearancePrefs)
            }
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    var pendingSaveAttachment by remember { mutableStateOf<FileAttachmentData?>(null) }

    val anyFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.sendFileUri(it) } }

    val visualMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let { viewModel.sendFileUri(it) } }

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val att = pendingSaveAttachment
        pendingSaveAttachment = null
        if (uri != null && att != null) {
            context.contentResolver.openOutputStream(uri)?.let { os ->
                viewModel.saveAttachmentToStream(att, os)
            }
        }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(state.identity?.isProfileClaimed) {
        if (state.identity?.isProfileClaimed == true && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    DisposableEffect(viewModel) {
        onRegisterResumeReconnect { viewModel.reconnectRelaysNow() }
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val netCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                viewModel.reconnectRelaysNow()
            }
        }
        runCatching { cm?.registerDefaultNetworkCallback(netCallback) }
        onDispose {
            onRegisterResumeReconnect(null)
            runCatching { cm?.unregisterNetworkCallback(netCallback) }
        }
    }

    DisposableEffect(state.identity?.shakeToBurnEnabled) {
        onRegisterShakeHandler(
            if (state.identity?.shakeToBurnEnabled == true) {
                { viewModel.triggerPanicWipe() }
            } else null
        )
        onDispose { onRegisterShakeHandler(null) }
    }

    LaunchedEffect(state.panicShockwaveActive) {
        if (state.panicShockwaveActive) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    CipheraTheme(darkTheme = false, appearance = state.appearance) {
        val tokens = LocalCoeurTokens.current
        val identity = state.identity

        if (state.isLoading || identity == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tokens.white),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = tokens.accentDeep, strokeWidth = 2.5.dp)
            }
            return@CipheraTheme
        }

        if (!identity.isProfileClaimed) {
            UsernameSetupScreen(
                identity = identity,
                onClaimUsername = viewModel::claimUsername,
                onShuffleSuggestion = viewModel::shuffleUsernameSuggestion
            )
            return@CipheraTheme
        }

        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = state.activeRoom,
                transitionSpec = {
                    if (targetState != null) {
                        (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeIn()) togetherWith
                            fadeOut(spring(stiffness = Spring.StiffnessHigh))
                    } else {
                        fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                            (slideOutHorizontally { it / 3 } + fadeOut())
                    }
                },
                label = "chat_navigation"
            ) { room ->
                if (room != null) {
                    ChatRoomScreen(
                        room = room,
                        messages = state.activeMessages,
                        myHandle = identity.ephemeralHandle,
                        isRelayInspectorActive = state.isRelayInspectorActive,
                        composerMode = state.composerMode,
                        composerText = state.composerText,
                        transferProgress = state.transferProgress,
                        currentTimeMs = state.currentTimeMs,
                        onBack = viewModel::navigateBackToInbox,
                        onHeaderPanicTap = viewModel::onHeaderPanicTap,
                        onToggleRelayInspector = viewModel::toggleRelayInspector,
                        onToggleDmTone = viewModel::toggleDmTone,
                        onToggleFavorite = { viewModel.toggleRoomFavorite(room.id) },
                        onToggleMessageStarred = viewModel::toggleMessageStarred,
                        onClearRoomHistory = { viewModel.clearRoomHistory(room.id) },
                        onOpenWallpaperSettings = viewModel::openAppearanceFromRoom,
                        onStartAudioCall = { viewModel.startCall(CallType.AUDIO) },
                        onStartVideoCall = { viewModel.startCall(CallType.VIDEO) },
                        onOpenCamera = { viewModel.setShowCameraCapture(true) },
                        onPickAnyFile = { anyFilePicker.launch(arrayOf("*/*")) },
                        onPickMedia = {
                            visualMediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        },
                        onSaveAttachment = { att ->
                            pendingSaveAttachment = att
                            saveFileLauncher.launch(att.fileName)
                        },
                        onOpenRoomControls = { viewModel.setShowRoomControlsSheet(true) },
                        onComposerTextChanged = viewModel::onComposerTextChanged,
                        onComposerModeChanged = viewModel::setComposerMode,
                        onSendText = viewModel::sendCurrentTextMessage,
                        onPostPoll = viewModel::sendDecisionPoll,
                        onPostSplit = viewModel::sendExpenseSplit,
                        onVotePoll = viewModel::voteOnPoll,
                        onToggleSplitSettled = viewModel::toggleSplitSettled
                    )
                } else if (state.settingsSubPage != null) {
                    when (state.settingsSubPage) {
                        SettingsSubPage.APPEARANCE -> AppearanceSettingsScreen(
                            config = state.appearance,
                            onSelectAccent = viewModel::setAccentPalette,
                            onSelectDoodle = viewModel::setDoodle,
                            onDoodleIntensityChanged = viewModel::setDoodleIntensity,
                            onBack = { viewModel.openSettingsSubPage(null) }
                        )
                        SettingsSubPage.WALLPAPER -> WallpaperSettingsScreen(
                            config = state.appearance,
                            onSelectWallpaper = viewModel::setWallpaper,
                            onSelectDoodle = viewModel::setDoodle,
                            onBack = { viewModel.openSettingsSubPage(null) }
                        )
                        SettingsSubPage.FAVORITES -> FavoritesSettingsScreen(
                            rooms = state.rooms,
                            onToggleFavorite = viewModel::toggleRoomFavorite,
                            onOpenRoom = viewModel::openRoom,
                            onBack = { viewModel.openSettingsSubPage(null) }
                        )
                        SettingsSubPage.STARRED -> StarredMessagesScreen(
                            starredMessages = state.starredMessages,
                            onUnstar = viewModel::toggleMessageStarred,
                            onOpenRoomById = viewModel::openRoomById,
                            onBack = { viewModel.openSettingsSubPage(null) }
                        )
                        SettingsSubPage.CHAT_HISTORY -> ChatHistoryScreen(
                            rooms = state.rooms,
                            totalMessageCount = state.totalMessageCount,
                            onClearRoomHistory = viewModel::clearRoomHistory,
                            onClearAllHistory = viewModel::clearAllChatHistory,
                            onBack = { viewModel.openSettingsSubPage(null) }
                        )
                        SettingsSubPage.NETWORK, null -> Unit
                    }
                } else {
                    // Main iOS WhatsApp Shell with Bottom Tab Bar (Chats • Calls • Settings)
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f)) {
                            when (state.selectedTab) {
                                MainTab.CHATS -> InboxScreen(
                                    identity = identity,
                                    connectedRelays = state.connectedRelays,
                                    totalRelays = state.totalRelays,
                                    rooms = state.rooms,
                                    unlockedRoomIds = state.unlockedRoomIds,
                                    panicReceipt = state.panicReceipt,
                                    headerPanicTapCount = state.headerPanicTapCount,
                                    onHeaderPanicTap = viewModel::onHeaderPanicTap,
                                    onOpenRoom = viewModel::openRoom,
                                    onToggleFavorite = viewModel::toggleRoomFavorite,
                                    onClearRoomHistory = viewModel::clearRoomHistory,
                                    onOpenStarredMessages = { viewModel.openSettingsSubPage(SettingsSubPage.STARRED) },
                                    onOpenCreateRoom = { viewModel.setShowCreateRoomDialog(true) },
                                    onOpenConnectDialog = { viewModel.setShowConnectDialog(true) },
                                    onOpenQrScanner = { viewModel.setShowQrScanner(true) },
                                    onOpenIdentitySheet = { viewModel.setShowIdentitySheet(true) },
                                    onOpenSecuritySheet = { viewModel.setShowSecuritySheet(true) },
                                    onDismissPanicReceipt = viewModel::dismissPanicReceipt
                                )

                                MainTab.CALLS -> CallsTabScreen(
                                    rooms = state.rooms,
                                    onStartCall = viewModel::startCallInRoom,
                                    onOpenConnectDialog = { viewModel.setShowConnectDialog(true) }
                                )

                                MainTab.SETTINGS -> SettingsRootScreen(
                                    identity = identity,
                                    appearance = state.appearance,
                                    favoriteCount = state.rooms.count { it.isFavorite },
                                    starredCount = state.starredMessages.size,
                                    totalMessageCount = state.totalMessageCount,
                                    connectedRelays = state.connectedRelays,
                                    totalRelays = state.totalRelays,
                                    onOpenSubPage = { viewModel.openSettingsSubPage(it) },
                                    onOpenIdentitySheet = { viewModel.setShowIdentitySheet(true) },
                                    onOpenSecuritySheet = { viewModel.setShowSecuritySheet(true) },
                                    onReconnectRelays = viewModel::reconnectRelaysNow
                                )
                            }
                        }

                        IosWhatsAppBottomBar(
                            selectedTab = state.selectedTab,
                            unreadChatsCount = state.rooms.sumOf { it.unreadCount },
                            onSelectTab = viewModel::selectMainTab
                        )
                    }
                }
            }

            if (state.showCameraCapture) {
                CameraCaptureScreen(
                    onPhotoCaptured = viewModel::sendCapturedPhoto,
                    onClose = { viewModel.setShowCameraCapture(false) }
                )
            }

            if (state.showQrScanner) {
                QrScannerScreen(
                    onQrDetected = { scanned -> viewModel.connectByInput(scanned) },
                    onClose = { viewModel.setShowQrScanner(false) }
                )
            }

            val activeCall = state.activeCall
            if (activeCall != null) {
                val callRoomTitle = state.rooms.firstOrNull { it.id == activeCall.roomId }?.title
                    ?: "@${activeCall.callerHandle}"
                CallOverlayScreen(
                    roomTitle = callRoomTitle,
                    call = activeCall,
                    currentUid = identity.pubkeyHex,
                    webRtcCallManager = viewModel.webRtcCallManager,
                    onToggleMic = viewModel::setCallMicMuted,
                    onToggleCamera = viewModel::setCallCameraEnabled,
                    onSwitchCamera = viewModel::switchCallCamera,
                    onPermissionsGranted = viewModel::onCallPermissionsGranted,
                    onAccept = viewModel::acceptActiveCall,
                    onDecline = { viewModel.endActiveCall(declined = true) },
                    onEnd = { viewModel.endActiveCall(declined = false) }
                )
            }

            // Minimal floating toast banner
            AnimatedVisibility(
                visible = state.transientBanner != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 20.dp, end = 20.dp)
            ) {
                state.transientBanner?.let { banner ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = tokens.inkPrimary,
                        border = BorderStroke(1.dp, tokens.accentSoft.copy(alpha = 0.6f)),
                        shadowElevation = 6.dp
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            if (state.showCreateRoomDialog) {
                CreateRoomDialog(
                    onCreate = viewModel::createRoom,
                    onDismiss = { viewModel.setShowCreateRoomDialog(false) }
                )
            }

            if (state.showConnectDialog) {
                ConnectPeerDialog(
                    isConnecting = state.isConnectingPeer,
                    onConnect = viewModel::connectByInput,
                    onScanQr = {
                        viewModel.setShowConnectDialog(false)
                        viewModel.setShowQrScanner(true)
                    },
                    onDismiss = { viewModel.setShowConnectDialog(false) }
                )
            }

            if (state.showIdentitySheet) {
                IdentityKeycardSheet(
                    identity = identity,
                    onUpdateUsername = viewModel::updateUsernameFromSheet,
                    onRotateHandle = viewModel::rotateIdentityHandle,
                    onDismiss = { viewModel.setShowIdentitySheet(false) }
                )
            }

            if (state.showRoomControlsSheet && state.activeRoom != null) {
                RoomControlsSheet(
                    room = state.activeRoom!!,
                    onRotateEpoch = viewModel::rotateRoomEpoch,
                    onToggleLock = viewModel::toggleRoomLock,
                    onLockNow = viewModel::lockActiveRoomNow,
                    onDismiss = { viewModel.setShowRoomControlsSheet(false) }
                )
            }

            if (state.showSecuritySheet) {
                VaultSecuritySheet(
                    identity = identity,
                    onToggleShakeToBurn = viewModel::setShakeToBurnEnabled,
                    onExecutePanicWipe = viewModel::triggerPanicWipe,
                    onDismiss = { viewModel.setShowSecuritySheet(false) }
                )
            }

            state.pendingUnlockRoomId?.let { pendingId ->
                val pendingRoom = state.rooms.firstOrNull { it.id == pendingId }
                ThreadPinLockDialog(
                    roomTitle = pendingRoom?.title ?: "Locked Chat",
                    pinError = state.pinError,
                    onSubmitPin = viewModel::submitRoomPin,
                    onDismiss = viewModel::dismissPinDialog
                )
            }

            ShockwavePanicOverlay(
                visible = state.panicShockwaveActive,
                onAnimationFinished = viewModel::onPanicShockwaveComplete
            )
        }
    }
}

@Composable
private fun IosWhatsAppBottomBar(
    selectedTab: MainTab,
    unreadChatsCount: Int,
    onSelectTab: (MainTab) -> Unit
) {
    val tokens = LocalCoeurTokens.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(tokens.white)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 0.6.dp, color = tokens.hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            BottomTabItem(
                label = "Chats",
                selected = selectedTab == MainTab.CHATS,
                selectedIcon = Icons.Filled.ChatBubble,
                unselectedIcon = Icons.Outlined.ChatBubbleOutline,
                badgeCount = unreadChatsCount,
                testTag = "tab_chats",
                onClick = { onSelectTab(MainTab.CHATS) },
                modifier = Modifier.weight(1f)
            )
            BottomTabItem(
                label = "Calls",
                selected = selectedTab == MainTab.CALLS,
                selectedIcon = Icons.Filled.Call,
                unselectedIcon = Icons.Outlined.Call,
                badgeCount = 0,
                testTag = "tab_calls",
                onClick = { onSelectTab(MainTab.CALLS) },
                modifier = Modifier.weight(1f)
            )
            BottomTabItem(
                label = "Settings",
                selected = selectedTab == MainTab.SETTINGS,
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                badgeCount = 0,
                testTag = "tab_settings",
                onClick = { onSelectTab(MainTab.SETTINGS) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomTabItem(
    label: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    badgeCount: Int,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalCoeurTokens.current
    val tint = if (selected) tokens.accentDeep else tokens.inkSecondary

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(24.dp)
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 8.dp, y = (-4).dp)
                        .background(tokens.accentDeep, RoundedCornerShape(999.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = tint
        )
    }
}
