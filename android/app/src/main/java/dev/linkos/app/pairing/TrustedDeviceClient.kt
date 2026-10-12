package dev.linkos.app.pairing

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import dev.linkos.core.*
import kotlinx.coroutines.*
import java.net.*
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** LAN/hotspot routing adapter. No trust storage, identity mutation or Bluetooth scanning. */
internal class TrustedDeviceClient(private val context:Context, private val targets:List<InetSocketAddress>?=null):TrustedDeviceResolver {
    override suspend fun resolve(serverId:String):List<String> = suspendCancellableCoroutine { continuation ->
        val resource=AtomicReference<DatagramSocket?>()
        val job=CoroutineScope(Dispatchers.IO).launch {
            try {
                val socket=DatagramSocket();resource.set(socket)
                if(!continuation.isActive)return@launch
                socket.broadcast=true;socket.soTimeout=150
                val cm=context.getSystemService(ConnectivityManager::class.java)
                // Bind only an actual Wi-Fi network. Hotspot hosting has no Wi-Fi client network;
                // do not bind its discovery to the cellular default network.
                val wifi=cm.allNetworks.firstOrNull {cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true}
                if(targets==null)wifi?.bindSocket(socket)
                val interfaceName=wifi?.let {cm.getLinkProperties(it)?.interfaceName}
                val destinations=targets ?: buildList {
                    add(InetSocketAddress("255.255.255.255",TrustedDiscoveryProtocol.PORT))
                    NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                        .filter {it.isUp && !it.isLoopback && (interfaceName==null || it.name==interfaceName)}
                        .flatMap {it.interfaceAddresses}.mapNotNull {it.broadcast}.distinct().take(8)
                        .forEach {add(InetSocketAddress(it,TrustedDiscoveryProtocol.PORT))}
                }
                val nonce=PairingKeyProtocol.nonce()
                val bytes=TrustedDiscoveryProtocol.probe(serverId,nonce).toByteArray(Charsets.UTF_8)
                val found=linkedSetOf<String>();val deadline=System.nanoTime()+1_200_000_000L;var next=0L
                while(continuation.isActive && System.nanoTime()<deadline && found.size<8) {
                    if(System.nanoTime()>=next){destinations.forEach {runCatching {socket.send(DatagramPacket(bytes,bytes.size,it))}};next=System.nanoTime()+400_000_000L}
                    val packet=DatagramPacket(ByteArray(TrustedDiscoveryProtocol.LIMIT+1),TrustedDiscoveryProtocol.LIMIT+1)
                    try {socket.receive(packet)} catch(_:SocketTimeoutException){continue}
                    if(packet.length>TrustedDiscoveryProtocol.LIMIT || packet.address !is Inet4Address)continue
                    val endpoint=runCatching {TrustedDiscoveryProtocol.endpoint(serverId,nonce,BluetoothFrames.text(packet.data.copyOf(packet.length)),packet.address.hostAddress!!)}.getOrNull()
                    if(endpoint!=null)found.add(endpoint)
                }
                if(continuation.isActive)continuation.resume(found.toList())
            } catch(e:Exception){if(continuation.isActive)continuation.resumeWithException(e)}
            finally {runCatching {resource.getAndSet(null)?.close()}}
        }
        continuation.invokeOnCancellation {runCatching {resource.getAndSet(null)?.close()};job.cancel()}
    }
}
