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
import androidx.compose.ui.graphics.Color
import dev.linkos.app.pairing.PairingViewModel
import dev.linkos.app.ui.PairingScreen
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.linkos.app.ui.TransferIsland
import dev.linkos.app.ui.ConnectionIsland
import dev.linkos.app.ui.ReceiveFileSheet
import androidx.compose.foundation.isSystemInDarkTheme
import dev.linkos.app.ui.ChatScreen
import dev.linkos.app.transfer.ReceivedFile
import dev.linkos.app.transfer.ImagePickerContract
import dev.linkos.app.chat.ChatService
import dev.linkos.app.chat.copyMessage

class MainActivity : ComponentActivity() {
    private val permissionSetup=PermissionSetup(this){restoreBackground()}
    private val pairing: PairingViewModel by viewModels()
    private var scanWasPaused=false
    private var pickingFile=false
    private var pendingBackground=false
    private var backgroundPrompted=false
    private var chatRequest by mutableStateOf(0)
    private val smsPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()) {granted->
        pairing.runtime.setOtp(granted)
        pairing.controller.message(if(granted)"验证码自动复制已开启" else "短信权限未开启，验证码自动复制已关闭")
    }
    private val nearbySettings=registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {val resume=pendingBackground && pairing.runtime.backgroundEnabled.value && hasPermissions();pendingBackground=false;releaseIfStopped();if(resume)setBackground(true)}
    private val overlayPermission=registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {val resume=pendingBackground && pairing.runtime.backgroundEnabled.value && Settings.canDrawOverlays(this);pendingBackground=false;releaseIfStopped();if(resume)setBackground(true)else pairing.controller.message("灵动岛需要悬浮权限，可在聊天页授权并开启")}
    private val notificationPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()) {val resume=pendingBackground && pairing.runtime.backgroundEnabled.value;pendingBackground=false;releaseIfStopped();if(resume)startChatService()}
    private val filePicker=registerForActivityResult(ActivityResultContracts.OpenDocument(),::sendSelected)
    private val imagePicker=registerForActivityResult(ImagePickerContract(),::sendSelected)
    private val qrScan = registerForActivityResult(ScanContract()) { result ->
        result.contents?.let { pairing.controller.pair(it) } ?: run { if(!scanWasPaused) pairing.controller.allowAutomatic() }
    }
    private val permissions = arrayOf(Manifest.permission.BLUETOOTH_CONNECT)
    private var requested = false
    private var foreground = false
    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasPermissions()) { if(!pairing.state.value.automaticPaused)pairing.controller.allowAutomatic(); if(pendingBackground){pendingBackground=false;releaseIfStopped();if(pairing.runtime.backgroundEnabled.value)setBackground(true)}else restoreBackground() }
        else {pendingBackground=false;releaseIfStopped();pairing.controller.message("蓝牙权限未开启，可在连接设置中授权")}
    }

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requested = savedInstanceState?.getBoolean("permissionRequested") ?: false
        scanWasPaused = savedInstanceState?.getBoolean("scanWasPaused") ?: false
        pickingFile = savedInstanceState?.getBoolean("pickingFile") ?: false
        pendingBackground = savedInstanceState?.getBoolean("pendingBackground") ?: false
        backgroundPrompted = savedInstanceState?.getBoolean("backgroundPrompted") ?: false
        enableEdgeToEdge()
        setContent {
            val pairingState by pairing.state.collectAsStateWithLifecycle()
            val deviceName by pairing.runtime.deviceName.collectAsStateWithLifecycle()
            val transferState by pairing.files.state.collectAsStateWithLifecycle()
            val chatState by pairing.chat.state.collectAsStateWithLifecycle()
            val background by pairing.runtime.background.collectAsStateWithLifecycle()
            val backgroundEnabled by pairing.runtime.backgroundEnabled.collectAsStateWithLifecycle()
            val automatic by pairing.runtime.automatic.collectAsStateWithLifecycle()
            val received by pairing.runtime.received.collectAsStateWithLifecycle()
            val clipboard by pairing.runtime.clipboard.state.collectAsStateWithLifecycle()
            val otp by pairing.runtime.otpEnabled.collectAsStateWithLifecycle()
            var tab by rememberSaveable { mutableStateOf(0) }
            val pages = rememberSaveableStateHolder()
            androidx.compose.runtime.LaunchedEffect(chatRequest) {
                if(intent.action==Intent.ACTION_SEND){
                    val shared=intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                    intent.removeExtra(Intent.EXTRA_TEXT);intent.action=Intent.ACTION_MAIN;tab=0
                    if(shared!=null && !pairing.runtime.clipboard.capture(shared))pairing.controller.message("未同步：请先连接设备并在两端开启共享剪贴板，文本最多 2048 字节")
                }
                if(intent.getBooleanExtra("chat",false)){tab=0;intent.removeExtra("chat")}
                val image=intent.getBooleanExtra("pickImage",false)
                val file=intent.getBooleanExtra("pickFile",false)
                intent.removeExtra("pickImage");intent.removeExtra("pickFile")
                if(image || file)pickFile(image)
            }
            val dark=isSystemInDarkTheme()
            MaterialTheme(colorScheme = if(dark) darkColorScheme(primary=Color(0xff8bc2ff)) else lightColorScheme(primary = Color(0xff0066cc), background = Color.White, surface = Color.White,surfaceContainerLow=Color(0xfff5f5f7))) {
                Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background,contentColor=MaterialTheme.colorScheme.onBackground) {
                Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                    if(transferState.phase=="idle") ConnectionIsland(pairingState,onConnection={tab=1})
                    else TransferIsland(transferState,onCancel=pairing.files::cancel)
                    if(tab==0)FlowRow {
                        TextButton(onClick={startActivity(Intent(this@MainActivity,dev.linkos.app.audio.AudioShareActivity::class.java))}){Text("共享耳机")}
                        TextButton(onClick={startActivity(Intent(this@MainActivity,dev.linkos.app.screen.ScreenActivity::class.java))}){Text("屏幕投屏")}
                        TextButton(onClick={startActivity(Intent(this@MainActivity,dev.linkos.app.peripherals.PeripheralActivity::class.java))}){Text("手机外设与共享文件夹")}
                        TextButton(onClick={permissionSetup.request()}){Text("开启所需权限")}
                        TextButton(onClick={startActivity(Intent(this@MainActivity,dev.linkos.app.notifications.NotificationSettingsActivity::class.java))}){Text("通知同步")}
                    }
                    Box(Modifier.weight(1f)) {
                        pages.SaveableStateProvider(tab) {
                        if(tab==1) PairingScreen(pairingState, onScan = {
                            scanWasPaused=pairing.state.value.automaticPaused
                            pairing.controller.disconnect()
                            qrScan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("扫描电脑 LinkOS 的绑定二维码").setBeepEnabled(false).setOrientationLocked(false))
                        }, onConnect = pairing.controller::resume, onDisconnect = pairing.controller::disconnect, onRemove = pairing.controller::remove,
                            onTransports = pairing.runtime::setTransports, onBluetooth = ::chooseBluetooth,
                            onAutomatic=pairing.controller::allowAutomatic,onPermission=::requestScan,
                            onSettings={startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))},hasPermissions=hasPermissions(),
                            onKey=pairing.controller::pairKey,ownName=deviceName,onOwnName=pairing.runtime::setDeviceName,onRename=pairing.controller::rename)
                        else ChatScreen(pairingState,chatState,received,backgroundEnabled,automatic,backgroundRunning=background,
                            onSend={try{pairing.chat.send(it);true}catch(e:Exception){pairing.controller.message(e.message?:"消息发送失败");false}},
                            onCopy={copyMessage(this@MainActivity,it)},onPick=::pickFile,onOpen=::openReceived,onBackground=::setBackground,onAutomatic=pairing.runtime::setAutomatic,
                            onConnection={tab=1},transfer=transferState,
                            clipboard=clipboard,otp=otp,hasSmsPermission=hasSmsPermission(),
                            onClipboard=pairing.runtime::setClipboard,onOtp=::setOtp,onClipboardSync=pairing.runtime.clipboardAccess::capture)
                        }
                    }
                    if(!WindowInsets.isImeVisible) NavigationBar(containerColor=MaterialTheme.colorScheme.surface) {
                        listOf("聊天","连接").forEachIndexed {index,label -> NavigationBarItem(selected=tab==index,onClick={tab=index},icon={Text(listOf("··","L")[index],style=MaterialTheme.typography.titleLarge)},label={Text(label)})}
                    }
                }
                }
                ReceiveFileSheet(transferState,onAccept=pairing.files::accept,onReject=pairing.files::reject)
            }
        }
    }
    override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);chatRequest++}
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);pairing.runtime.clipboardAccess.focus(hasFocus)}
    override fun onStart() {
        super.onStart()
        foreground = true
        pairing.runtime.foregroundStarted(this,true)
        permissionSetup.once()
        if(!permissionSetup.busy)restoreBackground()
    }
    override fun onStop() { foreground = false; if(!pickingFile && !pendingBackground && !permissionSetup.busy) pairing.runtime.foregroundStarted(this,false); super.onStop() }
    override fun onDestroy(){pairing.runtime.foregroundStarted(this,false);super.onDestroy()}
    private fun releaseIfStopped(){if(!foreground && !pickingFile && !pendingBackground && !permissionSetup.busy)pairing.runtime.foregroundStarted(this,false)}
    override fun onSaveInstanceState(outState: Bundle) { outState.putBoolean("scanWasPaused",scanWasPaused); outState.putBoolean("permissionRequested", requested); outState.putBoolean("pickingFile",pickingFile); outState.putBoolean("pendingBackground",pendingBackground); outState.putBoolean("backgroundPrompted",backgroundPrompted); super.onSaveInstanceState(outState) }

    private fun hasPermissions() = permissions.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }
    private fun hasSmsPermission()=ContextCompat.checkSelfPermission(this,Manifest.permission.RECEIVE_SMS)==PackageManager.PERMISSION_GRANTED
    private fun setOtp(enabled:Boolean){
        if(!enabled){pairing.runtime.setOtp(false);return}
        if(hasSmsPermission()){pairing.runtime.setOtp(true);return}
        smsPermission.launch(Manifest.permission.RECEIVE_SMS)
    }
    private fun sendSelected(uri:Uri?){
        pickingFile=false
        if(uri!=null) try {pairing.files.send(pairing.fileAccess.selected(uri))} catch(e:Exception) {val message=e.message?:"无法读取所选文件，请重新选择";pairing.files.message(message);pairing.controller.message(message)}
        if(!foreground)pairing.runtime.foregroundStarted(this,false)
    }
    private fun pickFile(image:Boolean){
        if(pickingFile)return
        pickingFile=true
        try {
            if(image)imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            else filePicker.launch(arrayOf("*/*"))
        }catch(_:android.content.ActivityNotFoundException){
            pickingFile=false
            val message=if(image)"手机没有可选择图片的相册应用" else "手机没有可选择文件的应用"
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
        if(!Settings.canDrawOverlays(this)){pendingBackground=true;overlayPermission.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")));return}
        if(android.os.Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else {pendingBackground=false;releaseIfStopped();startChatService()}
    }
    private fun restoreBackground(){
        if(permissionSetup.busy || !foreground || pendingBackground || !pairing.runtime.backgroundEnabled.value || pairing.runtime.background.value || !hasPermissions())return
        if(Settings.canDrawOverlays(this) || !backgroundPrompted)setBackground(true)
    }
    private fun startChatService(){try{ContextCompat.startForegroundService(this,Intent(this,ChatService::class.java))}catch(_:Exception){pairing.controller.message("后台服务未能启动，请重新打开 LinkOS 后尝试")}}
    private fun openReceived(file:ReceivedFile){
        try{val view=Intent(Intent.ACTION_VIEW).setDataAndType(file.uri,file.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if(view.resolveActivity(packageManager)==null)throw android.content.ActivityNotFoundException()
            startActivity(Intent.createChooser(view,"打开 ${file.name}"))}
        catch(_:android.content.ActivityNotFoundException){android.widget.Toast.makeText(this,"手机还没有可打开此类文件的应用，文件已安全保存",android.widget.Toast.LENGTH_LONG).show()}
        catch(_:Exception){android.widget.Toast.makeText(this,"暂时无法打开文件，请检查文件是否仍存在",android.widget.Toast.LENGTH_LONG).show()}
    }
    private fun chooseBluetooth(device:dev.linkos.core.TrustedComputer){
        if(!pairing.state.value.policy.bluetooth){pairing.controller.message("请先在连接页开启蓝牙通道");return}
        if(!hasPermissions()){requestScan();return}
        try {
            val adapter=getSystemService(android.bluetooth.BluetoothManager::class.java).adapter
            val devices=adapter?.bondedDevices?.toList().orEmpty()
            if(devices.isEmpty()){pairing.controller.message("先在系统蓝牙设置中与电脑配对，再设置蓝牙地址");startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS));return}
            android.app.AlertDialog.Builder(this).setTitle("选择已配对的电脑").setItems(devices.map {it.name?:it.address}.toTypedArray()){_,index->pairing.controller.resume(device,"bt://${devices[index].address}/linkos")}.setNegativeButton("取消",null).show()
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
