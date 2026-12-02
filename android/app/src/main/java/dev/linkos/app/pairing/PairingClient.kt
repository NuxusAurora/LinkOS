package dev.linkos.app.pairing

import dev.linkos.core.*
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import okhttp3.*
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.*
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class PairingClient(private val app: android.content.Context? = null, private val onFailure:(Throwable,Boolean)->Unit={_,_->},private val socketFactory:javax.net.SocketFactory?=null) : PairingTransport {
    override suspend fun open(target: PairingTarget): SecureConnection {
        val invitation = target.endpoint == PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE
        if (invitation) {
            require(target.token.isNotEmpty() && target.alternateEndpoint.isEmpty())
        } else {
            PairingProtocol.validateEndpoint(target.endpoint)
        }
        if (invitation || PairingProtocol.isAndroidPeerBluetooth(target.endpoint)) {
            return AndroidPeerBluetoothClient(requireNotNull(app) { "蓝牙需要应用上下文" }).open(target)
        }
        if (target.endpoint.startsWith("bt://")) return BluetoothClient(requireNotNull(app) { "蓝牙需要应用上下文" }).open(target)
        return openWifi(target)
    }
    suspend fun openVideo(target: PairingTarget): ScreenVideoConnection = openWifi(target, true) as ScreenVideoConnection
    suspend fun openMirrorAudio(target:PairingTarget):ScreenVideoConnection=openWifi(target,true,true) as ScreenVideoConnection
    private suspend fun openWifi(target: PairingTarget, video: Boolean = false, mirrorAudio:Boolean=false): SecureConnection = suspendCancellableCoroutine { continuation ->
        PairingProtocol.validateEndpoint(target.endpoint)
        val endpoint=UsbTransport.websocket(target.endpoint)
        val trust = PinnedTrust(target.serverId, java.net.URI(endpoint).host)
        val context = SSLContext.getInstance("TLSv1.3").apply { init(null, arrayOf<TrustManager>(trust), null) }
        val client = OkHttpClient.Builder()
            .apply {this@PairingClient.socketFactory?.let {socketFactory(it)}}
            .sslSocketFactory(context.socketFactory, trust)
            // Keep OkHttp's default hostname verifier: the numeric address must match an IP SAN.
            .connectionSpecs(listOf(ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS).tlsVersions(TlsVersion.TLS_1_3).cipherSuites(CipherSuite.TLS_AES_256_GCM_SHA384).build()))
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            .connectTimeout(10, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).pingInterval(if(video)5 else 15, TimeUnit.SECONDS).build()
        val messages = SessionInbox(8)
        val locallyClosing=AtomicBoolean(false)
        var peer = ByteArray(0)
        fun release() { client.dispatcher.executorService.shutdown(); client.connectionPool.evictAll() }
        val request=Request.Builder().url(endpoint + if(video) "/media" else "")
        if(!video)request.header("X-LinkOS-File-Resume",if(app?.getSharedPreferences("linkos-chat",0)?.getBoolean("file-resume",false)==true)"1" else "supported")
        if(!video)request.header("X-LinkOS-Mesh","1").header(TransferProtocol.RESUME_OFFER_HEADER,"1")
        if(!video)request.header("X-LinkOS-Reverse-Desktop-HD","1").header("X-LinkOS-Desktop-Toolbar","1").header("X-LinkOS-Speed","1")
        if(!video){request.header("X-LinkOS-Reverse-Desktop","1");request.header("X-LinkOS-Route-Switch","1");request.header("X-LinkOS-Optional-Modules","1");request.header("X-LinkOS-Games","1");request.header("X-LinkOS-Android-Peer","1");request.header("X-LinkOS-Peer-Notifications","1");request.header("X-LinkOS-Experience","1");request.header("X-LinkOS-Name-Sync","1");request.header("X-LinkOS-Mirror","1");request.header("X-LinkOS-Content","1");request.header("X-LinkOS-Call-Notifications","1");request.header("X-LinkOS-Transfer-Window","1");request.header("X-LinkOS-Transfer-Stream","1")}
        if(mirrorAudio)request.header("X-LinkOS-Mirror-Audio","1")
        val socket = client.newWebSocket(request.build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                try {
                    val handshake = response.handshake ?: error("没有 TLS 握手")
                    require(handshake.tlsVersion == TlsVersion.TLS_1_3 && handshake.cipherSuite == CipherSuite.TLS_AES_256_GCM_SHA384)
                    val certificates=handshake.peerCertificates.map {it as X509Certificate}
                    peer = if(certificates.size==2)PeerTlsCertificate.identity(certificates,target.serverId) else certificates.first().publicKey.encoded
                    require(PairingProtocol.fingerprint(peer) == target.serverId)
                    val connection = object : ScreenVideoConnection {
                        override val reverseDesktopV1=!video && response.header("X-LinkOS-Reverse-Desktop")=="1" && response.header("X-LinkOS-Android-Peer")!="1"
                        override val reverseDesktopToolbar=reverseDesktopV1 && response.header("X-LinkOS-Desktop-Toolbar")=="1"
                        override val reverseDesktopHdV1=reverseDesktopV1 && response.header("X-LinkOS-Reverse-Desktop-HD")=="1"
                        override val routeSwitchV1=!video && response.header("X-LinkOS-Route-Switch")=="1"
                        override val resumeFilesV1=!video && response.header("X-LinkOS-File-Resume")=="1"
                        override val resumeOfferV1=!video && response.header(TransferProtocol.RESUME_OFFER_HEADER)=="1"
                        override val speedV1=!video && response.header("X-LinkOS-Speed")=="1"
                        override val gamesV1=!video && response.header("X-LinkOS-Games")=="1"
                        override val optionalModulesV1=!video && response.header("X-LinkOS-Optional-Modules")=="1"
                        override val meshV1=!video && response.header("X-LinkOS-Mesh")=="1"
                        override val androidPeerV1=!video && response.header("X-LinkOS-Android-Peer")=="1"
                        override val peerNotificationsV1=androidPeerV1 && response.header("X-LinkOS-Peer-Notifications")=="1"
                        override val mirrorV1=!video && response.header("X-LinkOS-Mirror")=="1"
                        override val contentV1 = !video && response.header("X-LinkOS-Content")=="1"
                        override val transferWindowV1 = !video && response.header("X-LinkOS-Transfer-Window")=="1"
                        override val transferStreamV1 = !video && response.header("X-LinkOS-Transfer-Stream")=="1"
                        override val nameSyncV1 = !video && response.header("X-LinkOS-Name-Sync")=="1"
                        override val experienceV1 = !video && response.header("X-LinkOS-Experience")=="1"
                        override val callNotificationsV1 = !video && response.header("X-LinkOS-Call-Notifications")=="1"
                        override val queuedBytes get() = webSocket.queueSize()
                        override val serverPublicKey get() = peer.copyOf()
                        override suspend fun receive() = (messages.receive() as? SessionFrame.Text)?.value ?: error("认证需要文本消息")
                        override suspend fun receiveFrame() = messages.receive()
                        override suspend fun flush() {withTimeout(1_000){while(webSocket.queueSize()>0)delay(5)}}
                        override fun send(text: String) { require(text.toByteArray().size <= (if(video)24576 else 4096)); if(!webSocket.send(text))throw TransportUnavailableException("发送通道暂时不可用") }
                        // Frame-specific lower bounds belong to each protocol decoder (audio can be 32 bytes).
                        override fun sendBinary(bytes:ByteArray) {require(bytes.size in 1..TransferProtocol.HEADER+TransferProtocol.CHUNK);if(!webSocket.send(okio.ByteString.of(*bytes)))throw TransportUnavailableException("二进制发送通道暂时不可用")}
                        override fun close() { locallyClosing.set(true); webSocket.cancel(); messages.close(); release() }
                    }
                    if (continuation.isActive) continuation.resume(connection) { _, value, _ -> value.close() } else connection.close()
                } catch (error: Exception) { locallyClosing.set(true); webSocket.cancel(); if (continuation.isActive) continuation.resumeWithException(SessionAuthenticationException("TLS 身份校验失败", error)); release() }
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (text.toByteArray().size > 4096) { locallyClosing.set(true); messages.close(SessionProtocolException("会话消息超过限制")); webSocket.cancel();return }
                try {messages.put(SessionFrame.Text(text))}catch(_:Exception){webSocket.cancel()}
            }
            override fun onMessage(webSocket: WebSocket, bytes: okio.ByteString) {
                if(bytes.size !in 1..TransferProtocol.HEADER+TransferProtocol.CHUNK) {locallyClosing.set(true); messages.close(SessionProtocolException("文件消息超过限制"));webSocket.cancel();return}
                try {messages.put(SessionFrame.Binary(bytes.toByteArray()))}catch(_:Exception){webSocket.cancel()}
            }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                messages.close(if(code in setOf(1002,1003,1007,1008,1009,1010)) SessionProtocolException("电脑拒绝了会话协议") else TransportUnavailableException("通道已关闭"))
                webSocket.close(code, null)
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { messages.close(TransportUnavailableException("通道已关闭")); release() }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                runCatching { onFailure(t,locallyClosing.get()) }
                val error = transportFailure(t)
                messages.close(error); if (continuation.isActive) continuation.resumeWithException(error); release()
            }
        })
        continuation.invokeOnCancellation { locallyClosing.set(true); socket.cancel(); messages.close(); release() }
    }
}

internal class PinnedTrust(
    private val expected: String,
    private val expectedHost: String,
    private val androidPeerBluetooth: Boolean = false,
) : X509TrustManager {
    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) { throw CertificateException("不支持客户端证书") }
    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        if (androidPeerBluetooth || (expectedHost.isNotEmpty() && chain?.size == 2)) {
            try {PeerTlsCertificate.identity(requireNotNull(chain).toList(),expected);return}
            catch(error:Exception){throw CertificateException("安卓接收端身份链无效",error)}
        }
        if (chain == null || chain.size != 1) throw CertificateException("需要固定身份的自签证书")
        val cert = chain[0]
        cert.checkValidity()
        if (PairingProtocol.fingerprint(cert.publicKey.encoded) != expected) throw CertificateException("电脑身份已变化")
        PairingProtocol.publicKey(PairingProtocol.b64(cert.publicKey.encoded))
        cert.verify(cert.publicKey)
    }
    // Android/OkHttp use this reflected overload to clean a validated chain.
    // Without it, the fallback cleaner has no public CA anchors for our pinned self-signed identity.
    @androidx.annotation.Keep
    @Throws(CertificateException::class)
    fun checkServerTrusted(chain: Array<X509Certificate>, authType: String, host: String?): List<X509Certificate> {
        // Conscrypt passes null for the hostless Bluetooth SSLEngine; Wi-Fi still requires its exact host.
        if ((host ?: "") != expectedHost) throw CertificateException("连接地址发生变化")
        checkServerTrusted(chain, authType)
        return chain.toList()
    }
}
