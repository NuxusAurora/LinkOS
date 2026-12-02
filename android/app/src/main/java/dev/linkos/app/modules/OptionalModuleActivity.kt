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
import dev.linkos.app.games.GamesActivity
import dev.linkos.app.ui.PhoneRow
import dev.linkos.app.LinkApplication
import dev.linkos.app.ui.PhoneHeader
import dev.linkos.app.ui.PhoneTheme
import kotlinx.coroutines.*

/** Installs private signed feature bytes, with no second application or system installer. */
class OptionalModuleActivity:ComponentActivity() {
    companion object {const val PACKAGE="dev.linkos.gamepad"}
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val packages by lazy{EmbeddedModulePackage(this)}
    private var installed by mutableStateOf(false)
    private var legacy by mutableStateOf(false)
    private var working by mutableStateOf(false)
    private var detail by mutableStateOf("未下载")
    @Suppress("DEPRECATION")private fun refresh(){
        installed=packages.installed()
        legacy=runCatching{packageManager.getPackageInfo(PACKAGE,PackageManager.GET_SIGNING_CERTIFICATES).signingInfo?.apkContentsSigners?.map{it.toCharsString()}?.toSet()==packageManager.getPackageInfo(packageName,PackageManager.GET_SIGNING_CERTIFICATES).signingInfo?.apkContentsSigners?.map{it.toCharsString()}?.toSet()}.getOrDefault(false)
        if(!working)detail=if(installed)"已下载"else"未下载"
    }
    override fun onResume(){super.onResume();refresh()}
    override fun onCreate(state:Bundle?){super.onCreate(state);enableEdgeToEdge();setContent{PhoneTheme{Surface(Modifier.fillMaxSize()){
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)){
            PhoneHeader("可选组件",back={finish()})
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                PhoneRow("游戏", symbol="game") {
                    startActivity(Intent(this@OptionalModuleActivity, GamesActivity::class.java))
                }
                Text("手机手柄",style=MaterialTheme.typography.titleLarge)
                Text(detail,style=MaterialTheme.typography.bodyMedium)
                if(installed){
                    Button(onClick={startActivity(Intent(this@OptionalModuleActivity,EmbeddedGamepadActivity::class.java))},enabled=!working,modifier=Modifier.heightIn(min=48.dp)){Text("打开手柄")}
                    TextButton(onClick={act(false)},enabled=!working,modifier=Modifier.heightIn(min=48.dp)){Text("卸载手柄组件",color=MaterialTheme.colorScheme.error)}
                }else Button(onClick={act(true)},enabled=!working,modifier=Modifier.heightIn(min=48.dp)){Text(if(working)"正在下载…"else"下载手柄组件")}
                if(legacy)TextButton(onClick={
                    (application as LinkApplication).runtime.modules.close()
                    runCatching{startActivity(Intent(Intent.ACTION_DELETE,Uri.parse("package:$PACKAGE")))}.onFailure{detail="系统卸载界面不可用"}
                },enabled=!working,modifier=Modifier.heightIn(min=48.dp)){Text("移除旧版独立手柄")}
            }
        }
    }}}}
    private fun act(download:Boolean){
        if(working)return;working=true;detail=if(download)"正在下载…"else"正在卸载…"
        if(!download){EmbeddedGamepadActivity.stopActive();(application as LinkApplication).runtime.modules.close()}
        scope.launch{
            try{withContext(Dispatchers.IO){if(download)packages.download{ensureActive()}else packages.uninstall()};working=false;refresh()}
            catch(e:Exception){if(e is CancellationException)throw e;installed=packages.installed();detail=e.message?:"组件操作失败"}
            finally{working=false}
        }
    }
    override fun onDestroy(){scope.cancel();super.onDestroy()}
}
