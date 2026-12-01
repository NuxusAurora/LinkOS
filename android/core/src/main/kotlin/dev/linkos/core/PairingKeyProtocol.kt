package dev.linkos.core

import org.bouncycastle.crypto.ec.CustomNamedCurves
import org.bouncycastle.math.ec.ECPoint
import org.bouncycastle.math.ec.FixedPointCombMultiplier
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** RFC 9382 SPAKE2; the short password is not exposed to passive offline guessing. */
object PairingKeyProtocol {
    const val PORT = 53318
    const val LIMIT = 1024
    private val curve = CustomNamedCurves.getByName("secp256r1")
    private val m = curve.curve.decodePoint(hex("02886e2f97ace46e55ba9dd7242579f2993b64e16ef3dcab95afd497333d8fa12f"))
    private val n = curve.curve.decodePoint(hex("03d8bbd6c639c62937b04d997f38c3770719c629d7014d49a24b4f98baa1292b49"))
    private fun hex(text: String) = text.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    fun normalize(value: String): String = value.trim(' ').also {
        require(value.length <= 16 && it.length == 5 && it.all { c -> c in '0'..'9' }) { "请输入对方设备显示的 5 位配对码" }
    }
    fun nonce(): String = PairingProtocol.b64(ByteArray(32).also { SecureRandom().nextBytes(it) })
    private fun randomScalar(): BigInteger {
        val random = SecureRandom()
        while(true) { val x = BigInteger(256, random); if(x.signum() > 0 && x < curve.n) return x }
    }
    private fun password(code: String): BigInteger {
        val spec = PBEKeySpec(normalize(code).toCharArray(), "LinkOS/key/spake2/v1".toByteArray(Charsets.UTF_8), 10_000, 320)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            try { return BigInteger(1, bytes).mod(curve.n).also { require(it.signum() > 0) } }
            finally { bytes.fill(0) }
        } finally { spec.clearPassword() }
    }
    private fun mul(point: ECPoint, scalar: BigInteger): ECPoint = FixedPointCombMultiplier().multiply(point, scalar).normalize()
    private fun point(value: String): ECPoint {
        val bytes = PairingProtocol.decode(value)
        require(bytes.size == 65 && bytes[0] == 4.toByte())
        return curve.curve.decodePoint(bytes).normalize().also { require(!it.isInfinity && it.isValid) }
    }
    private fun scalarBytes(w: BigInteger): ByteArray {
        val bytes = w.toByteArray().takeLast(32).toByteArray()
        return ByteArray(32).also { bytes.copyInto(it, 32 - bytes.size) }
    }
    private fun mac(key: ByteArray, bytes: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run {
        init(SecretKeySpec(key, "HmacSHA256")); doFinal(bytes)
    }
    private data class Keys(val encryption: ByteArray, val clientConfirmation: ByteArray, val serverConfirmation: ByteArray)
    private fun schedule(a: ByteArray, b: ByteArray, pa: ByteArray, pb: ByteArray, z: ByteArray, w: ByteArray): Keys {
        val out = java.io.ByteArrayOutputStream()
        for(field in listOf(a, b, pa, pb, z, w)) {
            out.write(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(field.size.toLong()).array()); out.write(field)
        }
        val tt = out.toByteArray()
        val hash = MessageDigest.getInstance("SHA-256").digest(tt)
        val prk = mac(ByteArray(32), hash.copyOfRange(16, 32))
        val confirmations = mac(prk, "ConfirmationKeys".toByteArray(Charsets.UTF_8) + byteArrayOf(1))
        val keys = Keys(hash.copyOfRange(0, 16), mac(confirmations.copyOfRange(0, 16), tt), mac(confirmations.copyOfRange(16, 32), tt))
        tt.fill(0); hash.fill(0); prk.fill(0); confirmations.fill(0)
        return keys
    }
    fun probe(nonce: String): String {
        require(PairingProtocol.decode(nonce).size == 32)
        return """{"v":1,"type":"key_probe","nonce":"$nonce"}"""
    }
    fun available(nonce: String, text: String): Boolean = runCatching {
        val f = fields(text)
        f.keys == setOf("v", "type", "nonce") && f["v"] == "1" && f["type"] == "key_available" && f["nonce"] == nonce
    }.getOrDefault(false)
    private fun fields(text: String) = PairingProtocol.fields(text.also { require(it.toByteArray(Charsets.UTF_8).size <= LIMIT) })
    fun start(code: String): Client = Client(normalize(code), nonce(), randomScalar())
    class Client internal constructor(code: String, val nonce: String, private val x: BigInteger) {
        private val w = password(code)
        private val pa = mul(curve.g, x).add(mul(m, w)).normalize()
        val request: String = """{"v":1,"type":"key_start","nonce":"$nonce","element":"${PairingProtocol.b64(pa.getEncoded(false))}"}"""
        fun confirm(text: String): Session {
            val f = fields(text)
            require(f.keys == setOf("v", "type", "nonce", "element", "proof") && f["v"] == "1" && f["type"] == "key_challenge" && f["nonce"] == nonce)
            val pb = point(f.getValue("element"))
            val unmasked = pb.subtract(mul(n, w)).normalize(); require(!unmasked.isInfinity)
            val z = mul(unmasked, x); require(!z.isInfinity)
            val keys = schedule("LinkOS/key/phone/v1\n$nonce".toByteArray(Charsets.UTF_8), "LinkOS/key/computer/v1".toByteArray(Charsets.UTF_8),
                pa.getEncoded(false), pb.getEncoded(false), z.getEncoded(false), scalarBytes(w))
            require(MessageDigest.isEqual(keys.serverConfirmation, PairingProtocol.decode(f.getValue("proof")))) { "密码不匹配" }
            val finish = """{"v":1,"type":"key_finish","nonce":"$nonce","proof":"${PairingProtocol.b64(keys.clientConfirmation)}"}"""
            keys.clientConfirmation.fill(0); keys.serverConfirmation.fill(0)
            return Session(nonce, finish, keys.encryption)
        }
    }
    class Responder internal constructor(val challenge: String, private val nonce: String,
        private val expected: ByteArray, private val encryption: ByteArray) : AutoCloseable {
        fun offer(text: String, qr: String): String {
            val f = fields(text)
            require(f.keys == setOf("v","type","nonce","proof") && f["v"]=="1" && f["type"]=="key_finish" && f["nonce"]==nonce)
            require(MessageDigest.isEqual(expected, PairingProtocol.decode(f.getValue("proof"))))
            val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(encryption,"AES"), GCMParameterSpec(128,iv))
                updateAAD("LinkOS/key/offer/v1\n$nonce\n".toByteArray())
            }
            val sealed = PairingProtocol.b64(cipher.doFinal(qr.toByteArray()))
            val encodedIv = PairingProtocol.b64(iv)
            return """{"v":1,"type":"key_offer","nonce":"$nonce","iv":"$encodedIv","sealed":"$sealed"}"""
        }
        override fun close() { expected.fill(0); encryption.fill(0) }
    }
    fun respond(code: String, request: String): Responder {
        val f = fields(request)
        require(f.keys == setOf("v","type","nonce","element") && f["v"]=="1" && f["type"]=="key_start")
        val nonce = f.getValue("nonce")
        require(PairingProtocol.decode(nonce).size == 32)
        val pa = point(f.getValue("element"))
        val w = password(code)
        val y = randomScalar()
        val pb = mul(curve.g,y).add(mul(n,w)).normalize()
        val unmasked = pa.subtract(mul(m,w)).normalize()
        require(!unmasked.isInfinity)
        val keys = schedule("LinkOS/key/phone/v1\n$nonce".toByteArray(), "LinkOS/key/computer/v1".toByteArray(),
            pa.getEncoded(false), pb.getEncoded(false), mul(unmasked,y).getEncoded(false), scalarBytes(w))
        val element = PairingProtocol.b64(pb.getEncoded(false))
        val proof = PairingProtocol.b64(keys.serverConfirmation)
        keys.serverConfirmation.fill(0)
        val challenge = """{"v":1,"type":"key_challenge","nonce":"$nonce","element":"$element","proof":"$proof"}"""
        return Responder(challenge,nonce,keys.clientConfirmation,keys.encryption)
    }
    class Session internal constructor(private val nonce: String, val finish: String, private val encryption: ByteArray) : AutoCloseable {
        fun open(text: String, now: Long): PairingTarget {
            val f = fields(text)
            require(f.keys == setOf("v", "type", "nonce", "iv", "sealed") && f["v"] == "1" && f["type"] == "key_offer" && f["nonce"] == nonce)
            val iv = PairingProtocol.decode(f.getValue("iv")); require(iv.size == 12)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(encryption, "AES"), GCMParameterSpec(128, iv))
                updateAAD("LinkOS/key/offer/v1\n$nonce\n".toByteArray(Charsets.UTF_8))
            }
            val qr = cipher.doFinal(PairingProtocol.decode(f.getValue("sealed")))
            try { return PairingProtocol.parseQr(BluetoothFrames.text(qr), now) }
            finally { qr.fill(0) }
        }
        override fun close() { encryption.fill(0) }
    }
    internal fun rfcVector(w: BigInteger, x: BigInteger, y: BigInteger): List<ByteArray> {
        val pa = mul(curve.g, x).add(mul(m, w)).normalize()
        val pb = mul(curve.g, y).add(mul(n, w)).normalize()
        val z = mul(pa.subtract(mul(m, w)), y)
        val k = schedule("server".toByteArray(), "client".toByteArray(), pa.getEncoded(false), pb.getEncoded(false), z.getEncoded(false), scalarBytes(w))
        return listOf(k.encryption, k.clientConfirmation, k.serverConfirmation)
    }
}
fun interface PairingKeyResolver {
    suspend fun resolve(key: String, policy: TransportPolicy): PairingTarget
}
