package dev.linkos.core

import java.io.File
import java.io.RandomAccessFile
import java.io.OutputStream
import java.security.MessageDigest

/** Private app staging. Publication still uses the user's normal receive destination. */
internal class ResumeFile(private val path:File, private val target:ReceiveDestination,
    private val offer:FileControl):PendingFile {
    private val file=RandomAccessFile(path,"rw")
    val digest=MessageDigest.getInstance("SHA-256")
    val offset:Long
    init {
        try {
            check(file.channel.tryLock()!=null){"断点正在使用"}
            val length=file.length()
            offset=if(length in 0..offer.size) length/TransferProtocol.CHUNK*TransferProtocol.CHUNK else 0
            file.setLength(offset)
            val buffer=ByteArray(TransferProtocol.CHUNK)
            while(file.filePointer<offset) {file.readFully(buffer);digest.update(buffer)}
        } catch(e:Throwable){file.close();throw e}
    }
    override val stream=object:OutputStream(){
        override fun write(b:Int)=file.write(b)
        override fun write(b:ByteArray,off:Int,len:Int)=file.write(b,off,len)
    }
    fun suspendFile(){if(published!=null)abort() else file.close()}
    private var published:PendingFile?=null
    override fun commit():String {
        file.fd.sync();file.seek(0)
        val dest=target.create(offer)
        try {
            val buffer=ByteArray(TransferProtocol.CHUNK)
            while(true){val n=file.read(buffer);if(n<0)break;dest.stream.write(buffer,0,n)}
            val location=dest.commit();published=dest;file.close();path.delete();return location
        } catch(e:Throwable){dest.discard();throw e}
    }
    override fun abort(){file.close();path.delete();published?.discard()}
    companion object {
        fun open(dir:File,peer:String,o:FileControl,destination:ReceiveDestination):ResumeFile {
            require(PairingProtocol.validId(peer) && PairingProtocol.validId(o.sha256))
            val root=File(dir,peer);check(root.isDirectory || root.mkdirs())
            val key=MessageDigest.getInstance("SHA-256").digest(o.name.toByteArray()).take(8).joinToString(""){"%02x".format(it)}
            val path=File(root,o.sha256+"-"+o.size+"-"+key+".part")
            // Each trusted peer keeps at most its current interrupted ordinary file.
            root.listFiles()?.filter {it!=path && it.name.endsWith(".part")}?.forEach {other->
                runCatching {RandomAccessFile(other,"rw").use {f->f.channel.tryLock()?.use {other.delete()}}}
            }
            return ResumeFile(path,destination,o)
        }
    }
}
