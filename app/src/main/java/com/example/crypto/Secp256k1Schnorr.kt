package com.example.crypto

import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Pure-Kotlin secp256k1 + BIP-340 Schnorr signature + x-only ECDH engine.
 * Zero external native libraries or Google Play Services dependencies.
 * Fully compliant with Nostr NIP-01 / BIP-340 so public Nostr relays verify every signed event.
 */
object Secp256k1Schnorr {

    val P: BigInteger = BigInteger("FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEFFFFFC2F", 16)
    val N: BigInteger = BigInteger("FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEBAAEDCE6AF48A03BBFD25E8CD0364141", 16)
    private val GX: BigInteger = BigInteger("79BE667EF9DCBBAC55A06295CE870B07029BFCDB2DCE28D959F2815B16F81798", 16)
    private val GY: BigInteger = BigInteger("483ADA7726A3C4655DA4FBFC0E1108A8FD17B448A68554199C47D08FFB10D4B8", 16)
    private val SEVEN: BigInteger = BigInteger.valueOf(7)
    private val THREE: BigInteger = BigInteger.valueOf(3)
    private val TWO: BigInteger = BigInteger.valueOf(2)
    private val SQRT_EXP: BigInteger = P.add(BigInteger.ONE).shiftRight(2) // (p + 1) / 4

    data class Point(val x: BigInteger, val y: BigInteger) {
        val isEvenY: Boolean get() = !y.testBit(0)
    }

    private val G = Point(GX, GY)
    private val secureRandom = SecureRandom()

    fun generatePrivateKey(): ByteArray {
        val bytes = ByteArray(32)
        while (true) {
            secureRandom.nextBytes(bytes)
            val d = BigInteger(1, bytes)
            if (d >= BigInteger.ONE && d < N) {
                return bytes
            }
        }
    }

    fun derivePublicKeyXOnly(privKey32: ByteArray): ByteArray {
        require(privKey32.size == 32) { "Private key must be 32 bytes" }
        val d = BigInteger(1, privKey32)
        require(d >= BigInteger.ONE && d < N) { "Invalid private key scalar" }
        val p = multiply(G, d) ?: error("Invalid scalar multiplication")
        return toBytes32(p.x)
    }

    fun signBip340(
        msg32: ByteArray,
        privKey32: ByteArray,
        auxRand32: ByteArray = ByteArray(32).also { secureRandom.nextBytes(it) }
    ): ByteArray {
        require(msg32.size == 32) { "Message hash must be 32 bytes" }
        require(privKey32.size == 32) { "Private key must be 32 bytes" }
        require(auxRand32.size == 32) { "Auxiliary randomness must be 32 bytes" }

        val d0 = BigInteger(1, privKey32)
        require(d0 >= BigInteger.ONE && d0 < N) { "Private key out of range" }

        val pubPoint = multiply(G, d0) ?: error("Failed to derive public point")
        val d = if (pubPoint.isEvenY) d0 else N.subtract(d0)
        val pubXBytes = toBytes32(pubPoint.x)

        val auxHash = taggedHash("BIP0340/aux", auxRand32)
        val t = xor32(toBytes32(d), auxHash)
        val rand = taggedHash("BIP0340/nonce", t + pubXBytes + msg32)
        val k0 = BigInteger(1, rand).mod(N)
        require(k0 != BigInteger.ZERO) { "Nonce k0 is zero" }

        val rPoint = multiply(G, k0) ?: error("Failed to derive nonce point")
        val k = if (rPoint.isEvenY) k0 else N.subtract(k0)
        val rXBytes = toBytes32(rPoint.x)

        val eHash = taggedHash("BIP0340/challenge", rXBytes + pubXBytes + msg32)
        val e = BigInteger(1, eHash).mod(N)
        val s = k.add(e.multiply(d)).mod(N)

        return rXBytes + toBytes32(s)
    }

    fun verifyBip340(msg32: ByteArray, pubKeyXOnly32: ByteArray, sig64: ByteArray): Boolean {
        if (msg32.size != 32 || pubKeyXOnly32.size != 32 || sig64.size != 64) return false
        return try {
            val pubPoint = liftX(BigInteger(1, pubKeyXOnly32)) ?: return false
            val rBytes = sig64.copyOfRange(0, 32)
            val sBytes = sig64.copyOfRange(32, 64)
            val r = BigInteger(1, rBytes)
            val s = BigInteger(1, sBytes)
            if (r >= P || s >= N) return false

            val eHash = taggedHash("BIP0340/challenge", rBytes + pubKeyXOnly32 + msg32)
            val e = BigInteger(1, eHash).mod(N)

            val sG = multiply(G, s)
            val negE = if (e == BigInteger.ZERO) BigInteger.ZERO else N.subtract(e)
            val negEP = multiply(pubPoint, negE)
            val rPoint = add(sG, negEP) ?: return false

            rPoint.isEvenY && rPoint.x == r
        } catch (_: Exception) {
            false
        }
    }

    fun computeEcdhSharedSecret(myPrivKey32: ByteArray, peerPubKeyXOnly32: ByteArray): ByteArray {
        require(myPrivKey32.size == 32 && peerPubKeyXOnly32.size == 32)
        val d = BigInteger(1, myPrivKey32)
        require(d >= BigInteger.ONE && d < N) { "Invalid private key" }
        val peerPoint = liftX(BigInteger(1, peerPubKeyXOnly32))
            ?: throw IllegalArgumentException("Invalid peer public key")
        val sharedPoint = multiply(peerPoint, d)
            ?: throw IllegalArgumentException("ECDH point at infinity")
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update("ciphera:ecdh:v1:".toByteArray(Charsets.UTF_8))
        digest.update(toBytes32(sharedPoint.x))
        return digest.digest()
    }

    fun isValidPubkeyHex(hex: String): Boolean {
        if (hex.length != 64 || !hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            return false
        }
        return liftX(BigInteger(1, hexToBytes(hex))) != null
    }

    fun liftX(x: BigInteger): Point? {
        if (x < BigInteger.ZERO || x >= P) return null
        val c = x.modPow(THREE, P).add(SEVEN).mod(P)
        val y = c.modPow(SQRT_EXP, P)
        if (y.modPow(TWO, P) != c) return null
        val evenY = if (!y.testBit(0)) y else P.subtract(y)
        return Point(x, evenY)
    }

    private fun add(p1: Point?, p2: Point?): Point? {
        if (p1 == null) return p2
        if (p2 == null) return p1
        if (p1.x == p2.x) {
            if (p1.y != p2.y || p1.y == BigInteger.ZERO) return null
            return doublePoint(p1)
        }
        val dy = p2.y.subtract(p1.y).mod(P)
        val dx = p2.x.subtract(p1.x).mod(P)
        val lambda = dy.multiply(dx.modInverse(P)).mod(P)
        val x3 = lambda.multiply(lambda).subtract(p1.x).subtract(p2.x).mod(P)
        val y3 = lambda.multiply(p1.x.subtract(x3)).subtract(p1.y).mod(P)
        return Point(x3, y3)
    }

    private fun doublePoint(p: Point): Point? {
        if (p.y == BigInteger.ZERO) return null
        val num = THREE.multiply(p.x).multiply(p.x).mod(P)
        val den = TWO.multiply(p.y).mod(P)
        val lambda = num.multiply(den.modInverse(P)).mod(P)
        val x3 = lambda.multiply(lambda).subtract(TWO.multiply(p.x)).mod(P)
        val y3 = lambda.multiply(p.x.subtract(x3)).subtract(p.y).mod(P)
        return Point(x3, y3)
    }

    private fun multiply(point: Point, scalar: BigInteger): Point? {
        var k = scalar.mod(N)
        if (k == BigInteger.ZERO) return null
        var result: Point? = null
        var addend: Point? = point
        while (k > BigInteger.ZERO) {
            if (k.testBit(0)) {
                result = add(result, addend)
            }
            addend = if (addend != null) doublePoint(addend) else null
            k = k.shiftRight(1)
        }
        return result
    }

    fun taggedHash(tag: String, msg: ByteArray): ByteArray {
        val sha = MessageDigest.getInstance("SHA-256")
        val tagHash = sha.digest(tag.toByteArray(Charsets.UTF_8))
        sha.reset()
        sha.update(tagHash)
        sha.update(tagHash)
        sha.update(msg)
        return sha.digest()
    }

    fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

    fun toBytes32(value: BigInteger): ByteArray {
        val raw = value.toByteArray()
        val out = ByteArray(32)
        when {
            raw.size == 32 -> System.arraycopy(raw, 0, out, 0, 32)
            raw.size > 32 -> System.arraycopy(raw, raw.size - 32, out, 0, 32)
            else -> System.arraycopy(raw, 0, out, 32 - raw.size, raw.size)
        }
        return out
    }

    private fun xor32(a: ByteArray, b: ByteArray): ByteArray =
        ByteArray(32) { i -> (a[i].toInt() xor b[i].toInt()).toByte() }

    fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    fun hexToBytes(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "Hex string must have even length" }
        return ByteArray(hex.length / 2) { i ->
            hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}
