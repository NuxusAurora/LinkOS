package dev.linkos.app.pairing

import android.content.Context
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Semaphore
import java.net.*
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.*

/** Owns LAN sockets only. The core owner authenticates and selects the sole business session. */
class AndroidPeerListener(
    private val context:Context,private val controller:PairingController,private val identity:PhoneKey,
    private val scope:CoroutineScope,
    private val routes:()->List<String> = {trustedDiscoveryRoutes(context).mapNotNull {it.localAddress?.hostAddress}},
    private val discoveryEnabled:Boolean=true,private val onFailure:(Throwable)->Unit={}
) {
    private var enabled=false
    private var monitor:Job?=null
    private var accept:Job?=null
    private var discovery:Job?=null
    private var server:SSLServerSocket?=null
    private var udp:DatagramSocket?=null
    private val sockets=ConcurrentHashMap.newKeySet<SSLSocket>()
    private var host=""
    private var certificateAt=0L
    private val slots=Semaphore(8)
    fun networkChanged(){if(enabled){active(false);active(true)}}
    fun active(value:Boolean) {
        if(enabled==value)return
        enabled=value
        if(!value){monitor?.cancel();monitor=null;stop();return}
        monitor=scope.launch {
            while(isActive && enabled) {
                try {
                    // Never create a replacement key before trust has loaded successfully.
                    val next=if(controller.state.value.loaded)withContext(Dispatchers.IO){routes().firstOrNull().orEmpty()} else ""
                    if(next!=host || (server==null && next.isNotEmpty()) || System.nanoTime()-certificateAt>43_200_000_000_000L) {
                        stop()
                        if(next.isNotEmpty())start(next)
                    }
                } catch(e:CancellationException){throw e} catch(error:Exception){runCatching {onFailure(error)};stop()}
                delay(3_000)
            }
        }
    }
    private suspend fun start(address:String) {
        val trusted=controller.state.value.devices.isNotEmpty()
        val provisional=java.util.concurrent.atomic.AtomicReference<SSLServerSocket?>()
        val listener=try {
            val opened=withContext(Dispatchers.IO) {
                val tls=identity.tls(listOf(address),trusted)
                (tls.serverSocketFactory.createServerSocket() as SSLServerSocket).also {provisional.set(it)}.apply {
                    reuseAddress=true;enabledProtocols=arrayOf("TLSv1.3");enabledCipherSuites=arrayOf("TLS_AES_256_GCM_SHA384")
                    bind(InetSocketAddress(address,53317),2)
                }
            }
            currentCoroutineContext().ensureActive()
            if(!enabled)return
            server=opened;provisional.set(null);opened
        } finally {runCatching {provisional.getAndSet(null)?.close()}}
        host=address;certificateAt=System.nanoTime()
        controller.listening("wss://$address:53317/linkos")
        accept=scope.launch(Dispatchers.IO) {
            var window=System.nanoTime();var attempts=0
            try {while(isActive) {
                val socket=listener.accept() as SSLSocket
                if(System.nanoTime()-window>60_000_000_000L){window=System.nanoTime();attempts=0}
                if(++attempts>20 || !slots.tryAcquire()){socket.close();continue}
                sockets.add(socket)
                launch {try {serve(socket)} catch(e:CancellationException){throw e} catch(error:Exception){runCatching {onFailure(error)}}}
                    .invokeOnCompletion {sockets.remove(socket);runCatching {socket.close()};slots.release()}
            }} catch(e:CancellationException){throw e} catch(_:Exception){}
        }
        if(discoveryEnabled)startDiscovery(PairingProtocol.fingerprint(withContext(Dispatchers.IO){identity.publicKey(true)}))
    }
    private suspend fun serve(socket:SSLSocket)=coroutineScope {
        socket.soTimeout=15_000;socket.enabledProtocols=arrayOf("TLSv1.3");socket.enabledCipherSuites=arrayOf("TLS_AES_256_GCM_SHA384")
        socket.startHandshake()
        require(socket.session.protocol=="TLSv1.3" && socket.session.cipherSuite=="TLS_AES_256_GCM_SHA384")
        val input=socket.inputStream;val output=socket.outputStream
        val capabilities=PeerWebSocket.upgrade(input,output,context.getSharedPreferences("linkos-chat",0).getBoolean("file-resume",false))
        val inbox=SessionInbox(8)
        val outgoing=Channel<PeerWebSocket.Frame>(8)
        val pending=java.util.concurrent.atomic.AtomicInteger()
        val raw=object:SecureConnection {
            override val androidPeerV1=true
            override val meshV1=capabilities.mesh
            override val resumeFilesV1=capabilities.resumeFiles
            override val resumeOfferV1=capabilities.resumeOffer
            override val peerNotificationsV1=capabilities.notifications
            override val nameSyncV1=capabilities.names
            override val contentV1=capabilities.content
            override val serverPublicKey=ByteArray(0)
            override suspend fun receive()=(inbox.receive() as? SessionFrame.Text)?.value ?: error("认证需要文本消息")
            override suspend fun receiveFrame()=inbox.receive()
            private fun enqueue(opcode:Int,bytes:ByteArray) {
                pending.incrementAndGet()
                if(outgoing.trySend(PeerWebSocket.Frame(opcode,bytes)).isFailure){pending.decrementAndGet();close();throw TransportUnavailableException("发送队列已满")}
            }
            override suspend fun flush(){withTimeout(1_000){while(pending.get()>0)delay(1)}}
            override fun send(text:String){val bytes=text.toByteArray();require(bytes.size<=4096);enqueue(1,bytes)}
            override fun sendBinary(bytes:ByteArray){require(bytes.size in 1..TransferProtocol.HEADER+TransferProtocol.CHUNK);enqueue(2,bytes.copyOf())}
            override fun close() {
                inbox.close()
                outgoing.cancel()
            }
        }
        val writer = launch {
            try {
                for (frame in outgoing) {
                    PeerWebSocket.write(output, frame)
                    pending.decrementAndGet()
                }
            } finally {
                // Closing can be requested from Main (e.g. revoke). Keep TLS
                // I/O on the socket owner, and explicitly end the WebSocket.
                raw.close()
                runCatching { PeerWebSocket.write(output, PeerWebSocket.Frame(8, byteArrayOf(3, -24))) }
                runCatching { socket.close() }
            }
        }
        var owner:Job?=null
        try {
            owner=withContext(Dispatchers.Main.immediate){controller.incoming(raw,socket.inetAddress.hostAddress!!)}
            socket.soTimeout=45_000
            while(isActive) {
                val frame=PeerWebSocket.read(input)
                when(frame.opcode) {
                    1->inbox.put(SessionFrame.Text(BluetoothFrames.text(frame.bytes)))
                    2->inbox.put(SessionFrame.Binary(frame.bytes))
                    8->break
                    9->{pending.incrementAndGet();if(outgoing.trySend(PeerWebSocket.Frame(10,frame.bytes)).isFailure){pending.decrementAndGet();break}}
                }
            }
        } finally {raw.close();owner?.cancel();writer.cancel()}
    }
    private fun startDiscovery(id:String) {
        discovery=scope.launch(Dispatchers.IO) {
            val socket=DatagramSocket(null)
            try {
                socket.reuseAddress=true;socket.bind(InetSocketAddress(TrustedDiscoveryProtocol.PORT));udp=socket
                val codes = PeerCodeDiscovery()
                var window=System.nanoTime();var count=0
                while(isActive) {
                    val packet=DatagramPacket(ByteArray(PairingKeyProtocol.LIMIT+1),PairingKeyProtocol.LIMIT+1);socket.receive(packet)
                    if(System.nanoTime()-window>1_000_000_000L){window=System.nanoTime();count=0}
                    if(++count>16 || packet.length>PairingKeyProtocol.LIMIT || packet.address !is Inet4Address)continue
                    val response=runCatching {
                        val text = BluetoothFrames.text(packet.data.copyOf(packet.length))
                        val fields=PairingProtocol.fields(text)
                        if (fields["type"]?.startsWith("key_") == true) {
                            val invitation = controller.state.value
                            val reply = codes.reply(packet.socketAddress, text, fields, invitation) ?: return@runCatching null
                            if (controller.state.value.pairingQr != invitation.pairingQr) return@runCatching null
                            return@runCatching reply.toByteArray()
                        }
                        require(fields.keys==setOf("v","type","server_id","nonce") && fields["v"]=="1" && fields["type"]=="trusted_probe" && fields["server_id"]==id)
                        val nonce=fields.getValue("nonce");require(PairingProtocol.decode(nonce).size==32)
                        """{"v":1,"type":"trusted_offer","server_id":"$id","nonce":"$nonce","port":53317}""".toByteArray()
                    }.getOrNull()?:continue
                    // Public routing hint only; the client pins identity over TLS before any data.
                    socket.send(DatagramPacket(response,response.size,packet.socketAddress))
                }
            } catch(e:CancellationException){throw e} catch(_:Exception){} finally {socket.close();if(udp===socket)udp=null}
        }
    }
    private fun stop() {
        controller.listening("");host=""
        runCatching {server?.close()};server=null
        runCatching {udp?.close()};udp=null
        sockets.forEach {runCatching {it.close()}}
        accept?.cancel();accept=null;discovery?.cancel();discovery=null
    }
}
