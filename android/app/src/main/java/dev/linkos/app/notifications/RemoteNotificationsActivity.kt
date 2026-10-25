package dev.linkos.app.notifications

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.LinkApplication
import dev.linkos.app.ui.*
import dev.linkos.core.*

class RemoteNotificationsActivity:ComponentActivity() {
    private val runtime get()=(application as LinkApplication).runtime
    private var alertsAllowed by mutableStateOf(false)
    private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()){refreshAlerts()}
    private fun refreshAlerts(){alertsAllowed=getSystemService(NotificationManager::class.java).areNotificationsEnabled();runtime.refreshRemoteNotificationAlerts()}
    override fun onResume(){super.onResume();runtime.foregroundStarted(this,true);refreshAlerts()}
    override fun onStop(){runtime.foregroundStarted(this,false);super.onStop()}
    override fun onDestroy(){runtime.foregroundStarted(this,false);super.onDestroy()}
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState);enableEdgeToEdge()
        setContent {
            val state by runtime.remoteNotifications.state.collectAsStateWithLifecycle()
            PhoneTheme {RemoteNotificationsContent(state,alertsAllowed,::finish,
                settings={startActivity(Intent(this,NotificationSettingsActivity::class.java))},
                allowAlerts={if(Build.VERSION.SDK_INT>=33 && !alertsAllowed)permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,packageName))},
                action={id,revision,action,text->runtime.remoteNotifications.action(state.deviceId?:error("设备已断开"),state.epoch,id,revision,action,text)})}
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun RemoteNotificationsContent(state:RemoteNotificationState,alertsAllowed:Boolean,back:()->Unit,settings:()->Unit,allowAlerts:()->Unit,
    action:(String,String,String,String)->Unit) {
    Surface(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal=20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            item {PhoneHeader("对端通知",back=back)}
            item {Text(state.deviceName.ifEmpty {"未连接设备"},style=MaterialTheme.typography.titleMedium);Text(state.detail,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)}
            item {FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                TextButton(onClick=settings,modifier=Modifier.heightIn(min=48.dp)){Text("通知同步设置")}
                if(!alertsAllowed)TextButton(onClick=allowAlerts,modifier=Modifier.heightIn(min=48.dp)){Text("开启系统提醒")}
            }}
            if(state.items.isEmpty())item {Text("暂无对端通知",Modifier.padding(vertical=20.dp),color=MaterialTheme.colorScheme.onSurfaceVariant)}
            items(state.items,key={state.epoch+it.notice.id+it.notice.revision}) {row->
                val notice=row.notice
                var replying by remember {mutableStateOf<NoticeAction?>(null)}
                var draft by remember {mutableStateOf("")}
                var error by remember {mutableStateOf("")}
                fun send(a:NoticeAction,text:String){runCatching {action(notice.id!!,notice.revision!!,a.id,text);draft="";replying=null;error=""}.onFailure {error=it.message?:"通知操作不可用"}}
                Column(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text(notice.app.orEmpty(),style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    if(!notice.title.isNullOrEmpty())Text(notice.title.orEmpty(),style=MaterialTheme.typography.titleMedium)
                    if(!notice.text.isNullOrEmpty())Text(notice.text.orEmpty(),style=MaterialTheme.typography.bodyMedium)
                    val result=noticeResult(row.result)
                    if(result.isNotEmpty())Text(result,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        notice.actions().forEach {a->TextButton(onClick={if(a.kind=="reply")replying=a else send(a,"")},enabled=state.ready && !row.used,
                            modifier=Modifier.heightIn(min=48.dp).semantics {contentDescription="${notice.app}：${a.label}"}){Text(a.label)}}
                    }
                    replying?.let {a->
                        OutlinedTextField(draft,{draft=it},label={Text("回复内容")},modifier=Modifier.fillMaxWidth().semantics {contentDescription="对端通知回复内容"},enabled=state.ready && !row.used,
                            isError=!NotificationProtocol.validText(draft,1024),minLines=1,maxLines=4)
                        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Button(onClick={send(a,draft)},enabled=state.ready && !row.used && draft.isNotBlank() && NotificationProtocol.validText(draft,1024),modifier=Modifier.heightIn(min=48.dp)){Text("发送回复")}
                            TextButton(onClick={replying=null;draft=""},modifier=Modifier.heightIn(min=48.dp)){Text("取消")}
                        }
                    }
                    if(error.isNotEmpty())Text(error,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
            }
            item {Spacer(Modifier.height(20.dp))}
        }
    }
}
