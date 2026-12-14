package com.example

import com.example.crypto.ParsedConnectTarget
import com.example.crypto.QrCodeEngine
import com.example.crypto.RoomCipher
import com.example.crypto.Secp256k1Schnorr
import com.example.data.RoomMood
import com.example.network.NostrProtocol
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.*
import org.junit.Test

class CryptoAndProtocolTest {

    @Test
    fun `BIP-340 official test vector 0 matches exact Schnorr specification`() {
        val secKey = Secp256k1Schnorr.hexToBytes(
            "0000000000000000000000000000000000000000000000000000000000000003"
        )
        val expectedPub = "f9308a019258c31049344f85f89d5229b531c845836f99b08601f113bce036f9"
        val msg = Secp256k1Schnorr.hexToBytes(
            "0000000000000000000000000000000000000000000000000000000000000000"
        )
        val aux = Secp256k1Schnorr.hexToBytes(
            "0000000000000000000000000000000000000000000000000000000000000000"
        )
        val expectedSig =
            "e907831f80848d1069a5371b402410364bdf1c5f8307b0084c55f1ce2dca8215" +
                "25f66a4a85ea8b71e482a74f382d2ce5ebeee8fdb2172f477df4900d310536c0"

        val pub = Secp256k1Schnorr.derivePublicKeyXOnly(secKey)
        assertEquals(expectedPub, Secp256k1Schnorr.bytesToHex(pub))

        val sig = Secp256k1Schnorr.signBip340(msg, secKey, aux)
        assertEquals(expectedSig, Secp256k1Schnorr.bytesToHex(sig))
        assertTrue(Secp256k1Schnorr.verifyBip340(msg, pub, sig))

        // Tampered message must fail verification
        val badMsg = msg.copyOf().apply { this[31] = 1 }
        assertFalse(Secp256k1Schnorr.verifyBip340(badMsg, pub, sig))
    }

    @Test
    fun `ECDH x-only shared secret is unconditionally commutative across random keypairs`() {
        repeat(10) {
            val alicePriv = Secp256k1Schnorr.generatePrivateKey()
            val alicePub = Secp256k1Schnorr.derivePublicKeyXOnly(alicePriv)
            val bobPriv = Secp256k1Schnorr.generatePrivateKey()
            val bobPub = Secp256k1Schnorr.derivePublicKeyXOnly(bobPriv)

            val secretA = Secp256k1Schnorr.computeEcdhSharedSecret(alicePriv, bobPub)
            val secretB = Secp256k1Schnorr.computeEcdhSharedSecret(bobPriv, alicePub)
            assertArrayEquals(secretA, secretB)

            val keyA = RoomCipher.deriveDmRoomKey(secretA)
            val keyB = RoomCipher.deriveDmRoomKey(secretB)
            assertArrayEquals(keyA.encoded, keyB.encoded)
            assertEquals(RoomCipher.deriveChannelTag(keyA.encoded), RoomCipher.deriveChannelTag(keyB.encoded))
        }
    }

    @Test
    fun `Nostr NIP-01 canonical serialization and BIP-340 signature verify cleanly`() {
        val priv = Secp256k1Schnorr.generatePrivateKey()
        val ev = NostrProtocol.createSignedEvent(
            privKey32 = priv,
            kind = NostrProtocol.KIND_APP_DATA,
            tags = listOf(listOf("d", "test:1"), listOf("t", "ciphera-v3")),
            content = "{\"iv\":\"abc\",\"ct\":\"line1\\nline2\"}"
        )
        assertEquals(64, ev.id.length)
        assertEquals(64, ev.pubkey.length)
        assertEquals(128, ev.sig.length)

        val serialized = NostrProtocol.serializeForId(ev.pubkey, ev.createdAt, ev.kind, ev.tags, ev.content)
        val recomputedId = Secp256k1Schnorr.sha256(serialized.toByteArray(Charsets.UTF_8))
        assertEquals(ev.id, Secp256k1Schnorr.bytesToHex(recomputedId))
        assertTrue(
            Secp256k1Schnorr.verifyBip340(
                recomputedId,
                Secp256k1Schnorr.hexToBytes(ev.pubkey),
                Secp256k1Schnorr.hexToBytes(ev.sig)
            )
        )
    }

    @Test
    fun `QR URI builder, ZXing QR encoder, and strict parser work end to end`() {
        val priv = Secp256k1Schnorr.generatePrivateKey()
        val pubHex = Secp256k1Schnorr.bytesToHex(Secp256k1Schnorr.derivePublicKeyXOnly(priv))

        val userUri = QrCodeEngine.buildUserQrUri("Alex_99", pubHex)
        val parsedUser = QrCodeEngine.parseConnectInput(userUri)
        assertTrue(parsedUser is ParsedConnectTarget.PeerProfile)
        assertEquals("alex_99", (parsedUser as ParsedConnectTarget.PeerProfile).username)
        assertEquals(pubHex, parsedUser.pubkeyHex)

        val roomUri = QrCodeEngine.buildRoomQrUri("CPH-A1B2C3D4", "Weekend Plan", RoomMood.GROUP_PLANNING)
        val parsedRoom = QrCodeEngine.parseConnectInput(roomUri)
        assertTrue(parsedRoom is ParsedConnectTarget.RoomInvite)
        assertEquals("CPH-A1B2C3D4", (parsedRoom as ParsedConnectTarget.RoomInvite).inviteCode)
        assertEquals("Weekend Plan", parsedRoom.title)
        assertEquals(RoomMood.GROUP_PLANNING, parsedRoom.mood)

        val parsedHandle = QrCodeEngine.parseConnectInput("@maya.k")
        assertTrue(parsedHandle is ParsedConnectTarget.UsernameLookup)
        assertEquals("maya.k", (parsedHandle as ParsedConnectTarget.UsernameLookup).username)

        val invalid = QrCodeEngine.parseConnectInput("javascript:alert(1)")
        assertTrue(invalid is ParsedConnectTarget.Invalid)

        val matrix = QRCodeWriter().encode(userUri, BarcodeFormat.QR_CODE, 256, 256)
        assertEquals(256, matrix.width)
        assertEquals(256, matrix.height)
    }
}
