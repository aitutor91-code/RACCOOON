package com.example.crypto

import android.util.Base64
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object RoomCipher {
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    fun deriveInviteRoomKey(inviteCode: String): SecretKey {
        val material = "ciphera:e2ee:invite:v3:${inviteCode.trim().uppercase()}"
        val hash = MessageDigest.getInstance("SHA-256").digest(material.toByteArray(Charsets.UTF_8))
        return SecretKeySpec(hash, "AES")
    }

    fun deriveDmRoomKey(ecdhSharedSecret32: ByteArray): SecretKey {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update("ciphera:e2ee:dm:v3:".toByteArray(Charsets.UTF_8))
        digest.update(ecdhSharedSecret32)
        return SecretKeySpec(digest.digest(), "AES")
    }

    fun deriveChannelTag(keyBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update("ciphera:relay-tag:v3:".toByteArray(Charsets.UTF_8))
        digest.update(keyBytes)
        return "cph_${Secp256k1Schnorr.bytesToHex(digest.digest()).take(20)}"
    }

    fun encryptBytes(key: SecretKey, plaintext: ByteArray): EncryptedBlob {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)
        return EncryptedBlob(
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
            ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
            byteLength = ciphertext.size
        )
    }

    fun decryptBytes(key: SecretKey, ivBase64: String, ciphertextBase64: String): ByteArray? {
        return try {
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            val ciphertext = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(ciphertext)
        } catch (_: Exception) {
            null
        }
    }
}
