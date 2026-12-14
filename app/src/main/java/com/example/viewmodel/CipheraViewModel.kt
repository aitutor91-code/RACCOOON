package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.ui.theme.AppearancePreferences
import com.example.ui.theme.CoeurAccentPalette
import com.example.ui.theme.CoeurAppearanceConfig
import com.example.ui.theme.CoeurDoodle
import com.example.ui.theme.CoeurWallpaper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.OutputStream

enum class ComposerMode {
    TEXT,
    DECIDE,
    SPLIT
}

enum class MainTab {
    CHATS,
    CALLS,
    SETTINGS
}

enum class SettingsSubPage {
    APPEARANCE,
    WALLPAPER,
    FAVORITES,
    STARRED,
    CHAT_HISTORY,
    NETWORK
}

data class CipheraUiState(
    val isLoading: Boolean = true,
    val identity: LocalIdentity? = null,
    val appearance: CoeurAppearanceConfig = CoeurAppearanceConfig(),
    val selectedTab: MainTab = MainTab.CHATS,
    val settingsSubPage: SettingsSubPage? = null,
    val connectedRelays: Int = 0,
    val totalRelays: Int = 6,
    val rooms: List<ChatRoom> = emptyList(),
    val starredMessages: List<StarredMessageItem> = emptyList(),
    val totalMessageCount: Int = 0,
    val activeRoomId: String? = null,
    val activeRoom: ChatRoom? = null,
    val activeMessages: List<DecryptedMessage> = emptyList(),
    val activeCall: CallSession? = null,
    val transferProgress: TransferProgressState? = null,
    val isRelayInspectorActive: Boolean = false,
    val composerMode: ComposerMode = ComposerMode.TEXT,
    val composerText: String = "",
    val unlockedRoomIds: Set<String> = emptySet(),
    val pendingUnlockRoomId: String? = null,
    val pinError: Boolean = false,
    val isConnectingPeer: Boolean = false,
    val showCameraCapture: Boolean = false,
    val showQrScanner: Boolean = false,
    val showCreateRoomDialog: Boolean = false,
    val showConnectDialog: Boolean = false,
    val showIdentitySheet: Boolean = false,
    val showSecuritySheet: Boolean = false,
    val showRoomControlsSheet: Boolean = false,
    val panicShockwaveActive: Boolean = false,
    val panicReceipt: PanicWipeReceipt? = null,
    val headerPanicTapCount: Int = 0,
    val currentTimeMs: Long = System.currentTimeMillis(),
    val transientBanner: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class CipheraViewModel(
    private val repository: DecentralizedRelayRepository,
    private val appearancePrefs: AppearancePreferences
) : ViewModel() {

    private val activeRoomIdFlow = MutableStateFlow<String?>(null)
    private val _appearance = MutableStateFlow(appearancePrefs.load())
    private val _uiControl = MutableStateFlow(UiControlState())
    private val currentTimeFlow = MutableStateFlow(System.currentTimeMillis())
    private var lastHeaderTapMs = 0L

    private data class UiControlState(
        val isLoading: Boolean = true,
        val selectedTab: MainTab = MainTab.CHATS,
        val settingsSubPage: SettingsSubPage? = null,
        val isRelayInspectorActive: Boolean = false,
        val composerMode: ComposerMode = ComposerMode.TEXT,
        val composerText: String = "",
        val unlockedRoomIds: Set<String> = emptySet(),
        val pendingUnlockRoomId: String? = null,
        val pinError: Boolean = false,
        val isConnectingPeer: Boolean = false,
        val showCameraCapture: Boolean = false,
        val showQrScanner: Boolean = false,
        val showCreateRoomDialog: Boolean = false,
        val showConnectDialog: Boolean = false,
        val showIdentitySheet: Boolean = false,
        val showSecuritySheet: Boolean = false,
        val showRoomControlsSheet: Boolean = false,
        val panicShockwaveActive: Boolean = false,
        val panicReceipt: PanicWipeReceipt? = null,
        val headerPanicTapCount: Int = 0,
        val transferProgress: TransferProgressState? = null,
        val transientBanner: String? = null
    )

    private val activeRoomFlow: Flow<ChatRoom?> = activeRoomIdFlow.flatMapLatest { id ->
        if (id == null) flowOf(null) else repository.observeRoom(id)
    }

    private val activeMessagesFlow: Flow<List<DecryptedMessage>> = activeRoomFlow.flatMapLatest { room ->
        if (room == null) flowOf(emptyList()) else repository.observeMessages(room)
    }

    private val activeCallFlow: Flow<CallSession?> = repository.observeAnyActiveCall()

    private val starredAndCountFlow: Flow<Pair<List<StarredMessageItem>, Int>> = combine(
        repository.observeStarredMessages(),
        repository.totalMessageCountFlow
    ) { starred, count -> starred to count }

    val webRtcCallManager get() = repository.webRtcCallManager

    val uiState: StateFlow<CipheraUiState> = combine(
        repository.localIdentityFlow,
        repository.connectedRelayCount,
        repository.roomsFlow,
        activeRoomFlow,
        activeMessagesFlow,
        activeCallFlow,
        _uiControl,
        currentTimeFlow,
        _appearance,
        starredAndCountFlow
    ) { values ->
        val identity = values[0] as LocalIdentity?
        val connectedRelays = values[1] as Int
        @Suppress("UNCHECKED_CAST")
        val rooms = values[2] as List<ChatRoom>
        val activeRoom = values[3] as ChatRoom?
        @Suppress("UNCHECKED_CAST")
        val messages = values[4] as List<DecryptedMessage>
        val activeCall = values[5] as CallSession?
        val ctrl = values[6] as UiControlState
        val nowMs = values[7] as Long
        val appearance = values[8] as CoeurAppearanceConfig
        @Suppress("UNCHECKED_CAST")
        val starredAndCount = values[9] as Pair<List<StarredMessageItem>, Int>

        val liveMessages = messages.filter { it.expiresAtMs == null || it.expiresAtMs > nowMs }

        CipheraUiState(
            isLoading = ctrl.isLoading,
            identity = identity,
            appearance = appearance,
            selectedTab = ctrl.selectedTab,
            settingsSubPage = ctrl.settingsSubPage,
            connectedRelays = connectedRelays,
            totalRelays = repository.totalRelayCount,
            rooms = rooms,
            starredMessages = starredAndCount.first,
            totalMessageCount = starredAndCount.second,
            activeRoomId = activeRoom?.id,
            activeRoom = activeRoom,
            activeMessages = liveMessages,
            activeCall = activeCall,
            transferProgress = ctrl.transferProgress,
            isRelayInspectorActive = ctrl.isRelayInspectorActive,
            composerMode = ctrl.composerMode,
            composerText = ctrl.composerText,
            unlockedRoomIds = ctrl.unlockedRoomIds,
            pendingUnlockRoomId = ctrl.pendingUnlockRoomId,
            pinError = ctrl.pinError,
            isConnectingPeer = ctrl.isConnectingPeer,
            showCameraCapture = ctrl.showCameraCapture,
            showQrScanner = ctrl.showQrScanner,
            showCreateRoomDialog = ctrl.showCreateRoomDialog,
            showConnectDialog = ctrl.showConnectDialog,
            showIdentitySheet = ctrl.showIdentitySheet,
            showSecuritySheet = ctrl.showSecuritySheet,
            showRoomControlsSheet = ctrl.showRoomControlsSheet,
            panicShockwaveActive = ctrl.panicShockwaveActive,
            panicReceipt = ctrl.panicReceipt,
            headerPanicTapCount = ctrl.headerPanicTapCount,
            currentTimeMs = nowMs,
            transientBanner = ctrl.transientBanner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CipheraUiState(appearance = appearancePrefs.load())
    )

    init {
        viewModelScope.launch {
            repository.bootstrap()
            _uiControl.update { it.copy(isLoading = false) }
        }
        viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                currentTimeFlow.value = System.currentTimeMillis()
                repository.purgeExpiredEnvelopes()
            }
        }
    }

    // ---- Navigation & Appearance ----

    fun selectMainTab(tab: MainTab) {
        _uiControl.update { it.copy(selectedTab = tab, settingsSubPage = null) }
    }

    fun openSettingsSubPage(page: SettingsSubPage?) {
        _uiControl.update {
            it.copy(
                selectedTab = if (page != null) MainTab.SETTINGS else it.selectedTab,
                settingsSubPage = page
            )
        }
    }

    fun openAppearanceFromRoom() {
        activeRoomIdFlow.value = null
        _uiControl.update {
            it.copy(
                selectedTab = MainTab.SETTINGS,
                settingsSubPage = SettingsSubPage.WALLPAPER,
                showRoomControlsSheet = false
            )
        }
    }

    fun setAccentPalette(accent: CoeurAccentPalette) {
        val updated = _appearance.value.copy(accent = accent)
        _appearance.value = updated
        appearancePrefs.save(updated)
    }

    fun setWallpaper(wallpaper: CoeurWallpaper) {
        val updated = _appearance.value.copy(wallpaper = wallpaper)
        _appearance.value = updated
        appearancePrefs.save(updated)
    }

    fun setDoodle(doodle: CoeurDoodle) {
        val updated = _appearance.value.copy(doodle = doodle)
        _appearance.value = updated
        appearancePrefs.save(updated)
    }

    fun setDoodleIntensity(intensity: Float) {
        val updated = _appearance.value.copy(doodleIntensity = intensity.coerceIn(0.25f, 1.0f))
        _appearance.value = updated
        appearancePrefs.save(updated)
    }

    // ---- Favorites, Starred & History ----

    fun toggleRoomFavorite(roomId: String) {
        viewModelScope.launch {
            repository.toggleRoomFavorite(roomId)
        }
    }

    fun toggleMessageStarred(messageId: String) {
        viewModelScope.launch {
            repository.toggleMessageStarred(messageId)
        }
    }

    fun clearRoomHistory(roomId: String) {
        viewModelScope.launch {
            val count = repository.clearRoomHistory(roomId)
            showBanner("Cleared $count messages")
        }
    }

    fun clearAllChatHistory() {
        viewModelScope.launch {
            val count = repository.clearAllChatHistory()
            showBanner("Cleared $count messages")
        }
    }

    // ---- Identity & Connections ----

    fun claimUsername(username: String) {
        viewModelScope.launch {
            repository.claimOrUpdateUsername(username)
                .onSuccess { updated -> showBanner("@${updated.ephemeralHandle} is live") }
                .onFailure { err -> showBanner(err.localizedMessage ?: "Invalid username") }
        }
    }

    fun shuffleUsernameSuggestion() {
        viewModelScope.launch {
            repository.rotateIdentityHandle()
        }
    }

    fun updateUsernameFromSheet(username: String) {
        viewModelScope.launch {
            repository.claimOrUpdateUsername(username)
                .onSuccess { updated -> showBanner("Updated to @${updated.ephemeralHandle}") }
                .onFailure { err -> showBanner(err.localizedMessage ?: "Invalid username") }
        }
    }

    fun createRoom(title: String, mood: RoomMood, burnTtlSeconds: Int = 120) {
        viewModelScope.launch {
            repository.createRoom(title, mood, burnTtlSeconds)
                .onSuccess { created ->
                    _uiControl.update {
                        it.copy(
                            showCreateRoomDialog = false,
                            unlockedRoomIds = it.unlockedRoomIds + created.id,
                            panicReceipt = null,
                            selectedTab = MainTab.CHATS,
                            settingsSubPage = null
                        )
                    }
                    activeRoomIdFlow.value = created.id
                    showBanner("Invite code: ${created.inviteCode}")
                }
                .onFailure { err ->
                    showBanner(err.localizedMessage ?: "Could not create room")
                }
        }
    }

    fun connectByInput(rawInput: String) {
        if (_uiControl.value.isConnectingPeer) return
        _uiControl.update { it.copy(isConnectingPeer = true) }
        viewModelScope.launch {
            val res = repository.connectByInput(rawInput)
            _uiControl.update { it.copy(isConnectingPeer = false) }
            res.onSuccess { room ->
                _uiControl.update {
                    it.copy(
                        showConnectDialog = false,
                        showQrScanner = false,
                        unlockedRoomIds = it.unlockedRoomIds + room.id,
                        panicReceipt = null,
                        selectedTab = MainTab.CHATS,
                        settingsSubPage = null
                    )
                }
                activeRoomIdFlow.value = room.id
                showBanner("Connected with ${room.title}")
            }.onFailure { err ->
                _uiControl.update { it.copy(showQrScanner = false) }
                showBanner(err.localizedMessage ?: "Could not connect")
            }
        }
    }

    fun openRoom(room: ChatRoom) {
        val unlocked = _uiControl.value.unlockedRoomIds.contains(room.id)
        if (room.isLocked && !unlocked) {
            _uiControl.update { it.copy(pendingUnlockRoomId = room.id, pinError = false) }
        } else {
            activeRoomIdFlow.value = room.id
            _uiControl.update {
                it.copy(
                    isRelayInspectorActive = false,
                    composerMode = ComposerMode.TEXT,
                    composerText = "",
                    settingsSubPage = null
                )
            }
        }
    }

    fun openRoomById(roomId: String) {
        val room = uiState.value.rooms.firstOrNull { it.id == roomId } ?: return
        openRoom(room)
    }

    fun submitRoomPin(pin: String) {
        val expected = uiState.value.identity?.vaultPin ?: "4242"
        val targetId = _uiControl.value.pendingUnlockRoomId ?: return
        if (pin == expected) {
            _uiControl.update {
                it.copy(
                    unlockedRoomIds = it.unlockedRoomIds + targetId,
                    pendingUnlockRoomId = null,
                    pinError = false
                )
            }
            activeRoomIdFlow.value = targetId
        } else {
            _uiControl.update { it.copy(pinError = true) }
        }
    }

    fun dismissPinDialog() {
        _uiControl.update { it.copy(pendingUnlockRoomId = null, pinError = false) }
    }

    fun navigateBackToInbox() {
        activeRoomIdFlow.value = null
        _uiControl.update {
            it.copy(
                isRelayInspectorActive = false,
                composerMode = ComposerMode.TEXT,
                composerText = "",
                showRoomControlsSheet = false,
                showCameraCapture = false
            )
        }
    }

    fun toggleRelayInspector(active: Boolean) {
        _uiControl.update { it.copy(isRelayInspectorActive = active) }
    }

    fun onComposerTextChanged(newText: String) {
        val trimmed = newText.trimStart()
        when {
            trimmed.equals("/decide", ignoreCase = true) || trimmed.startsWith("/decide ", ignoreCase = true) -> {
                _uiControl.update { it.copy(composerMode = ComposerMode.DECIDE, composerText = "") }
            }
            trimmed.equals("/split", ignoreCase = true) || trimmed.startsWith("/split ", ignoreCase = true) -> {
                _uiControl.update { it.copy(composerMode = ComposerMode.SPLIT, composerText = "") }
            }
            else -> _uiControl.update { it.copy(composerText = newText) }
        }
    }

    fun setComposerMode(mode: ComposerMode) {
        _uiControl.update { it.copy(composerMode = mode) }
    }

    fun sendCurrentTextMessage() {
        val room = uiState.value.activeRoom ?: return
        val body = _uiControl.value.composerText.trim()
        if (body.isEmpty()) return
        _uiControl.update { it.copy(composerText = "") }
        viewModelScope.launch {
            repository.sendTextMessage(room, body)
                .onFailure { showBanner("Send failed") }
        }
    }

    fun sendDecisionPoll(question: String, options: List<String>, tone: CardTone) {
        val room = uiState.value.activeRoom ?: return
        if (question.isBlank() || options.size < 2) return
        _uiControl.update { it.copy(composerMode = ComposerMode.TEXT) }
        viewModelScope.launch {
            repository.sendDecisionPoll(room, question, options, tone)
        }
    }

    fun sendExpenseSplit(title: String, amountDollars: Double, tone: CardTone) {
        val room = uiState.value.activeRoom ?: return
        val cents = (amountDollars * 100.0).toInt()
        if (title.isBlank() || cents <= 0) return
        _uiControl.update { it.copy(composerMode = ComposerMode.TEXT) }
        viewModelScope.launch {
            repository.sendExpenseSplit(room, title, cents, tone)
        }
    }

    fun voteOnPoll(messageId: String, optionId: String) {
        val room = uiState.value.activeRoom ?: return
        viewModelScope.launch {
            repository.togglePollVote(room, messageId, optionId)
        }
    }

    fun toggleSplitSettled(messageId: String, participantHandle: String) {
        val room = uiState.value.activeRoom ?: return
        viewModelScope.launch {
            repository.toggleSplitSettled(room, messageId, participantHandle)
        }
    }

    fun sendFileUri(uri: Uri) {
        val room = uiState.value.activeRoom ?: return
        viewModelScope.launch {
            repository.sendAnyFile(
                room = room,
                uri = uri,
                onProgress = { progress ->
                    _uiControl.update { it.copy(transferProgress = progress) }
                }
            ).onSuccess {
                showBanner("Encrypted file sent")
            }.onFailure { err ->
                showBanner(err.localizedMessage ?: "File send failed")
            }
        }
    }

    fun sendCapturedPhoto(jpegBytes: ByteArray) {
        val room = uiState.value.activeRoom ?: return
        _uiControl.update { it.copy(showCameraCapture = false) }
        viewModelScope.launch {
            repository.sendCapturedPhoto(room, jpegBytes)
                .onFailure { showBanner("Photo send failed") }
        }
    }

    fun saveAttachmentToStream(attachment: FileAttachmentData, outputStream: OutputStream) {
        val room = uiState.value.activeRoom ?: return
        viewModelScope.launch {
            repository.downloadAttachmentToStream(
                room = room,
                attachment = attachment,
                outputStream = outputStream,
                onProgress = { progress ->
                    _uiControl.update { it.copy(transferProgress = progress) }
                }
            ).onSuccess {
                showBanner("Saved ${attachment.fileName}")
            }.onFailure { err ->
                showBanner(err.localizedMessage ?: "Download failed")
            }
        }
    }

    fun startCall(callType: CallType) {
        val room = uiState.value.activeRoom ?: return
        startCallInRoom(room, callType)
    }

    fun startCallInRoom(room: ChatRoom, callType: CallType) {
        viewModelScope.launch {
            repository.startCall(room, callType)
                .onFailure { showBanner("Could not start call") }
        }
    }

    fun acceptActiveCall() {
        val call = uiState.value.activeCall ?: return
        viewModelScope.launch { repository.answerCall(call) }
    }

    fun endActiveCall(declined: Boolean = false) {
        val call = uiState.value.activeCall ?: return
        viewModelScope.launch { repository.endCall(call, declined) }
    }

    fun setCallMicMuted(muted: Boolean) {
        repository.webRtcCallManager.setMicMuted(muted)
    }

    fun setCallCameraEnabled(enabled: Boolean) {
        repository.webRtcCallManager.setCameraEnabled(enabled)
    }

    fun switchCallCamera() {
        repository.webRtcCallManager.switchCamera()
    }

    fun onCallPermissionsGranted(isVideo: Boolean) {
        repository.webRtcCallManager.onPermissionsGranted(isVideo)
    }

    fun reconnectRelaysNow() {
        repository.reconnectRelaysNow()
        showBanner("Reconnecting relays…")
    }

    fun toggleDmTone() {
        val room = uiState.value.activeRoom ?: return
        viewModelScope.launch { repository.toggleDmTone(room) }
    }

    fun toggleRoomLock() {
        val room = uiState.value.activeRoom ?: return
        viewModelScope.launch { repository.toggleRoomLock(room) }
    }

    fun lockActiveRoomNow() {
        val roomId = activeRoomIdFlow.value ?: return
        _uiControl.update {
            it.copy(unlockedRoomIds = it.unlockedRoomIds - roomId, showRoomControlsSheet = false)
        }
        activeRoomIdFlow.value = null
    }

    fun rotateRoomEpoch() {
        val room = uiState.value.activeRoom ?: return
        viewModelScope.launch {
            repository.rotateRoomEpoch(room)
            showBanner("Room key rotated")
        }
    }

    fun rotateIdentityHandle() {
        viewModelScope.launch {
            repository.rotateIdentityHandle()
                .onSuccess { updated -> showBanner("@${updated.ephemeralHandle}") }
        }
    }

    fun setShakeToBurnEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setShakeToBurnEnabled(enabled) }
    }

    fun setShowCameraCapture(show: Boolean) {
        _uiControl.update { it.copy(showCameraCapture = show) }
    }

    fun setShowQrScanner(show: Boolean) {
        _uiControl.update { it.copy(showQrScanner = show) }
    }

    fun setShowCreateRoomDialog(show: Boolean) {
        _uiControl.update { it.copy(showCreateRoomDialog = show) }
    }

    fun setShowConnectDialog(show: Boolean) {
        _uiControl.update { it.copy(showConnectDialog = show) }
    }

    fun setShowIdentitySheet(show: Boolean) {
        _uiControl.update { it.copy(showIdentitySheet = show) }
    }

    fun setShowSecuritySheet(show: Boolean) {
        _uiControl.update { it.copy(showSecuritySheet = show) }
    }

    fun setShowRoomControlsSheet(show: Boolean) {
        _uiControl.update { it.copy(showRoomControlsSheet = show) }
    }

    fun onHeaderPanicTap() {
        val now = System.currentTimeMillis()
        val next = if (now - lastHeaderTapMs <= 1600L) _uiControl.value.headerPanicTapCount + 1 else 1
        lastHeaderTapMs = now
        if (next >= 3) {
            _uiControl.update { it.copy(headerPanicTapCount = 0) }
            triggerPanicWipe()
        } else {
            _uiControl.update { it.copy(headerPanicTapCount = next) }
            viewModelScope.launch {
                delay(1650L)
                if (System.currentTimeMillis() - lastHeaderTapMs >= 1600L) {
                    _uiControl.update { it.copy(headerPanicTapCount = 0) }
                }
            }
        }
    }

    fun triggerPanicWipe() {
        if (_uiControl.value.panicShockwaveActive) return
        _uiControl.update {
            it.copy(
                panicShockwaveActive = true,
                showSecuritySheet = false,
                showIdentitySheet = false,
                showRoomControlsSheet = false,
                showCameraCapture = false,
                showQrScanner = false,
                pendingUnlockRoomId = null,
                unlockedRoomIds = emptySet()
            )
        }
        activeRoomIdFlow.value = null
        viewModelScope.launch {
            val receipt = repository.executePanicWipe()
            _uiControl.update { it.copy(panicReceipt = receipt) }
        }
    }

    fun onPanicShockwaveComplete() {
        _uiControl.update { it.copy(panicShockwaveActive = false) }
    }

    fun dismissPanicReceipt() {
        _uiControl.update { it.copy(panicReceipt = null) }
    }

    private fun showBanner(message: String) {
        _uiControl.update { it.copy(transientBanner = message) }
        viewModelScope.launch {
            delay(2600L)
            if (_uiControl.value.transientBanner == message) {
                _uiControl.update { it.copy(transientBanner = null) }
            }
        }
    }
}
