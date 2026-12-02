package dev.linkos.core

/**
 * Binds a completed handshake to the locally trusted identity. The owning
 * session gives decoded frames to the existing business consent handlers.
 */
internal class MeshControlSession private constructor(
    private val peer: TrustedComputer,
    private val trustedPeer: (String) -> TrustedComputer?,
    private val channel: MeshCrypto.Channel
) {
    val sessionId get() = channel.sessionId

    class Pending internal constructor(
        private val peer: TrustedComputer,
        private val trustedPeer: (String) -> TrustedComputer?,
        private val handshake: MeshCrypto.Initiator
    ) {
        val hello get() = handshake.hello

        fun finish(answer: MeshCrypto.Handshake): MeshControlSession {
            check(trustedPeer(peer.deviceId)?.publicKey == peer.publicKey)
            val key = PairingProtocol.publicKey(peer.publicKey)
            return MeshControlSession(peer, trustedPeer, handshake.finish(key, answer))
        }
    }

    data class Accepted(val answer: MeshCrypto.Handshake, val session: MeshControlSession)

    companion object {
        const val OPEN = "mesh_open_android"
        const val READY_ANDROID = "mesh_ready_android"
        const val READY_DESKTOP = "mesh_ready_desktop"
        const val CLOSE = "mesh_close"
        const val HEARTBEAT = "mesh_heartbeat"
        const val OPEN_GROUP = "mesh_open_group"
        const val READY_GROUP = "mesh_ready_group"
        const val OPEN_AUDIO = "linkos.mesh.audio.open.v1"
        const val READY_AUDIO = "linkos.mesh.audio.ready.v1"
        private val lifecycle = setOf(OPEN, READY_ANDROID, READY_DESKTOP, CLOSE, HEARTBEAT, OPEN_GROUP, READY_GROUP, OPEN_AUDIO, READY_AUDIO)

        fun initiate(
            local: String, destination: String, trustedPeer: (String) -> TrustedComputer?,
            sign: (ByteArray) -> ByteArray
        ): Pending {
            val peer = requireNotNull(trustedPeer(destination))
            require(peer.deviceId == destination && PairingProtocol.fingerprint(PairingProtocol.decode(peer.publicKey)) == destination)
            return Pending(peer, trustedPeer, MeshCrypto.initiate(local, destination, sign))
        }

        fun accept(
            local: String, origin: String, hello: MeshCrypto.Handshake,
            trustedPeer: (String) -> TrustedComputer?, sign: (ByteArray) -> ByteArray
        ): Accepted {
            val peer = requireNotNull(trustedPeer(origin))
            val key = PairingProtocol.publicKey(peer.publicKey)
            require(peer.deviceId == origin && PairingProtocol.fingerprint(key.encoded) == origin)
            val accepted = MeshCrypto.accept(local, key, hello, sign)
            return Accepted(accepted.answer, MeshControlSession(peer, trustedPeer, accepted.channel))
        }
    }

    fun sealGroup(bytes:ByteArray):ByteArray {
        require(isStillTrusted())
        return channel.seal(bytes,32_778)
    }
    fun openGroup(origin:String,record:ByteArray):ByteArray {
        require(origin==peer.deviceId && isStillTrusted())
        return channel.open(record,32_778)
    }

    fun seal(text: String): ByteArray {
        require(isStillTrusted())
        checkControl(text)
        return channel.seal(SessionTextLimits.outgoing(text))
    }

    fun open(origin: String, record: ByteArray): SessionFrame.Text {
        require(origin == peer.deviceId && isStillTrusted())
        val text = BluetoothFrames.text(channel.open(record))
        checkControl(text)
        return SessionFrame.Text(text)
    }

    private fun isStillTrusted(): Boolean = trustedPeer(peer.deviceId)?.publicKey == peer.publicKey

    private fun checkControl(text: String) {
        if (text in lifecycle) return
        val frame = SessionFrame.Text(text)
        when {
            ClipboardProtocol.handles(frame) -> ClipboardProtocol.parse(text)
            NotificationProtocol.handles(frame) -> NotificationProtocol.parse(text)
            ChatProtocol.handles(frame) -> ChatProtocol.parse(text)
            else -> error("不支持的中继业务消息")
        }
    }
}
