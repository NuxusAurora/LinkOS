package dev.linkos.app.pairing

import java.io.File
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.DataInputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.security.SecureRandom
import java.util.Locale
import javax.net.ssl.*

data class SpeedState(val available:Boolean=false,val running:Boolean=false,val detail:String="")

class LanSpeed(private val scope:CoroutineScope,private val files:TransferController,private val cache:File):SessionExtension {
    private val mutable=MutableStateFlow(SpeedState())
    val state=mutable.asStateFlow()
    private var target:PairingTarget?=null
    private var connection:SecureConnection?=null
    private var work:Job?=null
    private var ready:CompletableDeferred<Map<String,String>>?=null
    private var testName:String?=null
    private fun cancelTestFile(){
        val t=files.state.value
        if(testName!=null && t.active && t.connectedId==target?.serverId && t.name==testName)files.cancel()
        testName=null
    }
    private var benchmarkSocket:Socket?=null

    override fun connected(target:PairingTarget,connection:SecureConnection) {
        this.connection=connection;this.target=target
        mutable.value=SpeedState(connection.speedV1 && target.endpoint.startsWith("wss://"))
    }
    override fun disconnected(connection:SecureConnection) {
        if(this.connection!==connection)return
        val interrupted = mutable.value.running
        this.connection=null;cancel();target=null
        mutable.value=SpeedState(detail=if(interrupted) "连接已断开，测速已停止" else "")
    }
    override suspend fun frame(frame:SessionFrame) {
        val fields=PairingProtocol.fields((frame as SessionFrame.Text).value)
        if(fields["type"]=="speed_request"){start();return}
        if(fields["type"]=="speed_error") {
            ready?.completeExceptionally(IllegalStateException("电脑端测速中断"))
            if(work?.isActive==true){cancel();publish(SpeedState(true,false,"电脑端测速中断"))}
        } else ready?.complete(fields)
    }
    private fun publish(value:SpeedState) {
        mutable.value=value
        if(value.detail.isNotEmpty())runCatching {connection?.send(org.json.JSONObject().put("type","speed_status").put("detail",value.detail).toString())}
    }
    fun cancel() {
        cancelTestFile();work?.cancel();work=null;ready=null
        runCatching { benchmarkSocket?.close() };benchmarkSocket=null
        if(mutable.value.running)runCatching { connection?.send("""{"type":"speed_stop"}""") }
        publish(SpeedState(mutable.value.available,false,"已取消测速"))
    }
    fun start() {
        val peer=target?:return
        val link=connection?:return
        if(!state.value.available || state.value.running)return
        if(files.state.value.active){publish(SpeedState(true,false,"请等待当前文件传输完成"));return}
        val response=CompletableDeferred<Map<String,String>>()
        ready=response
        publish(SpeedState(true,true,"正在准备局域网测速"))
        work=scope.launch {
            var fixture:File?=null
            var reservation:AutoCloseable?=null
            try {
                withTimeout(180_000) {
                    link.send("""{"type":"speed_start"}""")
                    val f=withTimeout(12_000){response.await()}
                    val token=f.getValue("token")
                    require(token.matches(Regex("[0-9a-f]{64}")))
                    val name="LinkOS-speed-"+token.take(12)+".bin"
                    require(f["name"]==name);testName=name
                    val path=File.createTempFile("linkos-speed-", ".tmp", cache)
                    fixture=path
                    reservation=files.expectTemporary(link,name,SIZE,ReceiveDestination {
                        // Open only the existing inode. A cancelled run cannot recreate it.
                        val stream=java.nio.file.Files.newOutputStream(path.toPath(), java.nio.file.StandardOpenOption.WRITE)
                        object:PendingFile {
                            override val stream=stream
                            override fun commit():String { stream.close();return "" }
                            override fun abort(){stream.close()}
                        }
                    })
                    val host=URI(peer.endpoint).host
                    val port=f.getValue("port").toInt().also {require(it in 1..65535)}
                    publish(SpeedState(true,true,"正在测量局域网上传和下载"))
                    val socket=Socket()
                    benchmarkSocket=socket
                    val network=withContext(Dispatchers.IO) {socket.use {baseline(it,host,port,peer.serverId,token)}}
                    publish(SpeedState(true,true,"正在接收 16 MiB 测试文件"))
                    val down=waitFile(peer.serverId,name,"receive")
                    val file=object:SelectedFile {
                        override val name=name
                        override fun open()=path.inputStream()
                    }
                    publish(SpeedState(true,true,"正在回传已校验的测试文件"))
                    files.sendTo(peer.serverId,file)
                    val up=waitFile(peer.serverId,name,"send")
                    val downRate=rate(down.elapsedMs);val upRate=rate(up.elapsedMs)
                    val detail=listOf("手机上传：局域网 "+fmt(network.first)+"，文件 "+fmt(upRate)+" Mbps",
                        "手机下载：局域网 "+fmt(network.second)+"，文件 "+fmt(downRate)+" Mbps",
                        conclusion("上传",upRate,network.first),conclusion("下载",downRate,network.second)).joinToString("\n")
                    publish(SpeedState(true,false,detail))
                }
            } catch(e:TimeoutCancellationException){publish(SpeedState(true,false,"测速超时，请检查连接或接收确认"))}
            catch(e:CancellationException){throw e}
            catch(e:Exception){publish(SpeedState(true,false,e.message?:"测速中断"))}
            finally {reservation?.close();fixture?.delete();if(ready===response){cancelTestFile();ready=null;benchmarkSocket=null;runCatching {link.send("""{"type":"speed_stop"}""")}}}
        }
    }
    private suspend fun waitFile(peer:String,name:String,direction:String):TransferState {
        val t=files.state.first {it.connectedId==peer && it.name==name && it.direction==direction &&
            it.phase in setOf("completed","cancelled","rejected","failed")}
        check(t.phase=="completed" && t.size==SIZE && t.bytes==SIZE){t.detail}
        return t
    }
    private fun baseline(raw:Socket,host:String,port:Int,id:String,token:String):Pair<Double,Double> {
        raw.connect(InetSocketAddress(host,port),8000);raw.soTimeout=15000
        val ssl=SSLContext.getInstance("TLSv1.3").apply {init(null,arrayOf<TrustManager>(PinnedTrust(id,host)),null)}
        (ssl.socketFactory.createSocket(raw,host,port,true) as SSLSocket).use {socket->
            socket.enabledProtocols=arrayOf("TLSv1.3")
            socket.startHandshake()
            val input=DataInputStream(socket.inputStream);val output=socket.outputStream
            val block=ByteArray(65536).also {SecureRandom().nextBytes(it)}
            output.write(token.chunked(2).map {it.toInt(16).toByte()}.toByteArray())
            val start=System.nanoTime()
            repeat(256){output.write(block)};output.flush();check(input.readUnsignedByte()==1)
            val turnaround=System.nanoTime()
            repeat(256){input.readFully(block)}
            val end=System.nanoTime()
            output.write(1);output.flush()
            return SIZE*8000.0/(turnaround-start) to SIZE*8000.0/(end-turnaround)
        }
    }
    companion object {
        private const val SIZE=16L*1024*1024
        fun handles(frame:SessionFrame)=SessionRouter.controlType(frame) in setOf("speed_ready","speed_error","speed_request")
        private fun fmt(value:Double)=String.format(Locale.ROOT,"%.1f",value)
        private fun rate(ms:Long)=SIZE*8.0/(1000*ms.coerceAtLeast(1))
        private fun conclusion(direction:String,file:Double,lan:Double)=if(file<lan*0.7)
            direction+"文件速度明显低于网络基准，建议检查文件处理和存储。"
            else direction+"文件速度达到网络基准的七成以上。"
    }
}
