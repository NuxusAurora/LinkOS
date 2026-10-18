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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.LinkApplication
import dev.linkos.app.ui.PhoneHeader
import dev.linkos.app.ui.PhoneTheme

class NotificationSettingsActivity:ComponentActivity(){
    private val runtime get()=(application as LinkApplication).runtime
    override fun onResume(){super.onResume();runtime.foregroundStarted(this,true);runtime.notificationAccess.refresh()}
    override fun onStop(){runtime.foregroundStarted(this,false);super.onStop()}
    override fun onDestroy(){runtime.foregroundStarted(this,false);super.onDestroy()}
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent {
        val state by runtime.notifications.state.collectAsStateWithLifecycle()
        var selected by remember {mutableStateOf(runtime.notificationAccess.allowed())}
        var error by remember {mutableStateOf("")}
        var query by rememberSaveable {mutableStateOf("")}
        var onlyEnabled by rememberSaveable {mutableStateOf(false)}
        val apps=remember {runtime.notificationAccess.apps()}
        val visible=apps.filter {(pkg,name)->(!onlyEnabled || pkg in selected) && (query.isBlank() || name.contains(query.trim(),ignoreCase=true) || pkg.contains(query.trim(),ignoreCase=true))}
        fun save(action:()->Unit){runCatching {action();selected=runtime.notificationAccess.allowed();error=""}.onFailure {error="通知设置无法保存"}}
        PhoneTheme {
            Surface(Modifier.fillMaxSize()){
                LazyColumn(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    item {PhoneHeader("通知同步",back=::finish)}
                    item {Row(Modifier.fillMaxWidth().heightIn(min=48.dp),horizontalArrangement=Arrangement.SpaceBetween){Text("同步到可信电脑",Modifier.weight(1f));Switch(state.enabled,{enabled->save {runtime.notificationAccess.setEnabled(enabled)}},modifier=Modifier.semantics {contentDescription="通知同步"})}}
                    item {Text(state.detail,style=MaterialTheme.typography.bodyMedium);TextButton(onClick={startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}){Text("通知访问权限")}}
                    if(error.isNotEmpty())item{Text(error,color=MaterialTheme.colorScheme.error)}
                    item {Text("允许的应用",style=MaterialTheme.typography.titleMedium)}
                    item {OutlinedTextField(query,{query=it},label={Text("搜索应用")},singleLine=true,modifier=Modifier.fillMaxWidth())}
                    item {Row(Modifier.fillMaxWidth().heightIn(min=48.dp),horizontalArrangement=Arrangement.SpaceBetween){Text("仅看已开启",Modifier.weight(1f));Switch(onlyEnabled,{onlyEnabled=it},modifier=Modifier.semantics{contentDescription="仅看已开启"})}}
                    item {Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        TextButton(enabled=visible.isNotEmpty(),onClick={val packages=visible.map{it.first}.toSet();save{runtime.notificationAccess.setAllowed(packages,true)}}){Text("开启 ${visible.size} 项")}
                        TextButton(enabled=visible.isNotEmpty(),onClick={val packages=visible.map{it.first}.toSet();save{runtime.notificationAccess.setAllowed(packages,false)}}){Text("关闭 ${visible.size} 项")}
                    }}
                    items(visible,key={it.first}){(pkg,name)->Row(Modifier.fillMaxWidth().heightIn(min=48.dp),horizontalArrangement=Arrangement.SpaceBetween){Text(name,Modifier.weight(1f));Checkbox(pkg in selected,{checked->save {runtime.notificationAccess.setAllowed(pkg,checked)}},modifier=Modifier.semantics {contentDescription=name})}}
                    if(apps.isNotEmpty() && visible.isEmpty())item{Text("没有匹配的应用")}
                    if(apps.isEmpty())item{Text("没有可选择的应用")}
                    item{Spacer(Modifier.height(20.dp))}
                }
            }
        }
    }}
}
