package dev.linkos.app.pairing

import android.content.Context
import dev.linkos.core.*
import kotlinx.coroutines.*
import java.net.*
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** LAN/hotspot routing adapter. No trust storage, identity mutation or Bluetooth scanning. */
internal class TrustedDeviceClient(private val context:Context, private val targets:List<InetSocketAddress>?=null):TrustedDeviceResolver {
    override suspend fun resolve(serverId:String):List<String> = suspendCancellableCoroutine { continuation ->
        val resources=CopyOnWriteArrayList<DatagramSocket>()
        val job=CoroutineScope(Dispatchers.IO).launch {
            try {
                val routes=targets?.let {listOf(TrustedDiscoveryRoute(null,null,it))} ?: trustedDiscoveryRoutes(context)
                val sockets=routes.mapNotNull {route ->
                    val socket=DatagramSocket(null);resources.add(socket)
                    if(!continuation.isActive){socket.close();return@mapNotNull null}
                    runCatching {
                        // WIFI|VPN would force LAN queries through tun0. STA uses its physical
                        // Network; an AP without a client Network uses its own local IPv4.
                        route.network?.bindSocket(socket)
                        socket.bind(InetSocketAddress(route.localAddress,0))
                        socket.broadcast=true;socket.soTimeout=50
                        socket to route.destinations
                    }.getOrElse {socket.close();null}
                }.toMutableList()
                val nonce=PairingKeyProtocol.nonce()
                val bytes=TrustedDiscoveryProtocol.probe(serverId,nonce).toByteArray(Charsets.UTF_8)
                val found=linkedSetOf<String>();val deadline=System.nanoTime()+1_200_000_000L;var next=0L
                while(continuation.isActive && System.nanoTime()<deadline && found.size<8 && sockets.isNotEmpty()) {
                    if(System.nanoTime()>=next){
                        sockets.forEach {(socket,destinations) -> destinations.forEach {runCatching {socket.send(DatagramPacket(bytes,bytes.size,it))}}}
                        next=System.nanoTime()+400_000_000L
                    }
                    for((socket,_) in sockets.toList()) {
                        if(!continuation.isActive || System.nanoTime()>=deadline || found.size>=8)break
                        val packet=DatagramPacket(ByteArray(TrustedDiscoveryProtocol.LIMIT+1),TrustedDiscoveryProtocol.LIMIT+1)
                        try {socket.receive(packet)} catch(_:SocketTimeoutException){continue} catch(_:SocketException){
                            socket.close();sockets.removeAll {it.first===socket};continue
                        }
                        if(packet.length>TrustedDiscoveryProtocol.LIMIT || packet.address !is Inet4Address)continue
                        val endpoint=runCatching {TrustedDiscoveryProtocol.endpoint(serverId,nonce,BluetoothFrames.text(packet.data.copyOf(packet.length)),packet.address.hostAddress!!)}.getOrNull()
                        if(endpoint!=null)found.add(endpoint)
                    }
                }
                if(continuation.isActive)continuation.resume(found.toList())
            } catch(e:Exception){if(continuation.isActive)continuation.resumeWithException(e)}
            finally {resources.forEach {runCatching {it.close()}};resources.clear()}
        }
        continuation.invokeOnCancellation {resources.forEach {runCatching {it.close()}};job.cancel()}
    }
}
