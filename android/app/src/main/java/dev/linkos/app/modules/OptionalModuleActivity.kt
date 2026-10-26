package dev.linkos.app.modules

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import dev.linkos.app.LinkApplication
import dev.linkos.app.ui.PhoneHeader
import dev.linkos.app.ui.PhoneTheme
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** Main app only owns delivery. UI, mapping and gamepad implementation are in a separate APK. */
class OptionalModuleActivity:ComponentActivity() {
    companion object {const val PACKAGE="dev.linkos.gamepad";const val BASE="https://nuxusaurora.cn/updates/linkos/modules/gamepad/android/"}
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var installed by mutableStateOf(false)
    private var working by mutableStateOf(false)
    private var ready by mutableStateOf(false)
    private var detail by mutableStateOf("未安装")
    private val apk get()=File(cacheDir,"updates/gamepad.apk")
    @Suppress("DEPRECATION")private fun signature(packageName:String)=packageManager.getPackageInfo(packageName,PackageManager.GET_SIGNING_CERTIFICATES).signingInfo?.apkContentsSigners?.map{it.toCharsString()}?.toSet()
    private fun refresh(){installed=runCatching{signature(PACKAGE)==signature(packageName)}.getOrDefault(false);if(installed){apk.delete();ready=false};if(!working)detail=if(installed)"已安装"else if(ready)"下载完成"else"未安装"}
    override fun onResume(){super.onResume();refresh()}
    override fun onCreate(state:Bundle?){super.onCreate(state);enableEdgeToEdge();setContent{PhoneTheme{Surface(Modifier.fillMaxSize()){
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)){
            PhoneHeader("可选组件",back={finish()})
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                Text("手机手柄",style=MaterialTheme.typography.titleLarge)
                Text(detail,style=MaterialTheme.typography.bodyMedium)
                if(installed){
                    Button(onClick={runCatching{startActivity(Intent().setClassName(PACKAGE,"$PACKAGE.GamepadActivity"))}.onFailure{detail="手柄组件无法打开"}},modifier=Modifier.heightIn(min=48.dp)){Text("打开手柄")}
                    TextButton(onClick={
                        (application as LinkApplication).runtime.modules.close()
                        runCatching{startActivity(Intent(Intent.ACTION_DELETE,Uri.parse("package:$PACKAGE")))}.onFailure{detail="系统卸载界面不可用"}
                    },modifier=Modifier.heightIn(min=48.dp)){Text("卸载手柄组件",color=MaterialTheme.colorScheme.error)}
                }else if(ready)Button(onClick=::install,enabled=!working,modifier=Modifier.heightIn(min=48.dp)){Text("安装组件")}
                else Button(onClick=::download,enabled=!working,modifier=Modifier.heightIn(min=48.dp)){Text(if(working)"正在下载…"else"下载手柄组件")}
            }
        }
    }}}}
    private fun install(){runCatching{
        check(apk.isFile){"请重新下载组件"}
        if(!packageManager.canRequestPackageInstalls()){startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:$packageName")));return}
        val uri=FileProvider.getUriForFile(this,"$packageName.update",apk)
        startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }.onFailure{detail=it.message?:"组件无法安装"}}
    @Suppress("DEPRECATION")private fun download(){if(working)return;working=true;detail="正在下载…";scope.launch{
        try{withContext(Dispatchers.IO){
            val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).connectTimeout(10,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS).callTimeout(120,TimeUnit.SECONDS).build()
            fun get(url:String,max:Long):ByteArray=client.newCall(Request.Builder().url(url).build()).execute().use{r->
                check(r.isSuccessful){"手柄组件尚未发布或暂时无法下载"};val body=checkNotNull(r.body);check(body.contentLength()<=max)
                body.byteStream().use{input->val out=java.io.ByteArrayOutputStream();val b=ByteArray(65536);while(true){val n=input.read(b);if(n<0)break;check(out.size()+n<=max){"组件下载过大"};out.write(b,0,n)};out.toByteArray()}
            }
            val offer=JSONObject(String(get(BASE+"latest.json",8192),Charsets.UTF_8))
            check(offer.keys().asSequence().toSet()==setOf("v","module","platform","version","code","url","size","sha256"))
            val code=offer.getLong("code");val size=offer.getLong("size");val url=BASE+"$code/LinkOS-Gamepad.apk"
            check(offer.getInt("v")==1 && offer.getString("module")=="gamepad" && offer.getString("platform")=="android" && code in 1..Int.MAX_VALUE && size in 1..32*1024*1024 && offer.getString("url")==url)
            val bytes=get(url,size);check(bytes.size.toLong()==size && MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}==offer.getString("sha256")){"组件校验失败"}
            check(apk.parentFile!!.mkdirs() || apk.parentFile!!.isDirectory);apk.writeBytes(bytes)
            val archive=checkNotNull(packageManager.getPackageArchiveInfo(apk.absolutePath,PackageManager.GET_SIGNING_CERTIFICATES))
            check(archive.packageName==PACKAGE && archive.longVersionCode==code && archive.versionName==offer.getString("version"))
            val signer=archive.signingInfo?.apkContentsSigners?.map{it.toCharsString()}?.toSet();check(!signer.isNullOrEmpty() && signer==signature(packageName)){"组件签名不匹配"}
        };ready=true;detail="下载完成"}
        catch(e:Exception){apk.delete();ready=false;detail=e.message?:"组件下载失败";if(e is CancellationException)throw e}
        finally{working=false}
    }}
    override fun onDestroy(){scope.cancel();super.onDestroy()}
}
