package dev.linkos.core

import com.google.gson.Gson
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.*

/** Only a foreground game lease. Does not implement SecureConnection or SessionExtension. */
class GameRoomClient {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val mutable=MutableStateFlow(GameBridgeState());val state=mutable.asStateFlow()
    private var address:GameRoomAddress?=null
    private var generation=0L
    private var socket:Socket?=null
    private var job:Job?=null
    private var outgoing:Channel<String>?=null
    private val gson=Gson()
    val selected:Boolean @Synchronized get()=address!=null
    @Synchronized fun select(target:GameRoomAddress){close();address=target;mutable.value=GameBridgeState(connected=true,available=true,detail="已扫描游戏房间")}
    @Synchronized fun forget(){close();address=null;mutable.value=GameBridgeState()}
    @Synchronized fun open():String {
        val target=checkNotNull(address){"请从游戏页扫码加入"};close()
        val epoch=generation;val id=ByteArray(16).also{SecureRandom().nextBytes(it)}.joinToString(""){"%02x".format(it)}
        val queue=Channel<String>(8);outgoing=queue
        mutable.value=GameBridgeState(connected=true,available=true,id=id,phase="starting",detail="正在加入游戏房间")
        job=scope.launch {
            var transport:Socket?=null
            try {
                val raw=Socket();transport=raw;synchronized(this@GameRoomClient){check(epoch==generation);socket=raw}
                raw.connect(InetSocketAddress(target.host,target.port),3000);raw.soTimeout=1200;raw.tcpNoDelay=true
                val context=SSLContext.getInstance("TLSv1.3")
                val trust=object:X509TrustManager {
                    override fun getAcceptedIssuers()=emptyArray<X509Certificate>()
                    override fun checkClientTrusted(chain:Array<X509Certificate>,authType:String){error("不接受客户端证书")}
                    override fun checkServerTrusted(chain:Array<X509Certificate>,authType:String){
                        check(chain.size==1);chain[0].checkValidity()
                        val actual=MessageDigest.getInstance("SHA-256").digest(chain[0].encoded).joinToString(""){"%02x".format(it)}
                        check(MessageDigest.isEqual(actual.toByteArray(),target.pin.toByteArray())){"房间证书不匹配"}
                    }
                }
                context.init(null,arrayOf(trust),SecureRandom())
                val tls=context.socketFactory.createSocket(raw,target.host,target.port,true) as SSLSocket
                transport=tls;synchronized(this@GameRoomClient){check(epoch==generation);socket=tls}
                tls.enabledProtocols=arrayOf("TLSv1.3");tls.startHandshake()
                val output=tls.outputStream;val input=tls.inputStream
                fun send(text:String){require(text.toByteArray().size<=4096);output.write((text+"\n").toByteArray(Charsets.UTF_8));output.flush()}
                send(gson.toJson(mapOf("v" to 1,"type" to "room_join","game" to "sky-island","room" to target.room,"key" to target.key)))
                val auth=PairingProtocol.fields(readLine(input));check(auth==mapOf("v" to "1","type" to "room_ready","game" to "sky-island"))
                send(packet("game_open",id));receive(epoch,id,readLine(input))
                for(text in queue){send(text);receive(epoch,id,readLine(input))}
            } catch(_:Exception) {
                synchronized(this@GameRoomClient){if(epoch==generation)mutable.value=mutable.value.copy(connected=true,available=true,phase="stopped",detail="房间已关闭或连接中断")}
            } finally {
                runCatching{transport?.close()};queue.close()
                synchronized(this@GameRoomClient){if(epoch==generation){socket=null;outgoing=null}}
            }
        };return id
    }
    @Synchronized private fun receive(epoch:Long,id:String,text:String) {
        check(epoch==generation)
        val f=PairingProtocol.fields(text);check(f["v"]=="1"&&f["game"]=="sky-island"&&f["id"]==id)
        when(f["type"]){
            "game_state"->{check(f.keys==setOf("v","type","game","id","phase","detail")&&f["phase"]=="ready"&&f.getValue("detail").length<=200);mutable.value=mutable.value.copy(phase="ready",detail="已加入游戏房间")}
            "game_reply"->{check(f.keys==setOf("v","type","game","id","payload")&&f.getValue("payload").toByteArray().size<=1024);mutable.value=mutable.value.copy(reply=f.getValue("payload"))}
            else->error("不是游戏回执")
        }
    }
    @Synchronized fun input(id:String,payload:String){check(state.value.id==id&&state.value.phase=="ready");val text=packet("game_input",id,payload);GameBridgeProtocol.validateOutbound(text);check(outgoing?.trySend(text)?.isSuccess==true){"游戏输入拥堵"}}
    @Synchronized fun close(){generation++;runCatching{socket?.close()};socket=null;outgoing?.close();outgoing=null;job?.cancel();job=null;mutable.value=GameBridgeState(connected=address!=null,available=address!=null,detail=if(address==null)"请从游戏页扫码加入"else"已离开房间")}
    private fun packet(type:String,id:String,payload:String=""):String {val data=linkedMapOf<String,Any>("v" to 1,"type" to type,"game" to "sky-island","id" to id);if(type=="game_input")data["payload"]=payload;return gson.toJson(data)}
    private fun readLine(input:InputStream):String {val data=java.io.ByteArrayOutputStream();while(data.size()<4096){val byte=input.read();check(byte>=0);if(byte==10)return data.toByteArray().toString(Charsets.UTF_8);data.write(byte)};error("游戏消息过大")}
}
