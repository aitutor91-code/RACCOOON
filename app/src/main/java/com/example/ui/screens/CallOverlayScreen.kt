package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.CallSession
import com.example.data.CallStatus
import com.example.data.CallType
import com.example.ui.adaptive.StampedStatusPill
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun CallOverlayScreen(
    roomTitle: String,
    call: CallSession,
    currentUid: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onEnd: () -> Unit
) {
    BackHandler(onBack = onEnd)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }

    val isVideo = call.callType == CallType.VIDEO
    val isIncomingRinging = call.status == CallStatus.RINGING && call.callerUid != currentUid

    var isMuted by remember { mutableStateOf(false) }
    var isSpeakerOn by remember { mutableStateOf(isVideo) }
    var cameraEnabled by remember { mutableStateOf(isVideo) }
    var useFrontCamera by remember { mutableStateOf(true) }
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
        permissionsGranted = results.values.all { it }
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .testTag("call_overlay_screen")
    ) {
        // Live CameraX preview for Video Call
        if (isVideo && cameraEnabled && permissionsGranted) {
            val previewView = remember { PreviewView(context) }
            LaunchedEffect(useFrontCamera, cameraEnabled) {
                val future = ProcessCameraProvider.getInstance(context)
                future.addListener({
                    try {
                        val provider = future.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val selector = if (useFrontCamera) {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        } else {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        }
                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, selector, preview)
                    } catch (_: Exception) {
                    }
                }, ContextCompat.getMainExecutor(context))
            }
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
            )
        }

        // Top call header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 28.dp, start = 24.dp, end = 24.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StampedStatusPill(
                text = if (isVideo) "ENCRYPTED VIDEO" else "ENCRYPTED VOICE",
                accentColor = RelayPhosphorMint,
                backgroundColor = Color(0x330A1C15),
                borderColor = RelayPhosphorMint.copy(alpha = 0.6f),
                pulseDot = true
            )

            Text(
                text = roomTitle.uppercase(),
                style = MaterialTheme.typography.displayMedium,
                color = ChalkWhite
            )

            Text(
                text = when {
                    isIncomingRinging -> "Incoming from @${call.callerHandle}"
                    call.status == CallStatus.RINGING -> "Ringing…"
                    else -> "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60)
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (call.status == CallStatus.ACTIVE) RelayPhosphorMint else EditorialOchre
            )
        }

        // Center avatar ring for voice call or camera-off video call
        if (!isVideo || !cameraEnabled) {
            Box(
                modifier = Modifier
                    .size((124 * pulseScale).dp)
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(EditorialCoral.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.size(92.dp),
                    shape = CircleShape,
                    color = ObsidianCard,
                    border = BorderStroke(2.dp, EditorialCoral)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isVideo) Icons.Filled.VideocamOff else Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = EditorialCoral,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
            }
        }

        // Bottom controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 36.dp, start = 24.dp, end = 24.dp)
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isIncomingRinging) {
                Surface(
                    onClick = onDecline,
                    modifier = Modifier
                        .size(68.dp)
                        .testTag("call_decline_button"),
                    shape = CircleShape,
                    color = BurnEmber
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.CallEnd, contentDescription = "Decline call", tint = ChalkWhite, modifier = Modifier.size(30.dp))
                    }
                }

                Surface(
                    onClick = onAccept,
                    modifier = Modifier
                        .size(68.dp)
                        .testTag("call_accept_button"),
                    shape = CircleShape,
                    color = RelayPhosphorMint
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Call, contentDescription = "Accept call", tint = ObsidianVoid, modifier = Modifier.size(30.dp))
                    }
                }
            } else {
                CallControlCircle(
                    icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    contentDesc = "Toggle mute",
                    active = isMuted,
                    onClick = { isMuted = !isMuted }
                )

                CallControlCircle(
                    icon = if (isSpeakerOn) Icons.Filled.VolumeUp else Icons.Filled.VolumeDown,
                    contentDesc = "Toggle speaker",
                    active = isSpeakerOn,
                    onClick = { isSpeakerOn = !isSpeakerOn }
                )

                if (isVideo) {
                    CallControlCircle(
                        icon = if (cameraEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                        contentDesc = "Toggle camera",
                        active = !cameraEnabled,
                        onClick = { cameraEnabled = !cameraEnabled }
                    )
                    CallControlCircle(
                        icon = Icons.Filled.Cameraswitch,
                        contentDesc = "Flip camera",
                        active = false,
                        onClick = { useFrontCamera = !useFrontCamera }
                    )
                }

                Surface(
                    onClick = onEnd,
                    modifier = Modifier
                        .size(64.dp)
                        .testTag("call_end_button"),
                    shape = CircleShape,
                    color = BurnEmber
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.CallEnd, contentDescription = "End call", tint = ChalkWhite, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControlCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(54.dp),
        shape = CircleShape,
        color = if (active) EditorialCreamBg else Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = if (active) EditorialInk else ChalkWhite,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
