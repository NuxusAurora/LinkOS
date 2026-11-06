package dev.linkos.app.update

import android.app.*
import android.content.*
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import dev.linkos.app.R
import dev.linkos.core.AppUpdateOffer
import dev.linkos.core.AppUpdateNotes
import dev.linkos.core.BinaryDelta
import dev.linkos.core.DeltaOffer
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class UpdateState(val enabled:Boolean=true,val phase:String="idle",val detail:String="等待检查更新",val version:String="",val ready:Boolean=false,val downloaded:Long=0,val total:Long?=null,val available:Boolean=false,val notice:Long=0,val notes:String=""){
    val working get()=phase in setOf("checking","downloading","rebuilding","verifying")
}

/** Network and package validation only. Android's installer owns installation consent and replacement. */
class AppUpdates(private val app:Application,private val scope:CoroutineScope,private val notesSource:(suspend (AppUpdateOffer)->String)?=null,private val offerSource:(suspend ()->AppUpdateOffer)?=null){
    private val prefs=app.getSharedPreferences("linkos-updates",0)
    private val mutable=MutableStateFlow(UpdateState(enabled=prefs.getBoolean("enabled",true)))
    val state=mutable.asStateFlow()
    private val busy=AtomicBoolean(false)
    private val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).connectTimeout(10,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS).callTimeout(10,TimeUnit.MINUTES).build()
    @Volatile private var offer:AppUpdateOffer?=null
    private fun announcement(next:AppUpdateOffer):String {
        val notesClient=client.newBuilder().callTimeout(5,TimeUnit.SECONDS).readTimeout(5,TimeUnit.SECONDS).build()
        return notesClient.newCall(Request.Builder().url("https://space.nuxusaurora.com/updates/linkos/windows/${next.version}/latest.json").build()).execute().use {r->
            check(r.isSuccessful);checkNotNull(r.body).byteStream().use {input->
                val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(4096)
                while(true){val count=input.read(buffer);if(count<0)break;check(output.size()+count<=16384);output.write(buffer,0,count)}
                AppUpdateNotes.parse(output.toString("UTF-8"),next.version)
            }
        }
    }
    private val root get()=File(app.cacheDir,"updates").apply {check(mkdirs() || isDirectory)}
    init {scope.launch {withContext(Dispatchers.IO){runCatching {val code=installed().longVersionCode;root.listFiles().orEmpty().forEach {file->val match=Regex("LinkOS-([0-9]+)\\.(apk|partial)").matchEntire(file.name);if(match!=null && match.groupValues[1].toLongOrNull()?.let {it<=code}==true && file.canonicalFile.parentFile==root.canonicalFile)file.delete()}}};delay(15_000);while(isActive){if(state.value.enabled)checkForUpdate();delay(6*60*60*1000L)}}}
    fun setEnabled(value:Boolean){val wasEnabled=state.value.enabled;check(prefs.edit().putBoolean("enabled",value).commit());mutable.update {it.copy(enabled=value)};if(!value)app.getSystemService(NotificationManager::class.java).cancel(7601)else if(!wasEnabled)scope.launch {checkForUpdate()}}
    private fun status(phase:String,detail:String){mutable.update {it.copy(phase=phase,detail=detail,ready=false,downloaded=0,total=null)}}
    private fun downloading(detail:String,total:Long){mutable.update {it.copy(phase="downloading",detail=detail,ready=false,downloaded=0,total=total)}}
    private fun progress(done:Long,total:Long){mutable.update {it.copy(downloaded=done,total=total)}}
    suspend fun checkForUpdate(manual:Boolean=false)=withContext(Dispatchers.IO){
        if(!busy.compareAndSet(false,true))return@withContext
        try{
            val wasReady=state.value.ready;val previous=offer;status("checking","正在检查新版")
            val next=offerSource?.invoke()?:client.newCall(Request.Builder().url("https://space.nuxusaurora.com/updates/linkos/android/latest.json").build()).execute().use {r->check(r.isSuccessful);checkNotNull(r.body).byteStream().use {input->val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(4096);while(true){val count=input.read(buffer);if(count<0)break;check(output.size()+count<=16384);output.write(buffer,0,count)};AppUpdateOffer.parse(output.toString("UTF-8"))}}
            if(!manual && !state.value.enabled){status("disabled","自动更新已关闭");return@withContext}
            if(next.code<=installed().longVersionCode){offer=null;status("current","已是最新版本");mutable.update {it.copy(version=installed().versionName.orEmpty(),available=false,notes="")};return@withContext}
            val notes=try{notesSource?.invoke(next)?:if(offerSource==null)announcement(next)else ""}catch(error:Exception){if(error is CancellationException)throw error;""}
            if(!manual && !state.value.enabled){status("disabled","自动更新已关闭");return@withContext}
            offer=next
            mutable.update {it.copy(phase=if(wasReady && previous==next)"ready"else"available",detail="已检测到新版本 ${next.version}",version=next.version,available=true,ready=wasReady && previous==next,notice=it.notice+1,notes=notes)}
            announce(next)
        }catch(error:Exception){status(if(!state.value.enabled && !manual)"disabled"else"failed",if(!state.value.enabled && !manual)"自动更新已关闭"else"暂时无法检查更新，保留当前版本");if(error is CancellationException)throw error}
        finally{busy.set(false)}
    }
    suspend fun downloadUpdate()=withContext(Dispatchers.IO){
        if(!busy.compareAndSet(false,true))return@withContext
        try{
            val next=checkNotNull(offer)
            mutable.update {it.copy(version=next.version)};status("verifying","正在校验新版")
            val file=File(root,"LinkOS-${next.code}.apk")
            if(!runCatching {verify(file,next)}.getOrDefault(false)){
                val partial=File(root,"LinkOS-${next.code}.partial")
                try{if(!tryDelta(next,partial,true)){
                    downloading("正在下载新版",next.size)
                    client.newCall(Request.Builder().url(next.url).build()).execute().use {r->
                    check(r.isSuccessful);val body=checkNotNull(r.body);check(body.contentLength()==-1L || body.contentLength()==next.size)
                    body.byteStream().use {input->partial.outputStream().use {output->copyUpdateDownload(input,output,next.size,{true},::progress)}}
                }};status("verifying","正在校验新版");check(verify(partial,next));check(!file.exists() || file.delete());check(partial.renameTo(file))}finally{partial.delete()}
            }
            offer=next;status("ready","新版已就绪，等待系统安装确认");mutable.update {it.copy(ready=true)}
        }catch(error:Exception){status("failed","暂时无法下载新版，保留当前版本");if(error is CancellationException)throw error}
        finally{busy.set(false)}
    }
    private fun tryDelta(next:AppUpdateOffer,output:File,manual:Boolean):Boolean {
        val patch=File(root,"delta.partial")
        return try {
            check(!output.exists() || output.delete())
            status("checking","正在检查差分更新")
            val info=client.newCall(Request.Builder().url("https://space.nuxusaurora.com/updates/linkos/android/${next.code}/delta.json").build()).execute().use {r->
                check(r.isSuccessful);checkNotNull(r.body).byteStream().use {input->val bytes=java.io.ByteArrayOutputStream();val buffer=ByteArray(4096);while(true){val n=input.read(buffer);if(n<0)break;check(bytes.size()+n<=16384);bytes.write(buffer,0,n)};DeltaOffer.parse(bytes.toString("UTF-8"))}
            }
            check(info.matches(installed().versionName.orEmpty(),next.version,next.size,next.sha))
            status("verifying","正在校验差分基线")
            val base=File(app.applicationInfo.sourceDir);check(base.isFile && base.length()==info.baseSize && BinaryDelta.sha(base)==info.baseSha)
            downloading("正在下载差分更新",info.patchSize)
            client.newCall(Request.Builder().url("https://space.nuxusaurora.com/updates/linkos/android/${next.code}/from-${info.baseVersion}.ldp").build()).execute().use {r->
                check(r.isSuccessful);checkNotNull(r.body).byteStream().use {input->patch.outputStream().use {out->copyUpdateDownload(input,out,info.patchSize,{state.value.enabled || manual},::progress)}}
            }
            check(state.value.enabled || manual);status("rebuilding","正在合成新版");BinaryDelta.apply(base,patch,output,info);status("verifying","正在校验新版");check(verify(output,next));true
        }catch(error:Exception){output.delete();if(error is CancellationException || (!state.value.enabled && !manual))throw error;false}finally{patch.delete()}
    }
    @Suppress("DEPRECATION")private fun installed()=app.packageManager.getPackageInfo(app.packageName,PackageManager.GET_SIGNING_CERTIFICATES)
    @Suppress("DEPRECATION")private fun verify(file:File,expected:AppUpdateOffer):Boolean{
        if(!file.isFile || file.length()!=expected.size)return false
        val digest=MessageDigest.getInstance("SHA-256");file.inputStream().use {input->val bytes=ByteArray(65536);while(true){val n=input.read(bytes);if(n<0)break;digest.update(bytes,0,n)}}
        if(digest.digest().joinToString(""){"%02x".format(it)}!=expected.sha)return false
        val archive=app.packageManager.getPackageArchiveInfo(file.absolutePath,PackageManager.GET_SIGNING_CERTIFICATES)?:return false
        val current=installed()
        val original=current.signingInfo?.apkContentsSigners?.map {it.toCharsString()}?.toSet().orEmpty()
        return expected.accepts(archive.packageName,archive.longVersionCode,archive.versionName,archive.signingInfo?.apkContentsSigners?.map {it.toCharsString()}?.toSet().orEmpty(),current.longVersionCode,original)
    }
    suspend fun installer():Intent=withContext(Dispatchers.IO){
        val expected=checkNotNull(offer);val file=File(root,"LinkOS-${expected.code}.apk");check(verify(file,expected))
        Intent(Intent.ACTION_VIEW).setDataAndType(FileProvider.getUriForFile(app,"${app.packageName}.update",file),"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    private fun announce(next:AppUpdateOffer){
        val manager=app.getSystemService(NotificationManager::class.java);manager.createNotificationChannel(NotificationChannel("linkos-update","应用更新",NotificationManager.IMPORTANCE_DEFAULT))
        val intent=Intent(app,AppUpdateActivity::class.java).setIdentifier("${next.code}:${next.sha}")
        val open=PendingIntent.getActivity(app,7601,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        runCatching {manager.notify(7601,NotificationCompat.Builder(app,"linkos-update").setSmallIcon(R.drawable.ic_linkos).setContentTitle("已检测到新版本").setContentText("LinkOS ${next.version} · 点此查看").setContentIntent(open).setAutoCancel(true).build())}
    }
}
