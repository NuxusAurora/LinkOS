package dev.linkos.core

/** Resolves routing hints for an existing identity. Never pairs or modifies trust. */
fun interface TrustedDeviceResolver { suspend fun resolve(serverId: String): List<String> }
object TrustedDiscoveryProtocol {
    const val LIMIT = 512
    const val PORT = 53318
    fun probe(id:String, nonce:String):String {
        require(id.matches(Regex("[0-9a-f]{64}")) && PairingProtocol.decode(nonce).size==32)
        return """{"v":1,"type":"trusted_probe","server_id":"$id","nonce":"$nonce"}"""
    }
    fun endpoint(id:String,nonce:String,text:String,source:String):String {
        require(text.toByteArray(Charsets.UTF_8).size<=LIMIT)
        val f=mutableMapOf<String,String>()
        com.google.gson.stream.JsonReader(java.io.StringReader(text)).use {reader->
            reader.strictness=com.google.gson.Strictness.STRICT
            reader.beginObject()
            while(reader.hasNext()) {
                val key=reader.nextName();require(key !in f)
                require(reader.peek()==if(key=="v" || key=="port")com.google.gson.stream.JsonToken.NUMBER else com.google.gson.stream.JsonToken.STRING)
                f[key]=reader.nextString()
            }
            reader.endObject();require(reader.peek()==com.google.gson.stream.JsonToken.END_DOCUMENT)
        }
        require(f.keys==setOf("v","type","server_id","nonce","port") && f["v"]=="1" && f["type"]=="trusted_offer" && f["server_id"]==id && f["nonce"]==nonce)
        require(PairingProtocol.decode(nonce).size==32)
        val port=f.getValue("port");require(port.matches(Regex("[1-9][0-9]{0,4}")))
        return "wss://$source:$port/linkos".also(PairingProtocol::validateEndpoint)
    }
}
