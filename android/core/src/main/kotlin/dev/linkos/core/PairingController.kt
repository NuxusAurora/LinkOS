package dev.linkos.core

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TrustedComputer(val deviceId: String, val deviceName: String, val publicKey: String, val endpoint: String, val lastSeen: Long)
interface ComputerStore { suspend fun list(): List<TrustedComputer>; suspend fun save(device: TrustedComputer); suspend fun remove(id: String) }
interface PhoneIdentity { fun publicKey(requireExisting: Boolean): ByteArray; fun sign(bytes: ByteArray): ByteArray }
sealed interface SessionFrame { data class Text(val value:String):SessionFrame; data class Binary(val value:ByteArray):SessionFrame }
interface SecureConnection {
    val serverPublicKey: ByteArray; suspend fun receive(): String; fun send(text: String); fun close()
    suspend fun receiveFrame():SessionFrame = SessionFrame.Text(receive())
    fun sendBinary(bytes:ByteArray) {error("此连接不支持文件传输")}
}
interface SessionExtension {
    fun connected(target:PairingTarget,connection:SecureConnection)
    suspend fun frame(frame:SessionFrame)
    fun disconnected(connection:SecureConnection)
    fun removed(peerId:String) {}
}
interface PairingTransport { suspend fun open(target: PairingTarget): SecureConnection }
data class PairingState(val devices: List<TrustedComputer> = emptyList(), val connectedId: String? = null, val busy: Boolean = false, val loaded: Boolean = false, val message: String = "正在读取可信设备…")

class PairingController(private val store: ComputerStore, private val identity: PhoneIdentity, private val transport: PairingTransport, private val scope: CoroutineScope, private val cryptoDispatcher: CoroutineDispatcher = Dispatchers.IO, private val extension:SessionExtension? = null, private val now: () -> Long = { System.currentTimeMillis()/1000 }) {
    private val mutable = MutableStateFlow(PairingState())
    val state = mutable.asStateFlow()
    private var generation = 0
    private var job: Job? = null
    private var connection: SecureConnection? = null
    private var revoked: CompletableDeferred<Unit>? = null
    private var removing = false
    init { scope.launch { try { mutable.value = PairingState(devices = checkedDevices(), loaded = true, message = "扫码绑定电脑，或选择已绑定设备连接") } catch (_: Exception) { mutable.value = PairingState(message = "信任数据库无法读取；已停止连接，请保留数据后处理") } } }
    private suspend fun checkedDevices(): List<TrustedComputer> = store.list().also { devices ->
        require(devices.size <= 64 && devices.map { it.deviceId }.distinct().size == devices.size)
        devices.forEach { d ->
            require(PairingProtocol.validName(d.deviceName))
            require(PairingProtocol.fingerprint(PairingProtocol.publicKey(d.publicKey).encoded) == d.deviceId)
            PairingProtocol.validateEndpoint(d.endpoint)
        }
    }.toList()
    fun pair(qr: String) {
        if (!state.value.loaded || removing) return
        try { connect(PairingProtocol.parseQr(qr, now())) } catch (_: Exception) { message("二维码无效或已过期，请在电脑重新生成") }
    }
    fun resume(device: TrustedComputer, address: String = device.endpoint) {
        if (!state.value.loaded || removing) return
        try { PairingProtocol.validateEndpoint(address); connect(PairingTarget(device.deviceName, device.deviceId, address)) }
        catch (_: Exception) { message("地址无效，请输入 wss://局域网IPv4:53317/linkos 或选择已配对电脑的蓝牙地址") }
    }
    private fun connect(target: PairingTarget) {
        disconnect()
        val current = generation
        mutable.value = state.value.copy(busy = true, message = "正在验证电脑身份…")
        job = scope.launch {
            var opened: SecureConnection? = null
            try {
                val devices = checkedDevices()
                val key = withContext(cryptoDispatcher) { identity.publicKey(devices.isNotEmpty()) }
                val socket = withTimeout(15_000) { transport.open(target) }; opened = socket; connection = socket
                // Transport guarantees certificate validation; enforce identity again at the domain boundary.
                require(PairingProtocol.fingerprint(socket.serverPublicKey) == target.serverId) { "电脑身份不匹配" }
                withTimeout(15_000) {
                    val challenge = PairingProtocol.fields(socket.receive())
                    require(challenge.keys == setOf("v","type","server_id","challenge") && challenge["v"] == "1" && challenge["type"] == "challenge" && challenge["server_id"] == target.serverId)
                    val nonce = challenge.getValue("challenge"); require(PairingProtocol.decode(nonce).size == 32)
                    if (target.token.isNotEmpty()) require(target.expires > now()) { "二维码已过期" }
                    val auth = AuthMessage(mode = if (target.token.isEmpty()) "resume" else "pair", public_key = PairingProtocol.b64(key), name = "我的手机", token = target.token)
                    val signature = withContext(cryptoDispatcher) { identity.sign(PairingProtocol.transcript(target.serverId, nonce, auth)) }
                    socket.send(PairingProtocol.encode(auth.copy(signature = PairingProtocol.b64(signature))))
                    val ready = PairingProtocol.fields(socket.receive())
                    require(ready.keys == setOf("v","type","server_id","session_id") && ready["v"] == "1" && ready["type"] == "ready" && ready["server_id"] == target.serverId)
                    require(PairingProtocol.decode(ready.getValue("session_id")).size == 32)
                }
                // Keep the saved Wi-Fi address when a trusted peer is temporarily reached over Bluetooth.
                val savedEndpoint=if(target.endpoint.startsWith("bt://") && target.token.isEmpty()) devices.find {it.deviceId==target.serverId}?.endpoint?:target.endpoint else target.endpoint
                store.save(TrustedComputer(target.serverId, target.name, PairingProtocol.b64(socket.serverPublicKey), savedEndpoint, now()))
                val saved = checkedDevices()
                ensureActive()
                extension?.connected(target,socket)
                mutable.value = state.value.copy(devices = saved, connectedId = target.serverId, busy = false, message = "已建立安全会话 · TLS 1.3 · "+if(target.endpoint.startsWith("bt://"))"仅蓝牙" else "Wi-Fi")
                while (true) {
                    val message = socket.receiveFrame()
                    if (message is SessionFrame.Text && message.value == "{\"type\":\"revoked\"}") { revoked?.complete(Unit); break }
                    if(extension!=null) extension.frame(message) else error("不支持的会话消息")
                }
            } catch (_: TimeoutCancellationException) {
                if (generation == current) message("连接或身份验证超时，请检查电脑服务与网络")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (generation == current) message("连接已结束或验证失败。请检查电脑服务、网络、二维码有效期及是否已解绑")
            } finally {
                opened?.let { extension?.disconnected(it) }
                opened?.close()
                if (generation == current) { connection = null; mutable.value = state.value.copy(connectedId = null, busy = false) }
            }
        }
    }
    fun disconnect() {
        connection?.let { extension?.disconnected(it) }
        generation++; job?.cancel(); job = null; connection?.close(); connection = null
        mutable.value = state.value.copy(connectedId = null, busy = false, message = "安全会话已断开；可信记录已保留")
    }
    fun remove(id: String) {
        if (!state.value.loaded || removing) return
        removing = true
        scope.launch {
            var remote = false
            try {
                val socket = if (state.value.connectedId == id) connection else null
                if (socket != null) {
                    val ack = CompletableDeferred<Unit>(); revoked = ack
                    try { socket.send("{\"type\":\"revoke\"}"); withTimeout(3000) { ack.await() }; remote = true }
                    catch (e: CancellationException) { if (e !is TimeoutCancellationException) throw e }
                    catch (_: Exception) { /* Local removal still proceeds. */ }
                }
                if (state.value.connectedId == id || socket != null) disconnect()
                store.remove(id)
                extension?.removed(id)
                mutable.value = state.value.copy(devices = checkedDevices(), message = if (remote) "双方已解除绑定" else "本机已移除；请同时在电脑端移除此手机")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { disconnect(); message("无法删除可信记录；会话已关闭，请检查存储") }
            finally { revoked = null; removing = false }
        }
    }
    fun message(text: String) { mutable.value = state.value.copy(message = text) }
}
