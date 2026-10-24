package dev.linkos.app.update

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.linkos.app.LinkApplication
import dev.linkos.app.ui.*
import kotlinx.coroutines.launch

class AppUpdateActivity:ComponentActivity(){
    private val runtime get()=(application as LinkApplication).runtime
    private var awaitingPermission=false
    private var opening by mutableStateOf(false)
    private var problem by mutableStateOf("")
    private fun install(){if(opening)return;opening=true;problem="";lifecycleScope.launch {
        try{if(!packageManager.canRequestPackageInstalls()){awaitingPermission=true;startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:$packageName")))}else startActivity(runtime.appUpdates.installer())}
        catch(_:Exception){problem="新版暂时无法安装，请重新检查更新"}
        finally{opening=false}
    }}
    override fun onResume(){super.onResume();runtime.foregroundStarted(this,true);if(awaitingPermission){awaitingPermission=false;if(packageManager.canRequestPackageInstalls())install()}}
    override fun onStop(){runtime.foregroundStarted(this,false);super.onStop()}
    override fun onDestroy(){runtime.foregroundStarted(this,false);super.onDestroy()}
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent {
        val state by runtime.appUpdates.state.collectAsStateWithLifecycle();var error by remember {mutableStateOf("")}
        AppUpdateContent(state,error,problem,opening,::finish,{value->runCatching {runtime.appUpdates.setEnabled(value)}.onFailure {error="更新设置无法保存"}},{lifecycleScope.launch {runtime.appUpdates.checkForUpdate(manual=true)}},::install,{lifecycleScope.launch {runtime.appUpdates.downloadUpdate()}})
    }}
}

@Composable internal fun AppUpdateContent(state:UpdateState,error:String="",problem:String="",opening:Boolean=false,onBack:()->Unit,onEnabled:(Boolean)->Unit,onCheck:()->Unit,onInstall:()->Unit,onDownload:()->Unit={}){
    PhoneTheme{Surface(Modifier.fillMaxSize()){Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
        PhoneHeader("应用更新",back=onBack)
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp),horizontalArrangement=Arrangement.SpaceBetween){Text("自动更新",Modifier.weight(1f));Switch(state.enabled,onEnabled)}
        Text(if(opening)"正在准备安装" else state.detail)
        if(state.version.isNotEmpty())Text(state.version,style=MaterialTheme.typography.bodyMedium)
        if(state.working || state.ready || opening){
            val total=state.total?.takeIf {it>0}
            val done=state.downloaded.coerceAtLeast(0)
            if(!opening && state.phase=="downloading" && total!=null){
                LinearProgressIndicator(progress={(done.toDouble()/total).toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
                val context=LocalContext.current
                Text("${(done.toDouble()/total*100).toInt().coerceIn(0,100)}% · ${Formatter.formatShortFileSize(context,done)} / ${Formatter.formatShortFileSize(context,total)}",style=MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings="tnum"))
            }else if(state.ready && !opening){
                LinearProgressIndicator(progress={1f},modifier=Modifier.fillMaxWidth())
                Text("下载完成",style=MaterialTheme.typography.bodyMedium)
            }else LinearProgressIndicator(modifier=Modifier.fillMaxWidth())
        }
        if(error.isNotEmpty())Text(error,color=MaterialTheme.colorScheme.error)
        if(problem.isNotEmpty())Text(problem,color=MaterialTheme.colorScheme.error)
        Button(onClick=onCheck,enabled=!state.working && !opening,modifier=Modifier.heightIn(min=48.dp)){Text("检查更新")}
        if(state.available && !state.ready)Button(onClick=onDownload,enabled=!state.working && !opening,modifier=Modifier.heightIn(min=48.dp)){Text("下载更新")}
        if(state.ready)Button(onClick=onInstall,enabled=!opening,modifier=Modifier.heightIn(min=48.dp)){Text("安装新版")}
        if(state.available){
            Text("本次更新 · ${state.version}",style=MaterialTheme.typography.titleSmall)
            Text(releaseNoteText(state.notes).ifBlank {"本次更新暂无说明"},style=MaterialTheme.typography.bodyMedium)
        }
        ReleaseNotesSection()
    }}}
}
