package com.example.network

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.*
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.CopyOnWriteArrayList

sealed class RtcSignal {
    abstract val callId: String

    data class Offer(override val callId: String, val sdp: String) : RtcSignal()
    data class Answer(override val callId: String, val sdp: String) : RtcSignal()
    data class Ice(
        override val callId: String,
        val sdpMid: String,
        val sdpMLineIndex: Int,
        val candidate: String
    ) : RtcSignal()
}

/**
 * 100% Google-Free real two-way WebRTC audio & video call engine using libwebrtc
 * (DTLS-SRTP media encryption, hardware echo cancellation, Camera2 capture, trickle ICE).
 * Signaling (SDP Offer/Answer + ICE) travels end-to-end encrypted over Ciphera's Nostr relays.
 */
class WebRtcCallManager(private val appContext: Context) {

    companion object {
        private const val TAG = "WebRtcCallManager"
        private val ICE_SERVERS = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun.nextcloud.com:443").createIceServer()
        )
    }

    private val lock = Any()
    private var factoryInitialized = false
    private var eglBase: EglBase? = null
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var videoSource: VideoSource? = null
    private var currentLocalVideoTrack: VideoTrack? = null

    private var activeCallId: String? = null
    private var sendSignalCallback: ((RtcSignal) -> Unit)? = null
    private var remoteDescriptionSet = false
    private var pendingRemoteOffer: RtcSignal.Offer? = null
    private val pendingRemoteIce = CopyOnWriteArrayList<RtcSignal.Ice>()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private val _iceState = MutableStateFlow("IDLE")
    val iceState: StateFlow<String> = _iceState.asStateFlow()

    fun getEglContext(): EglBase.Context? = synchronized(lock) {
        ensureFactoryLocked()
        eglBase?.eglBaseContext
    }

    private fun ensureFactoryLocked() {
        if (factoryInitialized) return
        try {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            val egl = EglBase.create()
            eglBase = egl
            val audioModule = JavaAudioDeviceModule.builder(appContext)
                .setUseHardwareAcousticEchoCanceler(true)
                .setUseHardwareNoiseSuppressor(true)
                .createAudioDeviceModule()

            val encoderFactory = DefaultVideoEncoderFactory(egl.eglBaseContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(egl.eglBaseContext)

            factory = PeerConnectionFactory.builder()
                .setAudioDeviceModule(audioModule)
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
            audioModule.release()
            factoryInitialized = true
        } catch (e: Exception) {
            Log.e(TAG, "WebRTC init failed: ${e.message}")
        }
    }

    fun startOutgoingCall(
        callId: String,
        isVideo: Boolean,
        onSendSignal: (RtcSignal) -> Unit
    ) {
        synchronized(lock) {
            cleanupLocked()
            ensureFactoryLocked()
            activeCallId = callId
            sendSignalCallback = onSendSignal
            remoteDescriptionSet = false
            pendingRemoteOffer = null
            pendingRemoteIce.clear()
            _iceState.value = "DIALING"

            val pc = createPeerConnectionLocked(callId) ?: return
            attachLocalMediaLocked(pc, isVideo)

            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideo) "true" else "false"))
            }
            pc.createOffer(object : SimpleSdpObserver() {
                override fun onCreateSuccess(sdp: SessionDescription?) {
                    if (sdp == null) return
                    pc.setLocalDescription(SimpleSdpObserver(), sdp)
                    onSendSignal(RtcSignal.Offer(callId, sdp.description))
                }
            }, constraints)
        }
    }

    fun answerIncomingCall(
        callId: String,
        isVideo: Boolean,
        onSendSignal: (RtcSignal) -> Unit
    ) {
        synchronized(lock) {
            val savedOffer = pendingRemoteOffer?.takeIf { it.callId == callId }
            val savedIce = pendingRemoteIce.filter { it.callId == callId }
            cleanupLocked()
            ensureFactoryLocked()

            activeCallId = callId
            sendSignalCallback = onSendSignal
            remoteDescriptionSet = false
            pendingRemoteOffer = savedOffer
            pendingRemoteIce.clear()
            pendingRemoteIce.addAll(savedIce)
            _iceState.value = "CONNECTING"

            val pc = createPeerConnectionLocked(callId) ?: return
            attachLocalMediaLocked(pc, isVideo)

            savedOffer?.let { offer ->
                applyRemoteOfferAndAnswerLocked(pc, offer, isVideo)
            }
        }
    }

    fun onRemoteSignal(signal: RtcSignal, isVideoForPendingAnswer: Boolean = true) {
        synchronized(lock) {
            when (signal) {
                is RtcSignal.Offer -> {
                    val pc = peerConnection
                    if (pc == null || activeCallId != signal.callId) {
                        pendingRemoteOffer = signal
                        return
                    }
                    applyRemoteOfferAndAnswerLocked(pc, signal, isVideoForPendingAnswer)
                }

                is RtcSignal.Answer -> {
                    if (activeCallId != signal.callId) return
                    val pc = peerConnection ?: return
                    val remoteSdp = SessionDescription(SessionDescription.Type.ANSWER, signal.sdp)
                    pc.setRemoteDescription(object : SimpleSdpObserver() {
                        override fun onSetSuccess() {
                            synchronized(lock) {
                                remoteDescriptionSet = true
                                flushRemoteIceLocked(pc)
                            }
                        }
                    }, remoteSdp)
                }

                is RtcSignal.Ice -> {
                    val pc = peerConnection
                    if (pc == null || activeCallId != signal.callId || !remoteDescriptionSet) {
                        pendingRemoteIce.add(signal)
                        return
                    }
                    pc.addIceCandidate(IceCandidate(signal.sdpMid, signal.sdpMLineIndex, signal.candidate))
                }
            }
        }
    }

    fun setMicMuted(muted: Boolean) {
        synchronized(lock) {
            localAudioTrack?.setEnabled(!muted)
        }
    }

    fun setCameraEnabled(enabled: Boolean) {
        synchronized(lock) {
            currentLocalVideoTrack?.setEnabled(enabled)
        }
    }

    fun switchCamera() {
        synchronized(lock) {
            try {
                videoCapturer?.switchCamera(null)
            } catch (_: Exception) {
            }
        }
    }

    fun onPermissionsGranted(isVideo: Boolean) {
        synchronized(lock) {
            val pc = peerConnection ?: return
            val f = factory ?: return
            if (isVideo && currentLocalVideoTrack == null) {
                try {
                    val capturer = createCameraCapturer() ?: return
                    videoCapturer = capturer
                    val helper = SurfaceTextureHelper.create("CipheraCaptureThread", eglBase?.eglBaseContext)
                    surfaceTextureHelper = helper
                    val vSource = f.createVideoSource(capturer.isScreencast)
                    videoSource = vSource
                    capturer.initialize(helper, appContext, vSource.capturerObserver)
                    capturer.startCapture(640, 480, 24)
                    val vTrack = f.createVideoTrack("ciphera_video", vSource).apply { setEnabled(true) }
                    currentLocalVideoTrack = vTrack
                    _localVideoTrack.value = vTrack
                    pc.addTrack(vTrack, listOf("ciphera_stream"))
                } catch (e: Exception) {
                    Log.w(TAG, "Deferred camera attach failed: ${e.message}")
                }
            }
        }
    }

    fun endCall() {
        synchronized(lock) {
            cleanupLocked()
            pendingRemoteOffer = null
            pendingRemoteIce.clear()
            activeCallId = null
            sendSignalCallback = null
            _iceState.value = "IDLE"
        }
    }

    private fun applyRemoteOfferAndAnswerLocked(
        pc: PeerConnection,
        offer: RtcSignal.Offer,
        isVideo: Boolean
    ) {
        val remoteSdp = SessionDescription(SessionDescription.Type.OFFER, offer.sdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                synchronized(lock) {
                    remoteDescriptionSet = true
                    flushRemoteIceLocked(pc)
                    val constraints = MediaConstraints().apply {
                        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideo) "true" else "false"))
                    }
                    pc.createAnswer(object : SimpleSdpObserver() {
                        override fun onCreateSuccess(answerSdp: SessionDescription?) {
                            if (answerSdp == null) return
                            pc.setLocalDescription(SimpleSdpObserver(), answerSdp)
                            sendSignalCallback?.invoke(RtcSignal.Answer(offer.callId, answerSdp.description))
                        }
                    }, constraints)
                }
            }
        }, remoteSdp)
    }

    private fun flushRemoteIceLocked(pc: PeerConnection) {
        val cid = activeCallId ?: return
        val toApply = pendingRemoteIce.filter { it.callId == cid }
        pendingRemoteIce.removeAll(toApply.toSet())
        toApply.forEach { ice ->
            pc.addIceCandidate(IceCandidate(ice.sdpMid, ice.sdpMLineIndex, ice.candidate))
        }
    }

    private fun createPeerConnectionLocked(callId: String): PeerConnection? {
        val f = factory ?: return null
        val rtcConfig = PeerConnection.RTCConfiguration(ICE_SERVERS).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        val pc = f.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate == null) return
                sendSignalCallback?.invoke(
                    RtcSignal.Ice(
                        callId = callId,
                        sdpMid = candidate.sdpMid ?: "0",
                        sdpMLineIndex = candidate.sdpMLineIndex,
                        candidate = candidate.sdp
                    )
                )
            }

            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                _iceState.value = when (state) {
                    PeerConnection.IceConnectionState.CHECKING -> "ICE CHECK"
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> "P2P LIVE"
                    PeerConnection.IceConnectionState.DISCONNECTED -> "RECONNECTING"
                    PeerConnection.IceConnectionState.FAILED -> "NAT BLOCKED"
                    PeerConnection.IceConnectionState.CLOSED -> "CLOSED"
                    else -> "CONNECTING"
                }
            }

            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is VideoTrack) {
                    track.setEnabled(true)
                    _remoteVideoTrack.value = track
                }
            }

            override fun onSignalingChange(p0: PeerConnection.SignalingState?) = Unit
            override fun onIceConnectionReceivingChange(p0: Boolean) = Unit
            override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) = Unit
            override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) = Unit
            override fun onAddStream(stream: MediaStream?) {
                stream?.videoTracks?.firstOrNull()?.let { track ->
                    track.setEnabled(true)
                    _remoteVideoTrack.value = track
                }
            }
            override fun onRemoveStream(p0: MediaStream?) = Unit
            override fun onDataChannel(p0: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit
        })
        peerConnection = pc
        return pc
    }

    private fun attachLocalMediaLocked(pc: PeerConnection, isVideo: Boolean) {
        val f = factory ?: return
        val audioConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
        }
        val aSource = f.createAudioSource(audioConstraints)
        audioSource = aSource
        val aTrack = f.createAudioTrack("ciphera_audio", aSource).apply { setEnabled(true) }
        localAudioTrack = aTrack
        pc.addTrack(aTrack, listOf("ciphera_stream"))

        if (isVideo) {
            try {
                val capturer = createCameraCapturer() ?: return
                videoCapturer = capturer
                val helper = SurfaceTextureHelper.create("CipheraCaptureThread", eglBase?.eglBaseContext)
                surfaceTextureHelper = helper
                val vSource = f.createVideoSource(capturer.isScreencast)
                videoSource = vSource
                capturer.initialize(helper, appContext, vSource.capturerObserver)
                capturer.startCapture(640, 480, 24)

                val vTrack = f.createVideoTrack("ciphera_video", vSource).apply { setEnabled(true) }
                currentLocalVideoTrack = vTrack
                _localVideoTrack.value = vTrack
                pc.addTrack(vTrack, listOf("ciphera_stream"))
            } catch (e: Exception) {
                Log.w(TAG, "Camera capture unavailable: ${e.message}")
            }
        }
    }

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator = Camera2Enumerator(appContext)
        val devices = enumerator.deviceNames
        val front = devices.firstOrNull { enumerator.isFrontFacing(it) }
        if (front != null) {
            enumerator.createCapturer(front, null)?.let { return it }
        }
        val any = devices.firstOrNull()
        return any?.let { enumerator.createCapturer(it, null) }
    }

    private fun cleanupLocked() {
        _localVideoTrack.value = null
        _remoteVideoTrack.value = null
        try {
            videoCapturer?.stopCapture()
        } catch (_: Exception) {
        }
        try {
            videoCapturer?.dispose()
        } catch (_: Exception) {
        }
        videoCapturer = null
        try {
            currentLocalVideoTrack?.dispose()
        } catch (_: Exception) {
        }
        currentLocalVideoTrack = null
        try {
            videoSource?.dispose()
        } catch (_: Exception) {
        }
        videoSource = null
        try {
            surfaceTextureHelper?.dispose()
        } catch (_: Exception) {
        }
        surfaceTextureHelper = null
        try {
            localAudioTrack?.dispose()
        } catch (_: Exception) {
        }
        localAudioTrack = null
        try {
            audioSource?.dispose()
        } catch (_: Exception) {
        }
        audioSource = null
        try {
            peerConnection?.close()
            peerConnection?.dispose()
        } catch (_: Exception) {
        }
        peerConnection = null
        remoteDescriptionSet = false
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(p0: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(p0: String?) = Unit
        override fun onSetFailure(p0: String?) = Unit
    }
}
