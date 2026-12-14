package com.example.data

import com.example.crypto.InnerEncryptedPayload
import com.example.crypto.OuterRoutingEnvelope

enum class RoomMood {
    PRIVATE_DM,
    GROUP_PLANNING,
    EPHEMERAL_BURN
}

enum class DmTone {
    DARK_SLATE,
    WARM_PAPER
}

enum class CardTone {
    CORAL,
    OCHRE,
    COBALT,
    CREAM
}

enum class MessageKind {
    TEXT,
    DECISION_POLL,
    EXPENSE_SPLIT,
    SYSTEM_EPOCH,
    FILE_ATTACHMENT,
    IMAGE_CAPTURE
}

enum class CallType {
    AUDIO,
    VIDEO
}

enum class CallStatus {
    RINGING,
    ACTIVE,
    ENDED,
    DECLINED
}

data class PollOption(
    val id: String,
    val label: String,
    val voters: List<String>
)

data class DecisionPollData(
    val question: String,
    val options: List<PollOption>,
    val cardTone: CardTone = CardTone.CORAL,
    val tagLabel: String = "VOTE"
) {
    val totalVotes: Int get() = options.sumOf { it.voters.size }
}

data class SplitParticipant(
    val handle: String,
    val displayName: String,
    val shareCents: Int,
    val settled: Boolean
)

data class ExpenseSplitData(
    val title: String,
    val totalCents: Int,
    val currencySymbol: String = "$",
    val paidByHandle: String,
    val participants: List<SplitParticipant>,
    val cardTone: CardTone = CardTone.OCHRE
) {
    val settledCount: Int get() = participants.count { it.settled }
}

data class FileAttachmentData(
    val transferId: String,
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val sha256Prefix: String,
    val totalChunks: Int,
    val deliveryMode: String,
    val inlineBase64: String? = null,
    val fileKeyBase64: String? = null,
    val blobUrls: List<String> = emptyList()
)

data class TransferProgressState(
    val transferId: String,
    val fileName: String,
    val bytesProcessed: Long,
    val totalBytes: Long,
    val isUpload: Boolean,
    val statusLabel: String
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (bytesProcessed.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class CallSession(
    val id: String,
    val roomId: String,
    val callerUid: String,
    val callerHandle: String,
    val calleeUid: String,
    val callType: CallType,
    val status: CallStatus,
    val createdAtMs: Long
)

data class ChatRoom(
    val id: String,
    val title: String,
    val subtitle: String,
    val mood: RoomMood,
    val dmTone: DmTone,
    val inviteCode: String = "",
    val peerPubkeyHex: String = "",
    val channelTag: String = "",
    val qrUri: String = "",
    val creatorUid: String = "",
    val memberUids: List<String> = emptyList(),
    val epochNumber: Int,
    val epochKeyHash: String,
    val members: List<String>,
    val isLocked: Boolean,
    val burnTtlSeconds: Int?,
    val unreadCount: Int,
    val lastActivityMs: Long,
    val lastPreview: String = "",
    val isFavorite: Boolean = false
)

data class DecryptedMessage(
    val id: String,
    val roomId: String,
    val outerEnvelope: OuterRoutingEnvelope,
    val innerPayload: InnerEncryptedPayload?,
    val createdAtMs: Long,
    val expiresAtMs: Long?,
    val isStarred: Boolean = false
) {
    val isUndecryptable: Boolean get() = innerPayload == null
}

data class StarredMessageItem(
    val message: DecryptedMessage,
    val roomTitle: String
)

data class LocalIdentity(
    val ephemeralHandle: String,
    val pubkeyHex: String = "",
    val uniqueId: String = "",
    val isProfileClaimed: Boolean = false,
    val safetyFingerprint: String,
    val backendLabel: String,
    val isStrongBoxBacked: Boolean,
    val vaultPin: String,
    val shakeToBurnEnabled: Boolean,
    val rotationCount: Int,
    val inviteUri: String
)

data class PanicWipeReceipt(
    val wipedAtMs: Long,
    val purgedEnvelopesCount: Int,
    val purgedEphemeralRoomsCount: Int,
    val newHandle: String,
    val newFingerprint: String
)

fun formatFileSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return "%.1f MB".format(mb)
    val gb = mb / 1024.0
    return "%.2f GB".format(gb)
}
