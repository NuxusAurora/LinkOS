package dev.linkos.core

import java.net.URI

/** Separate namespace from device pairing; no identities or trusted-device persistence. */
data class GameRoomAddress(val host:String,val port:Int,val room:String,val key:String,val pin:String) {
    override fun toString()="GameRoomAddress(redacted)"
    companion object {
        fun parse(text:String):GameRoomAddress {
            require(text.length in 1..1024){"游戏房间码无效"}
            val uri=URI(text)
            require(uri.scheme=="linkos-game" && uri.rawAuthority=="join" && uri.rawPath.isNullOrEmpty() && uri.rawFragment==null)
            val fields=linkedMapOf<String,String>()
            for(part in uri.rawQuery.orEmpty().split('&')) {
                val pair=part.split('=');require(pair.size==2 && fields.put(pair[0],pair[1])==null)
            }
            require(fields.keys==setOf("v","game","host","port","room","key","pin") && fields["v"]=="1" && fields["game"]=="sky-island")
            val host=fields.getValue("host");val parts=host.split('.')
            require(parts.size==4 && parts.all{it.matches(Regex("0|[1-9][0-9]{0,2}")) && it.toInt() in 0..255})
            val a=parts.map(String::toInt)
            require(a[0]==10 || a[0]==172&&a[1] in 16..31 || a[0]==192&&a[1]==168 || a[0]==169&&a[1]==254 || a[0]==127)
            val port=fields.getValue("port");require(port.matches(Regex("[1-9][0-9]{0,4}")) && port.toInt() in 1..65535)
            for((name,size) in listOf("room" to 32,"key" to 64,"pin" to 64))require(fields.getValue(name).matches(Regex("[0-9a-f]{$size}")))
            return GameRoomAddress(host,port.toInt(),fields.getValue("room"),fields.getValue("key"),fields.getValue("pin"))
        }
    }
}
