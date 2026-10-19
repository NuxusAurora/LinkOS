package dev.linkos.app.update

import java.io.InputStream
import java.io.OutputStream

/** Counts only successfully written bytes. Caller owns streams, partial-file rollback and state. */
internal fun copyUpdateDownload(input:InputStream,output:OutputStream,expected:Long,allowed:()->Boolean,onProgress:(Long,Long)->Unit){
    require(expected>0)
    val buffer=ByteArray(65536);var done=0L;var last=System.nanoTime()
    onProgress(0,expected)
    while(true){
        check(allowed()){ "自动更新已关闭" }
        val count=input.read(buffer);if(count<0)break
        check(count.toLong()<=expected-done){ "下载大小无效" }
        output.write(buffer,0,count);done+=count
        val now=System.nanoTime()
        if(now-last>=100_000_000L){onProgress(done,expected);last=now}
    }
    check(done==expected){ "下载不完整" }
    onProgress(done,expected)
}
