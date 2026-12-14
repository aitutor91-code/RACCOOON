package com.example.crypto

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.RoomMood
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.net.URLDecoder
import java.net.URLEncoder

sealed class ParsedConnectTarget {
    data class PeerProfile(val username: String, val pubkeyHex: String) : ParsedConnectTarget()
    data class UsernameLookup(val username: String) : ParsedConnectTarget()
    data class RoomInvite(
        val inviteCode: String,
        val title: String?,
        val mood: RoomMood?
    ) : ParsedConnectTarget()
    data class Invalid(val reason: String) : ParsedConnectTarget()
}

object QrCodeEngine {

    private val USERNAME_REGEX = Regex("^[a-z0-9_.-]{3,24}$")
    private val INVITE_CODE_REGEX = Regex("^CPH-[A-Z0-9]{6,16}$")

    fun normalizeUsername(raw: String): String {
        return raw.trim().removePrefix("@").lowercase()
    }

    fun isValidUsername(raw: String): Boolean {
        return USERNAME_REGEX.matches(normalizeUsername(raw))
    }

    fun buildUserQrUri(username: String, pubkeyHex: String): String {
        val cleanUser = normalizeUsername(username)
        val encodedUser = URLEncoder.encode(cleanUser, "UTF-8")
        return "ciphera://u?h=$encodedUser&p=${pubkeyHex.lowercase()}"
    }

    fun buildRoomQrUri(inviteCode: String, title: String, mood: RoomMood): String {
        val encodedTitle = URLEncoder.encode(title.take(48), "UTF-8")
        return "ciphera://r?c=${inviteCode.trim().uppercase()}&t=$encodedTitle&m=${mood.name}"
    }

    fun shortUniqueId(pubkeyHex: String): String {
        val up = pubkeyHex.take(12).uppercase()
        return if (up.length == 12) {
            "CID-${up.substring(0, 4)}-${up.substring(4, 8)}-${up.substring(8, 12)}"
        } else {
            "CID-$up"
        }
    }

    fun parseConnectInput(raw: String): ParsedConnectTarget {
        val input = raw.trim()
        if (input.isEmpty() || input.length > 512) {
            return ParsedConnectTarget.Invalid("Enter a @username, code, or scan QR")
        }

        if (input.startsWith("ciphera://u?", ignoreCase = true)) {
            val params = parseQueryParams(input.substringAfter("?"))
            val pub = params["p"]?.lowercase().orEmpty()
            val handle = normalizeUsername(params["h"].orEmpty())
            if (!Secp256k1Schnorr.isValidPubkeyHex(pub)) {
                return ParsedConnectTarget.Invalid("Invalid peer key in QR")
            }
            val safeHandle = if (USERNAME_REGEX.matches(handle)) handle else "peer-${pub.take(6)}"
            return ParsedConnectTarget.PeerProfile(safeHandle, pub)
        }

        if (input.startsWith("ciphera://r?", ignoreCase = true)) {
            val params = parseQueryParams(input.substringAfter("?"))
            val code = params["c"]?.trim()?.uppercase().orEmpty()
            if (!INVITE_CODE_REGEX.matches(code)) {
                return ParsedConnectTarget.Invalid("Invalid room invite QR")
            }
            val title = params["t"]?.take(60)?.ifBlank { null }
            val mood = RoomMood.entries.firstOrNull { it.name == params["m"] }
            return ParsedConnectTarget.RoomInvite(code, title, mood)
        }

        val upper = input.uppercase()
        if (INVITE_CODE_REGEX.matches(upper)) {
            return ParsedConnectTarget.RoomInvite(upper, null, null)
        }

        if (Secp256k1Schnorr.isValidPubkeyHex(input)) {
            val lower = input.lowercase()
            return ParsedConnectTarget.PeerProfile("peer-${lower.take(6)}", lower)
        }

        val cleanUser = normalizeUsername(input)
        if (USERNAME_REGEX.matches(cleanUser)) {
            return ParsedConnectTarget.UsernameLookup(cleanUser)
        }

        return ParsedConnectTarget.Invalid("Use @username, CPH-code, or QR")
    }

    fun generateQrBitmap(
        content: String,
        sizePx: Int = 512,
        darkColor: Int = Color.parseColor("#111318"),
        lightColor: Int = Color.parseColor("#F5EFE6")
    ): Bitmap? {
        return try {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 1
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix[x, y]) darkColor else lightColor
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseQueryParams(query: String): Map<String, String> {
        val result = mutableMapOf<String, String>()
        query.split("&").forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val key = pair.substring(0, idx)
                val value = try {
                    URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                } catch (_: Exception) {
                    pair.substring(idx + 1)
                }
                result[key] = value
            }
        }
        return result
    }
}
