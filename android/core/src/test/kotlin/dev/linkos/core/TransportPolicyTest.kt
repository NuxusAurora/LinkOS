package dev.linkos.core

import org.junit.Assert.*
import org.junit.Test

class TransportPolicyTest {
    private val wifi = "wss://192.168.1.2:53317/linkos"
    private val bt = "bt://02:12:34:56:78:9A/linkos"
    @Test fun allSwitchCombinationsAndWifiPriority() {
        val target = PairingTarget("PC", "a".repeat(64), bt, alternateEndpoint = wifi)
        assertEquals(listOf(wifi,bt), TransportPolicy().candidates(target).map { it.endpoint })
        assertEquals(listOf(wifi), TransportPolicy(true,false).candidates(target).map { it.endpoint })
        assertEquals(listOf(bt), TransportPolicy(false,true).candidates(target).map { it.endpoint })
        assertTrue(TransportPolicy(false,false).candidates(target).isEmpty())
    }
    @Test fun updatingWifiKeepsBluetoothAndChangingBluetoothKeepsWifi() {
        val newWifi = "wss://192.168.1.3:53317/linkos"
        assertEquals(listOf(newWifi,bt), TransportPolicy.endpoints(wifi,bt,newWifi))
        assertThrows(Exception::class.java) { TransportPolicy.endpoints(wifi,"bt://00:00:00:00:00:00/linkos") }
    }
}
