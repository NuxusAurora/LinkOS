package dev.linkos.core

/** Per-endpoint subscriptions on the authenticated group channel. All mutations run on main. */
internal class GroupClipboard(
    private val enabled: () -> Boolean,
    private val write: (String) -> Unit,
    private val changed: () -> Unit,
    private val status: (String) -> Unit,
    private val now: () -> Long
) {
    private class Link(val socket: SecureConnection, val files: TransferController, var since: Long) {
        var remote = false
        var subscribedAt=Long.MAX_VALUE
        var count = 0
        val received = linkedMapOf<String, String>()
        val pending = linkedMapOf<String, Long>()
    }

    private val links = mutableMapOf<String, Link>()
    // Transfer workers validate the exact receipt subscription again before publishing media.
    @Volatile private var leases = emptyMap<String, Any>()
    fun hasPeer(peer:String?)=peer!=null && links.containsKey(peer)
    val connected get() = links.isNotEmpty()
    val ready get() = leases.isNotEmpty()

    private fun refresh(peer: String) {
        val active = links[peer]?.remote == true && enabled()
        if(active && peer !in leases)links[peer]?.subscribedAt=now()
        leases = if (active) leases + (peer to (leases[peer] ?: Any())) else leases - peer
        changed()
    }

    fun mediaLease(peer: String): (() -> Boolean)? {
        val lease = leases[peer] ?: return null
        return { leases[peer] === lease }
    }

    fun mediaTargets(skip: String?, copiedAt:Long): List<Pair<TransferController, () -> Boolean>> =
        links.mapNotNull { (peer, link) ->
            if (peer == skip || !link.socket.contentV1 || copiedAt<link.subscribedAt) null
            else mediaLease(peer)?.let { link.files to it }
        }

    private fun mode() = ClipboardProtocol.encode(ClipboardControl(type = "clipboard_mode",
        enabled = if (enabled()) "on" else "off"))

    fun advertise() {
        for ((peer, link) in links.toMap()) {
            refresh(peer)
            if (!enabled()) { link.received.clear(); link.pending.clear() }
            runCatching { link.socket.send(mode()) }.onFailure { link.socket.close() }
        }
    }

    fun send(id: String, encoded: String, skip: String?, copiedAt:Long): Boolean {
        var sent = false
        for ((peer, link) in links) {
            if (peer == skip || peer !in leases || copiedAt<link.subscribedAt || link.pending.size >= 20) continue
            if (runCatching { link.socket.send(encoded) }.isSuccess) {
                link.pending[id] = now()
                sent = true
            }
        }
        return sent
    }

    fun expire() {
        var expired = false
        for (link in links.values) {
            expired = link.pending.entries.removeAll { now() - it.value >= 10_000 } || expired
        }
        if (expired) status("部分设备未确认同步")
    }

    fun session(peer: String, files: TransferController): SessionExtension = object : SessionExtension {
        private var current: Link? = null

        override fun connected(target: PairingTarget, connection: SecureConnection) {
            require(target.serverId == peer)
            val link = Link(connection, files, now())
            current = link
            links[peer] = link
            refresh(peer)
            connection.send(mode())
        }

        override fun disconnected(connection: SecureConnection) {
            val link = current ?: return
            if (link.socket !== connection || links[peer] !== link) return
            links.remove(peer)
            current = null
            refresh(peer)
        }

        override suspend fun frame(frame: SessionFrame) {
            val link = current ?: return
            if (links[peer] !== link) return
            val timestamp = now()
            if (timestamp - link.since >= 1000) { link.since = timestamp; link.count = 0 }
            require(++link.count <= 20) { "组网剪贴板消息过于频繁" }
            val c = ClipboardProtocol.parse((frame as SessionFrame.Text).value)
            when (c.type) {
                "clipboard_mode" -> {
                    if (link.remote != (c.enabled == "on")) {
                        link.remote = c.enabled == "on"
                        link.pending.clear()
                        link.received.clear()
                        refresh(peer)
                    }
                }
                "clipboard" -> {
                    require(c.kind == "text") { "组网仅支持普通文本" }
                    val id = requireNotNull(c.id)
                    val text = requireNotNull(c.text)
                    val digest = java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
                    val old = link.received[id]
                    require(old == null || old == digest) { "组网剪贴板标识冲突" }
                    val result = when {
                        peer !in leases -> "disabled"
                        old != null -> "applied"
                        runCatching { write(text) }.isFailure -> "failed"
                        else -> {
                            link.received[id] = digest
                            if (link.received.size > 64) link.received.remove(link.received.keys.first())
                            status("已收到组网剪贴板")
                            "applied"
                        }
                    }
                    link.socket.send(ClipboardProtocol.encode(ClipboardControl(type="clipboard_ack", id=id, status=result)))
                }
                "clipboard_ack" -> if (link.pending.remove(c.id) != null) {
                    status(if (c.status == "applied") "已同步到组网设备" else "部分设备未能同步")
                }
                else -> error("组网会话只交换本机开关状态")
            }
        }
    }
}
