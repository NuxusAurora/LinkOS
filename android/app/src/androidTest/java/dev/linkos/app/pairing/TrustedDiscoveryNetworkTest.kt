package dev.linkos.app.pairing

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrustedDiscoveryNetworkTest {
    @Test fun vpnWithWifiTransportCannotOwnLocalDiscovery() {
        assertFalse("WIFI|VPN cannot own local discovery",physicalWifiTransport(wifi=true,vpn=true))
        assertTrue(physicalWifiTransport(wifi=true,vpn=false))
        assertFalse(physicalWifiTransport(wifi=false,vpn=false))
        assertFalse(physicalWifiTransport(wifi=false,vpn=true))
    }
    @Test fun simultaneousStaAndHotspotKeepBothPhysicalInterfaces() {
        assertEquals(listOf("wlan0","wlan1"),discoveryInterfaceNames(listOf("tun0","wlan0","wlan1","rmnet_data0","lo"),"wlan0"))
    }
    @Test fun hotspotWithoutClientNetworkExcludesCellularVpnAndLoopback() {
        assertEquals(listOf("wlan1"),discoveryInterfaceNames(listOf("tun0","wlan1","rmnet_data0","lo"),null))
    }
    @Test fun actualPlatformPlanExcludesVpnAndBindsLocalIpv4() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val cm=context.getSystemService(ConnectivityManager::class.java)
        val routes=trustedDiscoveryRoutes(context)
        assertTrue("Dedicated B emulator must expose a physical Wi-Fi route",routes.isNotEmpty())
        assertTrue(routes.size<=8)
        routes.forEach {route ->
            assertNotNull(route.localAddress)
            assertFalse(route.localAddress!!.isLoopbackAddress)
            assertTrue(route.destinations.all {it.port==53318})
            route.network?.let {network ->
                val caps=cm.getNetworkCapabilities(network)!!
                assertTrue(caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))
                assertFalse(caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))
            }
        }
    }
    @Test fun actualUdpRejectsWrongIdentityAndCancellationFinishes() = runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val id="a".repeat(64)
        DatagramSocket(0,InetAddress.getByName("127.0.0.1")).use {server ->
            server.soTimeout=3000
            val responder=async(Dispatchers.IO) {
                val packet=DatagramPacket(ByteArray(513),513);server.receive(packet)
                val query=JSONObject(String(packet.data,0,packet.length,Charsets.UTF_8))
                val nonce=query.getString("nonce")
                for(replyId in listOf("b".repeat(64),id)) {
                    val reply="""{"v":1,"type":"trusted_offer","server_id":"$replyId","nonce":"$nonce","port":53317}""".toByteArray()
                    server.send(DatagramPacket(reply,reply.size,packet.socketAddress))
                }
            }
            val resolver=TrustedDeviceClient(context,listOf(InetSocketAddress("127.0.0.1",server.localPort)))
            assertEquals(listOf("wss://127.0.0.1:53317/linkos"),withTimeout(2500){resolver.resolve(id)})
            responder.await()
            val pending=launch {resolver.resolve(id)}
            delay(25);withTimeout(1000){pending.cancelAndJoin()}
        }
    }
}
