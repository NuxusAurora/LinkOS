package dev.linkos.core

import java.io.IOException

/** Availability permits another pinned route; authentication failures never do. */
class TransportUnavailableException(message: String, cause: Throwable? = null) : IOException(message, cause)
class SessionAuthenticationException(message: String, cause: Throwable? = null) : Exception(message, cause)
class SessionProtocolException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class TransportPolicy(val wifi: Boolean = true, val bluetooth: Boolean = true) {
    fun allows(endpoint: String) = if (endpoint.startsWith("bt://")) bluetooth else wifi
    fun candidates(target: PairingTarget): List<PairingTarget> {
        val addresses = endpoints(target.endpoint, target.alternateEndpoint)
        return addresses.filter(::allows).map { address -> target.copy(endpoint = address, alternateEndpoint = addresses.firstOrNull { it != address } ?: "") }
    }

    companion object {
        /** New locations replace only the matching transport, never the peer identity. */
        fun endpoints(vararg addresses: String): List<String> = addresses.filter { it.isNotEmpty() }
            .onEach(PairingProtocol::validateEndpoint)
            .associateBy { it.startsWith("bt://") }.toSortedMap().values.toList()
    }
}
