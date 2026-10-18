package dev.linkos.core

import com.google.gson.Strictness
import com.google.gson.stream.*
import java.io.*
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

data class DeltaOffer(val baseVersion:String,val targetVersion:String,val baseSize:Long,val baseSha:String,val targetSize:Long,val targetSha:String,val patchSize:Long,val patchSha:String) {
    fun matches(baseVersion:String,targetVersion:String,targetSize:Long,targetSha:String)=this.baseVersion==baseVersion && this.targetVersion==targetVersion && this.targetSize==targetSize && this.targetSha==targetSha && patchSize<targetSize
    companion object {
        fun parse(text:String):DeltaOffer {
            require(text.toByteArray().size<=16384)
            val numeric=setOf("base_size","target_size","patch_size");val keys=numeric+setOf("format","base_version","target_version","base_sha256","target_sha256","patch_sha256");val values=mutableMapOf<String,String>()
            JsonReader(StringReader(text)).use {r->r.strictness=Strictness.STRICT;r.beginObject();while(r.hasNext()){val key=r.nextName();require(key in keys && key !in values);require(r.peek()==if(key in numeric)JsonToken.NUMBER else JsonToken.STRING);values[key]=r.nextString()};r.endObject();require(r.peek()==JsonToken.END_DOCUMENT)}
            require(values.keys==keys && values["format"]=="linkos-copy-v1")
            fun number(key:String):Long {val value=values.getValue(key);require(value.matches(Regex("[1-9][0-9]*")));return value.toLong().also {require(it<=BinaryDelta.MAX)}}
            for(key in setOf("base_version","target_version"))require(values.getValue(key).matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+")))
            for(key in setOf("base_sha256","target_sha256","patch_sha256"))require(values.getValue(key).matches(Regex("[0-9a-f]{64}")))
            return DeltaOffer(values.getValue("base_version"),values.getValue("target_version"),number("base_size"),values.getValue("base_sha256"),number("target_size"),values.getValue("target_sha256"),number("patch_size"),values.getValue("patch_sha256"))
        }
    }
}

/** Converts complete packages in private staging only. No installation/network/business dependencies. */
object BinaryDelta {
    const val MAX=350L*1024*1024
    fun sha(file:File):String {val digest=MessageDigest.getInstance("SHA-256");file.inputStream().use {input->val buffer=ByteArray(65536);while(true){val n=input.read(buffer);if(n<0)break;digest.update(buffer,0,n)}};return digest.digest().joinToString(""){"%02x".format(it)}}
    fun apply(base:File,patch:File,output:File,offer:DeltaOffer) {
        require(!output.exists() && output.canonicalFile!=base.canonicalFile && output.canonicalFile!=patch.canonicalFile)
        require(offer.baseSize in 1..MAX && offer.targetSize in 1..MAX && offer.patchSize in 1..MAX)
        require(base.length()==offer.baseSize && sha(base)==offer.baseSha && patch.length()==offer.patchSize && sha(patch)==offer.patchSha)
        try {
            RandomAccessFile(base,"r").use {old->DataInputStream(GZIPInputStream(patch.inputStream())).use {data->output.outputStream().use {out->
                fun bytes(n:Int)=ByteArray(n).also {data.readFully(it)}
                fun u64()=java.lang.Long.reverseBytes(data.readLong()).also {require(it>=0)}
                fun u32()=Integer.toUnsignedLong(Integer.reverseBytes(data.readInt()))
                require(bytes(8).contentEquals("LINKOSD1".toByteArray()) && u64()==offer.targetSize)
                require(bytes(32).joinToString(""){"%02x".format(it)}==offer.baseSha && bytes(32).joinToString(""){"%02x".format(it)}==offer.targetSha)
                var total=0L;var operations=0;val buffer=ByteArray(65536)
                while(true){val op=data.readUnsignedByte();if(op==255)break;require(++operations<=131072)
                    val length:Long
                    when(op){0->{val offset=u64();length=u32();require(offset<=offer.baseSize && length<=offer.baseSize-offset);old.seek(offset)};1->length=u32();else->error("Invalid delta operation")}
                    require(length>0 && length<=offer.targetSize-total);var remaining=length
                    while(remaining>0){val count=minOf(buffer.size.toLong(),remaining).toInt();if(op==0)old.readFully(buffer,0,count)else data.readFully(buffer,0,count);out.write(buffer,0,count);remaining-=count}
                    total+=length
                }
                require(total==offer.targetSize && data.read()==-1)
            }}}
            require(sha(output)==offer.targetSha)
        }catch(error:Throwable){output.delete();throw error}
    }
}
