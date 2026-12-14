package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "rooms")
data class RoomEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subtitle: String,
    val moodName: String,
    val dmToneName: String,
    val inviteCode: String,
    val peerPubkeyHex: String,
    val channelTag: String,
    val encryptedRoomKeyIv: String,
    val encryptedRoomKeyCipher: String,
    val epochNumber: Int,
    val epochKeyHash: String,
    val membersCsv: String,
    val isLocked: Boolean,
    val burnTtlSeconds: Int?,
    val unreadCount: Int,
    val lastActivityMs: Long,
    val lastPreview: String,
    val isFavorite: Boolean = false
)

@Entity(
    tableName = "sealed_envelopes",
    foreignKeys = [
        ForeignKey(
            entity = RoomEntity::class,
            parentColumns = ["id"],
            childColumns = ["roomId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("roomId"), Index("expiresAtMs")]
)
data class EnvelopeEntity(
    @PrimaryKey val id: String,
    val roomId: String,
    val senderPubkeyHex: String,
    val ephemeralRoutingToken: String,
    val timestampBucket: String,
    val ivBase64: String,
    val ciphertextBase64: String,
    val payloadByteCount: Int,
    val createdAtMs: Long,
    val expiresAtMs: Long?,
    val isStarred: Boolean = false
)

@Entity(tableName = "local_identity")
data class IdentityEntity(
    @PrimaryKey val id: Int = 1,
    val ephemeralHandle: String,
    val isProfileClaimed: Boolean,
    val pubkeyHex: String,
    val encryptedPrivKeyIv: String,
    val encryptedPrivKeyCipher: String,
    val safetyFingerprint: String,
    val backendLabel: String,
    val isStrongBoxBacked: Boolean,
    val vaultPin: String,
    val shakeToBurnEnabled: Boolean,
    val rotationCount: Int,
    val inviteUri: String
)
