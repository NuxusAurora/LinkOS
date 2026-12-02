package dev.linkos.app.pairing

import android.bluetooth.BluetoothManager
import android.content.Context
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import java.io.IOException
import java.security.cert.X509Certificate
import java.util.UUID
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class BluetoothClient(private val context:Context) {
    suspend fun open(target:PairingTarget):SecureConnection = suspendCancellableCoroutine { continuation ->
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
        val messages=Channel<SessionFrame>(8)
        val outgoing=Channel<BluetoothFrames.Frame>(8)
        var socket:android.bluetooth.BluetoothSocket?=null
        fun close(error:Throwable?=null) {try{socket?.close()}catch(_:IOException){};messages.close(error);outgoing.close(error);scope.cancel()}
        continuation.invokeOnCancellation {close()}
        scope.launch {
            try {
                val adapter=context.getSystemService(BluetoothManager::class.java).adapter?:throw TransportUnavailableException("手机没有蓝牙适配器")
                if(!adapter.isEnabled) throw TransportUnavailableException("请开启手机蓝牙")
                val address=target.endpoint.removePrefix("bt://").removeSuffix("/linkos")
                // Explicit permission check and SecurityException handling also protect revoked permissions.
                if(context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)!=android.content.pm.PackageManager.PERMISSION_GRANTED) throw TransportUnavailableException("请允许附近设备权限")
                val device=adapter.getRemoteDevice(address)
                val opened=device.createRfcommSocketToServiceRecord(UUID.fromString("4c696e6b-4f53-4001-8001-000000000001"))
                socket=opened
                if(!continuation.isActive) {close();return@launch}
                opened.connect()
                val ssl=SSLContext.getInstance("TLSv1.3").apply {init(null,arrayOf<TrustManager>(PinnedTrust(target.serverId,"")),null)}
                val engine=ssl.createSSLEngine().apply {useClientMode=true;enabledProtocols=arrayOf("TLSv1.3");enabledCipherSuites=arrayOf("TLS_AES_256_GCM_SHA384")}
                engine.sslParameters=engine.sslParameters.apply {applicationProtocols=arrayOf(PairingProtocol.RESUME_OFFER_ALPN,PairingProtocol.MESH_ALPN,PairingProtocol.ROUTE_SWITCH_ALPN,PairingProtocol.CALL_NOTIFICATIONS_ALPN,PairingProtocol.CONTENT_ALPN,PairingProtocol.NAME_SYNC_ALPN)}
                val tls=BluetoothTlsStream(engine,opened.inputStream,opened.outputStream)
                tls.handshake()
                require(engine.session.protocol=="TLSv1.3" && engine.session.cipherSuite=="TLS_AES_256_GCM_SHA384")
                val peer=(engine.session.peerCertificates.first() as X509Certificate).publicKey.encoded
                require(PairingProtocol.fingerprint(peer)==target.serverId)
                val connection=object:SecureConnection {
                    override val resumeOfferV1=engine.applicationProtocol==PairingProtocol.RESUME_OFFER_ALPN
                    override val meshV1=resumeOfferV1 || engine.applicationProtocol==PairingProtocol.MESH_ALPN
                    override val routeSwitchV1=meshV1 || engine.applicationProtocol==PairingProtocol.ROUTE_SWITCH_ALPN
                    override val callNotificationsV1=routeSwitchV1 || engine.applicationProtocol==PairingProtocol.CALL_NOTIFICATIONS_ALPN
                    override val contentV1=callNotificationsV1 || engine.applicationProtocol==PairingProtocol.CONTENT_ALPN
                    override val nameSyncV1=contentV1 || engine.applicationProtocol==PairingProtocol.NAME_SYNC_ALPN
                    override val serverPublicKey get()=peer.copyOf()
                    override suspend fun receive()=(messages.receive() as? SessionFrame.Text)?.value?:error("认证需要文本消息")
                    override suspend fun receiveFrame()=messages.receive()
                    override fun send(text:String) {if(outgoing.trySend(BluetoothFrames.Frame(1,SessionTextLimits.outgoing(text))).isFailure)throw TransportUnavailableException("蓝牙发送队列暂时繁忙")}
                    override fun sendBinary(bytes:ByteArray) {require(bytes.size in TransferProtocol.HEADER+1..BluetoothFrames.BINARY_LIMIT);if(outgoing.trySend(BluetoothFrames.Frame(2,bytes.copyOf())).isFailure)throw TransportUnavailableException("蓝牙发送队列暂时繁忙")}
                    override fun close() {close(null)}
                }
                scope.launch {
                    try {for(frame in outgoing)BluetoothFrames.write(tls.output,frame)}
                    catch(error:Exception) {close(transportFailure(error))}
                }
                scope.launch {while(isActive) {delay(15000);if(outgoing.trySend(BluetoothFrames.Frame(9,byteArrayOf())).isFailure) {close(TransportUnavailableException("蓝牙发送队列暂时繁忙"));break}}}
                if(continuation.isActive)continuation.resume(connection) {_,value,_->value.close()} else {close();return@launch}
                while(isActive) {
                    val frame=BluetoothFrames.read(tls.input)
                    when(frame.opcode) {
                        1 -> messages.send(SessionFrame.Text(BluetoothFrames.text(frame.bytes)))
                        2 -> {require(frame.bytes.size>TransferProtocol.HEADER);messages.send(SessionFrame.Binary(frame.bytes))}
                        9 -> if(outgoing.trySend(BluetoothFrames.Frame(10,frame.bytes)).isFailure)throw TransportUnavailableException("蓝牙发送队列暂时繁忙")
                        8 -> {
                            val code=if(frame.bytes.size>=2) ((frame.bytes[0].toInt() and 255) shl 8) or (frame.bytes[1].toInt() and 255) else 1000
                            if(code in setOf(1002,1003,1007,1008,1009,1010)) throw SessionProtocolException("电脑拒绝了会话协议")
                            throw IOException("蓝牙连接已关闭")
                        }
                    }
                }
            } catch(error:Exception) {val failure=transportFailure(error);if(continuation.isActive)continuation.resumeWithException(failure);close(failure)}
        }
    }
}
