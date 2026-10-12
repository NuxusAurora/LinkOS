package dev.linkos.app.pairing
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dev.linkos.core.TrustedDiscoveryProtocol
import java.net.*

internal fun physicalWifiTransport(wifi:Boolean,vpn:Boolean):Boolean = wifi && !vpn

internal fun discoveryInterfaceNames(available:List<String>,clientInterface:String?):List<String> =
    available.filter {it==clientInterface || it.matches(Regex("(?:wlan|swlan|wifi|softap|ap)[0-9]+"))}

/** One physical egress. Hotspot interfaces need not have a ConnectivityManager client Network. */
internal data class TrustedDiscoveryRoute(val localAddress:Inet4Address?,val network:Network?,val destinations:List<InetSocketAddress>)

internal fun trustedDiscoveryRoutes(context:Context):List<TrustedDiscoveryRoute> {
    val cm=context.getSystemService(ConnectivityManager::class.java)
    val networks=cm.allNetworks.filter {network ->
        val caps=cm.getNetworkCapabilities(network)
        physicalWifiTransport(caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true,caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN)==true)
    }.mapNotNull {network -> cm.getLinkProperties(network)?.interfaceName?.let {it to network}}.toMap()
    val interfaces=NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().filter {it.isUp && !it.isLoopback}
    val names=networks.keys + discoveryInterfaceNames(interfaces.map {it.name},null)
    return interfaces.filter {it.name in names}.flatMap {iface ->
        iface.interfaceAddresses.mapNotNull {address ->
            val local=address.address as? Inet4Address ?: return@mapNotNull null
            if(local.isLoopbackAddress || local.isAnyLocalAddress)return@mapNotNull null
            val destinations=listOfNotNull(address.broadcast,InetAddress.getByName("255.255.255.255")).distinct()
                .map {InetSocketAddress(it,TrustedDiscoveryProtocol.PORT)}
            TrustedDiscoveryRoute(local,networks[iface.name],destinations)
        }
    }.take(8)
}
