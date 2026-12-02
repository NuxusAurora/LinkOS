package dev.linkos.core

import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Base64

/** Deliberately small RFC6455 server adapter: one bounded, unfragmented message per frame. */
object PeerWebSocket {
    data class Frame(val opcode:Int,val bytes:ByteArray)
    data class Capabilities(val content:Boolean,val names:Boolean,val notifications:Boolean=false,val resumeFiles:Boolean=false, val mesh:Boolean=false, val resumeOffer:Boolean=false)
    fun upgrade(input:InputStream,output:OutputStream,resumeEnabled:Boolean=false):Capabilities {
        val bytes=java.io.ByteArrayOutputStream()
        var tail=0
        while(bytes.size()<8192) {
            val b=input.read();require(b>=0);bytes.write(b)
            tail=(tail shl 8) or b
            if(bytes.size()>=4 && tail==0x0d0a0d0a)break
        }
        val request=bytes.toString(Charsets.US_ASCII.name())
        require(request.endsWith("\r\n\r\n"))
        val lines=request.split("\r\n")
        require(lines.first()=="GET /linkos HTTP/1.1")
        val headers=linkedMapOf<String,String>()
        for(line in lines.drop(1).filter {it.isNotEmpty()}) {
            val index=line.indexOf(':');require(index>0)
            val name=line.substring(0,index).lowercase(java.util.Locale.ROOT)
            require(name !in headers);headers[name]=line.substring(index+1).trim()
        }
        require(headers["upgrade"]?.equals("websocket",true)==true)
        require(headers["connection"]?.split(',')?.any {it.trim().equals("upgrade",true)}==true)
        require(headers["sec-websocket-version"]=="13" && headers["x-linkos-android-peer"]=="1")
        require("origin" !in headers)
        val key=headers.getValue("sec-websocket-key")
        require(PairingProtocol.decode(key).size==16 && headers["host"]?.isNotEmpty()==true)
        val accept=Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key+"258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray(Charsets.US_ASCII)))
        val resumeOffer = headers[TransferProtocol.RESUME_OFFER_HEADER.lowercase(java.util.Locale.ROOT)] == "1"
        val resumeFiles = !resumeOffer && (headers["x-linkos-file-resume"] == "1" ||
            (resumeEnabled && headers["x-linkos-file-resume"] == "supported"))
        val names=headers["x-linkos-name-sync"]=="1"
        val content=headers["x-linkos-content"]=="1"
        val notifications=headers["x-linkos-peer-notifications"]=="1"
        val mesh = headers["x-linkos-mesh"] == "1"
        output.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: $accept\r\nX-LinkOS-Android-Peer: 1\r\n"+
            (if(mesh)"X-LinkOS-Mesh: 1\r\n" else "")+(if(resumeOffer)"${TransferProtocol.RESUME_OFFER_HEADER}: 1\r\n" else "")+(if(resumeFiles)"X-LinkOS-File-Resume: 1\r\n" else "")+(if(names)"X-LinkOS-Name-Sync: 1\r\n" else "")+(if(content)"X-LinkOS-Content: 1\r\n" else "")+(if(notifications)"X-LinkOS-Peer-Notifications: 1\r\n" else "")+"\r\n").toByteArray(Charsets.US_ASCII))
        output.flush()
        return Capabilities(content,names,notifications,resumeFiles,mesh,resumeOffer)
    }
    private fun byte(input:InputStream)=input.read().also {require(it>=0){"连接已关闭"}}
    private fun readFully(input:InputStream,bytes:ByteArray) {
        var offset=0
        while(offset<bytes.size){val read=input.read(bytes,offset,bytes.size-offset);require(read>0){"连接已关闭"};offset+=read}
    }
    fun read(input:InputStream):Frame {
        val first=byte(input);val second=byte(input)
        require(first and 0x70==0 && first and 0x80!=0 && second and 0x80!=0)
        val opcode=first and 15;require(opcode in setOf(1,2,8,9,10))
        val marker=second and 127
        var size=marker.toLong()
        if(marker==126){size=(byte(input)*256+byte(input)).toLong();require(size>=126)}
        if(marker==127){size=0;repeat(8){val b=byte(input);require(size<=0x00FFFFFFFFFFFFFFL);size=(size shl 8) or b.toLong()};require(size>=65536)}
        val limit=if(opcode>=8)125 else if(opcode==1)4096 else TransferProtocol.HEADER+TransferProtocol.CHUNK
        require(size in 0..limit.toLong() && !(opcode==8 && size==1L))
        val mask=ByteArray(4).also {readFully(input,it)}
        val data=ByteArray(size.toInt()).also {readFully(input,it)}
        for(i in data.indices)data[i]=(data[i].toInt() xor mask[i%4].toInt()).toByte()
        return Frame(opcode,data)
    }
    fun write(output:OutputStream,frame:Frame) {
        val size=frame.bytes.size
        require(frame.opcode in setOf(1,2,8,9,10) && size<=TransferProtocol.HEADER+TransferProtocol.CHUNK)
        output.write(0x80 or frame.opcode)
        when {size<126->output.write(size);size<=65535->{output.write(126);output.write(size ushr 8);output.write(size)}
            else->{output.write(127);repeat(4){output.write(0)};for(shift in listOf(24,16,8,0))output.write(size ushr shift)}}
        output.write(frame.bytes);output.flush()
    }
}
