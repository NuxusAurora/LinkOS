package dev.linkos.app.pairing

import dev.linkos.core.PairingKeyProtocol
import dev.linkos.core.PairingProtocol
import dev.linkos.core.PairingState
import java.net.SocketAddress

/** Confined to the UDP receive loop. Retransmissions reuse a challenge and its attempt. */
internal class PeerCodeDiscovery {
    private var invitation = ""
    private var attempts = 0
    private val challenges = mutableMapOf<Pair<SocketAddress,String>, PairingKeyProtocol.Responder>()

    fun reply(source: SocketAddress, text: String, fields: Map<String,String>, state: PairingState): String? {
        if (invitation != state.pairingQr) {
            challenges.values.forEach { it.close() }
            challenges.clear()
            attempts = 0
            invitation = state.pairingQr
        }
        if (state.peerCode.isEmpty() || invitation.isEmpty()) return null
        val expires = PairingProtocol.fields(invitation)["expires"]?.toLongOrNull() ?: return null
        if (System.currentTimeMillis()/1000 >= expires || fields["v"] != "1") return null
        val nonce = fields["nonce"] ?: return null
        if (PairingProtocol.decode(nonce).size != 32) return null
        val key = source to nonce
        return when (fields["type"]) {
            "key_probe" -> if (attempts < 5 && fields.size == 3) """{"v":1,"type":"key_available","nonce":"$nonce"}""" else null
            "key_start" -> challenges[key]?.challenge ?: if (attempts < 5) {
                attempts++
                PairingKeyProtocol.respond(state.peerCode,text).also { challenges[key] = it }.challenge
            } else null
            "key_finish" -> challenges[key]?.offer(text,invitation)
            else -> null
        }
    }
}
