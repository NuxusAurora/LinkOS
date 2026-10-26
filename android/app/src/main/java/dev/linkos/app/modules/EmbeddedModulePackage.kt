package dev.linkos.app.modules

import android.content.Context
import android.util.AtomicFile
import dalvik.system.InMemoryDexClassLoader
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/** Optional bytes only. No gamepad UI, mapping, device identity or arbitrary module paths. */
internal class EmbeddedModulePackage(private val context:Context) {
    companion object {
        const val BASE="https://nuxusaurora.cn/updates/linkos/modules/gamepad/android-embedded/"
        private const val MAX=32*1024*1024
        private val lock=Any()
        private var generation=0L
        private fun read(input:InputStream,max:Int):ByteArray {
            val out=ByteArrayOutputStream();val buffer=ByteArray(65536)
            while(true){val n=input.read(buffer,0,minOf(buffer.size,max-out.size()+1));if(n<0)break;require(out.size()+n<=max){"组件文件过大"};out.write(buffer,0,n)}
            return out.toByteArray()
        }
    }
    private val folder get()=File(context.noBackupFilesDir,"modules/gamepad")
    private val record get()=AtomicFile(File(folder,"installed.json"))
    internal data class Offer(val code:Long,val version:String,val size:Int,val sha:String,val url:String) {
        companion object {
            fun parse(bytes:ByteArray):Offer {
                require(bytes.size in 1..8192){"组件清单过大"};val o=JSONObject(bytes.toString(Charsets.UTF_8))
                require(o.keys().asSequence().toSet()==setOf("v","module","platform","version","code","host_api","url","size","sha256")){"组件清单无效"}
                require(listOf("v","code","size","host_api").all{o.get(it) is Int || o.get(it) is Long}){"组件数值字段无效"}
                val code=o.getLong("code");val size=o.getLong("size");val version=o.getString("version");val sha=o.getString("sha256");val url=o.getString("url")
                require(o.getInt("v")==1 && o.getString("module")=="gamepad" && o.getString("platform")=="android-embedded" && o.getInt("host_api")==1 && code in 1..Int.MAX_VALUE && size in 1..MAX && version.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+")) && version.length<=32 && sha.matches(Regex("[a-f0-9]{64}")) && url=="$BASE$code/LinkOS-Gamepad.apk"){"组件版本不兼容"}
                return Offer(code,version,size.toInt(),sha,url)
            }
        }
    }
    fun installed():Boolean=synchronized(lock){record.baseFile.isFile || File(folder,"installed.json.bak").isFile}
    private fun verified():ByteArray {
        val bytes=record.openRead().use{read(it,16384)}
        val r=JSONObject(bytes.toString(Charsets.UTF_8));require(r.keys().asSequence().toSet()==setOf("manifest","signature"))
        val decoder=Base64.getDecoder();val manifest=decoder.decode(r.getString("manifest"));val signature=decoder.decode(r.getString("signature"))
        ModuleSignature.verify(manifest,signature);val offer=Offer.parse(manifest)
        val file=File(folder,"${offer.code}.apk");require(file.length()==offer.size.toLong()){"组件文件损坏，请卸载后重新下载"}
        val payload=file.inputStream().use{read(it,MAX)};checkPayload(offer,payload);return payload
    }
    private fun checkPayload(offer:Offer,bytes:ByteArray) {
        require(bytes.size==offer.size && MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}==offer.sha){"组件校验失败"}
    }
    fun install(manifest:ByteArray,signature:ByteArray,payload:ByteArray,expectedGeneration:Long?=null)=synchronized(lock) {
        check(expectedGeneration==null || expectedGeneration==generation){"组件下载已取消"}
        ModuleSignature.verify(manifest,signature);val offer=Offer.parse(manifest);checkPayload(offer,payload)
        check(!installed()){"手柄组件已下载"}
        check(folder.mkdirs() || folder.isDirectory)
        val file=File(folder,"${offer.code}.apk")
        try {
            check(!file.exists() || file.delete())
            file.outputStream().use{out->check(file.setReadOnly());out.write(payload);out.fd.sync()}
            val data=JSONObject().put("manifest",Base64.getEncoder().encodeToString(manifest)).put("signature",Base64.getEncoder().encodeToString(signature)).toString().toByteArray()
            val output=record.startWrite();try{output.write(data);record.finishWrite(output)}catch(e:Throwable){record.failWrite(output);throw e}
        }catch(e:Throwable){file.delete();throw e}
    }
    fun download(ensureActive:()->Unit={}) {
        val started=synchronized(lock){check(!installed()){"手柄组件已下载"};generation}
        val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).connectTimeout(10,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS).callTimeout(120,TimeUnit.SECONDS).build()
        try {
            fun get(url:String,max:Int)=client.newCall(Request.Builder().url(url).build()).execute().use{response->
                check(response.isSuccessful){"手柄组件暂时无法下载"};val body=checkNotNull(response.body);check(body.contentLength()<=max){"组件下载过大"}
                body.byteStream().use{read(it,max)}.also{ensureActive()}
            }
            val manifest=get(BASE+"latest.json",8192);val signature=get(BASE+"latest.json.sig",2048)
            ModuleSignature.verify(manifest,signature);val offer=Offer.parse(manifest);val payload=get(offer.url,offer.size);ensureActive();install(manifest,signature,payload,started)
        }finally{client.connectionPool.evictAll();client.dispatcher.executorService.shutdown()}
    }
    fun loadEntry():Class<*> = synchronized(lock) {
        // Load only the verified bytes, never re-open a path after verification.
        val payload=verified();val dex=mutableMapOf<Int,ByteBuffer>();var expanded=0;var entries=0
        ZipInputStream(payload.inputStream()).use{zip->
            while(true){val entry=zip.nextEntry?:break;require(++entries<=4096){"组件条目过多"}
                val bytes=read(zip,MAX-expanded);expanded+=bytes.size
                if(entry.name.matches(Regex("classes([2-9][0-9]*)?\\.dex"))){
                    val number=entry.name.removePrefix("classes").removeSuffix(".dex").ifEmpty{"1"}.toInt()
                    require(number in 1..8 && !dex.containsKey(number)){"组件代码格式无效"}
                    dex[number]=ByteBuffer.wrap(bytes)
                }
            }
        }
        require(dex.isNotEmpty() && dex.keys.sorted()==(1..dex.size).toList()){"组件代码缺失"}
        val loader=InMemoryDexClassLoader(dex.toSortedMap().values.toTypedArray(),context.classLoader)
        loader.loadClass("dev.linkos.gamepad.EmbeddedGamepad").also{require(it.classLoader===loader){"组件入口无效"}}
    }
    /** Caller stops the UI/control lease first; only this fixed private folder is removed. */
    fun uninstall()=synchronized(lock){generation++;check(!folder.exists() || folder.deleteRecursively()){"组件文件未完全移除，请重试"}}
}
