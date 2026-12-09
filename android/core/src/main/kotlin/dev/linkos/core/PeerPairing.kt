package dev.linkos.core

import com.google.gson.Gson
import java.security.SecureRandom

/** Ephemeral invitation; wall time is display/interoperability only, expiry is monotonic. */
class PeerPairingTicket(private val nanos:()->Long=System::nanoTime) {
    private var token=""
    private var acceptsWifi=false
    private var acceptsBluetooth=false
    private var deadline=0L
    fun create(name:String,id:String,endpoint:String,now:Long, bluetoothAlternate:Boolean=false):String {
        require(PairingProtocol.validName(name) && PairingProtocol.validId(id))
        if (endpoint != PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE) {
            PairingProtocol.validateEndpoint(endpoint)
            require(endpoint.startsWith("wss://"))
        }
        acceptsWifi=endpoint.startsWith("wss://")
        acceptsBluetooth=bluetoothAlternate || endpoint == PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE
        token=nonce();deadline=nanos()+120_000_000_000L
        val fields = mutableMapOf<String,Any>("v" to 1,"name" to name,"server_id" to id,"endpoint" to endpoint,"token" to token,"expires" to now+120)
        if (bluetoothAlternate) fields["alternate_endpoint"] = PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE
        return Gson().toJson(fields)
    }
    fun expired() = token.isNotEmpty() && nanos() >= deadline
    fun valid()=token.isNotEmpty() && !expired()
    fun consume(value:String, bluetooth:Boolean):Boolean {
        if (!(if (bluetooth) acceptsBluetooth else acceptsWifi)) return false
        return consume(value)
    }
    fun consume(value:String):Boolean {
        if(!valid() || !java.security.MessageDigest.isEqual(value.toByteArray(),token.toByteArray()))return false
        clear();return true
    }
    fun clear(){token="";deadline=0}
    companion object {
        fun nonce()=PairingProtocol.b64(ByteArray(32).also {SecureRandom().nextBytes(it)})
        fun endpoint(value:String,source:String):String {
            val f=PairingProtocol.fields(value)
            require(f.keys==setOf("v","type","endpoint") && f["v"]=="1" && f["type"]=="peer_endpoint")
            val endpoint=f.getValue("endpoint");PairingProtocol.validateEndpoint(endpoint)
            require(endpoint.startsWith("wss://") && java.net.URI(endpoint).host==source)
            return endpoint
        }
        fun encodeEndpoint(endpoint:String):String {
            PairingProtocol.validateEndpoint(endpoint);require(endpoint.startsWith("wss://"))
            return Gson().toJson(mapOf("v" to 1,"type" to "peer_endpoint","endpoint" to endpoint))
        }
        fun auth(text:String):AuthMessage {
            val f=PairingProtocol.fields(text)
            require(f.keys==setOf("v","mode","public_key","name","token","signature") && f["v"]=="1")
            return AuthMessage(mode=f.getValue("mode"),public_key=f.getValue("public_key"),name=f.getValue("name"),token=f.getValue("token"),signature=f.getValue("signature"))
        }
    }
}

/** The combination layer decides which existing features an authenticated peer may use. */
class PeerSessionRouter(private val desktop:SessionExtension,private val android:SessionExtension):SessionExtension {
    private var current:Pair<SecureConnection,SessionExtension>?=null
    override fun connected(target:PairingTarget,connection:SecureConnection) {
        current?.let {it.second.disconnected(it.first)}
        val route=if(connection.androidPeerV1)android else desktop
        current=connection to route;route.connected(target,connection)
    }
    override fun replaced(target: PairingTarget, previous: SecureConnection, connection: SecureConnection) {
        val route = if (connection.androidPeerV1) android else desktop
        val old = current
        if (old?.first !== previous || old.second !== route) {
            super.replaced(target, previous, connection)
            return
        }
        current = connection to route
        route.replaced(target, previous, connection)
    }
    override suspend fun frame(frame:SessionFrame){checkNotNull(current).second.frame(frame)}
    override fun disconnected(connection:SecureConnection){current?.takeIf {it.first===connection}?.let {current=null;it.second.disconnected(connection)}}
    override fun removed(peerId:String){desktop.removed(peerId);android.removed(peerId)}
    override fun renamed(peerId:String,name:String){current?.second?.renamed(peerId,name)}
}
