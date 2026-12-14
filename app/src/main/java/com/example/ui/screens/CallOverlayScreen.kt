package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CallSession
import com.example.data.CallStatus
import com.example.data.CallType
import com.example.network.WebRtcCallManager
import com.example.ui.theme.CoeurChatBackdrop
import com.example.ui.theme.CoeurSerifFont
import com.example.ui.theme.LocalCoeurTokens
import kotlinx.coroutines.delay
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

@Composable
fun CallOverlayScreen(
    roomTitle: String,
    call: CallSession,
    currentUid: String,
    webRtcCallManager: WebRtcCallManager,
    onToggleMic: (Boolean) -> Unit,
    onToggleCamera: (Boolean) -> Unit,
    onSwitchCamera: () -> Unit,
    onPermissionsGranted: (Boolean) -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onEnd: () -> Unit
) {
    BackHandler(onBack = onEnd)

    val tokens = LocalCoeurTokens.current
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }

    val localVideoTrack by webRtcCallManager.localVideoTrack.collectAsStateWithLifecycle()
    val remoteVideoTrack by webRtcCallManager.remoteVideoTrack.collectAsStateWithLifecycle()
    val iceState by webRtcCallManager.iceState.collectAsStateWithLifecycle()
    val eglContext = remember(webRtcCallManager) { webRtcCallManager.getEglContext() }

    val isVideo = call.callType == CallType.VIDEO
    val isIncomingRinging = call.status == CallStatus.RINGING && call.callerUid != currentUid

    var isMuted by remember { mutableStateOf(false) }
    var isSpeakerOn by remember { mutableStateOf(isVideo) }
    var cameraEnabled by remember { mutableStateOf(isVideo) }
    var elapsedSec by remember { mutableIntStateOf(0) }

    val requiredPerms = remember(isVideo) {
        if (isVideo) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        else arrayOf(Manifest.permission.RECORD_AUDIO)
    }

    var permissionsGranted by remember {
        mutableStateOf(
            requiredPerms.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        permissionsGranted = allGranted
        if (allGranted) onPermissionsGranted(isVideo)
    }

    LaunchedEffect(Unit) {
        if (!permissionsGranted) permLauncher.launch(requiredPerms)
    }

    DisposableEffect(isMuted, isSpeakerOn) {
        try {
            audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
            audioManager?.isMicrophoneMute = isMuted
            @Suppress("DEPRECATION")
            audioManager?.isSpeakerphoneOn = isSpeakerOn
        } catch (_: Exception) {
        }
        onDispose {
            try {
                audioManager?.isMicrophoneMute = false
                audioManager?.mode = AudioManager.MODE_NORMAL
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(call.status) {
        if (call.status == CallStatus.ACTIVE) {
            while (true) {
                delay(1000L)
                elapsedSec++
            }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "call_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val hasRemoteVideo = isVideo && remoteVideoTrack != null && eglContext != null
    val hasLocalVideo = isVideo && cameraEnabled && localVideoTrack != null && eglContext != null
    val videoShowing = hasRemoteVideo || hasLocalVideo

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (videoShowing) Color(0xFF111110) else tokens.white)
            .testTag("call_overlay_screen")
    ) {
        if (!videoShowing) {
            CoeurChatBackdrop(config = tokens.config)
        }

        if (hasRemoteVideo && remoteVideoTrack != null && eglContext != null) {
            WebRtcVideoSurface(
                videoTrack = remoteVideoTrack!!,
                eglContext = eglContext,
                mirror = false,
                isOverlay = false,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("call_remote_video")
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)))
            )
        } else if (hasLocalVideo && localVideoTrack != null && eglContext != null) {
            WebRtcVideoSurface(
                videoTrack = localVideoTrack!!,
                eglContext = eglContext,
                mirror = true,
                isOverlay = false,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("call_local_video_full")
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f))
            )
        }

        if (hasRemoteVideo && hasLocalVideo && localVideoTrack != null && eglContext != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 18.dp, end = 16.dp)
                    .width(106.dp)
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(2.dp, Color.White, RoundedCornerShape(16.dp))
                    .testTag("call_local_video_pip")
            ) {
                WebRtcVideoSurface(
                    videoTrack = localVideoTrack!!,
                    eglContext = eglContext,
                    mirror = true,
                    isOverlay = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Top Call Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 28.dp, start = 24.dp, end = if (hasRemoteVideo && hasLocalVideo) 136.dp else 24.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = if (hasRemoteVideo && hasLocalVideo) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (videoShowing) Color.Black.copy(alpha = 0.45f) else tokens.accentSoft.copy(alpha = 0.55f),
                border = BorderStroke(0.8.dp, if (videoShowing) Color.White.copy(alpha = 0.3f) else tokens.accentSoft)
            ) {
                Text(
                    text = when (iceState) {
                        "P2P LIVE" -> if (isVideo) "Encrypted Video · Live" else "Encrypted Voice · Live"
                        "ICE CHECK", "CONNECTING" -> "Connecting…"
                        else -> if (isVideo) "End-to-end Encrypted Video" else "End-to-end Encrypted Voice"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (videoShowing) Color.White else tokens.accentDeep,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            Text(
                text = roomTitle,
                style = MaterialTheme.typography.displayMedium.copy(fontFamily = CoeurSerifFont),
                color = if (videoShowing) Color.White else tokens.inkPrimary,
                maxLines = 1
            )

            Text(
                text = when {
                    isIncomingRinging -> "Incoming from @${call.callerHandle}"
                    call.status == CallStatus.RINGING -> "Ringing…"
                    else -> "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60)
                },
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = if (videoShowing) Color.White.copy(alpha = 0.85f) else tokens.inkSecondary
            )
        }

        // Center Monogram Medallion for Voice Calls
        if (!videoShowing) {
            Box(
                modifier = Modifier
                    .size((138 * pulseScale).dp)
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(tokens.accentSoft.copy(alpha = 0.36f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.size(96.dp),
                    shape = CircleShape,
                    color = tokens.white,
                    border = BorderStroke(2.dp, tokens.accentDeep),
                    shadowElevation = 6.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = roomTitle.removePrefix("@").firstOrNull()?.uppercaseChar()?.toString() ?: "Œ",
                            style = MaterialTheme.typography.displayMedium.copy(fontFamily = CoeurSerifFont),
                            color = tokens.accentDeep
                        )
                    }
                }
            }
        }

        // Bottom Controls Pill
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp, start = 20.dp, end = 20.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = if (videoShowing) Color(0xCC181715) else tokens.white.copy(alpha = 0.96f),
            border = BorderStroke(0.8.dp, if (videoShowing) Color.White.copy(alpha = 0.2f) else tokens.hairline),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isIncomingRinging) {
                    Surface(
                        onClick = onDecline,
                        modifier = Modifier
                            .size(62.dp)
                            .testTag("call_decline_button"),
                        shape = CircleShape,
                        color = Color(0xFFC8322B)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.CallEnd, contentDescription = "Decline call", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }

                    Surface(
                        onClick = onAccept,
                        modifier = Modifier
                            .size(62.dp)
                            .testTag("call_accept_button"),
                        shape = CircleShape,
                        color = tokens.accentDeep
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Call, contentDescription = "Accept call", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                } else {
                    CallControlCircle(
                        icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        contentDesc = "Toggle mute",
                        active = isMuted,
                        darkBackdrop = videoShowing,
                        testTag = "call_mute_button",
                        onClick = {
                            val next = !isMuted
                            isMuted = next
                            onToggleMic(next)
                        }
                    )

                    CallControlCircle(
                        icon = if (isSpeakerOn) Icons.Filled.VolumeUp else Icons.Filled.VolumeDown,
                        contentDesc = "Toggle speaker",
                        active = isSpeakerOn,
                        darkBackdrop = videoShowing,
                        testTag = "call_speaker_button",
                        onClick = { isSpeakerOn = !isSpeakerOn }
                    )

                    if (isVideo) {
                        CallControlCircle(
                            icon = if (cameraEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                            contentDesc = "Toggle camera",
                            active = !cameraEnabled,
                            darkBackdrop = videoShowing,
                            testTag = "call_camera_button",
                            onClick = {
                                val next = !cameraEnabled
                                cameraEnabled = next
                                onToggleCamera(next)
                            }
                        )
                        CallControlCircle(
                            icon = Icons.Filled.Cameraswitch,
                            contentDesc = "Flip camera",
                            active = false,
                            darkBackdrop = videoShowing,
                            testTag = "call_flip_camera_button",
                            onClick = onSwitchCamera
                        )
                    }

                    Surface(
                        onClick = onEnd,
                        modifier = Modifier
                            .size(58.dp)
                            .testTag("call_end_button"),
                        shape = CircleShape,
                        color = Color(0xFFC8322B)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.CallEnd, contentDescription = "End call", tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WebRtcVideoSurface(
    videoTrack: VideoTrack,
    eglContext: EglBase.Context,
    mirror: Boolean,
    isOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember(eglContext, isOverlay) {
        SurfaceViewRenderer(context).apply {
            init(eglContext, null)
            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            setEnableHardwareScaler(true)
            setMirror(mirror)
            if (isOverlay) setZOrderMediaOverlay(true)
        }
    }

    LaunchedEffect(mirror) { renderer.setMirror(mirror) }

    DisposableEffect(videoTrack, renderer) {
        runCatching { videoTrack.addSink(renderer) }
        onDispose { runCatching { videoTrack.removeSink(renderer) } }
    }

    DisposableEffect(renderer) {
        onDispose { runCatching { renderer.release() } }
    }

    AndroidView(factory = { renderer }, modifier = modifier)
}

@Composable
private fun CallControlCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    active: Boolean,
    darkBackdrop: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val tokens = LocalCoeurTokens.current
    val bg = when {
        active -> tokens.accentDeep
        darkBackdrop -> Color.White.copy(alpha = 0.16f)
        else -> tokens.inputFill
    }
    val fg = when {
        active -> Color.White
        darkBackdrop -> Color.White
        else -> tokens.inkPrimary
    }
    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(50.dp)
            .testTag(testTag),
        shape = CircleShape,
        color = bg
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = contentDesc, tint = fg, modifier = Modifier.size(22.dp))
        }
    }
}
