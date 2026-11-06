package dev.linkos.core
import org.junit.Assert.*
import org.junit.Test

class UsbTransportTest {
    @Test fun usbHasOneBoundedDestinationAndKeepsPinnedTls() {
        assertEquals("wss://127.0.0.1:53319/linkos",UsbTransport.websocket(UsbTransport.ENDPOINT))
        for(endpoint in listOf("usb://192.168.1.2:53319/linkos","usb://localhost:53319/linkos","usb://127.0.0.1:53320/linkos","usb://127.0.0.1:53319/linkos/media","usb://127.0.0.1:53319/linkos?x=1"))assertTrue(runCatching{PairingProtocol.validateEndpoint(endpoint)}.isFailure)
        assertFalse(TransportPolicy(false,false).allows(UsbTransport.ENDPOINT))
        assertTrue(TransportPolicy(false,false,true).allows(UsbTransport.ENDPOINT))
    }
    @Test fun usbPolicyIsIndependentAndPreservesRadioAddressKinds() {
        val wifi="wss://192.168.1.2:53317/linkos";val bt="bt://02:12:34:56:78:9A/linkos"
        assertEquals(listOf(wifi,bt,UsbTransport.ENDPOINT),TransportPolicy.endpoints(UsbTransport.ENDPOINT,wifi,bt))
        val target=PairingTarget("PC","a".repeat(64),UsbTransport.ENDPOINT,alternateEndpoint=wifi)
        assertEquals(listOf(UsbTransport.ENDPOINT),TransportPolicy(false,false,true).candidates(target).map{it.endpoint})
        assertEquals(listOf(wifi),TransportPolicy(true,false,false).candidates(target).map{it.endpoint})
    }
}
