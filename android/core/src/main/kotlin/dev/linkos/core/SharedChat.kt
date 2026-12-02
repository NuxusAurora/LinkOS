package dev.linkos.core

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.TimeUnit

data class SharedChatMessage(
    val id: String,
    val sender: String?,
    val text: String,
    val delivery: Map<String, String> = emptyMap(),
    val sentAt: Long
)

data class SharedChatState(
    val members: Set<String> = emptySet(),
    val online: Set<String> = emptySet(),
    val messages: List<SharedChatMessage> = emptyList()
)

/** A device shares only with explicitly selected, mutually trusted peers. Main dispatcher only. */
class SharedChat(private val scope: CoroutineScope) {
    private class Link(val socket: SecureConnection, var at: Long, var count: Int = 0)
    private val mutable = MutableStateFlow(SharedChatState())
    val state = mutable.asStateFlow()
    private val links = mutableMapOf<String, Link>()

    fun select(devices: Set<String>) {
        require(devices.size <= 8 && devices.all(PairingProtocol::validId))
        links.keys.filter { it !in devices }.forEach { links.remove(it)?.socket?.close() }
        mutable.value = state.value.copy(members = devices.toSet(), online = links.keys.toSet())
    }

    internal fun accept(peer: String, socket: SecureConnection) {
        if (peer !in state.value.members) { socket.close(); return }
        val entry = Link(socket, now())
        links.put(peer, entry)?.socket?.close()
        mutable.value = state.value.copy(online = links.keys.toSet())
        scope.launch {
            try {
                while (links[peer] === entry && peer in state.value.members) {
                    val control = ChatProtocol.parse(socket.receive())
                    val at = now()
                    if (at - entry.at >= 1000) { entry.at = at; entry.count = 0 }
                    if (++entry.count > 20) break
                    if (control.type == "chat") {
                        val previous = state.value.messages.firstOrNull { it.sender == peer && it.id == control.id }
                        if (previous == null) append(SharedChatMessage(control.id, peer, control.text!!, sentAt = at))
                        else if (previous.text != control.text) break
                        socket.send(ChatProtocol.encode(ChatControl(type = "chat_ack", id = control.id)))
                    } else {
                        mutable.value = state.value.copy(messages = state.value.messages.map {
                            if (it.sender == null && it.id == control.id && it.delivery[peer] == "sending")
                                it.copy(delivery = it.delivery + (peer to "delivered")) else it
                        })
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Losing one member leaves other connections available. */ }
            finally {
                if (links[peer] === entry) {
                    links.remove(peer)
                    val messages = state.value.messages.map {
                        if (it.delivery[peer] == "sending") it.copy(delivery = it.delivery + (peer to "failed")) else it
                    }
                    mutable.value = state.value.copy(online = links.keys.toSet(), messages = messages)
                }
                socket.close()
            }
        }
    }

    fun send(text: String) {
        require(ChatProtocol.validText(text)) { "消息需为 1–2048 字节" }
        check(links.isNotEmpty()) { "没有在线的共享会话成员" }
        val id = NotificationProtocol.id()
        val frame = ChatProtocol.encode(ChatControl(type = "chat", id = id, text = text))
        val delivery = state.value.members.associateWith { peer ->
            val link = links[peer]
            if (link != null && runCatching { link.socket.send(frame) }.isSuccess) "sending" else "failed"
        }
        append(SharedChatMessage(id, null, text, delivery, now()))
    }

    internal fun tick() {
        val at = now()
        val messages = state.value.messages.map { row ->
            if (at - row.sentAt >= 30_000 && "sending" in row.delivery.values)
                row.copy(delivery = row.delivery.mapValues { if (it.value == "sending") "failed" else it.value })
            else row
        }
        if (messages != state.value.messages) mutable.value = state.value.copy(messages = messages)
    }

    private fun append(row: SharedChatMessage) {
        mutable.value = state.value.copy(messages = (state.value.messages + row).takeLast(200))
    }
    private fun now() = TimeUnit.NANOSECONDS.toMillis(System.nanoTime())
}
