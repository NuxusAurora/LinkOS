package dev.linkos.app.notifications

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.LinkApplication

class NotificationSettingsActivity:ComponentActivity(){
    private val runtime get()=(application as LinkApplication).runtime
    override fun onResume(){super.onResume();runtime.foregroundStarted(this,true);runtime.notificationAccess.refresh()}
    override fun onStop(){runtime.foregroundStarted(this,false);super.onStop()}
    override fun onDestroy(){runtime.foregroundStarted(this,false);super.onDestroy()}
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent {
        val state by runtime.notifications.state.collectAsStateWithLifecycle()
        var selected by remember {mutableStateOf(runtime.notificationAccess.allowed())}
        var error by remember {mutableStateOf("")}
        val apps=remember {runtime.notificationAccess.apps()}
        fun save(enabled:Boolean,packages:Set<String>){runCatching {runtime.notificationAccess.configure(enabled,packages);selected=packages;error=""}.onFailure {error="通知设置无法保存"}}
        MaterialTheme(colorScheme=if(androidx.compose.foundation.isSystemInDarkTheme())darkColorScheme()else lightColorScheme()){
            Surface(Modifier.fillMaxSize()){
                LazyColumn(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    item {TextButton(onClick={finish()}){Text("返回 LinkOS")};Text("通知同步",style=MaterialTheme.typography.headlineMedium)}
                    item {Row(Modifier.fillMaxWidth().heightIn(min=48.dp),horizontalArrangement=Arrangement.SpaceBetween){Text("同步到可信电脑",Modifier.weight(1f));Switch(state.enabled,{save(it,selected)},modifier=Modifier.semantics {contentDescription="通知同步"})}}
                    item {Text(state.detail,style=MaterialTheme.typography.bodyMedium);TextButton(onClick={startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}){Text("通知访问权限")}}
                    if(error.isNotEmpty())item{Text(error,color=MaterialTheme.colorScheme.error)}
                    item {Text("允许的应用",style=MaterialTheme.typography.titleMedium)}
                    items(apps,key={it.first}){(pkg,name)->Row(Modifier.fillMaxWidth().heightIn(min=48.dp),horizontalArrangement=Arrangement.SpaceBetween){Text(name,Modifier.weight(1f));Checkbox(pkg in selected,{checked->save(state.enabled,if(checked)selected+pkg else selected-pkg)},modifier=Modifier.semantics {contentDescription=name})}}
                    if(apps.isEmpty())item{Text("没有可选择的应用")}
                    item{Spacer(Modifier.height(20.dp))}
                }
            }
        }
    }}
}
