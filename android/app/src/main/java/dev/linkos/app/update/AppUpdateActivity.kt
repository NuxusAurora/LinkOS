package dev.linkos.app.update

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.linkos.app.LinkApplication
import dev.linkos.app.ui.*
import kotlinx.coroutines.launch

class AppUpdateActivity:ComponentActivity(){
    private val runtime get()=(application as LinkApplication).runtime
    private var awaitingPermission=false
    private var opening=false
    private var problem by mutableStateOf("")
    private fun install(){if(opening)return;opening=true;lifecycleScope.launch {
        try{if(!packageManager.canRequestPackageInstalls()){awaitingPermission=true;startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:$packageName")))}else startActivity(runtime.appUpdates.installer())}
        catch(_:Exception){problem="新版暂时无法安装，请重新检查更新"}
        finally{opening=false}
    }}
    override fun onResume(){super.onResume();runtime.foregroundStarted(this,true);if(awaitingPermission){awaitingPermission=false;if(packageManager.canRequestPackageInstalls())install()}else if(intent.getBooleanExtra("install",false)){intent.removeExtra("install");if(runtime.appUpdates.state.value.ready)install()}}
    override fun onStop(){runtime.foregroundStarted(this,false);super.onStop()}
    override fun onDestroy(){runtime.foregroundStarted(this,false);super.onDestroy()}
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent {
        val state by runtime.appUpdates.state.collectAsStateWithLifecycle();var error by remember {mutableStateOf("")}
        PhoneTheme{Surface(Modifier.fillMaxSize()){Column(Modifier.safeDrawingPadding().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
            PhoneHeader("应用更新",back=::finish)
            Row(Modifier.fillMaxWidth().heightIn(min=48.dp),horizontalArrangement=Arrangement.SpaceBetween){Text("自动更新",Modifier.weight(1f));Switch(state.enabled,{value->runCatching {runtime.appUpdates.setEnabled(value)}.onFailure {error="更新设置无法保存"}})}
            Text(state.detail);if(state.version.isNotEmpty())Text(state.version,style=MaterialTheme.typography.bodyMedium)
            if(error.isNotEmpty())Text(error,color=MaterialTheme.colorScheme.error)
            if(problem.isNotEmpty())Text(problem,color=MaterialTheme.colorScheme.error)
            Button(onClick={lifecycleScope.launch {runtime.appUpdates.checkForUpdate(manual=true)}},enabled=state.phase !in setOf("checking","downloading"),modifier=Modifier.heightIn(min=48.dp)){Text("检查更新")}
            if(state.ready)Button(onClick=::install,modifier=Modifier.heightIn(min=48.dp)){Text("安装新版")}
        }}}
    }}
}
