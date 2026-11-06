package dev.linkos.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.linkos.core.*

enum class PhoneAction { Devices, Add, Screen, Audio, Peripheral, Folders, Clipboard, Notifications, PeerNotifications, Connection, Background, Permissions, Name, Update, Relay, Modules, Games, Adb, Desktop }
enum class PhoneSetting { Clipboard, Otp, Background, Automatic, Wifi, Bluetooth, OpenAfterReceive }

@Composable fun PhoneTheme(content:@Composable ()->Unit) {
    val dark=androidx.compose.foundation.isSystemInDarkTheme()
    MaterialTheme(colorScheme=if(dark)darkColorScheme(primary=Color(0xff8bc2ff),
        primaryContainer=Color(0xff233245),onPrimaryContainer=Color(0xffd5e7ff),
        secondaryContainer=Color(0xff233245),onSecondaryContainer=Color(0xffd5e7ff),
        background=Color(0xff141519),surface=Color(0xff202126),surfaceContainerLow=Color(0xff141519))
    else lightColorScheme(primary=Color(0xff0066cc),primaryContainer=Color(0xffeaf2fc),onPrimaryContainer=Color(0xff174878),
        secondaryContainer=Color(0xffeaf2fc),onSecondaryContainer=Color(0xff174878),
        background=Color.White,surface=Color.White,surfaceContainerLow=Color(0xfff5f5f7)),content=content)
}
enum class PhonePermission(val label:String) {
    Nearby("附近设备"), Capture("相机与麦克风"), Notifications("通知访问"), Storage("文件访问"), Overlay("悬浮显示"), Sms("短信接收")
}

/** Navigation-only snapshots. No runtime/controller references cross into these views. */
data class PhonePreferences(
    val name:String, val clipboard:ClipboardState, val otp:Boolean, val smsPermission:Boolean,
    val background:Boolean, val backgroundRunning:Boolean, val automatic:Boolean,
    val notifications:NotificationState, val wifi:Boolean, val bluetooth:Boolean, val nearbyPermission:Boolean,
    val openAfterReceive:Boolean=true
)

@Composable fun PhoneSymbol(kind:String,modifier:Modifier=Modifier) {
    val color=LocalContentColor.current
    Canvas(modifier.size(24.dp)) {
        val u=size.width/24f
        fun line(x:Float,y:Float,a:Float,b:Float)=drawLine(color,Offset(x*u,y*u),Offset(a*u,b*u),1.6f*u)
        fun box(x:Float,y:Float,w:Float,h:Float)=drawRoundRect(color,Offset(x*u,y*u),Size(w*u,h*u),CornerRadius(2*u),style=Stroke(1.6f*u))
        when(kind) {
            "chat"->{box(3f,3f,18f,14f);line(7f,17f,7f,21f);line(7f,21f,11f,17f)}
            "settings"->{line(3f,6f,21f,6f);line(3f,12f,21f,12f);line(3f,18f,21f,18f);box(7f,4f,3f,4f);box(15f,10f,3f,4f);box(8f,16f,3f,4f)}
            "audio"->{drawArc(color,180f,180f,false,Offset(4*u,3*u),Size(16*u,18*u),style=Stroke(1.6f*u));box(3f,11f,4f,9f);box(17f,11f,4f,9f)}
            "camera"->{box(2f,6f,20f,14f);box(8f,3f,8f,3f);drawCircle(color,4*u,Offset(12*u,13*u),style=Stroke(1.6f*u))}
            "folder"->{val p=Path().apply{moveTo(2*u,6*u);lineTo(9*u,6*u);lineTo(11*u,9*u);lineTo(22*u,9*u);lineTo(20*u,20*u);lineTo(2*u,20*u);close()};drawPath(p,color,style=Stroke(1.6f*u))}
            "clipboard"->{box(5f,4f,14f,18f);box(9f,2f,6f,4f);line(9f,11f,15f,11f);line(9f,15f,15f,15f)}
            "bell"->{val p=Path().apply{moveTo(4*u,17*u);lineTo(6*u,14*u);lineTo(6*u,8*u);cubicTo(6*u,1*u,18*u,1*u,18*u,8*u);lineTo(18*u,14*u);lineTo(20*u,17*u);close()};drawPath(p,color,style=Stroke(1.6f*u));drawArc(color,0f,180f,false,Offset(10*u,18*u),Size(4*u,3*u),style=Stroke(1.6f*u))}
            "phone"->{box(6f,2f,12f,20f);line(10f,18f,14f,18f)}
            "back"->{line(15f,5f,8f,12f);line(8f,12f,15f,19f)}
            else->{box(2f,3f,20f,14f);line(12f,17f,12f,21f);line(7f,21f,17f,21f)}
        }
    }
}

@Composable fun PhoneHeader(title:String,back:(()->Unit)?=null,action:(@Composable ()->Unit)?=null) {
    Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
        if(back!=null) IconButton(onClick=back,modifier=Modifier.semantics{contentDescription="返回"}){PhoneSymbol("back")}
        Text(title,style=if(back==null)MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
        action?.invoke()
    }
}
@Composable private fun PhoneGroup(content:@Composable ColumnScope.()->Unit) {
    Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surface) {Column(content=content)}
}
@Composable private fun PhoneSection(title:String) {
    Text(title,Modifier.padding(start=2.dp,top=18.dp,bottom=8.dp),style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
}
@Composable fun PhoneRow(title:String,value:String="",symbol:String?=null,onClick:()->Unit) {
    Surface(onClick=onClick,color=MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().heightIn(min=56.dp).padding(horizontal=16.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            if(symbol!=null)PhoneSymbol(symbol)
            Text(title,Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge)
            if(value.isNotEmpty())Text(value,modifier=Modifier.widthIn(max=140.dp),maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Text("›",color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable private fun PhoneToggle(title:String,checked:Boolean,enabled:Boolean=true,onChange:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp).heightIn(min=56.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(title,Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge)
        Switch(checked,onCheckedChange=onChange,enabled=enabled,modifier=Modifier.semantics{contentDescription=title})
    }
}

private fun notificationLabel(state:NotificationState)=if(!state.enabled)"未开启" else if(!state.available)"待授权" else "已开启"
internal fun clipboardLabel(state:ClipboardState)=when {
    !state.enabled->"未开启"
    !state.connected->"等待连接"
    !state.peerEnabled->"正在同步开关"
    else->"已就绪"
}

@Composable fun DeviceHome(state:PairingState,transfer:TransferState,clipboard:ClipboardState,notifications:NotificationState,
    onAction:(PhoneAction)->Unit,onPick:(Boolean)->Unit,onReconnect:(TrustedComputer)->Unit={},onTransport:(TrustedComputer,Boolean)->Unit={_,_->},onUsb:(TrustedComputer)->Unit={},remoteNotifications:RemoteNotificationState=RemoteNotificationState()) {
    Column(Modifier.fillMaxSize()) {
        PhoneHeader("设备",action={TextButton(onClick={onAction(PhoneAction.Add)}){Text("＋ 添加")}})
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=20.dp).padding(bottom=20.dp)) {
            val connected=state.devices.firstOrNull{it.deviceId==state.connectedId}
            val target=connected?:state.devices.firstOrNull()
            PhoneGroup {
                Surface(onClick={onAction(if(target==null)PhoneAction.Add else PhoneAction.Devices)},color=MaterialTheme.colorScheme.surface) {
                    Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        PhoneSymbol("device",Modifier.size(42.dp))
                        Column(Modifier.weight(1f)) {
                            Text(target?.deviceName?:"添加设备",style=MaterialTheme.typography.titleLarge)
                            Text(when{state.busy->"正在连接…";connected!=null->"已连接 · "+dev.linkos.core.UsbTransport.label(state.activeEndpoint);target==null->"扫码或输入五位配对码";state.automaticPaused->"连接已暂停";else->"未连接"},style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("›",color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if(target!=null) ConnectionTransportRow(state,target,{onReconnect(target)},onTransport,onUsb=onUsb,
                    modifier=Modifier.padding(horizontal=16.dp).padding(bottom=8.dp))
                Row(Modifier.fillMaxWidth().padding(start=16.dp,end=16.dp,bottom=16.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    Button(onClick={onPick(true)},enabled=connected!=null && !transfer.active,modifier=Modifier.weight(1f).heightIn(min=48.dp),shape=RoundedCornerShape(12.dp)){Text("发图片和视频")}
                    FilledTonalButton(onClick={onPick(false)},enabled=connected!=null && !transfer.active,modifier=Modifier.weight(1f).heightIn(min=48.dp),shape=RoundedCornerShape(12.dp)){Text("发文件")}
                }
            }
            if(state.connectedId==null && state.message!="等待设备连接")Text(state.message,Modifier.padding(top=8.dp),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(state.devices.size>1)TextButton(onClick={onAction(PhoneAction.Devices)}){Text("管理 ${state.devices.size} 台设备")}
            if(!state.androidPeer) {
            PhoneSection("电脑协同")
            val tools=listOf(Triple(PhoneAction.Desktop,"使用我的电脑","device"),Triple(PhoneAction.Games,"游戏","device"),Triple(PhoneAction.Screen,"屏幕投屏","device"),Triple(PhoneAction.Audio,"共享耳机","audio"),Triple(PhoneAction.Peripheral,"摄像头与麦克风","camera"),Triple(PhoneAction.Folders,"共享文件夹","folder"))
            tools.chunked(2).forEach {row->
                Row(Modifier.fillMaxWidth().padding(bottom=10.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    row.forEach {(action,title,symbol)->
                        Surface(onClick={onAction(action)},shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.surface,modifier=Modifier.weight(1f)) {
                            Column(Modifier.heightIn(min=108.dp).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){PhoneSymbol(symbol);Text(title,style=MaterialTheme.typography.bodyMedium)}
                        }
                    }
                }
            }
            }
            PhoneSection("同步")
            PhoneGroup {
                PhoneRow("任务接力","","folder"){onAction(PhoneAction.Relay)}
                HorizontalDivider(color=MaterialTheme.colorScheme.surfaceContainerLow)
                PhoneRow("共享剪贴板",clipboardLabel(clipboard),"clipboard"){onAction(PhoneAction.Clipboard)}
                HorizontalDivider(color=MaterialTheme.colorScheme.surfaceContainerLow)
                PhoneRow("通知同步",notificationLabel(notifications),"bell"){onAction(PhoneAction.Notifications)}
                if(state.androidPeer) {
                    HorizontalDivider(color=MaterialTheme.colorScheme.surfaceContainerLow)
                    PhoneRow("对端通知",if(remoteNotifications.ready)"${remoteNotifications.items.size} 条" else "未就绪","bell"){onAction(PhoneAction.PeerNotifications)}
                }
            }
        }
    }
}

@Composable internal fun ConnectionTransportRow(state:PairingState,device:TrustedComputer,onReconnect:()->Unit,
    onTransport:(TrustedComputer,Boolean)->Unit,modifier:Modifier=Modifier,onUsb:(TrustedComputer)->Unit={},reconnectEnabled:Boolean=!state.busy) {
    Row(modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
        if(state.connectedId!=device.deviceId) {
            TextButton(onClick=onReconnect,enabled=reconnectEnabled,
                modifier=Modifier.weight(1f).height(48.dp).semantics{contentDescription=if(state.busy)"正在连接设备" else "重新连接设备"},contentPadding=PaddingValues(horizontal=4.dp)) {
                Text(if(state.busy)"正在连接…" else "重新连接",maxLines=1,overflow=TextOverflow.Ellipsis)
            }
        } else {
            Text("已连接",Modifier.weight(1f).height(48.dp).wrapContentHeight(),
                style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)
        }
        ConnectionTransportPicker(state,device,onTransport,onUsb=onUsb)
    }
}

@Composable internal fun ConnectionTransportPicker(state:PairingState,device:TrustedComputer,onTransport:(TrustedComputer,Boolean)->Unit,modifier:Modifier=Modifier,onUsb:(TrustedComputer)->Unit={}) {
    var expanded by remember { mutableStateOf(false) }
    val current=if(state.connectedId==device.deviceId)dev.linkos.core.UsbTransport.label(state.activeEndpoint)else "连接方式"
    Box(modifier) {
        TextButton(onClick={expanded=true},enabled=state.loaded && !state.busy,
            modifier=Modifier.height(48.dp).semantics{contentDescription="选择连接方式"}) {Text("$current ▾",maxLines=1)}
        DropdownMenu(expanded=expanded && state.loaded && !state.busy,onDismissRequest={expanded=false}) {
            listOf("Wi-Fi","蓝牙","USB").forEach {label->
                DropdownMenuItem(text={Text(label)},onClick={expanded=false;if(label=="USB")onUsb(device)else onTransport(device,label=="蓝牙")},
                    modifier=Modifier.heightIn(min=48.dp).semantics{contentDescription="切换到$label"})
            }
        }
    }
}

@Composable fun PhoneSettings(preferences:PhonePreferences,page:PhoneAction?,onAction:(PhoneAction?)->Unit,
    onToggle:(PhoneSetting,Boolean)->Unit,onName:(String)->Unit,onSync:()->Unit,
    onNearby:()->Unit,onBluetoothSettings:()->Unit,permissions:Map<PhonePermission,Boolean>,
    onPermission:(PhonePermission)->Unit) {
    val p=preferences
    val title=when(page){PhoneAction.Clipboard->"共享剪贴板";PhoneAction.Connection->"连接方式";PhoneAction.Background->"后台胶囊";PhoneAction.Name->"本机名称";PhoneAction.Permissions->"系统权限";else->"设置"}
    Column(Modifier.fillMaxSize()) {
        PhoneHeader(title,back=if(page==null)null else {{onAction(null)}})
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=20.dp).padding(bottom=20.dp)) {
            when(page) {
                PhoneAction.Clipboard->{
                    PhoneGroup {PhoneToggle("共享剪贴板",p.clipboard.enabled){onToggle(PhoneSetting.Clipboard,it)}}
                    Text(p.clipboard.detail,Modifier.padding(vertical=12.dp),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick=onSync,enabled=p.clipboard.enabled && p.clipboard.connected && p.clipboard.peerEnabled,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("同步当前剪贴板")}
                    PhoneSection("验证码")
                    PhoneGroup {PhoneToggle("短信验证码自动复制",p.otp && p.smsPermission,p.clipboard.enabled){onToggle(PhoneSetting.Otp,it)}}
                    Text(if(p.backgroundRunning)"复制后轻点后台胶囊同步，或返回 LinkOS。" else "复制后返回 LinkOS，或分享到 LinkOS。",Modifier.padding(top=12.dp),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                PhoneAction.Connection->PhoneGroup {
                    PhoneToggle("Wi-Fi 连接通道",p.wifi){onToggle(PhoneSetting.Wifi,it)}
                    PhoneToggle("蓝牙连接通道",p.bluetooth){onToggle(PhoneSetting.Bluetooth,it)}
                    if(!p.nearbyPermission)PhoneRow("授权蓝牙",onClick=onNearby)
                    PhoneRow("系统蓝牙设置",onClick=onBluetoothSettings)
                }
                PhoneAction.Background->{
                    PhoneGroup {PhoneToggle("后台灵动胶囊",p.background){onToggle(PhoneSetting.Background,it)}}
                    if(p.background && !p.backgroundRunning)TextButton(onClick={onToggle(PhoneSetting.Background,true)}){Text("授权并开启灵动胶囊")}
                }
                PhoneAction.Name->{
                    var name by rememberSaveable(p.name){mutableStateOf(p.name)}
                    OutlinedTextField(name,{name=it},label={Text("手机名称")},singleLine=true,isError=!PairingProtocol.validName(name),modifier=Modifier.fillMaxWidth().semantics{contentDescription="手机名称输入"})
                    Button(onClick={onName(name);onAction(null)},enabled=name!=p.name && PairingProtocol.validName(name),modifier=Modifier.fillMaxWidth().padding(top=16.dp).heightIn(min=48.dp)){Text("保存手机名称")}
                }
                PhoneAction.Permissions->{
                    PhoneGroup {
                        PhonePermission.entries.forEach {permission->
                            PhoneRow(permission.label,if(permissions[permission]==true)"已允许" else "未允许"){onPermission(permission)}
                        }
                    }
                }
                else->{
                    PhoneGroup {PhoneRow("本机名称",p.name,"phone"){onAction(PhoneAction.Name)}}
                    PhoneSection("同步与接收")
                    PhoneGroup {
                        PhoneRow("共享剪贴板",clipboardLabel(p.clipboard),"clipboard"){onAction(PhoneAction.Clipboard)}
                        PhoneRow("通知同步",notificationLabel(p.notifications),"bell"){onAction(PhoneAction.Notifications)}
                        PhoneToggle("可信设备自动接收",p.automatic){onToggle(PhoneSetting.Automatic,it)}
                        PhoneToggle("收到文件后打开 LinkOS",p.openAfterReceive){onToggle(PhoneSetting.OpenAfterReceive,it)}
                    }
                    PhoneSection("连接与后台")
                    PhoneGroup {
                        PhoneRow("连接方式",listOfNotNull(if(p.wifi)"Wi-Fi" else null,if(p.bluetooth)"蓝牙" else null).joinToString(" / ").ifEmpty{"可选择 USB"}){onAction(PhoneAction.Connection)}
                        PhoneRow("后台胶囊",if(p.backgroundRunning)"运行中" else if(p.background)"待开启" else "未开启"){onAction(PhoneAction.Background)}
                        PhoneRow("系统权限"){onAction(PhoneAction.Permissions)}
                        PhoneRow("游戏"){onAction(PhoneAction.Games)}
            PhoneRow("可选组件"){onAction(PhoneAction.Modules)}
                        PhoneRow("ADB"){onAction(PhoneAction.Adb)}
                        PhoneRow("应用更新"){onAction(PhoneAction.Update)}
                    }
                }
            }
        }
    }
}

@Composable fun ActivePhoneOperation(title:String,onOpen:()->Unit,onStop:()->Unit) {
    Surface(shape=RoundedCornerShape(14.dp),color=MaterialTheme.colorScheme.secondaryContainer,modifier=Modifier.padding(horizontal=20.dp,vertical=4.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            TextButton(onClick=onOpen,modifier=Modifier.weight(1f)){Text(title)}
            TextButton(onClick=onStop,modifier=Modifier.heightIn(min=48.dp)){Text("停止",color=MaterialTheme.colorScheme.error)}
        }
    }
}
