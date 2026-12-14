package com.example.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.crypto.*
import com.example.network.CipheraNotificationHelper
import com.example.network.EncryptedBlobTransferEngine
import com.example.network.NostrEvent
import com.example.network.NostrProtocol
import com.example.network.NostrRelayEngine
import com.example.network.RtcSignal
import com.example.network.WebRtcCallManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

class DecentralizedRelayRepository(
    private val dao: CipheraDao,
    private val crypto: KeystoreCryptoManager,
    private val codec: SealedEnvelopeCodec,
    private val relayEngine: NostrRelayEngine,
    private val contentResolver: ContentResolver,
    val webRtcCallManager: WebRtcCallManager,
    private val blobTransferEngine: EncryptedBlobTransferEngine,
    private val notificationHelper: CipheraNotificationHelper
) {

    companion object {
        const val MAX_FILE_SIZE_BYTES = 4L * 1024L * 1024L * 1024L
        private const val INLINE_MAX_BYTES = 24 * 1024L
        private const val CHUNKED_RELAY_MAX_BYTES = 1536 * 1024L
        private const val CHUNK_SIZE_BYTES = 24 * 1024
        private const val PROTO_TAG = "ciphera-v3"
    }

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _activeCalls = MutableStateFlow<Map<String, CallSession>>(emptyMap())
    private val localChunkCache = ConcurrentHashMap<String, ConcurrentHashMap<Int, Pair<String, String>>>()

    val connectedRelayCount: StateFlow<Int> = relayEngine.connectedCount
    val totalRelayCount: Int get() = relayEngine.totalRelayCount

    val localIdentityFlow: Flow<LocalIdentity?> = dao.observeIdentity().map { it?.toDomain() }

    val roomsFlow: Flow<List<ChatRoom>> = dao.observeRooms().map { list ->
        list.map { it.toDomain() }
    }

    init {
        repoScope.launch {
            relayEngine.incomingEvents.collect { event ->
                handleIncomingNostrEvent(event)
            }
        }
    }

    fun reconnectRelaysNow() {
        relayEngine.reconnectDisconnected()
    }

    fun observeRoom(roomId: String): Flow<ChatRoom?> = dao.observeRoom(roomId).map { it?.toDomain() }

    fun observeActiveCall(roomId: String): Flow<CallSession?> = _activeCalls.map { map ->
        map[roomId]?.takeIf { it.status == CallStatus.RINGING || it.status == CallStatus.ACTIVE }
    }

    fun observeAnyActiveCall(): Flow<CallSession?> = _activeCalls.map { map ->
        map.values
            .filter { it.status == CallStatus.ACTIVE || it.status == CallStatus.RINGING }
            .maxByOrNull { it.createdAtMs }
    }

    fun observeMessages(room: ChatRoom): Flow<List<DecryptedMessage>> {
        return combine(
            dao.observeEnvelopesForRoom(room.id),
            dao.observeIdentity()
        ) { envelopes, identity ->
            val roomEntity = dao.getRoomById(room.id)
            val roomKey = roomEntity?.let { decryptStoredRoomKey(it) }
            val myPub = identity?.pubkeyHex.orEmpty()
            val myHandle = identity?.ephemeralHandle ?: "me"
            val nowMs = System.currentTimeMillis()
            envelopes
                .filter { it.expiresAtMs == null || it.expiresAtMs > nowMs }
                .map { entity ->
                    val outer = OuterRoutingEnvelope(
                        ephemeralRoutingToken = entity.ephemeralRoutingToken,
                        timestampBucket = entity.timestampBucket,
                        ivBase64 = entity.ivBase64,
                        ciphertextBase64 = entity.ciphertextBase64,
                        payloadByteCount = entity.payloadByteCount
                    )
                    val inner = if (roomKey != null) {
                        codec.unsealWithRoomKey(roomKey, outer, myHandle)
                            ?.copy(isFromMe = entity.senderPubkeyHex == myPub)
                    } else null
                    DecryptedMessage(
                        id = entity.id,
                        roomId = entity.roomId,
                        outerEnvelope = outer,
                        innerPayload = inner,
                        createdAtMs = entity.createdAtMs,
                        expiresAtMs = entity.expiresAtMs,
                        isStarred = entity.isStarred
                    )
                }
        }
    }

    val totalMessageCountFlow: Flow<Int> = dao.observeTotalEnvelopeCount()

    fun observeStarredMessages(): Flow<List<StarredMessageItem>> {
        return combine(
            dao.observeStarredEnvelopes(),
            dao.observeRooms(),
            dao.observeIdentity()
        ) { envelopes, rooms, identity ->
            val roomMap = rooms.associateBy { it.id }
            val myPub = identity?.pubkeyHex.orEmpty()
            val myHandle = identity?.ephemeralHandle ?: "me"
            val nowMs = System.currentTimeMillis()
            envelopes
                .filter { it.expiresAtMs == null || it.expiresAtMs > nowMs }
                .mapNotNull { entity ->
                    val roomEntity = roomMap[entity.roomId] ?: return@mapNotNull null
                    val roomKey = decryptStoredRoomKey(roomEntity)
                    val outer = OuterRoutingEnvelope(
                        ephemeralRoutingToken = entity.ephemeralRoutingToken,
                        timestampBucket = entity.timestampBucket,
                        ivBase64 = entity.ivBase64,
                        ciphertextBase64 = entity.ciphertextBase64,
                        payloadByteCount = entity.payloadByteCount
                    )
                    val inner = if (roomKey != null) {
                        codec.unsealWithRoomKey(roomKey, outer, myHandle)
                            ?.copy(isFromMe = entity.senderPubkeyHex == myPub)
                    } else null
                    StarredMessageItem(
                        message = DecryptedMessage(
                            id = entity.id,
                            roomId = entity.roomId,
                            outerEnvelope = outer,
                            innerPayload = inner,
                            createdAtMs = entity.createdAtMs,
                            expiresAtMs = entity.expiresAtMs,
                            isStarred = true
                        ),
                        roomTitle = roomEntity.title
                    )
                }
        }
    }

    suspend fun toggleRoomFavorite(roomId: String) = withContext(Dispatchers.IO) {
        val current = dao.getRoomById(roomId) ?: return@withContext
        dao.setRoomFavorite(roomId, !current.isFavorite)
    }

    suspend fun toggleMessageStarred(messageId: String) = withContext(Dispatchers.IO) {
        val current = dao.getEnvelopeById(messageId) ?: return@withContext
        dao.setEnvelopeStarred(messageId, !current.isStarred)
    }

    suspend fun clearRoomHistory(roomId: String): Int = withContext(Dispatchers.IO) {
        val deleted = dao.deleteEnvelopesForRoom(roomId)
        dao.clearRoomPreview(roomId)
        deleted
    }

    suspend fun clearAllChatHistory(): Int = withContext(Dispatchers.IO) {
        val deleted = dao.deleteAllEnvelopes()
        dao.clearAllRoomPreviews()
        deleted
    }

    suspend fun bootstrap(): LocalIdentity = withContext(Dispatchers.IO) {
        val status = crypto.ensureKeysReady()
        var entity = dao.getIdentityOnce()

        if (entity == null || entity.pubkeyHex.length != 64 || entity.encryptedPrivKeyCipher.isBlank()) {
            val privKey = Secp256k1Schnorr.generatePrivateKey()
            val pubHex = Secp256k1Schnorr.bytesToHex(Secp256k1Schnorr.derivePublicKeyXOnly(privKey))
            val privHex = Secp256k1Schnorr.bytesToHex(privKey)
            val encPriv = crypto.encryptPayload(privHex)
            val handle = crypto.generateEphemeralHandle()

            entity = IdentityEntity(
                id = 1,
                ephemeralHandle = handle,
                isProfileClaimed = false,
                pubkeyHex = pubHex,
                encryptedPrivKeyIv = encPriv.ivBase64,
                encryptedPrivKeyCipher = encPriv.ciphertextBase64,
                safetyFingerprint = status.identityFingerprint,
                backendLabel = status.backendLabel,
                isStrongBoxBacked = status.isStrongBoxBacked,
                vaultPin = entity?.vaultPin ?: "4242",
                shakeToBurnEnabled = entity?.shakeToBurnEnabled ?: true,
                rotationCount = 1,
                inviteUri = QrCodeEngine.buildUserQrUri(handle, pubHex)
            )
            dao.upsertIdentity(entity)
        }

        relayEngine.start()
        subscribePersonalInbox(entity.pubkeyHex)
        dao.getAllRoomsOnce().forEach { room ->
            subscribeRoomChannel(room.channelTag)
        }

        if (entity.isProfileClaimed) {
            publishDirectoryEntry(entity)
        }

        entity.toDomain()
    }

    suspend fun claimOrUpdateUsername(rawUsername: String): Result<LocalIdentity> = withContext(Dispatchers.IO) {
        val clean = QrCodeEngine.normalizeUsername(rawUsername)
        if (!QrCodeEngine.isValidUsername(clean)) {
            return@withContext Result.failure(IllegalArgumentException("Use 3–24 letters, numbers, _ . or -"))
        }
        val current = dao.getIdentityOnce() ?: run {
            bootstrap()
            dao.getIdentityOnce()!!
        }
        val updated = current.copy(
            ephemeralHandle = clean,
            isProfileClaimed = true,
            rotationCount = current.rotationCount + 1,
            inviteUri = QrCodeEngine.buildUserQrUri(clean, current.pubkeyHex)
        )
        dao.upsertIdentity(updated)
        publishDirectoryEntry(updated)
        Result.success(updated.toDomain())
    }

    suspend fun rotateIdentityHandle(): Result<LocalIdentity> = withContext(Dispatchers.IO) {
        val fresh = crypto.generateEphemeralHandle()
        claimOrUpdateUsername(fresh)
    }

    suspend fun createRoom(
        title: String,
        mood: RoomMood,
        burnTtlSeconds: Int = 0
    ): Result<ChatRoom> = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim().take(60)
        if (cleanTitle.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Room name required"))

        val identity = dao.getIdentityOnce() ?: return@withContext Result.failure(IllegalStateException("Identity not ready"))
        val inviteCode = "CPH-${crypto.generateRandomHex(4)}"
        val roomKey = RoomCipher.deriveInviteRoomKey(inviteCode)
        val channelTag = RoomCipher.deriveChannelTag(roomKey.encoded)
        val roomId = "rm_${channelTag.removePrefix("cph_")}"
        val encKey = crypto.encryptPayload(Secp256k1Schnorr.bytesToHex(roomKey.encoded))
        val ttl = if (mood == RoomMood.EPHEMERAL_BURN) burnTtlSeconds.coerceIn(30, 86400) else null
        val epochHash = crypto.deriveEpochKeyHash(roomId, 1)

        val entity = RoomEntity(
            id = roomId,
            title = cleanTitle,
            subtitle = inviteCode,
            moodName = mood.name,
            dmToneName = DmTone.DARK_SLATE.name,
            inviteCode = inviteCode,
            peerPubkeyHex = "",
            channelTag = channelTag,
            encryptedRoomKeyIv = encKey.ivBase64,
            encryptedRoomKeyCipher = encKey.ciphertextBase64,
            epochNumber = 1,
            epochKeyHash = epochHash,
            membersCsv = identity.ephemeralHandle,
            isLocked = mood == RoomMood.EPHEMERAL_BURN,
            burnTtlSeconds = ttl,
            unreadCount = 0,
            lastActivityMs = System.currentTimeMillis(),
            lastPreview = "Code $inviteCode"
        )
        dao.upsertRoom(entity)
        subscribeRoomChannel(channelTag)
        publishRoomMeta(identity, entity, roomKey)
        Result.success(entity.toDomain())
    }

    suspend fun connectByInput(rawInput: String): Result<ChatRoom> = withContext(Dispatchers.IO) {
        val identity = dao.getIdentityOnce() ?: return@withContext Result.failure(IllegalStateException("Identity not ready"))
        val myPriv = decryptIdentityPrivateKey(identity)
            ?: return@withContext Result.failure(IllegalStateException("Keystore unlock error"))

        when (val parsed = QrCodeEngine.parseConnectInput(rawInput)) {
            is ParsedConnectTarget.Invalid -> Result.failure(IllegalArgumentException(parsed.reason))

            is ParsedConnectTarget.PeerProfile -> {
                connectDirectPeer(identity, myPriv, parsed.username, parsed.pubkeyHex)
            }

            is ParsedConnectTarget.UsernameLookup -> {
                if (parsed.username == identity.ephemeralHandle) {
                    return@withContext Result.failure(IllegalArgumentException("That is your own @username"))
                }
                val filter = JSONObject().apply {
                    put("kinds", JSONArray().put(NostrProtocol.KIND_APP_DATA))
                    put("#t", JSONArray().put("ciphera-user-${parsed.username}"))
                    put("limit", 10)
                }
                val events = relayEngine.queryOnce(filter, timeoutMs = 4000L, returnOnFirstMatch = true)
                val match = events.firstOrNull { ev ->
                    try {
                        val obj = JSONObject(ev.content)
                        val claimedName = QrCodeEngine.normalizeUsername(obj.optString("u", ""))
                        val claimedPub = obj.optString("p", "").lowercase()
                        claimedName == parsed.username && claimedPub == ev.pubkey
                    } catch (_: Exception) {
                        false
                    }
                }
                if (match == null) {
                    return@withContext Result.failure(
                        IllegalArgumentException("@${parsed.username} not found on relays — try their QR code")
                    )
                }
                connectDirectPeer(identity, myPriv, parsed.username, match.pubkey)
            }

            is ParsedConnectTarget.RoomInvite -> {
                joinRoomByInviteCode(identity, parsed.inviteCode, parsed.title, parsed.mood)
            }
        }
    }

    private suspend fun connectDirectPeer(
        identity: IdentityEntity,
        myPrivKey32: ByteArray,
        peerUsername: String,
        peerPubkeyHex: String
    ): Result<ChatRoom> {
        if (peerPubkeyHex.equals(identity.pubkeyHex, ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Cannot start DM with yourself"))
        }
        val peerPubBytes = Secp256k1Schnorr.hexToBytes(peerPubkeyHex)
        val sharedSecret = Secp256k1Schnorr.computeEcdhSharedSecret(myPrivKey32, peerPubBytes)
        val dmKey = RoomCipher.deriveDmRoomKey(sharedSecret)
        val channelTag = RoomCipher.deriveChannelTag(dmKey.encoded)
        val roomId = "dm_${channelTag.removePrefix("cph_")}"

        val existing = dao.getRoomById(roomId)
        if (existing != null) {
            subscribeRoomChannel(channelTag)
            return Result.success(existing.toDomain())
        }

        val encKey = crypto.encryptPayload(Secp256k1Schnorr.bytesToHex(dmKey.encoded))
        val epochHash = crypto.deriveEpochKeyHash(roomId, 1)
        val entity = RoomEntity(
            id = roomId,
            title = "@$peerUsername",
            subtitle = QrCodeEngine.shortUniqueId(peerPubkeyHex),
            moodName = RoomMood.PRIVATE_DM.name,
            dmToneName = DmTone.DARK_SLATE.name,
            inviteCode = "",
            peerPubkeyHex = peerPubkeyHex.lowercase(),
            channelTag = channelTag,
            encryptedRoomKeyIv = encKey.ivBase64,
            encryptedRoomKeyCipher = encKey.ciphertextBase64,
            epochNumber = 1,
            epochKeyHash = epochHash,
            membersCsv = listOf(identity.ephemeralHandle, peerUsername).distinct().joinToString(","),
            isLocked = false,
            burnTtlSeconds = null,
            unreadCount = 0,
            lastActivityMs = System.currentTimeMillis(),
            lastPreview = "End-to-end encrypted"
        )
        dao.upsertRoom(entity)
        subscribeRoomChannel(channelTag)

        val handshake = InnerEncryptedPayload(
            trueSenderHandle = identity.ephemeralHandle,
            senderDisplayName = identity.ephemeralHandle,
            isFromMe = true,
            senderFingerprint = identity.safetyFingerprint,
            epochNumber = 1,
            kind = MessageKind.SYSTEM_EPOCH,
            body = "@${identity.ephemeralHandle} connected • ECDH VERIFIED"
        )
        sealSaveAndBroadcast(identity, entity, dmKey, handshake, preview = "Connected")
        return Result.success(entity.toDomain())
    }

    private suspend fun joinRoomByInviteCode(
        identity: IdentityEntity,
        inviteCode: String,
        hintTitle: String?,
        hintMood: RoomMood?
    ): Result<ChatRoom> {
        val roomKey = RoomCipher.deriveInviteRoomKey(inviteCode)
        val channelTag = RoomCipher.deriveChannelTag(roomKey.encoded)
        val roomId = "rm_${channelTag.removePrefix("cph_")}"

        val existing = dao.getRoomById(roomId)
        if (existing != null) {
            subscribeRoomChannel(channelTag)
            return Result.success(existing.toDomain())
        }

        var resolvedTitle = hintTitle ?: "Room ${inviteCode.takeLast(4)}"
        var resolvedMood = hintMood ?: RoomMood.GROUP_PLANNING
        var resolvedBurnTtl: Int? = if (resolvedMood == RoomMood.EPHEMERAL_BURN) 120 else null
        val members = mutableListOf(identity.ephemeralHandle)

        val metaFilter = JSONObject().apply {
            put("kinds", JSONArray().put(NostrProtocol.KIND_APP_DATA))
            put("#t", JSONArray().put("meta_$channelTag"))
            put("limit", 3)
        }
        val metaEvents = relayEngine.queryOnce(metaFilter, timeoutMs = 2500L, returnOnFirstMatch = true)
        metaEvents.firstOrNull()?.let { ev ->
            try {
                val envJson = JSONObject(ev.content)
                val plain = RoomCipher.decryptBytes(
                    roomKey,
                    envJson.getString("iv"),
                    envJson.getString("ct")
                )
                if (plain != null) {
                    val meta = JSONObject(String(plain, Charsets.UTF_8))
                    resolvedTitle = meta.optString("title", resolvedTitle).take(60)
                    resolvedMood = RoomMood.entries.firstOrNull { it.name == meta.optString("mood") } ?: resolvedMood
                    val ttlVal = meta.optInt("burnTtl", 0)
                    resolvedBurnTtl = if (ttlVal > 0) ttlVal else null
                    val creator = meta.optString("creatorHandle", "")
                    if (creator.isNotBlank() && creator != identity.ephemeralHandle) {
                        members.add(0, creator)
                    }
                }
            } catch (_: Exception) {
            }
        }

        val encKey = crypto.encryptPayload(Secp256k1Schnorr.bytesToHex(roomKey.encoded))
        val epochHash = crypto.deriveEpochKeyHash(roomId, 2)
        val entity = RoomEntity(
            id = roomId,
            title = resolvedTitle,
            subtitle = inviteCode,
            moodName = resolvedMood.name,
            dmToneName = DmTone.DARK_SLATE.name,
            inviteCode = inviteCode,
            peerPubkeyHex = "",
            channelTag = channelTag,
            encryptedRoomKeyIv = encKey.ivBase64,
            encryptedRoomKeyCipher = encKey.ciphertextBase64,
            epochNumber = 2,
            epochKeyHash = epochHash,
            membersCsv = members.distinct().joinToString(","),
            isLocked = resolvedMood == RoomMood.EPHEMERAL_BURN,
            burnTtlSeconds = resolvedBurnTtl,
            unreadCount = 0,
            lastActivityMs = System.currentTimeMillis(),
            lastPreview = "Joined $inviteCode"
        )
        dao.upsertRoom(entity)
        subscribeRoomChannel(channelTag)

        val joinPayload = InnerEncryptedPayload(
            trueSenderHandle = identity.ephemeralHandle,
            senderDisplayName = identity.ephemeralHandle,
            isFromMe = true,
            senderFingerprint = epochHash,
            epochNumber = 2,
            kind = MessageKind.SYSTEM_EPOCH,
            body = "@${identity.ephemeralHandle} joined • EPOCH #02"
        )
        sealSaveAndBroadcast(identity, entity, roomKey, joinPayload, preview = "Epoch #02")
        return Result.success(entity.toDomain())
    }

    suspend fun sendTextMessage(room: ChatRoom, text: String): Result<Unit> = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext Result.success(Unit)
        val (identity, entity, roomKey) = loadRoomContext(room.id)
            ?: return@withContext Result.failure(IllegalStateException("Room key unavailable"))

        val payload = InnerEncryptedPayload(
            trueSenderHandle = identity.ephemeralHandle,
            senderDisplayName = identity.ephemeralHandle,
            isFromMe = true,
            senderFingerprint = identity.safetyFingerprint,
            epochNumber = entity.epochNumber,
            kind = MessageKind.TEXT,
            body = clean
        )
        sealSaveAndBroadcast(identity, entity, roomKey, payload, preview = clean.take(48))
        Result.success(Unit)
    }

    suspend fun sendDecisionPoll(
        room: ChatRoom,
        question: String,
        options: List<String>,
        tone: CardTone
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val (identity, entity, roomKey) = loadRoomContext(room.id)
            ?: return@withContext Result.failure(IllegalStateException("Room key unavailable"))

        val pollData = DecisionPollData(
            question = question.trim(),
            options = options.mapIndexed { idx, label ->
                PollOption("opt_${idx}_${crypto.generateRandomHex(2).lowercase()}", label.trim(), emptyList())
            },
            cardTone = tone,
            tagLabel = "VOTE"
        )
        val payload = InnerEncryptedPayload(
            trueSenderHandle = identity.ephemeralHandle,
            senderDisplayName = identity.ephemeralHandle,
            isFromMe = true,
            senderFingerprint = identity.safetyFingerprint,
            epochNumber = entity.epochNumber,
            kind = MessageKind.DECISION_POLL,
            body = question.trim(),
            pollCard = pollData
        )
        sealSaveAndBroadcast(identity, entity, roomKey, payload, preview = "Vote: ${question.take(30)}")
        Result.success(Unit)
    }

    suspend fun sendExpenseSplit(
        room: ChatRoom,
        title: String,
        totalCents: Int,
        tone: CardTone
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val (identity, entity, roomKey) = loadRoomContext(room.id)
            ?: return@withContext Result.failure(IllegalStateException("Room key unavailable"))

        val handles = (listOf(identity.ephemeralHandle) + room.members).distinct()
        val count = handles.size.coerceAtLeast(1)
        val baseShare = totalCents / count
        val remainder = totalCents % count
        val participants = handles.mapIndexed { idx, h ->
            SplitParticipant(
                handle = h,
                displayName = if (h == identity.ephemeralHandle) "You" else h,
                shareCents = baseShare + if (idx < remainder) 1 else 0,
                settled = h == identity.ephemeralHandle
            )
        }
        val splitData = ExpenseSplitData(
            title = title.trim(),
            totalCents = totalCents,
            currencySymbol = "$",
            paidByHandle = identity.ephemeralHandle,
            participants = participants,
            cardTone = tone
        )
        val payload = InnerEncryptedPayload(
            trueSenderHandle = identity.ephemeralHandle,
            senderDisplayName = identity.ephemeralHandle,
            isFromMe = true,
            senderFingerprint = identity.safetyFingerprint,
            epochNumber = entity.epochNumber,
            kind = MessageKind.EXPENSE_SPLIT,
            body = title.trim(),
            splitCard = splitData
        )
        sealSaveAndBroadcast(identity, entity, roomKey, payload, preview = "Split: ${title.take(30)}")
        Result.success(Unit)
    }

    suspend fun togglePollVote(room: ChatRoom, messageId: String, optionId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val (identity, entity, roomKey) = loadRoomContext(room.id)
                ?: return@withContext Result.failure(IllegalStateException("Room unavailable"))
            val env = dao.getEnvelopeById(messageId) ?: return@withContext Result.success(Unit)
            val outer = OuterRoutingEnvelope(env.ephemeralRoutingToken, env.timestampBucket, env.ivBase64, env.ciphertextBase64, env.payloadByteCount)
            val current = codec.unsealWithRoomKey(roomKey, outer) ?: return@withContext Result.success(Unit)
            val poll = current.pollCard ?: return@withContext Result.success(Unit)

            val myHandle = identity.ephemeralHandle
            val alreadyVoted = poll.options.firstOrNull { it.id == optionId }?.voters?.contains(myHandle) == true
            val updatedOpts = poll.options.map { opt ->
                val cleaned = opt.voters.filterNot { it == myHandle }
                if (opt.id == optionId && !alreadyVoted) opt.copy(voters = cleaned + myHandle) else opt.copy(voters = cleaned)
            }
            val updatedPayload = current.copy(pollCard = poll.copy(options = updatedOpts))
            sealSaveAndBroadcast(identity, entity, roomKey, updatedPayload, overrideEnvelopeId = messageId, preview = "Vote updated")
            Result.success(Unit)
        }

    suspend fun toggleSplitSettled(room: ChatRoom, messageId: String, participantHandle: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val (identity, entity, roomKey) = loadRoomContext(room.id)
                ?: return@withContext Result.failure(IllegalStateException("Room unavailable"))
            val env = dao.getEnvelopeById(messageId) ?: return@withContext Result.success(Unit)
            val outer = OuterRoutingEnvelope(env.ephemeralRoutingToken, env.timestampBucket, env.ivBase64, env.ciphertextBase64, env.payloadByteCount)
            val current = codec.unsealWithRoomKey(roomKey, outer) ?: return@withContext Result.success(Unit)
            val split = current.splitCard ?: return@withContext Result.success(Unit)

            val updatedParticipants = split.participants.map { p ->
                if (p.handle == participantHandle) p.copy(settled = !p.settled) else p
            }
            val updatedPayload = current.copy(splitCard = split.copy(participants = updatedParticipants))
            sealSaveAndBroadcast(identity, entity, roomKey, updatedPayload, overrideEnvelopeId = messageId, preview = "Split updated")
            Result.success(Unit)
        }

    suspend fun sendAnyFile(
        room: ChatRoom,
        uri: Uri,
        onProgress: (TransferProgressState?) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val transferId = "tr_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        try {
            val (identity, entity, roomKey) = loadRoomContext(room.id)
                ?: return@withContext Result.failure(IllegalStateException("Room unavailable"))
            val myPriv = decryptIdentityPrivateKey(identity)
                ?: return@withContext Result.failure(IllegalStateException("Key unavailable"))

            val (fileName, fileSizeBytes) = queryFileMetadata(uri)
            val mimeType = contentResolver.getType(uri) ?: "application/octet-stream"
            if (fileSizeBytes > MAX_FILE_SIZE_BYTES) {
                return@withContext Result.failure(IllegalArgumentException("Max file size is 4 GB"))
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var totalRead = 0L
            val buffer = ByteArray(64 * 1024)
            contentResolver.openInputStream(uri)?.use { stream ->
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                    totalRead += read
                    if (fileSizeBytes > 256 * 1024) {
                        onProgress(
                            TransferProgressState(
                                transferId = transferId,
                                fileName = fileName,
                                bytesProcessed = totalRead,
                                totalBytes = fileSizeBytes.coerceAtLeast(totalRead),
                                isUpload = true,
                                statusLabel = "Encrypting"
                            )
                        )
                    }
                }
            } ?: return@withContext Result.failure(IllegalStateException("Cannot read selected file"))

            val actualSize = if (fileSizeBytes > 0L) fileSizeBytes else totalRead
            val shaPrefix = digest.digest().take(8).joinToString("") { "%02X".format(it) }

            val attachment: FileAttachmentData = when {
                actualSize <= INLINE_MAX_BYTES -> {
                    val rawBytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                    FileAttachmentData(
                        transferId = transferId,
                        fileName = fileName,
                        mimeType = mimeType,
                        fileSizeBytes = actualSize,
                        sha256Prefix = shaPrefix,
                        totalChunks = 1,
                        deliveryMode = "INLINE",
                        inlineBase64 = Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                    )
                }

                actualSize <= CHUNKED_RELAY_MAX_BYTES -> {
                    val totalChunks = ((actualSize + CHUNK_SIZE_BYTES - 1) / CHUNK_SIZE_BYTES).toInt().coerceAtLeast(1)
                    var uploadedBytes = 0L
                    val chunkMap = localChunkCache.getOrPut(transferId) { ConcurrentHashMap() }
                    contentResolver.openInputStream(uri)?.use { stream ->
                        val chunkBuf = ByteArray(CHUNK_SIZE_BYTES)
                        for (idx in 0 until totalChunks) {
                            val read = readFully(stream, chunkBuf)
                            if (read <= 0) break
                            val slice = if (read == chunkBuf.size) chunkBuf else chunkBuf.copyOf(read)
                            val encrypted = RoomCipher.encryptBytes(roomKey, slice)
                            chunkMap[idx] = encrypted.ivBase64 to encrypted.ciphertextBase64

                            val chunkJson = JSONObject().apply {
                                put("tid", transferId)
                                put("idx", idx)
                                put("tot", totalChunks)
                                put("iv", encrypted.ivBase64)
                                put("ct", encrypted.ciphertextBase64)
                            }.toString()

                            val chunkEvent = NostrProtocol.createSignedEvent(
                                privKey32 = myPriv,
                                kind = NostrProtocol.KIND_APP_DATA,
                                tags = listOf(
                                    listOf("d", "chk:$transferId:$idx"),
                                    listOf("t", "chk_$transferId"),
                                    listOf("t", entity.channelTag),
                                    listOf("t", PROTO_TAG),
                                    listOf("type", "chunk")
                                ),
                                content = chunkJson
                            )
                            relayEngine.publishEvent(chunkEvent)

                            uploadedBytes += read
                            onProgress(
                                TransferProgressState(
                                    transferId = transferId,
                                    fileName = fileName,
                                    bytesProcessed = uploadedBytes,
                                    totalBytes = actualSize,
                                    isUpload = true,
                                    statusLabel = "Sending ${idx + 1}/$totalChunks"
                                )
                            )
                            if (idx % 4 == 3) delay(80)
                        }
                    }
                    FileAttachmentData(
                        transferId = transferId,
                        fileName = fileName,
                        mimeType = mimeType,
                        fileSizeBytes = actualSize,
                        sha256Prefix = shaPrefix,
                        totalChunks = totalChunks,
                        deliveryMode = "CHUNKED_RELAY",
                        inlineBase64 = null
                    )
                }

                else -> {
                    val uploaded = blobTransferEngine.encryptAndUploadFile(
                        uri = uri,
                        totalBytes = actualSize,
                        onProgress = { processed, label ->
                            onProgress(
                                TransferProgressState(
                                    transferId = transferId,
                                    fileName = fileName,
                                    bytesProcessed = processed,
                                    totalBytes = actualSize,
                                    isUpload = true,
                                    statusLabel = label
                                )
                            )
                        }
                    )
                    FileAttachmentData(
                        transferId = transferId,
                        fileName = fileName,
                        mimeType = mimeType,
                        fileSizeBytes = actualSize,
                        sha256Prefix = shaPrefix,
                        totalChunks = uploaded.segmentCount,
                        deliveryMode = "ENCRYPTED_BLOB",
                        inlineBase64 = null,
                        fileKeyBase64 = uploaded.fileKeyBase64,
                        blobUrls = uploaded.blobUrls
                    )
                }
            }

            val isInlineImage = mimeType.startsWith("image/") && attachment.inlineBase64 != null
            val payload = InnerEncryptedPayload(
                trueSenderHandle = identity.ephemeralHandle,
                senderDisplayName = identity.ephemeralHandle,
                isFromMe = true,
                senderFingerprint = identity.safetyFingerprint,
                epochNumber = entity.epochNumber,
                kind = if (isInlineImage) MessageKind.IMAGE_CAPTURE else MessageKind.FILE_ATTACHMENT,
                body = fileName,
                fileAttachment = attachment
            )
            sealSaveAndBroadcast(identity, entity, roomKey, payload, preview = if (isInlineImage) "Photo" else fileName)
            onProgress(null)
            Result.success(Unit)
        } catch (e: CancellationException) {
            onProgress(null)
            throw e
        } catch (e: Exception) {
            onProgress(null)
            Result.failure(e)
        }
    }

    suspend fun sendCapturedPhoto(room: ChatRoom, jpegBytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        val (identity, entity, roomKey) = loadRoomContext(room.id)
            ?: return@withContext Result.failure(IllegalStateException("Room unavailable"))
        val transferId = "cam_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val shaPrefix = MessageDigest.getInstance("SHA-256")
            .digest(jpegBytes).take(8).joinToString("") { "%02X".format(it) }

        val attachment = FileAttachmentData(
            transferId = transferId,
            fileName = "photo_${System.currentTimeMillis() % 100000}.jpg",
            mimeType = "image/jpeg",
            fileSizeBytes = jpegBytes.size.toLong(),
            sha256Prefix = shaPrefix,
            totalChunks = 1,
            deliveryMode = "INLINE",
            inlineBase64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        )
        val payload = InnerEncryptedPayload(
            trueSenderHandle = identity.ephemeralHandle,
            senderDisplayName = identity.ephemeralHandle,
            isFromMe = true,
            senderFingerprint = identity.safetyFingerprint,
            epochNumber = entity.epochNumber,
            kind = MessageKind.IMAGE_CAPTURE,
            body = attachment.fileName,
            fileAttachment = attachment
        )
        sealSaveAndBroadcast(identity, entity, roomKey, payload, preview = "Photo")
        Result.success(Unit)
    }

    suspend fun downloadAttachmentToStream(
        room: ChatRoom,
        attachment: FileAttachmentData,
        outputStream: OutputStream,
        onProgress: (TransferProgressState?) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val (_, _, roomKey) = loadRoomContext(room.id)
                ?: return@withContext Result.failure(IllegalStateException("Room key unavailable"))

            if (attachment.inlineBase64 != null) {
                val bytes = Base64.decode(attachment.inlineBase64, Base64.NO_WRAP)
                outputStream.use { it.write(bytes) }
                return@withContext Result.success(Unit)
            }

            if (attachment.deliveryMode == "CHUNKED_RELAY") {
                val chunkMap = mutableMapOf<Int, Pair<String, String>>()
                localChunkCache[attachment.transferId]?.let { chunkMap.putAll(it) }

                if (chunkMap.size < attachment.totalChunks) {
                    val filter = JSONObject().apply {
                        put("kinds", JSONArray().put(NostrProtocol.KIND_APP_DATA))
                        put("#t", JSONArray().put("chk_${attachment.transferId}"))
                        put("limit", attachment.totalChunks + 10)
                    }
                    val events = relayEngine.queryOnce(filter, timeoutMs = 5000L, returnOnFirstMatch = false)
                    events.forEach { ev ->
                        try {
                            val obj = JSONObject(ev.content)
                            if (obj.optString("tid") == attachment.transferId) {
                                chunkMap[obj.getInt("idx")] = obj.getString("iv") to obj.getString("ct")
                            }
                        } catch (_: Exception) {
                        }
                    }
                }

                if (chunkMap.isEmpty()) {
                    return@withContext Result.failure(IllegalStateException("Encrypted chunks unavailable"))
                }

                var written = 0L
                val sorted = chunkMap.entries.sortedBy { it.key }
                outputStream.use { out ->
                    sorted.forEachIndexed { i, (_, pair) ->
                        val plain = RoomCipher.decryptBytes(roomKey, pair.first, pair.second)
                            ?: error("Chunk decrypt failed")
                        out.write(plain)
                        written += plain.size
                        onProgress(
                            TransferProgressState(
                                transferId = attachment.transferId,
                                fileName = attachment.fileName,
                                bytesProcessed = written,
                                totalBytes = attachment.fileSizeBytes,
                                isUpload = false,
                                statusLabel = "Decrypting ${i + 1}/${sorted.size}"
                            )
                        )
                    }
                }
                onProgress(null)
                return@withContext Result.success(Unit)
            }

            if (attachment.deliveryMode == "ENCRYPTED_BLOB" &&
                attachment.blobUrls.isNotEmpty() &&
                !attachment.fileKeyBase64.isNullOrBlank()
            ) {
                blobTransferEngine.downloadAndDecryptToStream(
                    blobUrls = attachment.blobUrls,
                    fileKeyBase64 = attachment.fileKeyBase64,
                    totalBytes = attachment.fileSizeBytes,
                    outputStream = outputStream,
                    onProgress = { written, label ->
                        onProgress(
                            TransferProgressState(
                                transferId = attachment.transferId,
                                fileName = attachment.fileName,
                                bytesProcessed = written,
                                totalBytes = attachment.fileSizeBytes,
                                isUpload = false,
                                statusLabel = label
                            )
                        )
                    }
                )
                onProgress(null)
                return@withContext Result.success(Unit)
            }

            onProgress(null)
            Result.failure(IllegalStateException("Encrypted file data expired or unavailable"))
        } catch (e: CancellationException) {
            onProgress(null)
            throw e
        } catch (e: Exception) {
            onProgress(null)
            Result.failure(e)
        }
    }

    suspend fun startCall(room: ChatRoom, callType: CallType): Result<CallSession> = withContext(Dispatchers.IO) {
        val (identity, entity, roomKey) = loadRoomContext(room.id)
            ?: return@withContext Result.failure(IllegalStateException("Room unavailable"))
        val session = CallSession(
            id = "call_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            roomId = room.id,
            callerUid = identity.pubkeyHex,
            callerHandle = identity.ephemeralHandle,
            calleeUid = "",
            callType = callType,
            status = CallStatus.RINGING,
            createdAtMs = System.currentTimeMillis()
        )
        _activeCalls.update { it + (room.id to session) }
        publishCallSignal(identity, entity, roomKey, session)
        webRtcCallManager.startOutgoingCall(
            callId = session.id,
            isVideo = callType == CallType.VIDEO,
            onSendSignal = { signal -> publishRtcSignal(identity, entity, roomKey, signal) }
        )
        Result.success(session)
    }

    suspend fun answerCall(call: CallSession): Result<Unit> = withContext(Dispatchers.IO) {
        val (identity, entity, roomKey) = loadRoomContext(call.roomId)
            ?: return@withContext Result.failure(IllegalStateException("Room unavailable"))
        val updated = call.copy(status = CallStatus.ACTIVE, calleeUid = identity.pubkeyHex)
        _activeCalls.update { it + (call.roomId to updated) }
        publishCallSignal(identity, entity, roomKey, updated)
        webRtcCallManager.answerIncomingCall(
            callId = call.id,
            isVideo = call.callType == CallType.VIDEO,
            onSendSignal = { signal -> publishRtcSignal(identity, entity, roomKey, signal) }
        )
        Result.success(Unit)
    }

    suspend fun endCall(call: CallSession, declined: Boolean = false): Result<Unit> = withContext(Dispatchers.IO) {
        webRtcCallManager.endCall()
        val (identity, entity, roomKey) = loadRoomContext(call.roomId)
            ?: run {
                _activeCalls.update { it - call.roomId }
                return@withContext Result.success(Unit)
            }
        val updated = call.copy(status = if (declined) CallStatus.DECLINED else CallStatus.ENDED)
        _activeCalls.update { it - call.roomId }
        publishCallSignal(identity, entity, roomKey, updated)
        Result.success(Unit)
    }

    suspend fun toggleDmTone(room: ChatRoom) = withContext(Dispatchers.IO) {
        val entity = dao.getRoomById(room.id) ?: return@withContext
        val next = if (entity.dmToneName == DmTone.DARK_SLATE.name) DmTone.WARM_PAPER.name else DmTone.DARK_SLATE.name
        dao.upsertRoom(entity.copy(dmToneName = next))
    }

    suspend fun toggleRoomLock(room: ChatRoom) = withContext(Dispatchers.IO) {
        val entity = dao.getRoomById(room.id) ?: return@withContext
        dao.upsertRoom(entity.copy(isLocked = !entity.isLocked))
    }

    suspend fun rotateRoomEpoch(room: ChatRoom) = withContext(Dispatchers.IO) {
        val (identity, entity, roomKey) = loadRoomContext(room.id) ?: return@withContext
        val nextEpoch = entity.epochNumber + 1
        val nextHash = crypto.deriveEpochKeyHash(entity.id, nextEpoch)
        val updated = entity.copy(epochNumber = nextEpoch, epochKeyHash = nextHash)
        dao.upsertRoom(updated)

        val sysPayload = InnerEncryptedPayload(
            trueSenderHandle = identity.ephemeralHandle,
            senderDisplayName = "MLS",
            isFromMe = true,
            senderFingerprint = nextHash,
            epochNumber = nextEpoch,
            kind = MessageKind.SYSTEM_EPOCH,
            body = "Key ratcheted • EPOCH #${"%02d".format(nextEpoch)} [$nextHash]"
        )
        sealSaveAndBroadcast(identity, updated, roomKey, sysPayload, preview = "Epoch #${"%02d".format(nextEpoch)}")
    }

    suspend fun setShakeToBurnEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        val current = dao.getIdentityOnce() ?: return@withContext
        dao.upsertIdentity(current.copy(shakeToBurnEnabled = enabled))
    }

    suspend fun purgeExpiredEnvelopes(): Int = withContext(Dispatchers.IO) {
        dao.deleteExpiredEnvelopes(System.currentTimeMillis())
    }

    suspend fun executePanicWipe(): PanicWipeReceipt = withContext(Dispatchers.IO) {
        val purgedEnvelopes = dao.deleteAllEnvelopes()
        val purgedEphemeral = dao.deleteEphemeralRooms()
        dao.deleteAllRooms()
        webRtcCallManager.endCall()
        localChunkCache.clear()
        _activeCalls.value = emptyMap()

        val prev = dao.getIdentityOnce()
        val freshStatus = crypto.destroyAllKeysAndRegenerate()
        val freshPriv = Secp256k1Schnorr.generatePrivateKey()
        val freshPubHex = Secp256k1Schnorr.bytesToHex(Secp256k1Schnorr.derivePublicKeyXOnly(freshPriv))
        val encPriv = crypto.encryptPayload(Secp256k1Schnorr.bytesToHex(freshPriv))
        val freshHandle = crypto.generateEphemeralHandle()

        val newIdentity = IdentityEntity(
            id = 1,
            ephemeralHandle = freshHandle,
            isProfileClaimed = true,
            pubkeyHex = freshPubHex,
            encryptedPrivKeyIv = encPriv.ivBase64,
            encryptedPrivKeyCipher = encPriv.ciphertextBase64,
            safetyFingerprint = freshStatus.identityFingerprint,
            backendLabel = freshStatus.backendLabel,
            isStrongBoxBacked = freshStatus.isStrongBoxBacked,
            vaultPin = prev?.vaultPin ?: "4242",
            shakeToBurnEnabled = prev?.shakeToBurnEnabled ?: true,
            rotationCount = (prev?.rotationCount ?: 1) + 1,
            inviteUri = QrCodeEngine.buildUserQrUri(freshHandle, freshPubHex)
        )
        dao.upsertIdentity(newIdentity)
        subscribePersonalInbox(freshPubHex)
        publishDirectoryEntry(newIdentity)

        PanicWipeReceipt(
            wipedAtMs = System.currentTimeMillis(),
            purgedEnvelopesCount = purgedEnvelopes,
            purgedEphemeralRoomsCount = purgedEphemeral,
            newHandle = freshHandle,
            newFingerprint = freshStatus.identityFingerprint
        )
    }

    private fun subscribePersonalInbox(myPubkeyHex: String) {
        val filter = JSONObject().apply {
            put("kinds", JSONArray().put(NostrProtocol.KIND_APP_DATA))
            put("#p", JSONArray().put(myPubkeyHex.lowercase()))
            put("#t", JSONArray().put(PROTO_TAG))
            put("limit", 100)
        }
        relayEngine.subscribePersistent("inbox_${myPubkeyHex.take(8)}", filter)
    }

    private fun subscribeRoomChannel(channelTag: String) {
        val filter = JSONObject().apply {
            put("kinds", JSONArray().put(NostrProtocol.KIND_APP_DATA))
            put("#t", JSONArray().put(channelTag))
            put("limit", 150)
        }
        relayEngine.subscribePersistent("ch_$channelTag", filter)
    }

    private fun publishDirectoryEntry(identity: IdentityEntity) {
        val priv = decryptIdentityPrivateKey(identity) ?: return
        val content = JSONObject().apply {
            put("u", identity.ephemeralHandle)
            put("p", identity.pubkeyHex)
            put("fp", identity.safetyFingerprint)
        }.toString()
        val ev = NostrProtocol.createSignedEvent(
            privKey32 = priv,
            kind = NostrProtocol.KIND_APP_DATA,
            tags = listOf(
                listOf("d", "ciphera:user:${identity.ephemeralHandle}"),
                listOf("t", "ciphera-user-${identity.ephemeralHandle}"),
                listOf("t", "ciphera-dir")
            ),
            content = content
        )
        relayEngine.publishEvent(ev)
    }

    private fun publishRoomMeta(identity: IdentityEntity, room: RoomEntity, roomKey: SecretKey) {
        val priv = decryptIdentityPrivateKey(identity) ?: return
        val metaPlain = JSONObject().apply {
            put("title", room.title)
            put("mood", room.moodName)
            put("burnTtl", room.burnTtlSeconds ?: 0)
            put("creatorHandle", identity.ephemeralHandle)
        }.toString()
        val enc = RoomCipher.encryptBytes(roomKey, metaPlain.toByteArray(Charsets.UTF_8))
        val content = JSONObject().apply {
            put("iv", enc.ivBase64)
            put("ct", enc.ciphertextBase64)
        }.toString()
        val ev = NostrProtocol.createSignedEvent(
            privKey32 = priv,
            kind = NostrProtocol.KIND_APP_DATA,
            tags = listOf(
                listOf("d", "meta:${room.channelTag}"),
                listOf("t", "meta_${room.channelTag}"),
                listOf("t", room.channelTag),
                listOf("t", PROTO_TAG),
                listOf("type", "meta")
            ),
            content = content
        )
        relayEngine.publishEvent(ev)
    }

    private fun publishCallSignal(
        identity: IdentityEntity,
        room: RoomEntity,
        roomKey: SecretKey,
        call: CallSession
    ) {
        val priv = decryptIdentityPrivateKey(identity) ?: return
        val plain = JSONObject().apply {
            put("id", call.id)
            put("callerUid", call.callerUid)
            put("callerHandle", call.callerHandle)
            put("calleeUid", call.calleeUid)
            put("callType", call.callType.name)
            put("status", call.status.name)
            put("ts", call.createdAtMs)
        }.toString()
        val enc = RoomCipher.encryptBytes(roomKey, plain.toByteArray(Charsets.UTF_8))
        val content = JSONObject().apply {
            put("iv", enc.ivBase64)
            put("ct", enc.ciphertextBase64)
        }.toString()

        val tags = mutableListOf(
            listOf("d", "call:${call.id}:${call.status.name}"),
            listOf("t", room.channelTag),
            listOf("t", PROTO_TAG),
            listOf("type", "call")
        )
        if (room.peerPubkeyHex.isNotBlank()) {
            tags.add(listOf("p", room.peerPubkeyHex))
        }
        val ev = NostrProtocol.createSignedEvent(
            privKey32 = priv,
            kind = NostrProtocol.KIND_APP_DATA,
            tags = tags,
            content = content
        )
        relayEngine.publishEvent(ev)
    }

    private fun publishRtcSignal(
        identity: IdentityEntity,
        room: RoomEntity,
        roomKey: SecretKey,
        signal: RtcSignal
    ) {
        val priv = decryptIdentityPrivateKey(identity) ?: return
        val plainObj = JSONObject().apply {
            put("callId", signal.callId)
            when (signal) {
                is RtcSignal.Offer -> {
                    put("rtcType", "OFFER")
                    put("sdp", signal.sdp)
                }
                is RtcSignal.Answer -> {
                    put("rtcType", "ANSWER")
                    put("sdp", signal.sdp)
                }
                is RtcSignal.Ice -> {
                    put("rtcType", "ICE")
                    put("mid", signal.sdpMid)
                    put("idx", signal.sdpMLineIndex)
                    put("cand", signal.candidate)
                }
            }
        }
        val enc = RoomCipher.encryptBytes(roomKey, plainObj.toString().toByteArray(Charsets.UTF_8))
        val content = JSONObject().apply {
            put("iv", enc.ivBase64)
            put("ct", enc.ciphertextBase64)
        }.toString()

        val tags = mutableListOf(
            listOf("d", "rtc:${signal.callId}:${UUID.randomUUID().toString().take(8)}"),
            listOf("t", room.channelTag),
            listOf("t", PROTO_TAG),
            listOf("type", "rtc")
        )
        if (room.peerPubkeyHex.isNotBlank()) {
            tags.add(listOf("p", room.peerPubkeyHex))
        }
        val ev = NostrProtocol.createSignedEvent(
            privKey32 = priv,
            kind = NostrProtocol.KIND_APP_DATA,
            tags = tags,
            content = content
        )
        relayEngine.publishEvent(ev)
    }

    private suspend fun sealSaveAndBroadcast(
        identity: IdentityEntity,
        room: RoomEntity,
        roomKey: SecretKey,
        payload: InnerEncryptedPayload,
        overrideEnvelopeId: String? = null,
        preview: String
    ) {
        val priv = decryptIdentityPrivateKey(identity) ?: return
        val nowMs = System.currentTimeMillis()
        val outer = codec.sealWithRoomKey(roomKey, payload, nowMs)
        val envId = overrideEnvelopeId ?: "env_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val expiresAt = room.burnTtlSeconds?.let { if (it > 0) nowMs + it * 1000L else null }

        dao.upsertEnvelope(
            EnvelopeEntity(
                id = envId,
                roomId = room.id,
                senderPubkeyHex = identity.pubkeyHex,
                ephemeralRoutingToken = outer.ephemeralRoutingToken,
                timestampBucket = outer.timestampBucket,
                ivBase64 = outer.ivBase64,
                ciphertextBase64 = outer.ciphertextBase64,
                payloadByteCount = outer.payloadByteCount,
                createdAtMs = nowMs,
                expiresAtMs = expiresAt
            )
        )
        dao.upsertRoom(room.copy(lastActivityMs = nowMs, lastPreview = preview.take(100)))

        val wireContent = JSONObject().apply {
            put("id", envId)
            put("rtk", outer.ephemeralRoutingToken)
            put("ts", outer.timestampBucket)
            put("iv", outer.ivBase64)
            put("ct", outer.ciphertextBase64)
            put("bytes", outer.payloadByteCount)
            put("exp", expiresAt ?: 0L)
        }.toString()

        val tags = mutableListOf(
            listOf("d", "env:$envId"),
            listOf("t", room.channelTag),
            listOf("t", PROTO_TAG),
            listOf("type", "env")
        )
        if (room.peerPubkeyHex.isNotBlank()) {
            tags.add(listOf("p", room.peerPubkeyHex))
        }

        val nostrEvent = NostrProtocol.createSignedEvent(
            privKey32 = priv,
            kind = NostrProtocol.KIND_APP_DATA,
            tags = tags,
            content = wireContent
        )
        relayEngine.publishEvent(nostrEvent)
    }

    private suspend fun handleIncomingNostrEvent(event: NostrEvent) {
        if (event.kind != NostrProtocol.KIND_APP_DATA) return
        val type = event.firstTagValue("type") ?: return
        val identity = dao.getIdentityOnce() ?: return
        val channelTag = event.allTagValues("t").firstOrNull { it.startsWith("cph_") } ?: return

        var roomEntity = dao.getRoomByChannelTag(channelTag)
        var roomKey = roomEntity?.let { decryptStoredRoomKey(it) }

        if (roomEntity == null && event.pubkey != identity.pubkeyHex &&
            event.allTagValues("p").any { it.equals(identity.pubkeyHex, ignoreCase = true) }
        ) {
            val myPriv = decryptIdentityPrivateKey(identity) ?: return
            val shared = try {
                Secp256k1Schnorr.computeEcdhSharedSecret(myPriv, Secp256k1Schnorr.hexToBytes(event.pubkey))
            } catch (_: Exception) {
                return
            }
            val derivedKey = RoomCipher.deriveDmRoomKey(shared)
            val derivedTag = RoomCipher.deriveChannelTag(derivedKey.encoded)
            if (derivedTag == channelTag) {
                val roomId = "dm_${channelTag.removePrefix("cph_")}"
                val encKey = crypto.encryptPayload(Secp256k1Schnorr.bytesToHex(derivedKey.encoded))
                val fallbackHandle = "peer-${event.pubkey.take(6)}"
                val created = RoomEntity(
                    id = roomId,
                    title = "@$fallbackHandle",
                    subtitle = QrCodeEngine.shortUniqueId(event.pubkey),
                    moodName = RoomMood.PRIVATE_DM.name,
                    dmToneName = DmTone.DARK_SLATE.name,
                    inviteCode = "",
                    peerPubkeyHex = event.pubkey,
                    channelTag = channelTag,
                    encryptedRoomKeyIv = encKey.ivBase64,
                    encryptedRoomKeyCipher = encKey.ciphertextBase64,
                    epochNumber = 1,
                    epochKeyHash = crypto.deriveEpochKeyHash(roomId, 1),
                    membersCsv = listOf(identity.ephemeralHandle, fallbackHandle).joinToString(","),
                    isLocked = false,
                    burnTtlSeconds = null,
                    unreadCount = 1,
                    lastActivityMs = event.createdAt * 1000L,
                    lastPreview = "New encrypted message"
                )
                dao.upsertRoom(created)
                subscribeRoomChannel(channelTag)
                roomEntity = created
                roomKey = derivedKey
            }
        }

        val resolvedRoom = roomEntity ?: return
        val resolvedKey = roomKey ?: return

        when (type) {
            "env" -> {
                try {
                    val obj = JSONObject(event.content)
                    val envId = obj.optString("id").ifBlank { "env_${event.id.take(16)}" }
                    val outer = OuterRoutingEnvelope(
                        ephemeralRoutingToken = obj.getString("rtk"),
                        timestampBucket = obj.getString("ts"),
                        ivBase64 = obj.getString("iv"),
                        ciphertextBase64 = obj.getString("ct"),
                        payloadByteCount = obj.optInt("bytes", obj.getString("ct").length)
                    )
                    val decrypted = codec.unsealWithRoomKey(resolvedKey, outer, identity.ephemeralHandle) ?: return
                    val exp = obj.optLong("exp", 0L).let { if (it > 0L) it else null }
                    val tsMs = (event.createdAt * 1000L).coerceAtLeast(1L)
                    if (exp != null && exp <= System.currentTimeMillis()) return

                    dao.upsertEnvelope(
                        EnvelopeEntity(
                            id = envId,
                            roomId = resolvedRoom.id,
                            senderPubkeyHex = event.pubkey,
                            ephemeralRoutingToken = outer.ephemeralRoutingToken,
                            timestampBucket = outer.timestampBucket,
                            ivBase64 = outer.ivBase64,
                            ciphertextBase64 = outer.ciphertextBase64,
                            payloadByteCount = outer.payloadByteCount,
                            createdAtMs = tsMs,
                            expiresAtMs = exp
                        )
                    )

                    val members = resolvedRoom.membersCsv.split(",").filter { it.isNotBlank() }.toMutableList()
                    val senderHandle = decrypted.trueSenderHandle
                    if (senderHandle.isNotBlank() && senderHandle !in members) {
                        members.add(senderHandle)
                    }
                    val updatedTitle = if (resolvedRoom.peerPubkeyHex.isNotBlank() &&
                        resolvedRoom.title.startsWith("@peer-") &&
                        senderHandle.isNotBlank() &&
                        event.pubkey != identity.pubkeyHex
                    ) {
                        "@$senderHandle"
                    } else {
                        resolvedRoom.title
                    }
                    val previewText = when (decrypted.kind) {
                        MessageKind.IMAGE_CAPTURE -> "Photo"
                        MessageKind.FILE_ATTACHMENT -> decrypted.fileAttachment?.fileName ?: "File"
                        MessageKind.DECISION_POLL -> "Vote"
                        MessageKind.EXPENSE_SPLIT -> "Expense split"
                        else -> decrypted.body.take(48)
                    }
                    dao.upsertRoom(
                        resolvedRoom.copy(
                            title = updatedTitle,
                            membersCsv = members.distinct().joinToString(","),
                            lastActivityMs = maxOf(resolvedRoom.lastActivityMs, tsMs),
                            lastPreview = previewText
                        )
                    )
                    if (event.pubkey != identity.pubkeyHex &&
                        System.currentTimeMillis() - tsMs < 60_000L &&
                        decrypted.kind != MessageKind.SYSTEM_EPOCH
                    ) {
                        notificationHelper.notifyIncomingMessage(
                            roomTitle = updatedTitle,
                            senderHandle = senderHandle.ifBlank { "peer" },
                            preview = previewText
                        )
                    }
                } catch (_: Exception) {
                }
            }

            "call" -> {
                try {
                    val obj = JSONObject(event.content)
                    val plain = RoomCipher.decryptBytes(resolvedKey, obj.getString("iv"), obj.getString("ct")) ?: return
                    val callJson = JSONObject(String(plain, Charsets.UTF_8))
                    val status = CallStatus.entries.firstOrNull { it.name == callJson.optString("status") } ?: return
                    val callType = CallType.entries.firstOrNull { it.name == callJson.optString("callType") } ?: CallType.AUDIO
                    val session = CallSession(
                        id = callJson.getString("id"),
                        roomId = resolvedRoom.id,
                        callerUid = callJson.getString("callerUid"),
                        callerHandle = callJson.getString("callerHandle"),
                        calleeUid = callJson.optString("calleeUid", ""),
                        callType = callType,
                        status = status,
                        createdAtMs = callJson.optLong("ts", event.createdAt * 1000L)
                    )
                    if (System.currentTimeMillis() - session.createdAtMs > 90_000L && status == CallStatus.RINGING) return

                    if (status == CallStatus.ENDED || status == CallStatus.DECLINED) {
                        webRtcCallManager.endCall()
                        _activeCalls.update { it - resolvedRoom.id }
                    } else {
                        _activeCalls.update { it + (resolvedRoom.id to session) }
                        if (status == CallStatus.RINGING && session.callerUid != identity.pubkeyHex) {
                            notificationHelper.notifyIncomingCall(
                                roomTitle = resolvedRoom.title,
                                callerHandle = session.callerHandle,
                                isVideo = callType == CallType.VIDEO
                            )
                        }
                    }
                } catch (_: Exception) {
                }
            }

            "rtc" -> {
                if (event.pubkey.equals(identity.pubkeyHex, ignoreCase = true)) return
                try {
                    val obj = JSONObject(event.content)
                    val plain = RoomCipher.decryptBytes(resolvedKey, obj.getString("iv"), obj.getString("ct")) ?: return
                    val rtcJson = JSONObject(String(plain, Charsets.UTF_8))
                    val callId = rtcJson.getString("callId")
                    val rtcType = rtcJson.getString("rtcType")
                    val activeForRoom = _activeCalls.value[resolvedRoom.id]
                    val isVideo = activeForRoom?.callType != CallType.AUDIO
                    val signal: RtcSignal = when (rtcType) {
                        "OFFER" -> RtcSignal.Offer(callId, rtcJson.getString("sdp"))
                        "ANSWER" -> RtcSignal.Answer(callId, rtcJson.getString("sdp"))
                        "ICE" -> RtcSignal.Ice(
                            callId = callId,
                            sdpMid = rtcJson.optString("mid", "0"),
                            sdpMLineIndex = rtcJson.optInt("idx", 0),
                            candidate = rtcJson.getString("cand")
                        )
                        else -> return
                    }
                    webRtcCallManager.onRemoteSignal(signal, isVideoForPendingAnswer = isVideo)
                } catch (_: Exception) {
                }
            }

            "chunk" -> {
                try {
                    val obj = JSONObject(event.content)
                    val tid = obj.getString("tid")
                    val idx = obj.getInt("idx")
                    localChunkCache.getOrPut(tid) { ConcurrentHashMap() }[idx] =
                        obj.getString("iv") to obj.getString("ct")
                } catch (_: Exception) {
                }
            }
        }
    }

    private suspend fun loadRoomContext(roomId: String): Triple<IdentityEntity, RoomEntity, SecretKey>? {
        val identity = dao.getIdentityOnce() ?: return null
        val room = dao.getRoomById(roomId) ?: return null
        val key = decryptStoredRoomKey(room) ?: return null
        return Triple(identity, room, key)
    }

    private fun decryptIdentityPrivateKey(identity: IdentityEntity): ByteArray? {
        val hex = crypto.decryptPayload(identity.encryptedPrivKeyIv, identity.encryptedPrivKeyCipher) ?: return null
        return try {
            Secp256k1Schnorr.hexToBytes(hex)
        } catch (_: Exception) {
            null
        }
    }

    private fun decryptStoredRoomKey(room: RoomEntity): SecretKey? {
        val hex = crypto.decryptPayload(room.encryptedRoomKeyIv, room.encryptedRoomKeyCipher) ?: return null
        return try {
            SecretKeySpec(Secp256k1Schnorr.hexToBytes(hex), "AES")
        } catch (_: Exception) {
            null
        }
    }

    private fun queryFileMetadata(uri: Uri): Pair<String, Long> {
        var name = "attachment_${System.currentTimeMillis() % 10000}"
        var size = -1L
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) cursor.getString(nameIdx)?.let { name = it }
                    if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
                }
            }
        return name to size
    }

    private fun readFully(stream: java.io.InputStream, buffer: ByteArray): Int {
        var offset = 0
        while (offset < buffer.size) {
            val read = stream.read(buffer, offset, buffer.size - offset)
            if (read <= 0) break
            offset += read
        }
        return offset
    }

    private fun IdentityEntity.toDomain(): LocalIdentity = LocalIdentity(
        ephemeralHandle = ephemeralHandle,
        pubkeyHex = pubkeyHex,
        uniqueId = QrCodeEngine.shortUniqueId(pubkeyHex),
        isProfileClaimed = isProfileClaimed,
        safetyFingerprint = safetyFingerprint,
        backendLabel = backendLabel,
        isStrongBoxBacked = isStrongBoxBacked,
        vaultPin = vaultPin,
        shakeToBurnEnabled = shakeToBurnEnabled,
        rotationCount = rotationCount,
        inviteUri = inviteUri
    )

    private fun RoomEntity.toDomain(): ChatRoom {
        val resolvedMood = RoomMood.entries.firstOrNull { it.name == moodName } ?: RoomMood.PRIVATE_DM
        val resolvedTone = DmTone.entries.firstOrNull { it.name == dmToneName } ?: DmTone.DARK_SLATE
        val members = membersCsv.split(",").filter { it.isNotBlank() }
        val qrUri = if (inviteCode.isNotBlank()) {
            QrCodeEngine.buildRoomQrUri(inviteCode, title, resolvedMood)
        } else if (peerPubkeyHex.isNotBlank()) {
            QrCodeEngine.buildUserQrUri(title.removePrefix("@"), peerPubkeyHex)
        } else {
            ""
        }
        return ChatRoom(
            id = id,
            title = title,
            subtitle = subtitle,
            mood = resolvedMood,
            dmTone = resolvedTone,
            inviteCode = inviteCode,
            peerPubkeyHex = peerPubkeyHex,
            channelTag = channelTag,
            qrUri = qrUri,
            creatorUid = "",
            memberUids = members,
            epochNumber = epochNumber,
            epochKeyHash = epochKeyHash,
            members = members,
            isLocked = isLocked,
            burnTtlSeconds = burnTtlSeconds,
            unreadCount = unreadCount,
            lastActivityMs = lastActivityMs,
            lastPreview = lastPreview,
            isFavorite = isFavorite
        )
    }
}
