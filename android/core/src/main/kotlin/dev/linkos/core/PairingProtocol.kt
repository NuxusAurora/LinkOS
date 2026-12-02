package dev.linkos.core

import com.google.gson.Gson
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.google.gson.Strictness
import java.io.StringReader
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

data class PairingTarget(val name: String, val serverId: String, val endpoint: String, val token: String = "", val expires: Long = 0, val alternateEndpoint: String = "")
data class AuthMessage(val v: Int = 1, val mode: String, val public_key: String, val name: String, val token: String, val signature: String = "")

object PairingProtocol {
    const val NAME_SYNC_ALPN="linkos-name-sync-v1"
    const val CONTENT_ALPN="linkos-content-v1"
    const val CALL_NOTIFICATIONS_ALPN="linkos-call-notifications-v1"
    const val RESUME_OFFER_ALPN = "linkos-mesh-resume-offer-v1"
    const val ANDROID_RESUME_OFFER_ALPN = "linkos-android-mesh-resume-offer-v1"
    const val MESH_ALPN = "linkos-mesh-v1"
    const val ANDROID_MESH_ALPN = "linkos-android-mesh-v1"
    const val ROUTE_SWITCH_ALPN="linkos-route-switch-v1"
    const val ANDROID_PEER_BLUETOOTH_ALPN = "linkos-android-peer-bt-v1"
    const val ANDROID_PEER_BLUETOOTH_INVITE = "bt://bonded/linkos-peer"
    private val bluetoothEndpoint = Regex("bt://([0-9A-F]{2}(?::[0-9A-F]{2}){5})/linkos(?:-peer)?")

    fun isAndroidPeerBluetooth(endpoint: String) =
        endpoint.endsWith("/linkos-peer") && bluetoothEndpoint.matches(endpoint)
    fun isName(text:String)=runCatching {
        val value=com.google.gson.JsonParser.parseString(text).asJsonObject.get("type")
        value?.isJsonPrimitive==true && value.asJsonPrimitive.isString && value.asString=="device_name"
    }.getOrDefault(false)
    fun encodeName(name:String):String {
        require(validName(name))
        return gson.toJson(mapOf("v" to 1,"type" to "device_name","name" to name))
    }
    fun parseName(text:String):String {
        val f=fields(text)
        require(f.keys==setOf("v","type","name") && f["v"]=="1" && f["type"]=="device_name")
        return f.getValue("name").also {require(validName(it))}
    }
    private val gson = Gson()
    fun b64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
    fun decode(value: String): ByteArray {
        val bytes = Base64.getDecoder().decode(value)
        require(b64(bytes) == value) { "非法 Base64" }
        return bytes
    }
    fun fingerprint(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    fun validName(name: String) = name.isNotBlank() && name.toByteArray().size <= 64 && name.none { Character.isISOControl(it) }
    fun validId(id: String) = id.matches(Regex("[0-9a-f]{64}"))
    fun validateEndpoint(endpoint: String) {
        if(endpoint.startsWith("usb://")){require(UsbTransport.isUsb(endpoint)){"USB 地址无效"};return}
        if(endpoint.startsWith("bt://")){
            val m=bluetoothEndpoint.matchEntire(endpoint)?:error("蓝牙地址无效")
            val bytes=m.groupValues[1].split(':').map {it.toInt(16)};require(bytes.any {it!=0} && bytes[0] and 1==0);return
        }
        val match = Regex("wss://([0-9]+\\.[0-9]+\\.[0-9]+\\.[0-9]+):([0-9]+)/linkos").matchEntire(endpoint) ?: error("需要 wss://IPv4:端口/linkos 地址")
        val ip = match.groupValues[1].split('.').map { require(it == "0" || !it.startsWith('0')); it.toInt() }
        require(ip.all { it in 0..255 } && ip[0] !in 224..239 && ip != listOf(0,0,0,0) && ip != listOf(255,255,255,255) && !(ip[0] == 169 && ip[1] == 254)) { "无效 IPv4 地址" }
        require(match.groupValues[2].toInt() in 1..65535) { "无效端口" }
    }
    // Flat, bounded JSON only. Reject duplicates before a map can overwrite them.
    fun fields(text: String): Map<String, String> {
        require(text.toByteArray().size <= 4096) { "消息过大" }
        val result = mutableMapOf<String, String>()
        JsonReader(StringReader(text)).use { reader ->
            reader.strictness = Strictness.STRICT
            reader.beginObject()
            while (reader.hasNext()) {
                val key = reader.nextName()
                require(!result.containsKey(key)) { "重复字段" }
                val type = reader.peek()
                require(type == JsonToken.STRING || type == JsonToken.NUMBER) { "字段类型无效" }
                require(if (key == "v" || key == "expires") type == JsonToken.NUMBER else type == JsonToken.STRING) { "字段类型无效" }
                result[key] = reader.nextString()
            }
            reader.endObject(); require(reader.peek() == JsonToken.END_DOCUMENT)
        }
        return result.toMap()
    }
    fun parseQr(text: String, now: Long): PairingTarget {
        val f = fields(text)
        val required = setOf("v","name","server_id","endpoint","token","expires")
        require((f.keys == required || f.keys == required + "alternate_endpoint") && f["v"] == "1") { "不支持的绑定二维码" }
        val t = PairingTarget(f.getValue("name"), f.getValue("server_id"), f.getValue("endpoint"), f.getValue("token"), f.getValue("expires").toLong(), f["alternate_endpoint"] ?: "")
        require(validName(t.name) && validId(t.serverId) && decode(t.token).size == 32) { "无效绑定二维码" }
        if (t.endpoint == ANDROID_PEER_BLUETOOTH_INVITE) {
            require("alternate_endpoint" !in f)
        } else {
            validateEndpoint(t.endpoint)
        }
        if ("alternate_endpoint" in f) {
            if (t.alternateEndpoint == ANDROID_PEER_BLUETOOTH_INVITE) require(t.endpoint.startsWith("wss://")) else validateEndpoint(t.alternateEndpoint)
            require(UsbTransport.kind(t.endpoint) != UsbTransport.kind(t.alternateEndpoint)) { "备用地址必须使用另一种通道" }
        }
        require(t.expires > now && t.expires <= now + 120) { "二维码已过期或时间不一致，请在电脑重新生成" }
        return t
    }
    fun validateTarget(t: PairingTarget, now: Long) {
        require(validName(t.name) && validId(t.serverId) && decode(t.token).size == 32)
        validateEndpoint(t.endpoint)
        if(t.alternateEndpoint.isNotEmpty()) {
            if (t.alternateEndpoint == ANDROID_PEER_BLUETOOTH_INVITE) require(t.endpoint.startsWith("wss://")) else validateEndpoint(t.alternateEndpoint)
            require(UsbTransport.kind(t.endpoint) != UsbTransport.kind(t.alternateEndpoint))
        }
        require(t.expires > now && t.expires <= now + 120) { "绑定凭据已过期" }
    }
    fun transcript(serverId: String, challenge: String, auth: AuthMessage) =
        "LinkOS/auth/v1\n$serverId\n$challenge\n${auth.mode}\n${auth.public_key}\n${b64(auth.name.toByteArray(Charsets.UTF_8))}\n${auth.token}\n".toByteArray(Charsets.UTF_8)
    fun encode(auth: AuthMessage): String = gson.toJson(auth)
    fun publicKey(encoded: String): ECPublicKey {
        val der = decode(encoded)
        require(der.size == 91)
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(der)) as ECPublicKey
        require(key.params.curve.field.fieldSize == 256)
        return key
    }
    fun verify(serverId: String, challenge: String, auth: AuthMessage, allowMesh: Boolean = false): Boolean = runCatching {
        require(auth.v == 1 && validName(auth.name))
        require((auth.mode == "pair" && decode(auth.token).size == 32) || ((auth.mode == "resume" || allowMesh && auth.mode == "mesh_resume") && auth.token.isEmpty()))
        Signature.getInstance("SHA256withECDSA").run { initVerify(publicKey(auth.public_key)); update(transcript(serverId, challenge, auth)); verify(decode(auth.signature)) }
    }.getOrDefault(false)
}
