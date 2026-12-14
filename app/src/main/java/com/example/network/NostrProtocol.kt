package com.example.network

import com.example.crypto.Secp256k1Schnorr
import org.json.JSONArray
import org.json.JSONObject

data class NostrEvent(
    val id: String,
    val pubkey: String,
    val createdAt: Long,
    val kind: Int,
    val tags: List<List<String>>,
    val content: String,
    val sig: String
) {
    fun firstTagValue(name: String): String? =
        tags.firstOrNull { it.size >= 2 && it[0] == name }?.get(1)

    fun allTagValues(name: String): List<String> =
        tags.filter { it.size >= 2 && it[0] == name }.map { it[1] }

    fun toJsonObject(): JSONObject {
        val tagsArr = JSONArray()
        tags.forEach { tag ->
            val inner = JSONArray()
            tag.forEach { inner.put(it) }
            tagsArr.put(inner)
        }
        return JSONObject().apply {
            put("id", id)
            put("pubkey", pubkey)
            put("created_at", createdAt)
            put("kind", kind)
            put("tags", tagsArr)
            put("content", content)
            put("sig", sig)
        }
    }
}

object NostrProtocol {

    const val KIND_APP_DATA = 30078
    private const val MAX_CONTENT_BYTES = 96 * 1024

    fun escapeJsonString(value: String): String {
        val sb = StringBuilder(value.length + 16)
        sb.append('"')
        for (c in value) {
            when (c) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> {
                    if (c.code < 0x20) {
                        sb.append("\\u%04x".format(c.code))
                    } else {
                        sb.append(c)
                    }
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    fun serializeForId(
        pubkeyHex: String,
        createdAt: Long,
        kind: Int,
        tags: List<List<String>>,
        content: String
    ): String {
        val sb = StringBuilder(256 + content.length)
        sb.append("[0,")
        sb.append(escapeJsonString(pubkeyHex.lowercase()))
        sb.append(',')
        sb.append(createdAt)
        sb.append(',')
        sb.append(kind)
        sb.append(",[")
        tags.forEachIndexed { ti, tag ->
            if (ti > 0) sb.append(',')
            sb.append('[')
            tag.forEachIndexed { vi, item ->
                if (vi > 0) sb.append(',')
                sb.append(escapeJsonString(item))
            }
            sb.append(']')
        }
        sb.append("],")
        sb.append(escapeJsonString(content))
        sb.append(']')
        return sb.toString()
    }

    fun createSignedEvent(
        privKey32: ByteArray,
        kind: Int,
        tags: List<List<String>>,
        content: String,
        createdAt: Long = System.currentTimeMillis() / 1000L
    ): NostrEvent {
        val pubBytes = Secp256k1Schnorr.derivePublicKeyXOnly(privKey32)
        val pubHex = Secp256k1Schnorr.bytesToHex(pubBytes)
        val serialized = serializeForId(pubHex, createdAt, kind, tags, content)
        val idBytes = Secp256k1Schnorr.sha256(serialized.toByteArray(Charsets.UTF_8))
        val idHex = Secp256k1Schnorr.bytesToHex(idBytes)
        val sigBytes = Secp256k1Schnorr.signBip340(idBytes, privKey32)
        val sigHex = Secp256k1Schnorr.bytesToHex(sigBytes)
        return NostrEvent(
            id = idHex,
            pubkey = pubHex,
            createdAt = createdAt,
            kind = kind,
            tags = tags,
            content = content,
            sig = sigHex
        )
    }

    fun parseAndVerifyEvent(obj: JSONObject): NostrEvent? {
        return try {
            val id = obj.optString("id", "").lowercase()
            val pubkey = obj.optString("pubkey", "").lowercase()
            val createdAt = obj.optLong("created_at", -1L)
            val kind = obj.optInt("kind", -1)
            val content = obj.optString("content", "")
            val sig = obj.optString("sig", "").lowercase()

            if (id.length != 64 || pubkey.length != 64 || sig.length != 128) return null
            if (createdAt < 0L || kind < 0) return null
            if (content.length > MAX_CONTENT_BYTES) return null

            val tagsArr = obj.optJSONArray("tags") ?: JSONArray()
            if (tagsArr.length() > 64) return null
            val tags = mutableListOf<List<String>>()
            for (i in 0 until tagsArr.length()) {
                val tArr = tagsArr.optJSONArray(i) ?: continue
                val inner = mutableListOf<String>()
                for (j in 0 until tArr.length().coerceAtMost(12)) {
                    inner.add(tArr.optString(j, ""))
                }
                tags.add(inner)
            }

            val serialized = serializeForId(pubkey, createdAt, kind, tags, content)
            val expectedIdBytes = Secp256k1Schnorr.sha256(serialized.toByteArray(Charsets.UTF_8))
            val expectedIdHex = Secp256k1Schnorr.bytesToHex(expectedIdBytes)
            if (expectedIdHex != id) return null

            val pubBytes = Secp256k1Schnorr.hexToBytes(pubkey)
            val sigBytes = Secp256k1Schnorr.hexToBytes(sig)
            if (!Secp256k1Schnorr.verifyBip340(expectedIdBytes, pubBytes, sigBytes)) return null

            NostrEvent(
                id = id,
                pubkey = pubkey,
                createdAt = createdAt,
                kind = kind,
                tags = tags,
                content = content,
                sig = sig
            )
        } catch (_: Exception) {
            null
        }
    }

    fun buildEventFrame(event: NostrEvent): String {
        return JSONArray().apply {
            put("EVENT")
            put(event.toJsonObject())
        }.toString()
    }

    fun buildReqFrame(subId: String, filter: JSONObject): String {
        return JSONArray().apply {
            put("REQ")
            put(subId)
            put(filter)
        }.toString()
    }

    fun buildCloseFrame(subId: String): String {
        return JSONArray().apply {
            put("CLOSE")
            put(subId)
        }.toString()
    }
}
