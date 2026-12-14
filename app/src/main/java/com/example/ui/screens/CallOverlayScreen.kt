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
import com.example.ui.adaptive.CuttingMatStudioBackground
import com.example.ui.adaptive.StampedStatusPill
import com.example.ui.theme.*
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
        if (allGranted) {
            onPermissionsGranted(isVideo)
        }
    }

    LaunchedEffect(Unit) {
        if (!permissionsGranted) {
            permLauncher.launch(requiredPerms)
        }
    }

    // Configure real Android AudioManager communication mode during active call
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
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val hasRemoteVideo = isVideo && remoteVideoTrack != null && eglContext != null
    val hasLocalVideo = isVideo && cameraEnabled && localVideoTrack != null && eglContext != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CuttingMatDeep)
            .testTag("call_overlay_screen")
    ) {
        // Base backdrop: Cutting-Mat Studio surface for voice calls / dialing / waiting for remote video
        if (!hasRemoteVideo) {
            CuttingMatStudioBackground(
                matCenter = CuttingMatCenter,
                matEdge = CuttingMatDeep,
                showLeafShadows = true
            ) {}
        }

        // Full-screen WebRTC Video Renderer:
        // Shows live REMOTE video when connected; falls back to full-screen LOCAL preview while dialing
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
            // Subtle top & bottom contrast scrims for crisp readability over live video
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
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
                    .background(Color.Black.copy(alpha = 0.28f))
            )
        }

        // Floating Picture-in-Picture Local Camera Card when Remote Video is live
        if (hasRemoteVideo && hasLocalVideo && localVideoTrack != null && eglContext != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 18.dp, end = 16.dp)
                    .width(108.dp)
                    .height(152.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(2.dp, CreamPaper, RoundedCornerShape(14.dp))
                    .background(DarkTexturedGrain)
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

        // Top call header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 24.dp, start = 24.dp, end = if (hasRemoteVideo && hasLocalVideo) 136.dp else 24.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = if (hasRemoteVideo && hasLocalVideo) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val pillLabel = when {
                iceState == "P2P LIVE" -> if (isVideo) "P2P VIDEO • DTLS-SRTP" else "P2P VOICE • DTLS-SRTP"
                iceState == "ICE CHECK" || iceState == "CONNECTING" -> "CONNECTING P2P"
                iceState == "RECONNECTING" -> "RECONNECTING"
                iceState == "NAT BLOCKED" -> "NAT RESTRICTED"
                else -> if (isVideo) "ENCRYPTED VIDEO" else "ENCRYPTED VOICE"
            }
            val pillAccent = when (iceState) {
                "P2P LIVE" -> RelayPhosphorMint
                "NAT BLOCKED" -> StudioCoral
                else -> StudioOchre
            }

            StampedStatusPill(
                text = pillLabel,
                accentColor = pillAccent,
                backgroundColor = Color(0xCC0A1914),
                borderColor = pillAccent.copy(alpha = 0.72f),
                pulseDot = true
            )

            Text(
                text = roomTitle.uppercase(),
                style = MaterialTheme.typography.displayMedium,
                color = CreamPaper,
                maxLines = 1
            )

            Text(
                text = when {
                    isIncomingRinging -> "Incoming from @${call.callerHandle}"
                    call.status == CallStatus.RINGING -> "Ringing…"
                    else -> "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60)
                },
                style = if (call.status == CallStatus.ACTIVE) {
                    MaterialTheme.typography.headlineMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Black
                    )
                } else {
                    MaterialTheme.typography.labelLarge
                },
                color = if (call.status == CallStatus.ACTIVE) RelayPhosphorMint else WarmSand
            )
        }

        // Center tactile emblem for voice calls or camera-off state
        if (!hasRemoteVideo && !hasLocalVideo) {
            Box(
                modifier = Modifier
                    .size((134 * pulseScale).dp)
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(StudioCoral.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.size(96.dp),
                    shape = CircleShape,
                    color = CreamPaper,
                    border = BorderStroke(2.5.dp, StudioInk),
                    shadowElevation = 6.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isVideo) Icons.Filled.VideocamOff else Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = StudioCoral,
                            modifier = Modifier.size(42.dp)
                        )
                    }
                }
            }
        }

        // Bottom controls
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp, start = 20.dp, end = 20.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = DarkTexturedGrain.copy(alpha = 0.92f),
            border = BorderStroke(1.5.dp, CreamPaper.copy(alpha = 0.18f)),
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
                            .size(64.dp)
                            .testTag("call_decline_button"),
                        shape = CircleShape,
                        color = StudioCoral,
                        border = BorderStroke(1.5.dp, StudioInk)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.CallEnd,
                                contentDescription = "Decline call",
                                tint = CreamPaper,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = onAccept,
                        modifier = Modifier
                            .size(64.dp)
                            .testTag("call_accept_button"),
                        shape = CircleShape,
                        color = RelayPhosphorMint,
                        border = BorderStroke(1.5.dp, StudioInk)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.Call,
                                contentDescription = "Accept call",
                                tint = StudioInk,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                } else {
                    CallControlCircle(
                        icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        contentDesc = "Toggle mute",
                        active = isMuted,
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
                        testTag = "call_speaker_button",
                        onClick = { isSpeakerOn = !isSpeakerOn }
                    )

                    if (isVideo) {
                        CallControlCircle(
                            icon = if (cameraEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                            contentDesc = "Toggle camera",
                            active = !cameraEnabled,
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
                            testTag = "call_flip_camera_button",
                            onClick = onSwitchCamera
                        )
                    }

                    Surface(
                        onClick = onEnd,
                        modifier = Modifier
                            .size(60.dp)
                            .testTag("call_end_button"),
                        shape = CircleShape,
                        color = StudioCoral,
                        border = BorderStroke(1.5.dp, StudioInk)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.CallEnd,
                                contentDescription = "End call",
                                tint = CreamPaper,
                                modifier = Modifier.size(26.dp)
                            )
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
            if (isOverlay) {
                setZOrderMediaOverlay(true)
            }
        }
    }

    LaunchedEffect(mirror) {
        renderer.setMirror(mirror)
    }

    DisposableEffect(videoTrack, renderer) {
        try {
            videoTrack.addSink(renderer)
        } catch (_: Exception) {
        }
        onDispose {
            try {
                videoTrack.removeSink(renderer)
            } catch (_: Exception) {
            }
        }
    }

    DisposableEffect(renderer) {
        onDispose {
            try {
                renderer.release()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        factory = { renderer },
        modifier = modifier
    )
}

@Composable
private fun CallControlCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(52.dp)
            .testTag(testTag),
        shape = CircleShape,
        color = if (active) CreamPaper else Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.25.dp, if (active) StudioInk else CreamPaper.copy(alpha = 0.28f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = if (active) StudioInk else CreamPaper,
                modifier = Modifier.size(23.dp)
            )
        }
    }
}
