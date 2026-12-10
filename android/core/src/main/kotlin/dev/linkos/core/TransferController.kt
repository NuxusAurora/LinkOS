package dev.linkos.core

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.selects.onTimeout
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean

interface SelectedFile {val retryable:Boolean get()=false;val name:String;val content:FileContent? get()=null;fun valid()=true;fun release(){};fun open():InputStream}
interface PendingFile {val stream:OutputStream;fun commit():String;fun abort();fun discard()=abort()}
fun interface ReceiveDestination {fun create(name:String):PendingFile;fun create(offer:FileControl):PendingFile {require(offer.content==null){"此接收端不支持媒体用途"};return create(offer.name)}}
data class TransferState(
    val connectedId:String?=null,val deviceName:String="",val id:String="",val name:String="",val direction:String="",val phase:String="idle",
    val size:Long=0,val bytes:Long=0,val elapsedMs:Long=0,val detail:String="选择已连接的电脑，开始互传",val location:String="",val purpose:String="",
    val userInitiated:Boolean=false
) {val active get()=phase in setOf("preparing","waiting","offered","transferring","verifying")}

class TransferController(private val destination:ReceiveDestination,private val scope:CoroutineScope,private val io:CoroutineDispatcher=Dispatchers.IO,private val nanos:()->Long=System::nanoTime,private val autoReceive:()->Boolean={false},private val resumeDir:java.io.File?=null,
    private val resumeEnabled: () -> Boolean = { false }):SessionExtension {
    private val mutable=MutableStateFlow(TransferState());val state=mutable.asStateFlow()
    private val lifecycle=Any()
    data class Retry(val id:String,val peer:String,val name:String)
    private val sources=linkedMapOf<String,Pair<Retry,SelectedFile>>()
    private val mutableRetries=MutableStateFlow<List<Retry>>(emptyList())
    val retries=mutableRetries.asStateFlow()
    private fun rememberFailure(peer:String,id:String,file:SelectedFile)=synchronized(lifecycle) {
        if(!file.retryable || file.content!=null)return@synchronized
        sources.entries.removeAll {it.value.first.peer==peer && it.value.second===file}
        sources[id]=Retry(id,peer,file.name) to file
        while(sources.size>12)sources.remove(sources.keys.first())
        mutableRetries.value=sources.values.map {it.first}.reversed()
    }
    fun retry(peer:String,id:String)=synchronized(lifecycle) {
        val (row,file)=requireNotNull(sources[id]){"重传记录已过期"}
        require(row.peer==peer);sendTo(peer,file)
        sources.remove(id);mutableRetries.value=sources.values.map {it.first}.reversed()
    }
    override fun removed(peerId:String) {synchronized(lifecycle){
        sources.entries.removeAll {it.value.first.peer==peerId};mutableRetries.value=sources.values.map {it.first}.reversed()
    }}

    @Volatile private var socket:SecureConnection?=null
    @Volatile private var engine:Engine?=null
    private var worker:Job?=null
    private sealed interface Input {
        data class Frame(val frame:SessionFrame):Input
        data class Send(val file:SelectedFile,val started:(String)->Unit,val result:CompletableDeferred<TransferState>?=null):Input
        data object Accept:Input
        data object Reject:Input
        data object Cancel:Input
        data object Pump:Input
    }
    override fun connected(target:PairingTarget,connection:SecureConnection)=synchronized(lifecycle) {
        socket?.let { disconnected(it) };socket=connection
        mutable.value=state.value.copy(connectedId=target.serverId,deviceName=target.name,detail="安全连接已就绪，选择文件发送")
        val next=Engine(connection,target.serverId);engine=next;worker=scope.launch(io) {next.run()}
    }
    override suspend fun frame(frame:SessionFrame) {
        val current=engine?:throw TransportUnavailableException("文件连接已关闭")
        if(current.connection.transferStreamV1) current.queue.send(Input.Frame(frame))
        else if(current.queue.trySend(Input.Frame(frame)).isFailure)throw TransportUnavailableException("文件通道暂时繁忙，请重新发送")
    }
    override fun renamed(peerId:String,name:String)=synchronized(lifecycle) {if(state.value.connectedId==peerId) mutable.value=state.value.copy(deviceName=name)}
    override fun disconnected(connection:SecureConnection)=synchronized(lifecycle) {
        if(socket!==connection)return
        socket=null;val old=engine;engine=null;old?.cancelled?.set(true);worker?.cancel();worker=null
        mutable.value=state.value.copy(connectedId=null,phase=if(state.value.active) "failed" else state.value.phase,detail=if(state.value.active) "连接已断开，请在重新连接后重传" else state.value.detail)
    }
    fun sendTo(peerId:String,file:SelectedFile,started:(String)->Unit={})=synchronized(lifecycle) {
        check(state.value.connectedId==peerId){"接收电脑已变化，请重新选择"};send(file,started)
    }
    fun send(file:SelectedFile,started:(String)->Unit={})=synchronized(lifecycle) {
        queueSend(Input.Send(file,started))
    }
    /** Wait for the terminal state of this file, including receive confirmation. */
    suspend fun sendToAndWait(peerId:String,file:SelectedFile):TransferState {
        val result=CompletableDeferred<TransferState>()
        val caller=currentCoroutineContext()
        try {
            synchronized(lifecycle) {
                caller.ensureActive()
                check(state.value.connectedId==peerId){"接收电脑已变化，请重新选择"}
                queueSend(Input.Send(file,{},result))
            }
        } catch(e:Exception) {
            file.release()
            result.cancel()
            throw e
        }
        try {return result.await()} finally {result.cancel()}
    }
    private fun queueSend(input:Input.Send) {
        val current=engine?:error("请先建立安全连接，再传输文件")
        check(!state.value.active && current.sendPending.compareAndSet(false,true)) {"已有文件任务，请完成后再发送"}
        if(current.queue.trySend(input).isFailure){current.sendPending.set(false);error("文件队列已满，请稍后重试")}
    }
    /** Reserve one exact incoming offer on the current authenticated connection. */
    fun expectTemporary(connection:SecureConnection, name:String, size:Long, destination:ReceiveDestination):AutoCloseable {
        val current=synchronized(lifecycle) {
            check(socket===connection)
            requireNotNull(engine).also { it.temporary=Temporary(name,size,destination) }
        }
        return AutoCloseable { synchronized(lifecycle) {
            if(current.temporary?.destination===destination) current.temporary=Temporary(name,size,null)
        } }
    }
    private data class Temporary(val name:String,val size:Long,val destination:ReceiveDestination?)
    fun accept()=enqueue(Input.Accept)
    fun reject()=enqueue(Input.Reject)
    fun cancel() {engine?.cancelled?.set(true);enqueue(Input.Cancel)}
    fun message(detail:String) {mutable.value=state.value.copy(detail=detail)}
    private fun enqueue(input:Input) {if(engine?.queue?.trySend(input)?.isSuccess!=true) message("请先建立安全连接，再传输文件")}
    private inner class Engine(val connection:SecureConnection,val peer:String) {
        val queue=Channel<Input>(if(connection.transferWindowV1 || connection.transferStreamV1)32 else 8);val cancelled=AtomicBoolean(false);val sendPending=AtomicBoolean(false)
        var offer:FileControl?=null;var source:InputStream?=null;var pending:PendingFile?=null;var hash:MessageDigest?=null
        @Volatile var temporary:Temporary?=null
        var temporaryDestination:ReceiveDestination?=null
        var selected:SelectedFile?=null
        var sendResult:CompletableDeferred<TransferState>?=null
        var receiveResumable = false
        var offset=0L;var awaiting=0L;var acknowledged=0L;var accepted=false;var finished=false;var started=nanos();var deadline=Long.MAX_VALUE
        fun live()=engine===this && socket===connection
        fun publish(phase:String,bytes:Long=offset,detail:String,location:String=state.value.location,userInitiated:Boolean=state.value.userInitiated)=synchronized(lifecycle) {
            if(!live())return
            val o=offer;mutable.value=state.value.copy(id=o?.id?:state.value.id,name=o?.name?:state.value.name,size=o?.size?:state.value.size,phase=phase,bytes=bytes,elapsedMs=(nanos()-started)/1000000,detail=detail,location=location,userInitiated=userInitiated)
        }
        fun emit(c:FileControl)=synchronized(lifecycle) {check(live());connection.send(TransferProtocol.encode(c))}
        fun cleanup() {
            temporaryDestination=null
            val oldSource=source;val oldPending=pending;val oldSelected=selected;selected=null
            source=null;pending=null;hash=null;offer=null;deadline=Long.MAX_VALUE;offset=0;awaiting=0;acknowledged=0;accepted=false;finished=false
            try {oldSource?.close()} finally {try{oldPending?.discard()}finally{oldSelected?.release()}}
        }
        fun end(phase:String,detail:String,bytes:Long=offset) {
            if(phase=="failed")selected?.let {f->offer?.let {rememberFailure(peer,it.id,f)}}
            val result=sendResult
            sendResult=null
            val terminal=synchronized(lifecycle) {
                if(live()) {
                    publish(phase,bytes,detail)
                    state.value
                } else null
            }
            try {cleanup()} finally {
                if(terminal!=null)result?.complete(terminal)
                else result?.completeExceptionally(TransportUnavailableException("连接已断开，请重新选择"))
            }
        }
        fun fail(code:String,detail:String) {offer?.let {runCatching {emit(FileControl("error",it.id,code=code))}};end("failed",detail)}
        fun streaming()=connection.transferStreamV1 && accepted && source!=null && !finished
        fun writable()=connection.queuedBytes+TransferProtocol.CHUNK+TransferProtocol.HEADER<=TransferProtocol.WINDOW_BYTES
        @OptIn(ExperimentalCoroutinesApi::class)
        suspend fun run() {
            try {while(currentCoroutineContext().isActive) {
                val next=if(offer==null) queue.receive() else withTimeoutOrNull(((deadline-nanos())/1000000).coerceAtLeast(1)) {
                    if(streaming())select {queue.onReceive {it};onTimeout(if(writable())0 else 2) {Input.Pump}} else queue.receive()
                }
                if(next==null) {fail("timeout","等待超时，请重新发送");continue}
                try {handle(next)} catch(e:CancellationException) {throw e} catch(e:Exception) {if(!live())break;fail("storage",e.message?:"传输失败，请检查文件或存储空间")} finally {if(next is Input.Send)sendPending.set(false)}
                if(next==Input.Pump)yield()
            }} finally {
                if(!live()) {
                    selected?.let {f->offer?.let {rememberFailure(peer,it.id,f)}}
                    (pending as? ResumeFile)?.let {runCatching {it.suspendFile()};pending=null}
                }
                val disconnected=TransportUnavailableException("连接已断开，请重新选择")
                sendResult?.completeExceptionally(disconnected)
                runCatching {cleanup()};queue.close();while(true){val queued=queue.tryReceive().getOrNull()?:break;if(queued is Input.Send){
                    runCatching{queued.file.release()};queued.result?.completeExceptionally(disconnected)
                }}}
        }
        fun begin(o:FileControl,direction:String) {
            check(offer==null);cancelled.set(false);offer=o;receiveResumable=false;offset=0;awaiting=0;acknowledged=0;accepted=false;finished=false;started=nanos();deadline=nanos()+120_000_000_000
            synchronized(lifecycle) {if(live())mutable.value=state.value.copy(direction=direction,location="",purpose=if(temporaryDestination!=null)"benchmark" else o.content?.purpose?:"",userInitiated=direction=="send" && o.content?.purpose!="clipboard")}
        }
        suspend fun handle(input:Input) {
            when(input) {
                Input.Pump -> if(streaming() && writable())pump()
                is Input.Send -> {
                    if(input.result?.isActive==false){input.file.release();return}
                    if(offer!=null){
                        input.file.release()
                        input.result?.completeExceptionally(IllegalStateException("已有文件任务，请完成后再发送"))
                        return
                    }
                    selected=input.file
                    sendResult=input.result
                    check(input.file.valid()) {"复制内容已变化，请重新复制"}
                    require(input.file.content==null || connection.contentV1){"双方更新后才能同步媒体"}
                    require(TransferProtocol.validName(input.file.name)) {"文件名称不支持，请重命名后重试"}
                    val random=ByteArray(16).also {SecureRandom().nextBytes(it)};val id=random.joinToString("") {"%02x".format(it)}
                    val requestResume = connection.resumeOfferV1 && resumeEnabled()
                    begin(FileControl("offer",id,name=input.file.name,content=input.file.content),"send");publish("preparing",0,"正在校验所选文件…");input.started(id)
                    val digest=MessageDigest.getInstance("SHA-256");var size=0L;val buffer=ByteArray(TransferProtocol.CHUNK)
                    input.file.open().use { stream -> while(true) {currentCoroutineContext().ensureActive();if(cancelled.get()) {end("cancelled","已取消发送");return};val n=stream.read(buffer);if(n<0)break;if(n==0)continue;size+=n;require(size<=TransferProtocol.MAX_FILE) {"单个文件超过 ${TransferProtocol.MAX_FILE_LABEL}"};digest.update(buffer,0,n)} }
                    source=input.file.open();offer=offer!!.copy(size=size,resume=requestResume && input.file.content==null && size>=TransferProtocol.RESUME_MIN_BYTES,sha256=digest.digest().joinToString("") {"%02x".format(it)})
                    currentCoroutineContext().ensureActive();check(input.file.valid()){ "复制内容已变化，请重新复制" };if(cancelled.get()) {end("cancelled","已取消发送");return};emit(offer!!);deadline=nanos()+120_000_000_000;publish("waiting",0,"等待对方接收")
                }
                Input.Accept -> if(offer!=null && source==null && pending==null && state.value.phase=="offered") accept(userInitiated=true)
                Input.Reject -> if(offer!=null && source==null && pending==null) {emit(FileControl("reject",offer!!.id));end("rejected","已拒绝接收")}
                Input.Cancel -> if(offer!=null) {emit(FileControl("cancel",offer!!.id));end("cancelled","传输已取消，未完成文件已清理")}
                is Input.Frame -> when(val frame=input.frame) {
                    is SessionFrame.Text -> control(TransferProtocol.parse(frame.value))
                    is SessionFrame.Binary -> receive(TransferProtocol.decode(frame.value))
                }
            }
        }
        fun accept(userInitiated:Boolean=false) {
            val o=offer!!;check(live() && !cancelled.get())
            val created=if(receiveResumable && resumeDir!=null && TransferProtocol.resumeEligible(o))
                ResumeFile.open(resumeDir,peer,o,destination) else (temporaryDestination ?: destination).create(o)
            pending=created;check(live() && !cancelled.get())
            hash=(created as? ResumeFile)?.digest?:MessageDigest.getInstance("SHA-256");offset=(created as? ResumeFile)?.offset?:0L;acknowledged=offset;deadline=nanos()+30_000_000_000
            emit(if(offset>0) FileControl("resume_accept",o.id,offset=offset) else FileControl("accept",o.id));publish("transferring",offset,"正在接收",userInitiated=userInitiated)
        }
        fun control(c:FileControl) {
            if (c.type == "offer") {
                require(c.content == null || connection.contentV1) { "未协商媒体传输" }
                require(!c.resume || connection.resumeOfferV1) { "未协商按传输续传" }
                if (offer != null || sendPending.get()) {
                    emit(FileControl("error", c.id, code = "busy"))
                    return
                }
                synchronized(lifecycle) {
                    temporary?.takeIf { it.name==c.name }?.let { slot ->
                        if(slot.destination==null || c.content!=null || slot.size!=c.size) {
                            emit(FileControl("reject",c.id));return
                        }
                        temporaryDestination=slot.destination
                        temporary=slot.copy(destination=null)
                    }
                }
                begin(c, "receive")
                receiveResumable = if (connection.resumeOfferV1) c.resume || resumeEnabled() else connection.resumeFilesV1
                publish("offered", 0, "请求向你发送文件")
                if (temporaryDestination!=null || autoReceive() || c.content?.purpose == "clipboard") accept()
                return
            }
            val o=offer?:return;require(c.id==o.id) {"文件任务标识不匹配"}
            when(c.type) {
                "resume_accept" -> {
                    require((connection.resumeOfferV1 || connection.resumeFilesV1) && TransferProtocol.resumeEligible(o) && !accepted && !finished && awaiting==0L)
                    require(c.offset in 1..o.size && (c.offset == o.size || c.offset%TransferProtocol.CHUNK==0L))
                    val stream=requireNotNull(source);var left=c.offset
                    while(left>0){val skipped=stream.skip(left);if(skipped>0)left-=skipped else {require(stream.read()>=0);left--}}
                    offset=c.offset;awaiting=c.offset;accepted=true;pump()
                }
                "accept" -> {require(source!=null && !accepted && offset==0L && awaiting==0L && !finished);accepted=true;if(!connection.transferStreamV1 || writable())pump()}
                "ack" -> {require(source!=null && (!finished || connection.transferStreamV1) && TransferProtocol.validAck(c.offset,offset,awaiting,o.size,connection.transferWindowV1 || connection.transferStreamV1)) {"文件确认偏移无效"};offset=c.offset;if(!finished)publish("transferring",detail="正在发送");if(!connection.transferStreamV1)pump()}
                "finish" -> finish()
                "complete" -> {require(source!=null && finished);end("completed","发送完成 · 校验一致",o.size)}
                "reject" -> end("rejected","对方未接收此文件")
                "cancel" -> end("cancelled","对方取消了传输，未完成文件已清理")
                "error" -> end("failed","传输失败：${c.code}，请重试")
                else -> error("文件消息与状态不匹配")
            }
        }
        fun pump() {
            val o=offer!!;val stream=source?:error("非发送任务");check(live() && selected?.valid()!=false){"复制内容已变化，请重新复制"};if(cancelled.get())return
            deadline=nanos()+30_000_000_000
            if((if(connection.transferStreamV1)awaiting else offset)==o.size) {require(stream.read()==-1) {"文件已变化，请重新选择"};finished=true;emit(FileControl("finish",o.id));publish("verifying",o.size,"对方正在校验文件");return}
            val window=if(connection.transferWindowV1)TransferProtocol.WINDOW_BYTES.toLong() else TransferProtocol.CHUNK.toLong()
            while(awaiting<o.size && (connection.transferStreamV1 || awaiting-offset<window)) {
                check(live() && selected?.valid()!=false){"复制内容已变化，请重新复制"};if(cancelled.get())return
                val buffer=ByteArray((o.size-awaiting).coerceAtMost(TransferProtocol.CHUNK.toLong()).toInt());var n=0
                while(n<buffer.size) {val read=stream.read(buffer,n,buffer.size-n);require(read>0) {"文件已变化或读取失败"};n+=read}
                val sent=awaiting;synchronized(lifecycle) {check(live());if(cancelled.get())return;connection.sendBinary(TransferProtocol.chunk(o.id,sent,buffer))};awaiting+=buffer.size
                if(connection.transferStreamV1)return
            }
        }
        fun receive(chunk:TransferProtocol.Chunk) {
            val o=offer?:error("未确认接收");val file=pending?:error("未确认接收")
            require(chunk.id==o.id && chunk.offset==offset && offset+chunk.payload.size<=o.size) {"文件分块偏移无效"}
            check(live() && !cancelled.get());file.stream.write(chunk.payload);check(live() && !cancelled.get());hash!!.update(chunk.payload);offset+=chunk.payload.size;deadline=nanos()+30_000_000_000
            publish("transferring",detail="正在接收")
            if(!(connection.transferWindowV1 || connection.transferStreamV1) || offset==o.size || offset-acknowledged>=TransferProtocol.ACK_BYTES) {emit(FileControl("ack",o.id,offset=offset));acknowledged=offset}
        }
        fun finish() {
            val o=offer!!;val file=pending?:error("未确认接收")
            if(offset!=o.size || hash!!.digest().joinToString("") {"%02x".format(it)}!=o.sha256) {fail("checksum","校验不一致，文件已丢弃");return}
            publish("verifying",detail="正在保存文件…");check(live() && !cancelled.get());val location=file.commit()
            // Storage belongs to this worker. Only the short publication is atomic
            // with teardown; a commit that finishes after cancellation is discarded.
            synchronized(lifecycle) {
                check(live() && !cancelled.get())
                publish("completed",o.size,"接收完成 · 校验一致",location);pending=null;emit(FileControl("complete",o.id))
            }
            cleanup()
        }
    }
}
