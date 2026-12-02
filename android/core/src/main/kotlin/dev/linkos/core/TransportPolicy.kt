package dev.linkos.core

import java.io.IOException

/** Availability permits another pinned route; authentication failures never do. */
class TransportUnavailableException(message: String, cause: Throwable? = null) : IOException(message, cause)
class SessionAuthenticationException(message: String, cause: Throwable? = null) : Exception(message, cause)
class SessionProtocolException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class TransportPolicy(val wifi: Boolean = true, val bluetooth: Boolean = true, val usb:Boolean=false) {
    fun allows(endpoint: String) = when(UsbTransport.kind(endpoint)){2->usb;1->bluetooth;else->wifi}
    fun candidates(target: PairingTarget): List<PairingTarget> {
        if (target.endpoint == PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE) {
            return if (bluetooth && target.token.isNotEmpty() && target.alternateEndpoint.isEmpty()) listOf(target) else emptyList()
        }
        if (target.alternateEndpoint == PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE) {
            require(target.token.isNotEmpty() && target.endpoint.startsWith("wss://"))
            return listOf(target.endpoint, target.alternateEndpoint).filter(::allows)
                .map { target.copy(endpoint = it, alternateEndpoint = "") }
        }
        val addresses = endpoints(target.endpoint, target.alternateEndpoint)
        return addresses.filter(::allows).map { address -> target.copy(endpoint = address, alternateEndpoint = addresses.firstOrNull { it != address } ?: "") }
    }

    companion object {
        /** New locations replace only the matching transport, never the peer identity. */
        fun endpoints(vararg addresses: String): List<String> = addresses.filter { it.isNotEmpty() }
            .onEach(PairingProtocol::validateEndpoint)
            .associateBy { UsbTransport.kind(it) }.toSortedMap().values.toList()
    }
}
