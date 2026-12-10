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
    val messages: List<SharedChatMessage> = emptyList(),
    val offers: List<TransferState> = emptyList()
)

data class SharedPeerServices(val files: TransferController, val clipboard: SessionExtension)

/** Each authenticated group endpoint owns its transfer worker and clipboard consent session. */
class SharedChat(private val scope: CoroutineScope,
                 private val services: (String) -> SharedPeerServices? = { null },
                 private val received: (TransferState) -> Unit = {},
                 private val mediaProgress:(TransferState)->Unit = {}) {
    private class Link(val socket: SecureConnection, val services: SharedPeerServices?, var at: Long, var count: Int = 0) {
        val attachmentIds=java.util.concurrent.ConcurrentHashMap<String,String>()
    }
    private val mutable = MutableStateFlow(SharedChatState())
    val state = mutable.asStateFlow()
    private val links = mutableMapOf<String, Link>()

    private fun publishLinks() {
        val online=links.keys.toSet()
        mutable.value=state.value.copy(online=online,members=online,
            offers=links.values.mapNotNull { it.services?.files?.state?.value }
                .filter { it.phase=="offered" && it.purpose!="clipboard" })
    }

    fun receiveDecision(offer:TransferState,accept:Boolean) {
        val worker=links[offer.connectedId]?.services?.files ?: return
        val current=worker.state.value
        if(current.id!=offer.id || current.phase!="offered")return
        if(accept)worker.accept() else worker.reject()
    }

    fun sendFile(recipients:Set<String> = state.value.online,open:()->SelectedFile):String {
        val targets=links.filter { (peer,link) -> peer in recipients && link.services!=null }
        check(targets.isNotEmpty()) { "没有在线的组网设备" }
        val first=open()
        if(first.content!=null || !TransferProtocol.validName(first.name)) {
            first.release()
            error("文件名称无效")
        }
        val batch="file-"+NotificationProtocol.id()
        append(SharedChatMessage(batch,null,"文件 · ${first.name}",targets.keys.associateWith { "sending" },now()))
        var sent=0
        for ((index,target) in targets.entries.withIndex()) {
            val (peer,link)=target
            var file:SelectedFile?=null
            try {
                file=if(index==0)first else open()
                require(file.name==first.name && file.content==null)
                checkNotNull(link.services).files.sendTo(peer,file) { id->link.attachmentIds[id]=batch }
                sent++
            } catch(e:Exception) {
                file?.release()
                delivery(batch,peer,"failed")
            }
        }
        check(sent>0) { "文件未能发送，请等待当前传输完成" }
        return batch
    }

    internal fun accept(peer: String, socket: SecureConnection) {
        val attached=services(peer)
        val entry = Link(socket, attached, now())
        links.put(peer, entry)?.socket?.close()
        val target=PairingTarget("组网设备 ${peer.take(6)}",peer,"")
        scope.launch {
            var progress:Job?=null
            try {
                attached?.files?.connected(target,socket)
                attached?.clipboard?.connected(target,socket)
                publishLinks()
                if(attached!=null)progress=launch {
                    var lastId=""
                    attached.files.state.collect { row ->
                        if(links[peer]!==entry)return@collect
                        publishLinks()
                        if(row.purpose=="clipboard")mediaProgress(row)
                        if(row.id.isEmpty() || row.id==lastId || row.purpose=="clipboard" ||
                            row.phase !in setOf("completed","rejected","failed","cancelled"))return@collect
                        lastId=row.id
                        val outgoing=row.direction=="send"
                        val status=if(row.phase=="completed")"delivered" else "failed"
                        val batch=if(outgoing) entry.attachmentIds.remove(row.id) else null
                        if(batch!=null)delivery(batch,peer,status)
                        else append(SharedChatMessage("file-${row.id}",if(outgoing)null else peer,
                            "文件 · ${row.name}",mapOf(peer to status),now()))
                        if(!outgoing && row.phase=="completed")received(row)
                    }
                }
                while (links[peer] === entry) {
                    val frame=socket.receiveFrame()
                    if(ClipboardProtocol.handles(frame)) {
                        requireNotNull(attached).clipboard.frame(frame)
                        continue
                    }
                    if(TransferProtocol.handles(frame)) {
                        if(frame is SessionFrame.Text && SessionRouter.controlType(frame)=="offer") {
                            val purpose=TransferProtocol.parse(frame.value).content?.purpose
                            require(purpose==null || purpose=="clipboard")
                        }
                        requireNotNull(attached).files.frame(frame)
                        continue
                    }
                    val control = ChatProtocol.parse((frame as SessionFrame.Text).value)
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
                progress?.cancel()
                attached?.files?.disconnected(socket)
                attached?.clipboard?.disconnected(socket)
                if (links[peer] === entry) {
                    links.remove(peer)
                    val messages = state.value.messages.map {
                        if (it.delivery[peer] == "sending") it.copy(delivery = it.delivery + (peer to "failed")) else it
                    }
                    mutable.value = state.value.copy(messages = messages)
                    publishLinks()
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
            if (!row.id.startsWith("file-") && at - row.sentAt >= 30_000 && "sending" in row.delivery.values)
                row.copy(delivery = row.delivery.mapValues { if (it.value == "sending") "failed" else it.value })
            else row
        }
        if (messages != state.value.messages) mutable.value = state.value.copy(messages = messages)
    }

    private fun delivery(id:String,peer:String,status:String) {
        mutable.value=state.value.copy(messages=state.value.messages.map { row ->
            if(row.id==id && row.delivery[peer]=="sending")row.copy(delivery=row.delivery+(peer to status)) else row
        })
    }

    private fun append(row: SharedChatMessage) {
        mutable.value = state.value.copy(messages = (state.value.messages + row).takeLast(200))
    }
    private fun now() = TimeUnit.NANOSECONDS.toMillis(System.nanoTime())
}
