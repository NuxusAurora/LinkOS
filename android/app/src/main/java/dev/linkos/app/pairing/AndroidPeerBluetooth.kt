package dev.linkos.app.pairing

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.Closeable
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.security.cert.X509Certificate
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TLS_VERSION = "TLSv1.3"
private const val TLS_SUITE = "TLS_AES_256_GCM_SHA384"

private fun serviceId(peerId: String) =
    UUID.nameUUIDFromBytes("LinkOS/android-peer/v1/$peerId".toByteArray(Charsets.UTF_8))

private fun peerEndpoint(address: String) = "bt://$address/linkos-peer".also(PairingProtocol::validateEndpoint)

private fun Context.bluetoothAdapter(): BluetoothAdapter {
    if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
        throw TransportUnavailableException("请允许 LinkOS 使用附近设备")
    }
    return getSystemService(BluetoothManager::class.java)?.adapter
        ?: throw TransportUnavailableException("此设备没有可用的蓝牙适配器")
}

@SuppressLint("MissingPermission")
internal class AndroidPeerBluetoothClient(private val context: Context) {
    suspend fun open(target: PairingTarget): SecureConnection {
        val adapter = context.bluetoothAdapter()
        if (!adapter.isEnabled) throw TransportUnavailableException("请开启两台设备的蓝牙")
        val bonded = adapter.bondedDevices
        if (target.endpoint != PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE) {
            val device = bonded.firstOrNull { peerEndpoint(it.address) == target.endpoint }
                ?: throw TransportUnavailableException("请先在系统设置中配对两台设备")
            return dial(target.serverId, device)
        }
        if (bonded.isEmpty()) throw TransportUnavailableException("请先在系统设置中配对两台设备")

        // A normal Android app has no local adapter MAC to put in the QR. Try only
        // system-bonded devices, and return only a socket whose TLS pin matches the QR.
        var selected: SecureConnection? = null
        try {
            return coroutineScope {
                val results = Channel<SecureConnection>(1, onUndeliveredElement = { it.close() })
                val slots = Semaphore(2)
                val attempts = bonded.sortedBy { it.address }.take(8).map { device ->
                    launch {
                        try {
                            slots.withPermit {
                                var pending: SecureConnection? = null
                                try {
                                    withTimeoutOrNull(7_500) {
                                        val connection = dial(target.serverId, device)
                                        pending = connection
                                        if (results.trySend(connection).isSuccess) pending = null
                                    }
                                } finally {
                                    pending?.close()
                                }
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            // Other bonded devices cannot establish this invitation's pinned connection.
                        }
                    }
                }
                val done = launch { attempts.joinAll(); results.close() }
                try {
                    (results.receiveCatching().getOrNull()
                        ?: throw TransportUnavailableException("找不到扫码设备，请确认系统蓝牙已配对且对端二维码仍在显示"))
                        .also { selected = it }
                } finally {
                    attempts.forEach { it.cancel() }
                    done.cancel()
                    results.cancel()
                }
            }
        } catch (error: Exception) {
            selected?.close()
            throw error
        }
    }

    private suspend fun dial(peerId: String, device: BluetoothDevice): SecureConnection =
        suspendCancellableCoroutine { continuation ->
            val pending = AtomicReference<BluetoothSocket?>()
            val endpoint = peerEndpoint(device.address)
            val task = CoroutineScope(Dispatchers.IO).launch {
                try {
                    val socket = device.createRfcommSocketToServiceRecord(serviceId(peerId))
                    pending.set(socket)
                    if (!continuation.isActive) return@launch
                    socket.connect()
                    val session = AndroidPeerBluetoothSession.openClient(
                        peerId, endpoint, socket.inputStream, socket.outputStream, socket
                    )
                    pending.set(null)
                    continuation.resume(session) { _, undelivered, _ -> undelivered.close() }
                } catch (error: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(transportFailure(error))
                } finally {
                    runCatching { pending.getAndSet(null)?.close() }
                }
            }
            continuation.invokeOnCancellation {
                runCatching { pending.getAndSet(null)?.close() }
                task.cancel()
            }
        }
}

/** Owns RFCOMM listeners and their sockets. PairingController owns tickets, trust and session selection. */
@SuppressLint("MissingPermission")
internal class AndroidPeerBluetoothListener(
    private val context: Context,
    private val controller: PairingController,
    private val identity: PhoneKey,
    private val scope: CoroutineScope,
) {
    private var monitor: Job? = null
    private var accept: Job? = null
    private var listener: BluetoothServerSocket? = null
    private var certificateAt = 0L
    private val sockets = mutableSetOf<BluetoothSocket>()

    fun active(value: Boolean) {
        if (!value) {
            monitor?.cancel()
            monitor = null
            stopListening()
        } else if (monitor == null) {
            monitor = scope.launch {
                while (isActive) {
                    try {
                        val state = controller.state.value
                        val adapter = withContext(Dispatchers.IO) {
                            if (!state.loaded) null else context.bluetoothAdapter()
                                .takeIf { it.isEnabled && it.bondedDevices.isNotEmpty() }
                        }
                        if (adapter == null) stopListening()
                        else if (accept?.isActive != true || System.nanoTime() - certificateAt >= 43_200_000_000_000L) {
                            startListening(adapter, state.devices.isNotEmpty())
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        stopListening()
                    }
                    delay(2_000)
                }
            }
        }
    }

    private suspend fun startListening(adapter: BluetoothAdapter, trusted: Boolean) {
        stopListening()
        val provisional = AtomicReference<BluetoothServerSocket?>()
        try {
            val (server, tls) = withContext(Dispatchers.IO) {
                val id = PairingProtocol.fingerprint(identity.publicKey(trusted))
                val tls = identity.tls(emptyList(), trusted)
                val server = adapter.listenUsingRfcommWithServiceRecord("LinkOS", serviceId(id))
                provisional.set(server)
                server to tls
            }
            currentCoroutineContext().ensureActive()
            listener = server
            certificateAt = System.nanoTime()
            provisional.set(null)
            controller.bluetoothListening(true)
            accept = scope.launch(Dispatchers.IO) {
                val slots = Semaphore(8)
                var window = System.nanoTime()
                var attempts = 0
                try {
                    while (isActive) {
                        val socket = server.accept()
                        if (System.nanoTime() - window >= 60_000_000_000L) {
                            window = System.nanoTime()
                            attempts = 0
                        }
                        val registered = synchronized(sockets) {
                            if (!isActive || ++attempts > 20 || !slots.tryAcquire()) false
                            else { sockets.add(socket); true }
                        }
                        if (!registered) {
                            socket.close()
                            continue
                        }
                        launch {
                            try {
                                val remote = socket.remoteDevice
                                if (remote.bondState == BluetoothDevice.BOND_BONDED) {
                                    AndroidPeerBluetoothSession.serve(
                                        tls, peerEndpoint(remote.address), socket.inputStream, socket.outputStream, socket, controller
                                    )
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                // Failed handshakes never reach the trust owner.
                            }
                        }.invokeOnCompletion {
                            synchronized(sockets) { sockets.remove(socket) }
                            runCatching { socket.close() }
                            slots.release()
                        }
                    }
                } catch (_: java.io.IOException) {
                    // An active owner recreates a stopped platform listener on the next poll.
                } catch (_: SecurityException) {
                    // Permission can be revoked while blocked in accept.
                }
            }
        } finally {
            runCatching { provisional.getAndSet(null)?.close() }
        }
    }

    private fun stopListening() {
        controller.bluetoothListening(false)
        accept?.cancel()
        accept = null
        runCatching { listener?.close() }
        listener = null
        synchronized(sockets) { sockets.toList() }.forEach { runCatching { it.close() } }
    }
}

/** TLS and framing shared by the two Android RFCOMM roles. The socket stays cancellable by closing it. */
internal class AndroidPeerBluetoothSession private constructor(
    private val tls: BluetoothTlsStream,
    private val socket: Closeable,
    private val server: Boolean,
    override val observedEndpoint: String,
    override val serverPublicKey: ByteArray,
    override val meshV1: Boolean,
    override val resumeOfferV1: Boolean,
) : SecureConnection {
    override val androidPeerV1 = true
    override val nameSyncV1 = true
    override val contentV1 = true
    override val peerNotificationsV1 = true
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inbox = SessionInbox(8)
    private val outgoing = Channel<BluetoothFrames.Frame>(8)
    private val pending = AtomicInteger()
    private val lastFrame = AtomicLong(System.nanoTime())

    private val reader = scope.launch(start = CoroutineStart.LAZY) {
        try {
            while (isActive) {
                val frame = if (server) PeerWebSocket.read(tls.input).let { BluetoothFrames.Frame(it.opcode, it.bytes) }
                    else BluetoothFrames.read(tls.input)
                lastFrame.set(System.nanoTime())
                when (frame.opcode) {
                    1 -> inbox.put(SessionFrame.Text(BluetoothFrames.text(frame.bytes)))
                    2 -> inbox.put(SessionFrame.Binary(frame.bytes))
                    8 -> throw EOFException("蓝牙连接已关闭")
                    9 -> enqueue(10, frame.bytes)
                }
            }
        } catch (error: Exception) {
            closeWith(error)
        }
    }

    private fun start() {
        reader.start()
        scope.launch {
            try {
                for (frame in outgoing) {
                    if (server) PeerWebSocket.write(tls.output, PeerWebSocket.Frame(frame.opcode, frame.bytes))
                    else BluetoothFrames.write(tls.output, frame)
                    pending.decrementAndGet()
                }
            } catch (error: Exception) {
                closeWith(error)
            }
        }
        scope.launch {
            try {
                while (isActive) {
                    delay(15_000)
                    if (System.nanoTime() - lastFrame.get() >= 45_000_000_000L) {
                        throw EOFException("蓝牙对端未响应")
                    }
                    enqueue(9, byteArrayOf())
                }
            } catch (error: Exception) {
                closeWith(error)
            }
        }
    }

    private fun enqueue(opcode: Int, bytes: ByteArray) {
        pending.incrementAndGet()
        if (outgoing.trySend(BluetoothFrames.Frame(opcode, bytes)).isFailure) {
            pending.decrementAndGet()
            val error = TransportUnavailableException("蓝牙发送队列暂时繁忙")
            closeWith(error)
            throw error
        }
    }

    override suspend fun receive() = (receiveFrame() as? SessionFrame.Text)?.value ?: error("认证需要文本消息")
    override suspend fun receiveFrame() = inbox.receive()
    override fun send(text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        require(bytes.size <= 4096)
        enqueue(1, bytes)
    }
    override fun sendBinary(bytes: ByteArray) {
        require(bytes.size in TransferProtocol.HEADER + 1..BluetoothFrames.BINARY_LIMIT)
        enqueue(2, bytes.copyOf())
    }
    override suspend fun flush() = withTimeout(1_000) {
        while (pending.get() > 0) delay(1)
    }
    override fun close() = closeWith(null)

    private fun closeWith(error: Exception?) {
        inbox.close(error?.let(::transportFailure))
        outgoing.cancel()
        scope.cancel()
        runCatching { socket.close() }
    }

    companion object {
        private val supportedAlpn = arrayOf(PairingProtocol.ANDROID_RESUME_OFFER_ALPN,
            PairingProtocol.ANDROID_MESH_ALPN, PairingProtocol.ANDROID_PEER_BLUETOOTH_ALPN)

        private fun stream(engine: SSLEngine, server: Boolean, input: InputStream, output: OutputStream): Pair<BluetoothTlsStream, String> {
            engine.useClientMode = !server
            engine.enabledProtocols = arrayOf(TLS_VERSION)
            engine.enabledCipherSuites = arrayOf(TLS_SUITE)
            engine.sslParameters = engine.sslParameters.apply {
                applicationProtocols = supportedAlpn
            }
            val tls = BluetoothTlsStream(engine, input, output)
            tls.handshake()
            if (engine.session.protocol != TLS_VERSION || engine.session.cipherSuite != TLS_SUITE ||
                engine.applicationProtocol !in supportedAlpn) {
                throw SessionAuthenticationException("安卓蓝牙 TLS 协商失败")
            }
            return tls to engine.applicationProtocol
        }

        fun openClient(
            peerId: String, endpoint: String, input: InputStream, output: OutputStream, socket: Closeable,
        ): SecureConnection {
            val context = SSLContext.getInstance(TLS_VERSION).apply {
                init(null, arrayOf(PinnedTrust(peerId, "", androidPeerBluetooth = true)), null)
            }
            val engine = context.createSSLEngine()
            val (tls, protocol) = stream(engine, false, input, output)
            val key = PeerTlsCertificate.identity(engine.session.peerCertificates.map { it as X509Certificate }, peerId)
            return AndroidPeerBluetoothSession(tls, socket, false, endpoint, key,
                protocol != PairingProtocol.ANDROID_PEER_BLUETOOTH_ALPN, protocol == PairingProtocol.ANDROID_RESUME_OFFER_ALPN).also { it.start() }
        }

        suspend fun serve(
            context: SSLContext, endpoint: String, input: InputStream, output: OutputStream,
            socket: Closeable, controller: PairingController,
        ) = coroutineScope {
            // RFCOMM has no SO_TIMEOUT. Closing the socket unblocks a stalled handshake.
            val timeout = launch { delay(15_000); runCatching { socket.close() } }
            val (tls, protocol) = try { stream(context.createSSLEngine(), true, input, output) } finally { timeout.cancel() }
            val connection = AndroidPeerBluetoothSession(tls, socket, true, endpoint, byteArrayOf(),
                protocol != PairingProtocol.ANDROID_PEER_BLUETOOTH_ALPN, protocol == PairingProtocol.ANDROID_RESUME_OFFER_ALPN)
            try {
                connection.start()
                val owner = withContext(Dispatchers.Main.immediate) {
                    controller.incomingBluetooth(connection, endpoint)
                }
                try { owner.join() } finally { owner.cancel() }
            } finally {
                connection.close()
            }
        }
    }
}
