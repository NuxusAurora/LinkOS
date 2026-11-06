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
internal enum class SignedFeatureSpec(val id:String,val base:String,val file:String,val entry:String){
 GAMEPAD("gamepad","https://nuxusaurora.cn/updates/linkos/modules/gamepad/android-embedded/","LinkOS-Gamepad.apk","dev.linkos.gamepad.EmbeddedGamepad"),
 SKY_ISLAND("sky-island","https://nuxusaurora.cn/updates/linkos/games/sky-island/android-embedded/","LinkOS-SkyIsland.apk","dev.linkos.skyisland.EmbeddedSkyIsland");
 val lock=Any();var generation=0L
}
internal class EmbeddedModulePackage(private val context:Context,private val spec:SignedFeatureSpec=SignedFeatureSpec.GAMEPAD) {
    companion object {
        const val BASE="https://nuxusaurora.cn/updates/linkos/modules/gamepad/android-embedded/"
        private const val MAX=32*1024*1024
        private fun read(input:InputStream,max:Int):ByteArray {
            val out=ByteArrayOutputStream();val buffer=ByteArray(65536)
            while(true){val n=input.read(buffer,0,minOf(buffer.size,max-out.size()+1));if(n<0)break;require(out.size()+n<=max){"组件文件过大"};out.write(buffer,0,n)}
            return out.toByteArray()
        }
    }
    private val folder get()=File(context.noBackupFilesDir,"modules/${spec.id}")
    private val record get()=AtomicFile(File(folder,"installed.json"))
    private fun digest(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
    internal data class Offer(val code:Long,val version:String,val size:Int,val sha:String,val url:String) {
        companion object {
            fun parse(bytes:ByteArray,spec:SignedFeatureSpec=SignedFeatureSpec.GAMEPAD):Offer {
                require(bytes.size in 1..8192){"组件清单过大"};val o=JSONObject(bytes.toString(Charsets.UTF_8))
                require(o.keys().asSequence().toSet()==setOf("v","module","platform","version","code","host_api","url","size","sha256")){"组件清单无效"}
                require(listOf("v","code","size","host_api").all{o.get(it) is Int || o.get(it) is Long}){"组件数值字段无效"}
                val code=o.getLong("code");val size=o.getLong("size");val version=o.getString("version");val sha=o.getString("sha256");val url=o.getString("url")
                require(o.getInt("v")==1 && o.getString("module")==spec.id && o.getString("platform")=="android-embedded" && o.getInt("host_api")==1 && code in 1..Int.MAX_VALUE && size in 1..MAX && version.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+")) && version.length<=32 && sha.matches(Regex("[a-f0-9]{64}")) && url=="${spec.base}$code/${spec.file}"){"组件版本不兼容"}
                return Offer(code,version,size.toInt(),sha,url)
            }
        }
    }
    fun installed():Boolean=synchronized(spec.lock){record.baseFile.isFile || File(folder,"installed.json.bak").isFile}
    private fun signedRecord():Pair<ByteArray,ByteArray> {
        val bytes=record.openRead().use{read(it,16384)}
        val r=JSONObject(bytes.toString(Charsets.UTF_8));require(r.keys().asSequence().toSet()==setOf("manifest","signature"))
        val decoder=Base64.getDecoder();val manifest=decoder.decode(r.getString("manifest"));val signature=decoder.decode(r.getString("signature"))
        require(manifest.size<=8192 && signature.size<=2048)
        ModuleSignature.verify(manifest,signature);Offer.parse(manifest,spec);return manifest to signature
    }
    fun installedVersion():String?=synchronized(spec.lock){runCatching{Offer.parse(signedRecord().first,spec).version}.getOrNull()}
    private fun verified():ByteArray {
        val offer=Offer.parse(signedRecord().first,spec)
        val file=File(folder,"${offer.code}.apk");require(file.length()==offer.size.toLong()){"组件文件损坏，请卸载后重新下载"}
        val payload=file.inputStream().use{read(it,MAX)};checkPayload(offer,payload);return payload
    }
    private fun checkPayload(offer:Offer,bytes:ByteArray) {
        require(bytes.size==offer.size && MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}==offer.sha){"组件校验失败"}
    }
    fun install(manifest:ByteArray,signature:ByteArray,payload:ByteArray,expectedGeneration:Long?=null)=synchronized(spec.lock) {
        check(expectedGeneration==null || expectedGeneration==spec.generation){"组件下载已取消"}
        ModuleSignature.verify(manifest,signature);val offer=Offer.parse(manifest,spec);checkPayload(offer,payload)
        check(!installed()){"组件已下载"}
        check(folder.mkdirs() || folder.isDirectory)
        val file=File(folder,"${offer.code}.apk")
        try {
            check(!file.exists() || file.delete())
            file.outputStream().use{out->check(file.setReadOnly());out.write(payload);out.fd.sync()}
            val data=JSONObject().put("manifest",Base64.getEncoder().encodeToString(manifest)).put("signature",Base64.getEncoder().encodeToString(signature)).toString().toByteArray()
            val output=record.startWrite();try{output.write(data);record.finishWrite(output)}catch(e:Throwable){record.failWrite(output);throw e}
        }catch(e:Throwable){file.delete();throw e}
    }
    private data class Fetched(val manifest:ByteArray,val signature:ByteArray,val payload:ByteArray)
    private fun fetch(ensureActive:()->Unit,current:Offer?=null):Fetched? {
        val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).connectTimeout(10,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS).callTimeout(120,TimeUnit.SECONDS).build()
        try {
            fun get(url:String,max:Int)=client.newCall(Request.Builder().url(url.replaceFirst("https://nuxusaurora.cn/updates/linkos/","https://space.nuxusaurora.com/updates/linkos/")).build()).execute().use{response->
                check(response.isSuccessful){"组件暂时无法下载"};val body=checkNotNull(response.body);check(body.contentLength()<=max){"组件下载过大"}
                body.byteStream().use{read(it,max)}.also{ensureActive()}
            }
            val manifest=get(spec.base+"latest.json",8192);val signature=get(spec.base+"latest.json.sig",2048)
            ModuleSignature.verify(manifest,signature);val offer=Offer.parse(manifest,spec)
            if(current!=null){
                if(offer==current)return null
                check(offer.code>current.code){"服务器游戏版本无效，已保留当前版本"}
            }
            val payload=get(offer.url,offer.size);ensureActive();return Fetched(manifest,signature,payload)
        }finally{client.connectionPool.evictAll();client.dispatcher.executorService.shutdown()}
    }
    fun download(ensureActive:()->Unit={}) {
        val started=synchronized(spec.lock){check(!installed()){"组件已下载"};spec.generation}
        val f=checkNotNull(fetch(ensureActive));ensureActive();install(f.manifest,f.signature,f.payload,started)
    }
    internal data class PendingUpdate(val manifest:ByteArray,val signature:ByteArray,val payload:ByteArray,val generation:Long,val recordHash:String)
    private data class Baseline(val generation:Long,val hash:String,val offer:Offer)
    private fun baseline():Baseline=synchronized(spec.lock){
        check(spec==SignedFeatureSpec.SKY_ISLAND){"组件不支持此操作"}
        val manifest=signedRecord().first
        Baseline(spec.generation,digest(record.openRead().use{read(it,16384)}),Offer.parse(manifest,spec))
    }
    private fun unchanged(b:Baseline){check(spec.generation==b.generation && digest(record.openRead().use{read(it,16384)})==b.hash){"游戏更新已取消"}}
    private fun stage(b:Baseline,f:Fetched):PendingUpdate?=synchronized(spec.lock){
        unchanged(b);ModuleSignature.verify(f.manifest,f.signature);val o=Offer.parse(f.manifest,spec)
        if(o==b.offer)return@synchronized null
        check(o.code>b.offer.code){"服务器游戏版本无效，已保留当前版本"};checkPayload(o,f.payload)
        PendingUpdate(f.manifest,f.signature,f.payload,b.generation,b.hash)
    }
    /** Prepare bytes first; the caller ends its controller/room lease before activation. */
    fun prepareUpdate(ensureActive:()->Unit={}):PendingUpdate? {
        val b=baseline();val f=fetch(ensureActive,b.offer);ensureActive()
        return if(f==null)synchronized(spec.lock){unchanged(b);null}else stage(b,f)
    }
    internal fun prepareUpdate(manifest:ByteArray,signature:ByteArray,payload:ByteArray):PendingUpdate?=stage(baseline(),Fetched(manifest,signature,payload))
    fun activateUpdate(next:PendingUpdate)=synchronized(spec.lock){
        val b=baseline();check(next.generation==b.generation && next.recordHash==b.hash){"游戏更新已取消"}
        ModuleSignature.verify(next.manifest,next.signature);val o=Offer.parse(next.manifest,spec);check(o.code>b.offer.code);checkPayload(o,next.payload)
        val file=File(folder,"${o.code}.apk")
        try{
            check(!file.exists()||file.delete())
            file.outputStream().use{out->check(file.setReadOnly());out.write(next.payload);out.fd.sync()}
            val data=JSONObject().put("manifest",Base64.getEncoder().encodeToString(next.manifest)).put("signature",Base64.getEncoder().encodeToString(next.signature)).toString().toByteArray()
            val out=record.startWrite();try{out.write(data);record.finishWrite(out)}catch(e:Throwable){record.failWrite(out);throw e}
        }catch(e:Throwable){file.delete();throw e}
        File(folder,"${b.offer.code}.apk").delete()
        Unit
    }
    fun loadEntry():Class<*> = synchronized(spec.lock) {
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
        loader.loadClass(spec.entry).also{require(it.classLoader===loader){"组件入口无效"}}
    }
    /** Caller stops the UI/control lease first; only this fixed private folder is removed. */
    fun uninstall()=synchronized(spec.lock){spec.generation++;check(!folder.exists() || folder.deleteRecursively()){"组件文件未完全移除，请重试"}}
}
