package dev.linkos.core

import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * One end-to-end channel through authenticated neighbours. The caller owns
 * the pending handshake and must read the expected key from local trust.
 */
internal object MeshCrypto {
    data class Handshake(val key: String, val signature: String)
    data class Accepted(val answer: Handshake, val channel: Channel)

    class Initiator(private val key: KeyPair, private val offer: ByteArray, private val destination: String, val hello: Handshake) {
        private var used = false

        fun finish(remote: PublicKey, answer: Handshake): Channel {
            check(!used)
            used = true
            require(PairingProtocol.fingerprint(remote.encoded) == destination)
            val answerKey = pointBytes(answer.key)
            val transcript = answerBytes(offer, answer.key)
            require(verifies(remote, transcript, answer.signature))
            return channel(key, answerKey, transcript, true)
        }
    }

    fun initiate(local: String, destination: String, sign: (ByteArray) -> ByteArray): Initiator {
        val key = newKey()
        val encoded = encodePoint(key.public as ECPublicKey)
        val offer = offerBytes(local, destination, encoded)
        return Initiator(key, offer, destination, Handshake(encoded, PairingProtocol.b64(sign(offer))))
    }

    fun accept(local: String, remote: PublicKey, hello: Handshake, sign: (ByteArray) -> ByteArray): Accepted {
        val origin = PairingProtocol.fingerprint(remote.encoded)
        val offer = offerBytes(origin, local, hello.key)
        val offerKey = pointBytes(hello.key)
        require(verifies(remote, offer, hello.signature))
        val key = newKey()
        val encoded = encodePoint(key.public as ECPublicKey)
        val transcript = answerBytes(offer, encoded)
        return Accepted(
            Handshake(encoded, PairingProtocol.b64(sign(transcript))),
            channel(key, offerKey, transcript, false)
        )
    }

    private fun offerBytes(origin: String, destination: String, key: String): ByteArray {
        require(PairingProtocol.validId(origin) && PairingProtocol.validId(destination) && origin != destination)
        return "LinkOS/mesh/offer/v1\n$origin\n$destination\n$key\n".toByteArray(Charsets.US_ASCII)
    }

    private fun answerBytes(offer: ByteArray, key: String): ByteArray =
        "LinkOS/mesh/answer/v1\n".toByteArray(Charsets.US_ASCII) + offer + "$key\n".toByteArray(Charsets.US_ASCII)

    private fun newKey() = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()

    private fun encodePoint(key: ECPublicKey): String {
        fun coordinate(n: java.math.BigInteger): ByteArray =
            n.toByteArray().let { bytes -> ByteArray(32).also {
                val size = minOf(bytes.size, 32)
                bytes.copyInto(it, 32 - size, bytes.size - size)
            } }
        return PairingProtocol.b64(byteArrayOf(4) + coordinate(key.w.affineX) + coordinate(key.w.affineY))
    }

    private fun pointBytes(encoded: String): ByteArray {
        require(encoded.length == 88)
        return PairingProtocol.decode(encoded).also { require(it.size == 65 && it[0] == 4.toByte()) }
    }

    private fun verifies(key: PublicKey, data: ByteArray, signature: String): Boolean {
        require(signature.length in 12..96)
        return Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update(data)
            verify(PairingProtocol.decode(signature))
        }
    }

    private fun channel(privatePair: KeyPair, point: ByteArray, transcript: ByteArray, initiator: Boolean): Channel {
        val key = KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(
            ECPoint(java.math.BigInteger(1, point.copyOfRange(1, 33)), java.math.BigInteger(1, point.copyOfRange(33, 65))),
            (privatePair.public as ECPublicKey).params
        ))
        val secret = KeyAgreement.getInstance("ECDH").run {
            init(privatePair.private)
            doPhase(key, true)
            generateSecret()
        }
        return try { fromSecret(secret, transcript, initiator) } finally { secret.fill(0) }
    }

    internal fun fromSecret(secret: ByteArray, transcript: ByteArray, initiator: Boolean): Channel {
        val session = MessageDigest.getInstance("SHA-256").digest(transcript)
        fun hmac(key: ByteArray, data: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key, "HmacSHA256"))
            doFinal(data)
        }
        val prk = hmac(session, secret)
        val forward = hmac(prk, "LinkOS/mesh/i2r/v1".toByteArray(Charsets.US_ASCII) + byteArrayOf(1))
        val reverse = hmac(prk, "LinkOS/mesh/r2i/v1".toByteArray(Charsets.US_ASCII) + byteArrayOf(1))
        return try {
            if (initiator) Channel(session, forward, reverse) else Channel(session, reverse, forward)
        } finally { prk.fill(0); forward.fill(0); reverse.fill(0) }
    }

    class Channel internal constructor(session: ByteArray, sending: ByteArray, receiving: ByteArray) {
        private val id = session.copyOf()
        private val sendKey = SecretKeySpec(sending, "AES")
        private val receiveKey = SecretKeySpec(receiving, "AES")
        private var sent = 0L
        private var received = 0L
        val sessionId get() = PairingProtocol.b64(id)

        fun seal(bytes: ByteArray, limit:Int=SessionTextLimits.CONTROL_BYTES): ByteArray {
            require(bytes.size in 1..limit && sent < Long.MAX_VALUE)
            val serial = ++sent
            return ByteBuffer.allocate(8).putLong(serial).array() +
                crypt(Cipher.ENCRYPT_MODE, sendKey, serial, bytes)
        }

        fun open(record: ByteArray, limit:Int=SessionTextLimits.CONTROL_BYTES): ByteArray {
            require(record.size in 25..(limit + 24))
            val serial = ByteBuffer.wrap(record).long
            require(serial > received)
            val result = crypt(Cipher.DECRYPT_MODE, receiveKey, serial, record.copyOfRange(8, record.size))
            received = serial
            return result
        }

        private fun crypt(mode: Int, key: SecretKeySpec, serial: Long, input: ByteArray): ByteArray {
            val nonce = ByteBuffer.allocate(12).putInt(0).putLong(serial).array()
            return Cipher.getInstance("AES/GCM/NoPadding").run {
                init(mode, key, GCMParameterSpec(128, nonce))
                updateAAD(id)
                doFinal(input)
            }
        }
    }
}
