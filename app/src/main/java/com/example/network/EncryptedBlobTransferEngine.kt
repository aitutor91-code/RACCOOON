package com.example.network

import android.content.ContentResolver
import android.net.Uri
import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedBlobUploadResult(
    val fileKeyBase64: String,
    val blobUrls: List<String>,
    val segmentCount: Int
)

/**
 * Zero-knowledge streaming AES-256-GCM encrypted file transfer engine supporting files up to 4 GB.
 * Splits large files into <= 128 MB encrypted segments (framed in 512 KB AES-GCM chunks),
 * uploads opaque ciphertext segments to zero-login HTTPS blob relays (Litterbox + tmpfiles fallback),
 * and streams frame-by-frame AES-GCM decryption straight to disk on download.
 */
class EncryptedBlobTransferEngine(
    private val cacheDir: File,
    private val contentResolver: ContentResolver
) {
    companion object {
        private const val FRAME_PLAIN_BYTES = 512 * 1024
        private const val MAX_SEGMENT_PLAIN_BYTES = 128L * 1024L * 1024L
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val LITTERBOX_API = "https://litterbox.catbox.moe/resources/internals/api.php"
        private const val TMPFILES_API = "https://tmpfiles.org/api/v1/upload"
    }

    private val secureRandom = SecureRandom()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.MINUTES)
        .readTimeout(10, TimeUnit.MINUTES)
        .build()

    fun encryptAndUploadFile(
        uri: Uri,
        totalBytes: Long,
        onProgress: (bytesProcessed: Long, statusLabel: String) -> Unit
    ): EncryptedBlobUploadResult {
        val rawKey = ByteArray(32).also { secureRandom.nextBytes(it) }
        val secretKey: SecretKey = SecretKeySpec(rawKey, "AES")
        val keyB64 = Base64.encodeToString(rawKey, Base64.NO_WRAP)

        val uploadedUrls = mutableListOf<String>()
        var totalPlainProcessed = 0L
        var segmentIndex = 0
        val plainBuf = ByteArray(FRAME_PLAIN_BYTES)

        contentResolver.openInputStream(uri)?.use { rawIn ->
            val bufferedIn = BufferedInputStream(rawIn, FRAME_PLAIN_BYTES)
            var eof = false

            while (!eof) {
                val segFile = File(cacheDir, "cph_seg_${System.nanoTime()}_$segmentIndex.bin")
                var segPlainBytes = 0L
                try {
                    DataOutputStream(BufferedOutputStream(FileOutputStream(segFile), 64 * 1024)).use { segOut ->
                        while (segPlainBytes < MAX_SEGMENT_PLAIN_BYTES) {
                            val read = readFullFrame(bufferedIn, plainBuf)
                            if (read <= 0) {
                                eof = true
                                break
                            }
                            val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
                            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
                            val cipherBytes = cipher.doFinal(plainBuf, 0, read)

                            segOut.writeInt(cipherBytes.size)
                            segOut.write(iv)
                            segOut.write(cipherBytes)

                            segPlainBytes += read
                            totalPlainProcessed += read
                            onProgress(
                                (totalPlainProcessed * 0.45).toLong(),
                                "Encrypting part ${segmentIndex + 1}"
                            )
                        }
                    }

                    if (segPlainBytes > 0L) {
                        val baseProgress = (totalPlainProcessed * 0.45).toLong()
                        val url = uploadEncryptedSegment(
                            segFile = segFile,
                            segmentIndex = segmentIndex,
                            onUploadDelta = { uploadedSegBytes, segLength ->
                                val ratio = if (segLength > 0L) uploadedSegBytes.toDouble() / segLength.toDouble() else 1.0
                                val combined = (baseProgress + (segPlainBytes * 0.55 * ratio)).toLong()
                                    .coerceAtMost(totalBytes.coerceAtLeast(1L))
                                onProgress(combined, "Uploading part ${segmentIndex + 1}")
                            }
                        )
                        uploadedUrls.add(url)
                        segmentIndex++
                    }
                } finally {
                    segFile.delete()
                }
            }
        } ?: error("Unable to open selected file")

        if (uploadedUrls.isEmpty()) {
            error("No encrypted segments produced")
        }

        return EncryptedBlobUploadResult(
            fileKeyBase64 = keyB64,
            blobUrls = uploadedUrls,
            segmentCount = uploadedUrls.size
        )
    }

    fun downloadAndDecryptToStream(
        blobUrls: List<String>,
        fileKeyBase64: String,
        totalBytes: Long,
        outputStream: OutputStream,
        onProgress: (bytesProcessed: Long, statusLabel: String) -> Unit
    ) {
        val rawKey = Base64.decode(fileKeyBase64, Base64.NO_WRAP)
        val secretKey: SecretKey = SecretKeySpec(rawKey, "AES")
        var totalPlainWritten = 0L

        outputStream.use { out ->
            val bufferedOut = BufferedOutputStream(out, 64 * 1024)
            blobUrls.forEachIndexed { idx, url ->
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Ciphera/1.0")
                    .get()
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("Encrypted segment ${idx + 1} download failed (HTTP ${resp.code})")
                    }
                    val bodyStream = resp.body?.byteStream() ?: error("Empty encrypted stream")
                    DataInputStream(BufferedInputStream(bodyStream, 64 * 1024)).use { dataIn ->
                        while (true) {
                            val cipherLen = try {
                                dataIn.readInt()
                            } catch (_: EOFException) {
                                break
                            }
                            if (cipherLen <= 16 || cipherLen > FRAME_PLAIN_BYTES + 1024) {
                                error("Corrupted encrypted frame length")
                            }
                            val iv = ByteArray(GCM_IV_BYTES)
                            dataIn.readFully(iv)
                            val cipherBytes = ByteArray(cipherLen)
                            dataIn.readFully(cipherBytes)

                            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
                            val plain = cipher.doFinal(cipherBytes)
                            bufferedOut.write(plain)

                            totalPlainWritten += plain.size
                            onProgress(
                                totalPlainWritten.coerceAtMost(totalBytes.coerceAtLeast(totalPlainWritten)),
                                "Decrypting part ${idx + 1}/${blobUrls.size}"
                            )
                        }
                    }
                }
            }
            bufferedOut.flush()
        }
    }

    private fun uploadEncryptedSegment(
        segFile: File,
        segmentIndex: Int,
        onUploadDelta: (Long, Long) -> Unit
    ): String {
        val errors = mutableListOf<String>()

        try {
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("reqtype", "fileupload")
                .addFormDataPart("time", "72h")
                .addFormDataPart(
                    "fileToUpload",
                    "ciphera_seg_$segmentIndex.bin",
                    CountingFileRequestBody(segFile, onUploadDelta)
                )
                .build()

            val request = Request.Builder()
                .url(LITTERBOX_API)
                .header("User-Agent", "Ciphera/1.0")
                .post(body)
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val text = resp.body?.string()?.trim().orEmpty()
                if (resp.isSuccessful && text.startsWith("https://")) {
                    return text
                }
                errors.add("Primary HTTP ${resp.code}")
            }
        } catch (e: Exception) {
            errors.add("Primary: ${e.message}")
        }

        try {
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    "ciphera_seg_$segmentIndex.bin",
                    CountingFileRequestBody(segFile, onUploadDelta)
                )
                .build()

            val request = Request.Builder()
                .url(TMPFILES_API)
                .header("User-Agent", "Ciphera/1.0")
                .post(body)
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val text = resp.body?.string()?.trim().orEmpty()
                if (resp.isSuccessful && text.isNotEmpty()) {
                    val url = JSONObject(text).optJSONObject("data")?.optString("url").orEmpty()
                    if (url.startsWith("http")) {
                        return url
                            .replace("http://tmpfiles.org/", "https://tmpfiles.org/dl/")
                            .replace("https://tmpfiles.org/", "https://tmpfiles.org/dl/")
                    }
                }
                errors.add("Fallback HTTP ${resp.code}")
            }
        } catch (e: Exception) {
            errors.add("Fallback: ${e.message}")
        }

        error("Encrypted upload failed (${errors.joinToString("; ")})")
    }

    private fun readFullFrame(input: BufferedInputStream, buffer: ByteArray): Int {
        var offset = 0
        while (offset < buffer.size) {
            val n = input.read(buffer, offset, buffer.size - offset)
            if (n <= 0) break
            offset += n
        }
        return offset
    }

    private class CountingFileRequestBody(
        private val file: File,
        private val onProgress: (Long, Long) -> Unit
    ) : RequestBody() {
        override fun contentType() = "application/octet-stream".toMediaType()
        override fun contentLength(): Long = file.length()
        override fun writeTo(sink: BufferedSink) {
            val total = file.length()
            val buf = ByteArray(32 * 1024)
            var sent = 0L
            FileInputStream(file).use { fis ->
                while (true) {
                    val read = fis.read(buf)
                    if (read <= 0) break
                    sink.write(buf, 0, read)
                    sent += read
                    onProgress(sent, total)
                }
            }
        }
    }
}
