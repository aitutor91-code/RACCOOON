package com.example.crypto

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import android.util.Base64
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class EncryptedBlob(
    val ivBase64: String,
    val ciphertextBase64: String,
    val byteLength: Int
)

data class CryptoKeyStatus(
    val isStrongBoxBacked: Boolean,
    val backendLabel: String,
    val identityFingerprint: String,
    val publicKeyShortHex: String
)

/**
 * Hardware-backed cryptographic key manager utilizing Android Keystore (StrongBox where supported,
 * with graceful TEE/software fallback) for AES-256-GCM sealed-sender envelopes and EC P-256
 * zero-phone-number identity keys.
 */
class KeystoreCryptoManager {

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val AES_KEY_ALIAS = "ciphera_vault_aes256_v1"
        private const val IDENTITY_KEY_ALIAS = "ciphera_identity_ec_v1"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128

        private val ADJECTIVES = listOf(
            "obsidian", "amber", "cobalt", "velvet", "ochre", "cipher", "silent",
            "vermilion", "slate", "lunar", "cedar", "prism", "quartz", "indigo"
        )
        private val NOUNS = listOf(
            "lynx", "wren", "kestrel", "otter", "fox", "heron", "moth",
            "fern", "sparrow", "falcon", "ibis", "viper", "crane", "finch"
        )
    }

    private val secureRandom = SecureRandom()
    private var strongBoxActive = false
    private var backendLabel = "ANDROID KEYSTORE"
    private var inMemoryFallbackAesKey: SecretKey? = null
    private var inMemoryFallbackPubHash: String? = null

    @Synchronized
    fun ensureKeysReady(): CryptoKeyStatus {
        getOrCreateAesKey()
        val (fingerprint, pubShort) = getOrCreateIdentityFingerprint()
        return CryptoKeyStatus(
            isStrongBoxBacked = strongBoxActive,
            backendLabel = backendLabel,
            identityFingerprint = fingerprint,
            publicKeyShortHex = pubShort
        )
    }

    @Synchronized
    fun encrypt(plaintext: ByteArray): EncryptedBlob {
        val secretKey = getOrCreateAesKey()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)
        return EncryptedBlob(
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
            ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
            byteLength = ciphertext.size
        )
    }

    @Synchronized
    fun decrypt(ivBase64: String, ciphertextBase64: String): ByteArray? {
        return try {
            val secretKey = getOrCreateAesKey()
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            val ciphertext = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(ciphertext)
        } catch (_: Exception) {
            null
        }
    }

    fun encryptPayload(plaintext: String): EncryptedBlob =
        encrypt(plaintext.toByteArray(Charsets.UTF_8))

    fun decryptPayload(ivBase64: String, ciphertextBase64: String): String? =
        decrypt(ivBase64, ciphertextBase64)?.toString(Charsets.UTF_8)

    @Synchronized
    fun destroyAllKeysAndRegenerate(): CryptoKeyStatus {
        try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(AES_KEY_ALIAS)) {
                ks.deleteEntry(AES_KEY_ALIAS)
            }
            if (ks.containsAlias(IDENTITY_KEY_ALIAS)) {
                ks.deleteEntry(IDENTITY_KEY_ALIAS)
            }
        } catch (_: Exception) {
            // Fallback keystore unavailable in host JVM
        }
        inMemoryFallbackAesKey = null
        inMemoryFallbackPubHash = null
        return ensureKeysReady()
    }

    fun generateEphemeralHandle(): String {
        val adj = ADJECTIVES[secureRandom.nextInt(ADJECTIVES.size)]
        val noun = NOUNS[secureRandom.nextInt(NOUNS.size)]
        val num = 100 + secureRandom.nextInt(899)
        return "$adj-$noun-$num"
    }

    fun generateRandomHex(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02X".format(it) }
    }

    fun deriveEpochKeyHash(roomId: String, epochNumber: Int, salt: String = generateRandomHex(6)): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$roomId:epoch:$epochNumber:$salt".toByteArray(Charsets.UTF_8))
        return digest.take(6).joinToString("") { "%02X".format(it) }
    }

    fun buildInviteUri(handle: String, fingerprint: String): String {
        val compactFp = fingerprint.replace(":", "")
        val nonce = generateRandomHex(4).lowercase()
        return "ciphera://v1/seal?h=$handle&fp=$compactFp&n=$nonce"
    }

    private fun getOrCreateAesKey(): SecretKey {
        try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getKey(AES_KEY_ALIAS, null) as? SecretKey
            if (existing != null) {
                return existing
            }
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val baseBuilder = KeyGenParameterSpec.Builder(
                AES_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    keyGenerator.init(baseBuilder.setIsStrongBoxBacked(true).build())
                    val key = keyGenerator.generateKey()
                    strongBoxActive = true
                    backendLabel = "STRONGBOX HSM"
                    return key
                } catch (_: StrongBoxUnavailableException) {
                    strongBoxActive = false
                } catch (_: Exception) {
                    strongBoxActive = false
                }
            }

            val teeSpec = KeyGenParameterSpec.Builder(
                AES_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGenerator.init(teeSpec)
            backendLabel = "TEE KEYSTORE"
            return keyGenerator.generateKey()
        } catch (_: Exception) {
            // Host JVM / test environment fallback
            inMemoryFallbackAesKey?.let { return it }
            val fallbackGen = KeyGenerator.getInstance("AES")
            fallbackGen.init(256, secureRandom)
            val key = fallbackGen.generateKey()
            inMemoryFallbackAesKey = key
            strongBoxActive = false
            backendLabel = "AES-256 VAULT"
            return key
        }
    }

    private fun getOrCreateIdentityFingerprint(): Pair<String, String> {
        try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val cert = ks.getCertificate(IDENTITY_KEY_ALIAS) ?: run {
                val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
                val spec = KeyGenParameterSpec.Builder(
                    IDENTITY_KEY_ALIAS,
                    KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
                )
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .build()
                kpg.initialize(spec)
                kpg.generateKeyPair()
                ks.getCertificate(IDENTITY_KEY_ALIAS)
            }
            val digest = MessageDigest.getInstance("SHA-256").digest(cert.publicKey.encoded)
            return formatFingerprint(digest)
        } catch (_: Exception) {
            val fallbackHex = inMemoryFallbackPubHash ?: generateRandomHex(16).also {
                inMemoryFallbackPubHash = it
            }
            val fp = fallbackHex.chunked(4).take(4).joinToString(":")
            return fp to fallbackHex.take(12)
        }
    }

    private fun formatFingerprint(digest: ByteArray): Pair<String, String> {
        val hex = digest.joinToString("") { "%02X".format(it) }
        val grouped = hex.take(16).chunked(4).joinToString(":")
        return grouped to hex.take(12)
    }
}
