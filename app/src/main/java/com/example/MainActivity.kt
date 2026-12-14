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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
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
import com.example.ui.adaptive.AdaptiveVisualEngine
import com.example.ui.adaptive.ShockwavePanicOverlay
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.viewmodel.CipheraViewModel
import kotlin.math.sqrt

class MainActivity : ComponentActivity(), SensorEventListener {

    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var lastShakeTimeMs = 0L
    private var onShakeCallback: (() -> Unit)? = null
    private var onResumeReconnectCallback: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        setContent {
            CipheraApp(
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
private fun CipheraApp(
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
                CipheraViewModel(repo)
            }
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activeVisual = AdaptiveVisualEngine.resolveForRoom(state.activeRoom, state.isRelayInspectorActive)
    val haptic = LocalHapticFeedback.current

    var pendingSaveAttachment by remember { mutableStateOf<FileAttachmentData?>(null) }

    // Zero-permission SAF any-file picker (supports ANY file type up to 4 GB)
    val anyFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.sendFileUri(it) }
    }

    // Zero-permission Android Photo Picker for images/videos
    val visualMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.sendFileUri(it) }
    }

    // Zero-permission SAF document saver for decrypted file downloads
    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val att = pendingSaveAttachment
        pendingSaveAttachment = null
        if (uri != null && att != null) {
            val os = context.contentResolver.openOutputStream(uri)
            if (os != null) {
                viewModel.saveAttachmentToStream(att, os)
            }
        }
    }

    // Android 13+ notification permission for incoming global messages & calls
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

    // Auto-reconnect WebSocket relays immediately on app resume or Wi-Fi <-> 4G/5G transitions
    DisposableEffect(viewModel) {
        onRegisterResumeReconnect { viewModel.reconnectRelaysNow() }
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val netCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                viewModel.reconnectRelaysNow()
            }
        }
        try {
            cm?.registerDefaultNetworkCallback(netCallback)
        } catch (_: Exception) {
        }
        onDispose {
            onRegisterResumeReconnect(null)
            try {
                cm?.unregisterNetworkCallback(netCallback)
            } catch (_: Exception) {
            }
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

    CipheraTheme(darkTheme = activeVisual.isDark) {
        val identity = state.identity
        if (state.isLoading || identity == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianVoid),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = RelayPhosphorMint)
            }
            return@CipheraTheme
        }

        // First-launch 100% Google-free @username claim screen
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
                        (slideInHorizontally(
                            initialOffsetX = { it / 3 },
                            animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
                        ) + fadeIn()) togetherWith fadeOut(spring(stiffness = Spring.StiffnessHigh))
                    } else {
                        fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                            (slideOutHorizontally(targetOffsetX = { it / 3 }) + fadeOut())
                    }
                },
                label = "room_navigation"
            ) { room ->
                if (room == null) {
                    InboxScreen(
                        identity = identity,
                        connectedRelays = state.connectedRelays,
                        totalRelays = state.totalRelays,
                        rooms = state.rooms,
                        unlockedRoomIds = state.unlockedRoomIds,
                        panicReceipt = state.panicReceipt,
                        headerPanicTapCount = state.headerPanicTapCount,
                        onHeaderPanicTap = viewModel::onHeaderPanicTap,
                        onOpenRoom = viewModel::openRoom,
                        onOpenCreateRoom = { viewModel.setShowCreateRoomDialog(true) },
                        onOpenConnectDialog = { viewModel.setShowConnectDialog(true) },
                        onOpenQrScanner = { viewModel.setShowQrScanner(true) },
                        onOpenIdentitySheet = { viewModel.setShowIdentitySheet(true) },
                        onOpenSecuritySheet = { viewModel.setShowSecuritySheet(true) },
                        onDismissPanicReceipt = viewModel::dismissPanicReceipt
                    )
                } else {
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
                }
            }

            // Live CameraX photo capture overlay
            if (state.showCameraCapture) {
                CameraCaptureScreen(
                    onPhotoCaptured = viewModel::sendCapturedPhoto,
                    onClose = { viewModel.setShowCameraCapture(false) }
                )
            }

            // Live CameraX + ZXing QR Scanner overlay
            if (state.showQrScanner) {
                QrScannerScreen(
                    onQrDetected = { scanned -> viewModel.connectByInput(scanned) },
                    onClose = { viewModel.setShowQrScanner(false) }
                )
            }

            // Live Global Two-Way WebRTC Audio/Video Call overlay (rings from Inbox or any room)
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

            // Transient banner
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
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianVoid,
                        border = BorderStroke(1.dp, RelayPhosphorMint),
                        shadowElevation = 6.dp
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.labelMedium,
                            color = RelayPhosphorMint,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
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
                    roomTitle = pendingRoom?.title ?: "Locked Room",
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
