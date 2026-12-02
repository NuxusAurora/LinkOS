package dev.linkos.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.linkos.app.pairing.PairingViewModel
import dev.linkos.app.ui.PairingScreen
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.ui.TransferIsland
import dev.linkos.app.ui.ConnectionIsland
import dev.linkos.app.ui.ReceiveFileSheet
import dev.linkos.app.ui.ChatScreen
import dev.linkos.app.transfer.ReceivedFile
import dev.linkos.app.transfer.ImagePickerContract
import dev.linkos.app.chat.ChatService
import dev.linkos.app.chat.copyMessage
import dev.linkos.app.dynamicisland.SystemTransferIsland
import dev.linkos.app.ui.*
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged

class MainActivity : ComponentActivity() {
    private val permissionSetup=PermissionSetup(this){permissionRevision++;releaseIfStopped();restoreBackground()}
    private val pairing: PairingViewModel by viewModels()
    private var scanningQr = false
    private var pickingFile=false
    private var pickingShared=false
    private var pickRecipients=emptySet<String>()
    private val chatCamera=dev.linkos.app.chat.ChatCamera(this,::sendAttachment) { failure ->
        pickingFile=false
        pickingShared=false
        pickRecipients=emptySet()
        if(failure!=null)pairing.controller.message(failure)
        releaseIfStopped()
    }
    private var pendingBackground=false
    private var backgroundPrompted=false
    private var chatRequest by mutableStateOf(0)
    private var permissionRevision by mutableStateOf(0)
    private val smsPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()) {granted->
        permissionRevision++
        pairing.runtime.setOtp(granted)
        pairing.controller.message(if(granted)"验证码自动复制已开启" else "短信权限未开启，验证码自动复制已关闭")
    }
    private val nearbySettings=registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {val resume=pendingBackground && pairing.runtime.backgroundEnabled.value && hasPermissions();pendingBackground=false;releaseIfStopped();if(resume)setBackground(true)}
    private val overlayPermission=registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {val resume=pendingBackground && pairing.runtime.backgroundEnabled.value && Settings.canDrawOverlays(this);pendingBackground=false;releaseIfStopped();if(resume)setBackground(true)else pairing.controller.message("灵动岛需要悬浮权限，可在聊天页授权并开启")}
    private val notificationPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()) {val resume=pendingBackground && pairing.runtime.backgroundEnabled.value;pendingBackground=false;releaseIfStopped();if(resume)startChatService()}
    private val filePicker=registerForActivityResult(ActivityResultContracts.OpenDocument(),::sendSelected)
    private val imagePicker=registerForActivityResult(ImagePickerContract(),::sendSelected)
    private val qrScan = registerForActivityResult(ScanContract()) { result ->
        scanningQr = false
        result.contents?.let { pairing.controller.pair(it) }
        releaseIfStopped()
    }
    private val permissions = arrayOf(Manifest.permission.BLUETOOTH_CONNECT)
    private var requested = false
    private var foreground = false
    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionRevision++
        if (hasPermissions()) { if(!pairing.state.value.automaticPaused)pairing.controller.allowAutomatic(); if(pendingBackground){pendingBackground=false;releaseIfStopped();if(pairing.runtime.backgroundEnabled.value)setBackground(true)}else restoreBackground() }
        else {pendingBackground=false;releaseIfStopped();pairing.controller.message("蓝牙权限未开启，可在设置中授权")}
    }

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requested = savedInstanceState?.getBoolean("permissionRequested") ?: false
        scanningQr = savedInstanceState?.getBoolean("scanningQr") ?: false
        if (scanningQr) pairing.runtime.foregroundStarted(this, true)
        chatCamera.restore(savedInstanceState)
        pickRecipients=savedInstanceState?.getStringArrayList("chatRecipients")?.toSet().orEmpty()
        pickingShared = savedInstanceState?.getBoolean("pickingShared") ?: false
        pickingFile = savedInstanceState?.getBoolean("pickingFile") ?: false
        pendingBackground = savedInstanceState?.getBoolean("pendingBackground") ?: false
        backgroundPrompted = savedInstanceState?.getBoolean("backgroundPrompted") ?: false
        enableEdgeToEdge()
        setContent {
            val pairingState by pairing.state.collectAsStateWithLifecycle()
            val deviceName by pairing.runtime.deviceName.collectAsStateWithLifecycle()
            val transferState by pairing.files.state.collectAsStateWithLifecycle()
            val chatState by pairing.chat.state.collectAsStateWithLifecycle()
            val sharedChatState by pairing.runtime.sharedChat.state.collectAsStateWithLifecycle()
            val background by pairing.runtime.background.collectAsStateWithLifecycle()
            val backgroundEnabled by pairing.runtime.backgroundEnabled.collectAsStateWithLifecycle()
            val automatic by pairing.runtime.automatic.collectAsStateWithLifecycle()
            val received by pairing.runtime.received.collectAsStateWithLifecycle()
            val openAfterReceive by pairing.runtime.receivedPresentation.enabled.collectAsStateWithLifecycle()
            val clipboard by pairing.runtime.clipboard.state.collectAsStateWithLifecycle()
            val otp by pairing.runtime.otpEnabled.collectAsStateWithLifecycle()
            val notifications by pairing.runtime.notifications.state.collectAsStateWithLifecycle()
            val remoteNotifications by pairing.runtime.remoteNotifications.state.collectAsStateWithLifecycle()
            val audio by pairing.runtime.audio.state.collectAsStateWithLifecycle()
            val rememberedPhones by pairing.runtime.rememberedPhones.collectAsStateWithLifecycle()
            val disconnectTimes by pairing.runtime.disconnectTimes.collectAsStateWithLifecycle()
            val meshAudio by pairing.runtime.meshAudio.state.collectAsStateWithLifecycle()
            val screen by pairing.runtime.screenVideo.state.collectAsStateWithLifecycle()
            val legacyScreen by pairing.runtime.screen.state.collectAsStateWithLifecycle()
            val captureFlow=androidx.compose.runtime.remember {dev.linkos.app.peripherals.CaptureService.preview.map {it.camera || it.microphone}.distinctUntilChanged()}
            val captureActive by captureFlow.collectAsStateWithLifecycle(initialValue=false)
            var openAudioOptions by rememberSaveable { mutableStateOf(false) }
            var tab by rememberSaveable { mutableStateOf(0) }
            var page by rememberSaveable { mutableStateOf<PhoneAction?>(null) }
            var pickTarget by rememberSaveable { mutableStateOf<String?>(null) }
            var pickImage by rememberSaveable { mutableStateOf(false) }
            androidx.compose.runtime.LaunchedEffect(pickTarget,pairingState.connectedId,pairingState.busy) {
                val target=pickTarget ?: return@LaunchedEffect
                if(pairingState.connectedId==target) {
                    pickTarget=null
                    pickFile(pickImage)
                } else if(!pairingState.busy){pickTarget=null}
            }
            var returnToDeviceManager by rememberSaveable { mutableStateOf(false) }
            val closePage = {
                page = if (page == PhoneAction.Add && returnToDeviceManager) PhoneAction.Devices else null
                returnToDeviceManager = false
            }
            var receivedFilesRequest by rememberSaveable {mutableStateOf(0)}
            val pages = rememberSaveableStateHolder()
            val smsGranted=androidx.compose.runtime.remember(permissionRevision){hasSmsPermission()}
            val nearbyGranted=androidx.compose.runtime.remember(permissionRevision){hasPermissions()}
            val permissionStates=androidx.compose.runtime.remember(permissionRevision,notifications.available){
                mapOf(PhonePermission.Nearby to hasPermissions(),
                    PhonePermission.Capture to (checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED && checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED),
                    PhonePermission.Notifications to getSystemService(android.app.NotificationManager::class.java).isNotificationListenerAccessGranted(android.content.ComponentName(this@MainActivity,dev.linkos.app.notifications.PhoneNotificationListener::class.java)),
                    PhonePermission.Storage to android.os.Environment.isExternalStorageManager(),
                    PhonePermission.Overlay to Settings.canDrawOverlays(this@MainActivity),PhonePermission.Sms to hasSmsPermission())
            }
            val navigate:(PhoneAction)->Unit={action->
                when(action) {
                    PhoneAction.Desktop->{
                        val target=pairingState.connectedId
                        if(target!=null && pairing.runtime.reverseDesktop.state.value.supported)
                            startActivity(dev.linkos.app.desktop.ReverseDesktopActivity.forDevice(this@MainActivity,target))
                        else android.widget.Toast.makeText(this@MainActivity,"请先连接支持投屏的电脑",android.widget.Toast.LENGTH_SHORT).show()
                    }
                    PhoneAction.Games->startActivity(Intent(this@MainActivity,dev.linkos.app.games.GamesActivity::class.java))
                    PhoneAction.Modules->startActivity(Intent(this@MainActivity,dev.linkos.app.modules.OptionalModuleActivity::class.java))
                    PhoneAction.Adb->startActivity(Intent(this@MainActivity,dev.linkos.app.adb.AdbSetupActivity::class.java))
                    PhoneAction.Screen->startActivity(Intent(this@MainActivity,dev.linkos.app.screen.ScreenActivity::class.java))
                    PhoneAction.ScanPairing->scanDevice()
                    PhoneAction.Audio->{tab=0;page=null;openAudioOptions=true}
                    PhoneAction.Folders -> startActivity(Intent(this@MainActivity,dev.linkos.app.peripherals.PeripheralActivity::class.java).putExtra("section","folders"))
                    PhoneAction.Camera,PhoneAction.Microphone -> {tab=0;page=null}
                    PhoneAction.Notifications->startActivity(Intent(this@MainActivity,dev.linkos.app.notifications.NotificationSettingsActivity::class.java))
                    PhoneAction.PeerNotifications->startActivity(Intent(this@MainActivity,dev.linkos.app.notifications.RemoteNotificationsActivity::class.java))
                    PhoneAction.Update->startActivity(Intent(this@MainActivity,dev.linkos.app.update.AppUpdateActivity::class.java))
                    else -> { returnToDeviceManager = false; page = action }
                }
            }
            BackHandler(enabled = page != null, onBack = closePage)
            androidx.compose.runtime.LaunchedEffect(chatRequest) {
                if(intent.action==Intent.ACTION_SEND){
                    val shared=intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                    intent.removeExtra(Intent.EXTRA_TEXT);intent.action=Intent.ACTION_MAIN;tab=1;page=null
                    if(shared!=null && !pairing.runtime.clipboard.capture(shared))pairing.controller.message("未同步：请先连接设备并在两端开启共享剪贴板，文本最多 2048 字节")
                }
                if(intent.getBooleanExtra("chat",false)){tab=1;page=null;intent.removeExtra("chat")}
                if(intent.getBooleanExtra("receivedFiles",false)){
                    intent.removeExtra("receivedFiles");tab=1;page=null;receivedFilesRequest++
                    pairing.runtime.receivedPresentation.opened()
                    getSystemService(android.view.inputmethod.InputMethodManager::class.java).hideSoftInputFromWindow(window.decorView.windowToken,0)
                }
                if(intent.getBooleanExtra("audioOptions",false)){intent.removeExtra("audioOptions");navigate(PhoneAction.Audio)}
                val image=intent.getBooleanExtra("pickImage",false)
                val file=intent.getBooleanExtra("pickFile",false)
                intent.removeExtra("pickImage");intent.removeExtra("pickFile")
                if(image || file){tab=1;page=null;pickFile(image)}
            }
            val monochrome = page == PhoneAction.Devices || page == PhoneAction.Add || (page == null && tab != 2)
            PhoneTheme(monochrome = monochrome) {
                Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.surfaceContainerLow,contentColor=MaterialTheme.colorScheme.onBackground) {
                Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                    if(transferState.phase!="idle")TransferIsland(transferState,onCancel=pairing.files::cancel)
                    if(screen.active)ActivePhoneOperation(when(screen.phase){"consent"->"等待投屏确认";"streaming"->"正在投屏 · ${screen.name}";else->"正在准备投屏"},{navigate(PhoneAction.Screen)},{pairing.runtime.screenVideo.stop(screen.id)})
                    if(legacyScreen.active)ActivePhoneOperation(if(legacyScreen.phase=="consent")"等待投屏确认" else "正在投屏 · ${legacyScreen.name}",{navigate(PhoneAction.Screen)},{pairing.runtime.screen.stop(legacyScreen.id)})
                    if(meshAudio.enabled)ActivePhoneOperation(if(meshAudio.ready)"正在共享耳机" else meshAudio.detail.ifBlank {"正在准备共享耳机"},{navigate(PhoneAction.Audio)},{pairing.runtime.meshAudio.stop()})
                    else if(audio.active)ActivePhoneOperation(when(audio.phase){"consent"->"等待声音共享确认";"streaming"->"正在共享耳机";else->"正在准备共享耳机"},{navigate(PhoneAction.Audio)},{pairing.runtime.audio.stop(audio.id)})
                    dev.linkos.app.ui.CaptureOperationBanner(captureActive,
                        onOpen={navigate(if(dev.linkos.app.peripherals.CaptureService.preview.value.camera)PhoneAction.Camera else PhoneAction.Microphone)},
                        onStop={stopService(Intent(this@MainActivity,dev.linkos.app.peripherals.CaptureService::class.java))})
                    Box(Modifier.weight(1f)) {
                        pages.SaveableStateProvider("$tab/${page?.name.orEmpty()}") {
                        if (page == PhoneAction.Devices) DeviceManagementScreen(
                            pairingState, disconnectTimes=disconnectTimes, mobileDevices=rememberedPhones, onBack = closePage,
                            onAdd = { returnToDeviceManager = true; page = PhoneAction.Add },
                            onJoin = pairing.controller::joinDevice, onConnect = pairing.controller::resume,
                            onTransport = ::switchTransport, onUsb = { pairing.controller.switchUsb(it) },
                            onBluetooth = { chooseBluetooth(it) }, onRename = pairing.controller::rename,
                            onRemove = pairing.controller::remove, onConnectionSettings = { page = PhoneAction.Connection },
                            transferPanel = {
                                val runtime = pairing.runtime
                                val resume = runtime.resumeEnabled.collectAsStateWithLifecycle().value
                                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column(Modifier.weight(1f)) {
                                        Text("大文件断点续传", style = MaterialTheme.typography.bodyLarge)
                                        Text("64 MiB 起，下一次传输生效", style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = resume, onCheckedChange = runtime::setFileResume,
                                        colors = phoneActionSwitchColors(),
                                        modifier = Modifier.semantics { contentDescription = "大文件断点续传" })
                                }
                                val retries = runtime.files.retries.collectAsStateWithLifecycle().value
                                retries.filter { it.peer == pairingState.connectedId }.forEach { row ->
                                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerLow)
                                    PhoneRow("重传 " + row.name) {
                                        runCatching { runtime.files.retry(row.peer, row.id) }
                                            .onFailure { runtime.files.message(it.message ?: "重传失败") }
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerLow)
                                val speed = runtime.speed
                                val status = speed.state.collectAsStateWithLifecycle().value
                                if (status.available) {
                                    PhoneRow(if (status.running) "取消测速" else "局域网测速") {
                                        if (status.running) speed.cancel() else speed.start()
                                    }
                                    if (status.detail.isNotEmpty()) {
                                        Text(status.detail, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                            style = MaterialTheme.typography.bodyMedium)
                                    }
                                } else {
                                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp),
                                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                        Text("局域网测速", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("连接支持测速的设备后可用", style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            })
                        else if (page == PhoneAction.Add) Column {
                            PhoneHeader("添加设备", back = closePage)
                            PairingScreen(pairingState, onScan = ::scanDevice, hasPermissions = hasPermissions(),
                                onKey = pairing.controller::pairKey, onShowPairing = pairing.controller::showPairing,
                                onHidePairing = pairing.controller::cancelPairing,
                                onCancelBinding = pairing.controller::cancelPairingAttempt)
                        }
                        else if(page!=null || tab==2) PhoneSettings(
                            PhonePreferences(deviceName,clipboard,otp,smsGranted,backgroundEnabled,background,automatic,notifications,pairingState.policy.wifi,pairingState.policy.bluetooth,nearbyGranted,openAfterReceive),page,
                            onAction={if(it==null)page=null else navigate(it)},
                            onToggle={setting,enabled->when(setting){
                                PhoneSetting.Clipboard->pairing.runtime.setClipboard(enabled)
                                PhoneSetting.Otp->setOtp(enabled)
                                PhoneSetting.Background->setBackground(enabled)
                                PhoneSetting.Automatic->pairing.runtime.setAutomatic(enabled)
                                PhoneSetting.OpenAfterReceive->pairing.runtime.receivedPresentation.setEnabled(enabled)
                                PhoneSetting.Wifi->pairing.runtime.setTransports(enabled,pairingState.policy.bluetooth)
                                PhoneSetting.Bluetooth->{pairing.runtime.setTransports(pairingState.policy.wifi,enabled);if(enabled && !hasPermissions())requestScan()}
                            }},
                            onName=pairing.runtime::setDeviceName,onSync=pairing.runtime.clipboardAccess::capture,
                            onNearby=::requestScan,onBluetoothSettings={startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))},
                            permissions=permissionStates,onPermission=::openPermissionSettings)
                        else if(tab==0)DeviceHome(pairingState,transferState,clipboard,notifications,navigate,::pickFile,
                            localName=deviceName,onLocalConnection=pairing.runtime::setConnectionEnabled,
                            remoteNotifications = remoteNotifications, onClipboard = pairing.runtime::setClipboard,
                            onPickDevice={device,image ->
                                if(device.deviceId==pairingState.connectedId)pickFile(image)
                                else {pickImage=image;pickTarget=device.deviceId;pairing.controller.resume(device)}
                            },
                            quickControls={dev.linkos.app.ui.QuickDeviceControls(pairing.runtime,navigate,permissionSetup::requestStorage,openAudioOptions){openAudioOptions=false}},
                            onNotifications = { enabled ->
                                runCatching { pairing.runtime.notificationAccess.setEnabled(enabled) }
                                    .onFailure { pairing.controller.message("通知设置无法保存") }
                            })
                        else ChatScreen(pairingState,chatState,received,
                            onSend={try{pairing.chat.send(it);true}catch(e:Exception){pairing.controller.message(e.message?:"消息发送失败");false}},
                            onCopy={copyMessage(this@MainActivity,it)},onPick=::pickFile,onOpen=::openReceived,
                            onConnection={page=PhoneAction.Devices},transfer=transferState,receivedFilesRequest=receivedFilesRequest,
                            onTakePhoto=::takeChatPhoto,onPickShared={pickAttachment(it,true)},shared=sharedChatState,onSwitchPeer=pairing.controller::resume,
                            onCancelConnection=pairing.controller::cancelPairingAttempt,
                            onSendShared={try { pairing.runtime.sharedChat.send(it); true }
                                catch(e: Exception) { pairing.controller.message(e.message ?: "消息发送失败"); false }})
                        }
                    }
                    if(!WindowInsets.isImeVisible) NavigationBar(containerColor=MaterialTheme.colorScheme.surface) {
                        listOf("设备","聊天","设置").forEachIndexed {index,label -> NavigationBarItem(selected=tab==index,onClick={tab=index;page=null},icon={PhoneSymbol(listOf("device","chat","settings")[index])},label={Text(label)},colors=NavigationBarItemDefaults.colors(selectedIconColor=MaterialTheme.colorScheme.primary,selectedTextColor=MaterialTheme.colorScheme.primary,indicatorColor=MaterialTheme.colorScheme.primary.copy(alpha=.10f)))}
                    }
                }
                }
                if(transferState.phase=="offered")ReceiveFileSheet(transferState,onAccept=pairing.files::accept,onReject=pairing.files::reject)
                else sharedChatState.offers.firstOrNull()?.let { offer ->
                    ReceiveFileSheet(offer,onAccept={pairing.runtime.sharedChat.receiveDecision(offer,true)},
                        onReject={pairing.runtime.sharedChat.receiveDecision(offer,false)})
                }
            }
        }
    }
    override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);chatRequest++}
    override fun onResume(){super.onResume();permissionRevision++}
    private fun openPermissionSettings(permission:PhonePermission) {
        if(permission==PhonePermission.Nearby && !hasPermissions()){requestScan();return}
        when(permission){
            PhonePermission.Capture->{if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED || checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){permissionSetup.requestCapture();return}}
            PhonePermission.Sms->{if(!hasSmsPermission()){permissionSetup.requestSms();return}}
            PhonePermission.Storage->{if(!android.os.Environment.isExternalStorageManager()){permissionSetup.requestStorage();return}}
            PhonePermission.Overlay->{if(!Settings.canDrawOverlays(this)){permissionSetup.requestOverlay();return}}
            else->Unit
        }
        val fallback=Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName"))
        val target=when(permission){
            PhonePermission.Notifications->Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            PhonePermission.Storage->Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:$packageName"))
            PhonePermission.Overlay->Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName"))
            else->fallback
        }
        try{startActivity(target)}catch(_:android.content.ActivityNotFoundException){
            try{startActivity(fallback)}catch(_:android.content.ActivityNotFoundException){android.widget.Toast.makeText(this,"暂时无法打开系统设置",android.widget.Toast.LENGTH_SHORT).show()}
        }
    }
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);pairing.runtime.clipboardAccess.focus(hasFocus)}
    private fun scanDevice() {
        if(!pairing.state.value.connectionEnabled){pairing.controller.message("请先开启本机连接");return}
        scanningQr = true
        pairing.runtime.foregroundStarted(this, true)
        runCatching {
            qrScan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt("扫描另一台设备的 LinkOS 绑定二维码").setBeepEnabled(false).setOrientationLocked(false))
        }.onFailure {
            scanningQr = false
            releaseIfStopped()
            pairing.controller.message("无法打开扫码，请使用配对码")
        }
    }

    override fun onStart() {
        super.onStart()
        foreground = true
        pairing.runtime.foregroundStarted(this,true)
        restoreBackground()
    }
    override fun onStop() { if (pairing.state.value.bluetoothPairingQr) pairing.controller.cancelPairing(); foreground = false; if(!scanningQr && !pickingFile && !pendingBackground && !permissionSetup.busy) pairing.runtime.foregroundStarted(this,false); super.onStop() }
    override fun onDestroy(){if(isFinishing)chatCamera.discard();pairing.runtime.foregroundStarted(this,false);super.onDestroy()}
    private fun releaseIfStopped(){if(!foreground && !scanningQr && !pickingFile && !pendingBackground && !permissionSetup.busy)pairing.runtime.foregroundStarted(this,false)}
    override fun onSaveInstanceState(outState: Bundle) { chatCamera.save(outState);outState.putStringArrayList("chatRecipients",ArrayList(pickRecipients)); outState.putBoolean("scanningQr",scanningQr); outState.putBoolean("permissionRequested", requested); outState.putBoolean("pickingFile",pickingFile); outState.putBoolean("pickingShared",pickingShared); outState.putBoolean("pendingBackground",pendingBackground); outState.putBoolean("backgroundPrompted",backgroundPrompted); super.onSaveInstanceState(outState) }

    private fun hasPermissions() = permissions.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }
    private fun hasSmsPermission()=ContextCompat.checkSelfPermission(this,Manifest.permission.RECEIVE_SMS)==PackageManager.PERMISSION_GRANTED
    private fun setOtp(enabled:Boolean){
        if(!enabled){pairing.runtime.setOtp(false);return}
        if(hasSmsPermission()){pairing.runtime.setOtp(true);return}
        smsPermission.launch(Manifest.permission.RECEIVE_SMS)
    }
    private fun sendAttachment(open:()->dev.linkos.core.SelectedFile) {
        if(pickingShared)pairing.runtime.sharedChat.sendFile(pickRecipients,open)
        else {
            val recipient=pickRecipients.singleOrNull() ?: error("原会话已结束")
            val file=open()
            try {pairing.files.sendTo(recipient,file)}catch(e:Exception){file.release();throw e}
        }
    }
    private fun sendSelected(uri:Uri?){
        try {
            if(uri!=null)sendAttachment { pairing.fileAccess.selected(uri) }
        } catch(e:Exception) {
            val message=e.message?:"无法读取所选文件，请重新选择"
            pairing.files.message(message);pairing.controller.message(message)
        } finally {
            pickingFile=false;pickingShared=false;pickRecipients=emptySet()
            releaseIfStopped()
        }
    }
    private fun startAttachment(shared:Boolean):Boolean {
        if(pickingFile)return false
        pickRecipients=if(shared)pairing.runtime.sharedChat.state.value.online.toSet()
            else setOfNotNull(pairing.files.state.value.connectedId)
        if(pickRecipients.isEmpty()){pairing.controller.message("请先连接聊天设备");return false}
        pickingFile=true;pickingShared=shared
        return true
    }
    private fun takeChatPhoto(shared:Boolean) {
        if(startAttachment(shared))chatCamera.start()
    }
    private fun pickFile(image:Boolean)=pickAttachment(image,false)
    private fun pickAttachment(image:Boolean,shared:Boolean){
        if(!startAttachment(shared))return
        try {
            if(image)imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            else filePicker.launch(arrayOf("*/*"))
        }catch(_:android.content.ActivityNotFoundException){
            pickingFile=false
            val message=if(image)"手机没有可选择图片和视频的应用" else "手机没有可选择文件的应用"
            pairing.files.message(message);pairing.controller.message(message)
        }catch(_:Exception){
            pickingFile=false
            val message="暂时无法打开选择器，请重试"
            pairing.files.message(message);pairing.controller.message(message)
        }
    }
    private fun setBackground(enabled:Boolean){
        pairing.runtime.setBackgroundEnabled(enabled)
        if(!enabled){pendingBackground=false;releaseIfStopped();pairing.runtime.stopBackground();return}
        backgroundPrompted=true
        pendingBackground=true
        if(!hasPermissions()){pendingBackground=true;requestScan();return}
        if(!canStartBackgroundIsland()){overlayPermission.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")));return}
        if(android.os.Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else {pendingBackground=false;releaseIfStopped();startChatService()}
    }
    private fun restoreBackground(){
        if(permissionSetup.busy || !foreground || pendingBackground || !pairing.runtime.backgroundEnabled.value || pairing.runtime.background.value || !hasPermissions())return
        // Restoring the app must not launch a permission cascade. Explicitly enabling
        // the capsule still uses setBackground() and its individual system requests.
        if(pairing.state.value.devices.isEmpty() || !canStartBackgroundIsland())return
        if(android.os.Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return
        setBackground(true)
    }
    private fun canStartBackgroundIsland()=Settings.canDrawOverlays(this) || SystemTransferIsland.canUseWithoutOverlay(this)
    private fun startChatService(){try{ContextCompat.startForegroundService(this,Intent(this,ChatService::class.java))}catch(_:Exception){pairing.controller.message("后台服务未能启动，请重新打开 LinkOS 后尝试")}}
    private fun openReceived(file:ReceivedFile){
        try {
            val columns=arrayOf(android.provider.MediaStore.MediaColumns.VOLUME_NAME,
                android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.provider.MediaStore.MediaColumns.DISPLAY_NAME)
            val document=contentResolver.query(file.uri,columns,null,null,null)?.use { row ->
                check(row.moveToFirst())
                val volume=row.getString(0).let { if(it=="external_primary") "primary" else it }
                val id="$volume:${row.getString(1).trimEnd('/')}/${row.getString(2)}"
                android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents",id)
            } ?: error("收件已移动")
            val browse=Intent(Intent.ACTION_VIEW).setDataAndType(document,
                android.provider.DocumentsContract.Document.MIME_TYPE_DIR)
            try { startActivity(browse) } catch (_:android.content.ActivityNotFoundException) {
                startActivity(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*").putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,document))
            }
        } catch(_:Exception) {
            android.widget.Toast.makeText(this,"无法定位文件，请检查文件是否仍在收件目录",android.widget.Toast.LENGTH_LONG).show()
        }
    }
    private fun switchTransport(device:dev.linkos.core.TrustedComputer,bluetooth:Boolean){
        if(bluetooth && !hasPermissions()){requestScan();return}
        if(bluetooth && listOf(device.endpoint,device.alternateEndpoint).none{it.startsWith("bt://")}) {
            chooseBluetooth(device,true);return
        }
        pairing.runtime.switchTransport(device,bluetooth)
    }
    private fun chooseBluetooth(device:dev.linkos.core.TrustedComputer,switch:Boolean=false){
        if(!switch && !pairing.state.value.policy.bluetooth){pairing.controller.message("请先在连接页开启蓝牙通道");return}
        if(!hasPermissions()){requestScan();return}
        try {
            val adapter=getSystemService(android.bluetooth.BluetoothManager::class.java).adapter
            val devices=adapter?.bondedDevices?.toList().orEmpty()
            if(devices.isEmpty()){pairing.controller.message("先在系统蓝牙设置中与电脑配对，再设置蓝牙地址");startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS));return}
            android.app.AlertDialog.Builder(this).setTitle("选择已配对的电脑").setItems(devices.map {it.name?:it.address}.toTypedArray()){_,index->
                val address="bt://${devices[index].address}/linkos"
                if(switch)pairing.runtime.switchTransport(device,true,address)else pairing.controller.resume(device,address)
            }.setNegativeButton("取消",null).show()
        }catch(_:SecurityException){pairing.controller.message("蓝牙权限已撤回，请重新授权附近设备")}
        catch(_:Exception){pairing.controller.message("蓝牙不可用，请开启蓝牙并授予附近设备权限")}
    }
    private fun requestScan() {
        if (hasPermissions()) return
        if (requested && permissions.any { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED && !shouldShowRequestPermissionRationale(it) }) {
            val settings=Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            if(pendingBackground)nearbySettings.launch(settings)else startActivity(settings)
            return
        }
        requested = true
        permissionRequest.launch(permissions)
    }
}
