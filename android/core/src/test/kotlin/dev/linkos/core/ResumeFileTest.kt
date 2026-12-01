package dev.linkos.core

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.nio.file.Files

class ResumeFileTest {
    @Test fun interruptedPrefixIsRehashedAndPublishedExactlyOnce() {
        val root=Files.createTempDirectory("resume-test").toFile()
        val bytes=ByteArray(TransferProtocol.CHUNK*2+17){it.toByte()}
        val hash=MessageDigest.getInstance("SHA-256").digest(bytes)
        val offer=FileControl("offer","a".repeat(32),"large.bin",bytes.size.toLong(),hash.joinToString(""){"%02x".format(it)})
        val sink=ByteArrayOutputStream()
        val dest=ReceiveDestination { object:PendingFile {
            override val stream=sink
            override fun commit()="saved"
            override fun abort(){sink.reset()}
        }}
        try {
            val first=ResumeFile.open(root,"b".repeat(64),offer,dest)
            first.stream.write(bytes,0,TransferProtocol.CHUNK+13);first.suspendFile()
            val other=ResumeFile.open(root,"c".repeat(64),offer,dest)
            assertEquals(0L,other.offset);other.abort()
            val next=ResumeFile.open(root,"b".repeat(64),offer.copy(id="d".repeat(32)),dest)
            val n=next.offset.toInt();assertEquals(TransferProtocol.CHUNK,n)
            next.stream.write(bytes,n,bytes.size-n);next.digest.update(bytes,n,bytes.size-n)
            assertArrayEquals(hash,next.digest.digest());assertEquals("saved",next.commit())
            assertArrayEquals(bytes,sink.toByteArray());assertFalse(root.walk().any {it.isFile})
        } finally {root.deleteRecursively()}
    }
}
