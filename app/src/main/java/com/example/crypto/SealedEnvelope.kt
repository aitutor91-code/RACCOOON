package com.example.crypto

import com.example.data.CardTone
import com.example.data.DecisionPollData
import com.example.data.ExpenseSplitData
import com.example.data.FileAttachmentData
import com.example.data.MessageKind
import com.example.data.PollOption
import com.example.data.SplitParticipant
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.SecretKey

/**
 * Outer routing layer visible to relay servers.
 * Contains ZERO sender identity, ZERO plaintext body, and ONLY quantized coarse timestamps.
 */
data class OuterRoutingEnvelope(
    val ephemeralRoutingToken: String,
    val timestampBucket: String,
    val ivBase64: String,
    val ciphertextBase64: String,
    val payloadByteCount: Int
)

/**
 * Inner encrypted payload decrypted exclusively on participants' devices.
 */
data class InnerEncryptedPayload(
    val trueSenderHandle: String,
    val senderDisplayName: String,
    val isFromMe: Boolean,
    val senderFingerprint: String,
    val epochNumber: Int,
    val kind: MessageKind,
    val body: String,
    val pollCard: DecisionPollData? = null,
    val splitCard: ExpenseSplitData? = null,
    val fileAttachment: FileAttachmentData? = null
)

class SealedEnvelopeCodec(private val crypto: KeystoreCryptoManager) {

    fun seal(payload: InnerEncryptedPayload, timestampMs: Long = System.currentTimeMillis()): OuterRoutingEnvelope {
        val json = encodePayloadToJson(payload)
        val encrypted = crypto.encrypt(json.toByteArray(Charsets.UTF_8))
        return OuterRoutingEnvelope(
            ephemeralRoutingToken = "rtk_${crypto.generateRandomHex(12).lowercase()}",
            timestampBucket = quantizeTimestampBucket(timestampMs),
            ivBase64 = encrypted.ivBase64,
            ciphertextBase64 = encrypted.ciphertextBase64,
            payloadByteCount = encrypted.byteLength
        )
    }

    fun sealWithRoomKey(
        roomKey: SecretKey,
        payload: InnerEncryptedPayload,
        timestampMs: Long = System.currentTimeMillis()
    ): OuterRoutingEnvelope {
        val json = encodePayloadToJson(payload)
        val encrypted = RoomCipher.encryptBytes(roomKey, json.toByteArray(Charsets.UTF_8))
        return OuterRoutingEnvelope(
            ephemeralRoutingToken = "rtk_${crypto.generateRandomHex(12).lowercase()}",
            timestampBucket = quantizeTimestampBucket(timestampMs),
            ivBase64 = encrypted.ivBase64,
            ciphertextBase64 = encrypted.ciphertextBase64,
            payloadByteCount = encrypted.byteLength
        )
    }

    fun unseal(envelope: OuterRoutingEnvelope): InnerEncryptedPayload? {
        val decryptedBytes = crypto.decrypt(envelope.ivBase64, envelope.ciphertextBase64) ?: return null
        return try {
            decodePayloadFromJson(String(decryptedBytes, Charsets.UTF_8))
        } catch (_: Exception) {
            null
        }
    }

    fun unsealWithRoomKey(
        roomKey: SecretKey,
        envelope: OuterRoutingEnvelope,
        currentUserHandle: String? = null
    ): InnerEncryptedPayload? {
        val decryptedBytes = RoomCipher.decryptBytes(roomKey, envelope.ivBase64, envelope.ciphertextBase64) ?: return null
        return try {
            val decoded = decodePayloadFromJson(String(decryptedBytes, Charsets.UTF_8))
            if (currentUserHandle != null) {
                decoded.copy(isFromMe = decoded.trueSenderHandle == currentUserHandle)
            } else {
                decoded
            }
        } catch (_: Exception) {
            null
        }
    }

    fun quantizeTimestampBucket(timestampMs: Long): String {
        val fifteenMinutesMs = 15L * 60L * 1000L
        val bucketedMs = (timestampMs / fifteenMinutesMs) * fifteenMinutesMs
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return "${sdf.format(Date(bucketedMs))} (±15m)"
    }

    private fun encodePayloadToJson(payload: InnerEncryptedPayload): String {
        val root = JSONObject().apply {
            put("trueSenderHandle", payload.trueSenderHandle)
            put("senderDisplayName", payload.senderDisplayName)
            put("isFromMe", payload.isFromMe)
            put("senderFingerprint", payload.senderFingerprint)
            put("epochNumber", payload.epochNumber)
            put("kind", payload.kind.name)
            put("body", payload.body)
            payload.pollCard?.let { poll ->
                put("pollCard", JSONObject().apply {
                    put("question", poll.question)
                    put("cardTone", poll.cardTone.name)
                    put("tagLabel", poll.tagLabel)
                    put("options", JSONArray().apply {
                        poll.options.forEach { opt ->
                            put(JSONObject().apply {
                                put("id", opt.id)
                                put("label", opt.label)
                                put("voters", JSONArray(opt.voters))
                            })
                        }
                    })
                })
            }
            payload.splitCard?.let { split ->
                put("splitCard", JSONObject().apply {
                    put("title", split.title)
                    put("totalCents", split.totalCents)
                    put("currencySymbol", split.currencySymbol)
                    put("paidByHandle", split.paidByHandle)
                    put("cardTone", split.cardTone.name)
                    put("participants", JSONArray().apply {
                        split.participants.forEach { p ->
                            put(JSONObject().apply {
                                put("handle", p.handle)
                                put("displayName", p.displayName)
                                put("shareCents", p.shareCents)
                                put("settled", p.settled)
                            })
                        }
                    })
                })
            }
            payload.fileAttachment?.let { file ->
                put("fileAttachment", JSONObject().apply {
                    put("transferId", file.transferId)
                    put("fileName", file.fileName)
                    put("mimeType", file.mimeType)
                    put("fileSizeBytes", file.fileSizeBytes)
                    put("sha256Prefix", file.sha256Prefix)
                    put("totalChunks", file.totalChunks)
                    put("deliveryMode", file.deliveryMode)
                    if (file.inlineBase64 != null) {
                        put("inlineBase64", file.inlineBase64)
                    }
                    if (file.fileKeyBase64 != null) {
                        put("fileKeyBase64", file.fileKeyBase64)
                    }
                    if (file.blobUrls.isNotEmpty()) {
                        put("blobUrls", JSONArray(file.blobUrls))
                    }
                })
            }
        }
        return root.toString()
    }

    private fun decodePayloadFromJson(jsonStr: String): InnerEncryptedPayload {
        val root = JSONObject(jsonStr)
        val pollCard = if (root.has("pollCard") && !root.isNull("pollCard")) {
            val pObj = root.getJSONObject("pollCard")
            val optsArr = pObj.getJSONArray("options")
            val options = buildList {
                for (i in 0 until optsArr.length()) {
                    val o = optsArr.getJSONObject(i)
                    val votersArr = o.getJSONArray("voters")
                    val voters = buildList {
                        for (j in 0 until votersArr.length()) add(votersArr.getString(j))
                    }
                    add(PollOption(o.getString("id"), o.getString("label"), voters))
                }
            }
            DecisionPollData(
                question = pObj.getString("question"),
                options = options,
                cardTone = CardTone.entries.firstOrNull { it.name == pObj.getString("cardTone") } ?: CardTone.CORAL,
                tagLabel = pObj.optString("tagLabel", "VOTE")
            )
        } else null

        val splitCard = if (root.has("splitCard") && !root.isNull("splitCard")) {
            val sObj = root.getJSONObject("splitCard")
            val pArr = sObj.getJSONArray("participants")
            val participants = buildList {
                for (i in 0 until pArr.length()) {
                    val p = pArr.getJSONObject(i)
                    add(
                        SplitParticipant(
                            handle = p.getString("handle"),
                            displayName = p.getString("displayName"),
                            shareCents = p.getInt("shareCents"),
                            settled = p.getBoolean("settled")
                        )
                    )
                }
            }
            ExpenseSplitData(
                title = sObj.getString("title"),
                totalCents = sObj.getInt("totalCents"),
                currencySymbol = sObj.optString("currencySymbol", "$"),
                paidByHandle = sObj.getString("paidByHandle"),
                participants = participants,
                cardTone = CardTone.entries.firstOrNull { it.name == sObj.getString("cardTone") } ?: CardTone.OCHRE
            )
        } else null

        val fileAttachment = if (root.has("fileAttachment") && !root.isNull("fileAttachment")) {
            val fObj = root.getJSONObject("fileAttachment")
            FileAttachmentData(
                transferId = fObj.getString("transferId"),
                fileName = fObj.getString("fileName"),
                mimeType = fObj.getString("mimeType"),
                fileSizeBytes = fObj.getLong("fileSizeBytes"),
                sha256Prefix = fObj.getString("sha256Prefix"),
                totalChunks = fObj.getInt("totalChunks"),
                deliveryMode = fObj.getString("deliveryMode"),
                inlineBase64 = if (fObj.has("inlineBase64") && !fObj.isNull("inlineBase64")) {
                    fObj.getString("inlineBase64")
                } else null,
                fileKeyBase64 = if (fObj.has("fileKeyBase64") && !fObj.isNull("fileKeyBase64")) {
                    fObj.getString("fileKeyBase64")
                } else null,
                blobUrls = if (fObj.has("blobUrls") && !fObj.isNull("blobUrls")) {
                    val arr = fObj.getJSONArray("blobUrls")
                    buildList {
                        for (i in 0 until arr.length()) add(arr.getString(i))
                    }
                } else emptyList()
            )
        } else null

        return InnerEncryptedPayload(
            trueSenderHandle = root.getString("trueSenderHandle"),
            senderDisplayName = root.getString("senderDisplayName"),
            isFromMe = root.getBoolean("isFromMe"),
            senderFingerprint = root.getString("senderFingerprint"),
            epochNumber = root.getInt("epochNumber"),
            kind = MessageKind.entries.firstOrNull { it.name == root.getString("kind") } ?: MessageKind.TEXT,
            body = root.getString("body"),
            pollCard = pollCard,
            splitCard = splitCard,
            fileAttachment = fileAttachment
        )
    }
}
