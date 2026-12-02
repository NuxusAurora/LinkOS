package dev.linkos.app

import android.app.Application
import android.content.Intent
import androidx.room.Room
import dev.linkos.app.pairing.*
import dev.linkos.app.transfer.AndroidFileAccess
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LinkApplication:Application() {
    lateinit var runtime:LinkRuntime;private set
    override fun onCreate(){super.onCreate();runCatching {dev.linkos.app.audio.MediaMuteLease.recover(this)};runtime=LinkRuntime(this)}
}
class LinkRuntime(val app:Application) {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val db=Room.databaseBuilder(app,TrustDatabase::class.java,"linkos-trust.db").openHelperFactory(PreserveTrustOnCorruption()).addMigrations(TrustDatabase.MIGRATION_1_2).build()
    private val preferences=app.getSharedPreferences("linkos-chat",0)
    private val deviceNameMutable=MutableStateFlow(
        preferences.getString("device-name",null)
            ?: runCatching { android.provider.Settings.Global.getString(app.contentResolver,"device_name") }.getOrNull()?.takeIf(PairingProtocol::validName)
            ?: android.os.Build.MODEL.takeIf(PairingProtocol::validName) ?: "Android"
    )
    private val nameSave=Mutex()
    val deviceName=deviceNameMutable.asStateFlow()
    val fileAccess=AndroidFileAccess(app)
    val receivedPresentation=dev.linkos.app.transfer.ReceivedFilePresentation(app)
    val chat=ChatController()
    val modules=ModuleTunnel()
    val reverseDesktop=ReverseDesktopController()
    val games=GameTunnel()
    val gameRoom=GameRoomClient()
    val mirrorInput=dev.linkos.app.mirror.AndroidMirrorInput(app)
    val mirrorFiles by lazy {dev.linkos.app.mirror.MirrorFiles(this)}
    val mirror=MirrorController(mirrorInput,delivery={mirrorFiles.deliver(it)},onStopped={mirrorFiles.stop(it)},cancelDelivery={mirrorFiles.cancelDelivery(it)})
    val notificationAccess=dev.linkos.app.notifications.PhoneNotifications(app,
        mirrorPeer={notificationMirrorPeer()},sharing={peer,id->screenVideo.state.value.let {it.peer==peer && it.id==id && it.phase=="streaming"}},
        presentOpen={presentNotificationOpen(it)},clearOpen={app.getSystemService(android.app.NotificationManager::class.java).cancel(7403)})
    val notifications=NotificationController(notificationAccess).also {notificationAccess.controller=it;notificationAccess.refresh()}
    val remoteNotifications=RemoteNotifications(enabled={notifications.state.value.enabled})
    private val peerNotifications=PeerNotificationSession(notifications,remoteNotifications)
    private val remoteNotificationAlerts=dev.linkos.app.notifications.RemoteNotificationAlerts(app,scope) {
        android.app.PendingIntent.getActivity(app,7402,Intent(app,dev.linkos.app.notifications.RemoteNotificationsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
    }
    val audio=AudioShareController({id->dev.linkos.app.audio.AudioShareService.stop(app,id)},{id,pcm->dev.linkos.app.audio.AudioShareService.enqueue(id,pcm)})
    val screen=ScreenController({id->dev.linkos.app.screen.ScreenCaptureService.stop(app,id)})
    val screenVideo=ScreenVideoController({id->dev.linkos.app.screen.ScreenVideoCaptureService.stop(app,id)},onEnded={phase,detail->dev.linkos.app.screen.ScreenSessionDiagnostics.record(app,"controller_end",phase,detail)},onStopped={id->mirror.stop(id)})
    val clipboardAccess=dev.linkos.app.clipboard.AndroidClipboard(app)
    val clipboardCopyGesture=dev.linkos.app.clipboard.ClipboardCopyGesture()
    val clipboard=ClipboardController(clipboardAccess,persist={enabled,pending->
        val editor=preferences.edit().putBoolean("clipboard-enabled",enabled).putBoolean("clipboard-pending",pending)
        if(pending || !preferences.contains("clipboard-group-enabled")){
            editor.putBoolean("clipboard-group-enabled",if(pending)enabled else preferences.getBoolean("clipboard-enabled",true))
        }
        check(editor.commit()) {"剪贴板设置无法保存"}
    }).apply {restore(preferences.getBoolean("clipboard-enabled",true),preferences.getBoolean("clipboard-pending",false),
        preferences.getBoolean("clipboard-group-enabled",preferences.getBoolean("clipboard-enabled",true)))}
    val mediaClipboard=dev.linkos.app.clipboard.AndroidMediaClipboard(app,fileAccess,clipboardAccess,clipboard,scope)
    val files=TransferController(mediaClipboard,scope,autoReceive={preferences.getBoolean("auto-receive",true)},
        resumeDir=app.cacheDir.resolve("file-resume"), resumeEnabled={preferences.getBoolean("file-resume",false)})
    val resumeEnabled=MutableStateFlow(preferences.getBoolean("file-resume",false))
    fun setFileResume(value:Boolean){
        preferences.edit().putBoolean("file-resume",value).apply()
        resumeEnabled.value=value
    }
    val speed=LanSpeed(scope,files,app.cacheDir)
    val peripheralAccess=dev.linkos.app.peripherals.PhonePeripherals(app,files,fileAccess,scope,open={
        val intent=Intent(app,dev.linkos.app.peripherals.PeripheralActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        android.app.PendingIntent.getActivity(app,0,intent,android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
    }) {r->
        val intent=Intent(app,dev.linkos.app.peripherals.PeripheralActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("startId",r.id)
        if(foreground || android.provider.Settings.canDrawOverlays(app))runCatching {app.startActivity(intent)}
        val manager=app.getSystemService(android.app.NotificationManager::class.java)
        manager.createNotificationChannel(android.app.NotificationChannel("linkos-peripheral-request","电脑外设请求",android.app.NotificationManager.IMPORTANCE_HIGH))
        val pending=android.app.PendingIntent.getActivity(app,0,intent,android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
        manager.notify(7301,androidx.core.app.NotificationCompat.Builder(app,"linkos-peripheral-request").setSmallIcon(dev.linkos.app.R.drawable.ic_linkos).setContentTitle(if(r.op=="album_delete")"清理已备份相册内容" else if(r.op=="photo")"手机拍照" else "使用手机${if(r.op=="camera")"摄像头" else "麦克风"}").setContentText("点此打开 LinkOS").setContentIntent(pending).setAutoCancel(true).build())
    }
    val peripherals=PeripheralController(peripheralAccess).also {peripheralAccess.controller=it}
    private val otpMutable=MutableStateFlow(preferences.getBoolean("otp-enabled",false));val otpEnabled=otpMutable.asStateFlow()
    private val identity=PhoneKey()
    val meshAudio=dev.linkos.app.audio.MeshAudioController(app,scope,
        {runCatching { PairingProtocol.fingerprint(identity.publicKey(true)) }.getOrNull()},
        { deviceName.value },{ if(audio.state.value.active)audio.stop() })
    val sharedChat = SharedChat(scope, services={ peer ->
        val groupFiles=TransferController(mediaClipboard.groupDestination(peer),scope,
            autoReceive={groupAutoReceive(peer)})
        SharedPeerServices(groupFiles,clipboard.groupSession(peer,groupFiles))
    },received={ row -> scope.launch {
        withContext(Dispatchers.IO){refreshReceived()}
        receivedPresentation.completed(row,foreground)
    } }, mediaProgress=mediaClipboard::progress)
    private fun groupAutoReceive(peer:String):Boolean =
        preferences.getBoolean("auto-receive",true) && controller.state.value.devices.any { it.deviceId==peer }

    val controller=PairingController(RoomComputerStore(db.computers()),identity,PairingClient(app,onFailure={error,local->if(screenVideo.state.value.active)dev.linkos.app.screen.ScreenSessionDiagnostics.record(app,"control_transport_failed",error=error,locallyClosing=local)}),scope,
        extension=PeerSessionRouter(
            SessionRouter(listOf(LanSpeed::handles to speed,ReverseDesktopProtocol::handles to reverseDesktop,GameTunnel::handles to games,ModuleTunnel::handles to modules,NotificationProtocol::handles to notifications,AudioShareProtocol::handles to audio,MirrorProtocol::handles to mirror,ScreenVideoController::handles to screenVideo,ScreenProtocol::handles to screen,PeripheralProtocol::handles to peripherals,ClipboardProtocol::handles to clipboard,ChatProtocol::handles to chat,{_:SessionFrame->true} to files)),
            SessionRouter(listOf(NotificationProtocol::handles to peerNotifications,ClipboardProtocol::handles to clipboard,ChatProtocol::handles to chat,TransferProtocol::handles to files))),
        initialPolicy=TransportPolicy(preferences.getBoolean("wifi-enabled",true),preferences.getBoolean("bluetooth-enabled",true)),
        keyResolver=PairingKeyClient(app),trustedResolver=TrustedDeviceClient(app),deviceName={deviceName.value}, meshEnabled=true, sharedChat=sharedChat, meshAudio=meshAudio::accept,
        meshBusiness=PeerSessionRouter(
            SessionRouter(listOf(NotificationProtocol::handles to notifications, ClipboardProtocol::handles to clipboard, ChatProtocol::handles to chat)),
            SessionRouter(listOf(NotificationProtocol::handles to peerNotifications, ClipboardProtocol::handles to clipboard, ChatProtocol::handles to chat))))
    init { controller.setConnectionEnabled(preferences.getBoolean("device-connection-enabled",true)) }
    private val deviceHistory=dev.linkos.app.pairing.DeviceDisconnectTimes(
        scope,controller.state,app.getSharedPreferences("device-disconnect-times",0))
    internal val disconnectTimes=deviceHistory.state
    internal val rememberedPhones=deviceHistory.mobileDevices
    val peerListener=AndroidPeerListener(app,controller,identity,scope)
    private val bluetoothPeerListener=dev.linkos.app.pairing.AndroidPeerBluetoothListener(app,controller,identity,scope)
    private val running=MutableStateFlow(false);val background=running.asStateFlow()
    private val backgroundEnabledMutable=MutableStateFlow(preferences.getBoolean("background-enabled",true));val backgroundEnabled=backgroundEnabledMutable.asStateFlow()
    private val receivedMutable=MutableStateFlow<List<dev.linkos.app.transfer.ReceivedFile>>(emptyList());val received=receivedMutable.asStateFlow()
    private val automaticMutable=MutableStateFlow(preferences.getBoolean("auto-receive",true));val automatic=automaticMutable.asStateFlow()
    private val foregroundOwners=mutableSetOf<Any>()
    private val captureOwners=mutableSetOf<Any>()
    private val foreground get()=foregroundOwners.isNotEmpty()
    private var foregroundStop:Job?=null
    val appUpdates=dev.linkos.app.update.AppUpdates(app,scope)
    private val updatePrompts=dev.linkos.app.update.UpdatePrompts(app,scope,appUpdates)
    private val automaticConnection=dev.linkos.app.pairing.AutomaticConnection(app,controller){peerListener.networkChanged()}
    val automaticAudio=dev.linkos.app.audio.AutomaticAudio(app,audio,scope,{foreground},{screen.state.value.active || screenVideo.state.value.active},groupAvailable={meshAudio.supports(meshAudio.localId()) || meshAudio.state.value.enabled})
    private fun notificationMirrorPeer():String? = screenVideo.state.value.let {s->
        s.peer?.takeIf {s.wifi && mirror.state.value.supported && notifications.peer()==it}
    }
    private fun presentNotificationOpen(token:String) {
        check(screenVideo.state.value.let {!it.active || it.phase=="streaming"}) {"请先完成或取消当前投屏确认"}
        val intent=Intent(app,dev.linkos.app.screen.ScreenActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("notificationOpen",token)
        val manager=app.getSystemService(android.app.NotificationManager::class.java)
        val canPresent=foreground || android.provider.Settings.canDrawOverlays(app)
        check(canPresent || manager.areNotificationsEnabled()) {"请在手机开启 LinkOS 通知或打开 LinkOS"}
        if(canPresent)runCatching {app.startActivity(intent)}
        if(manager.areNotificationsEnabled()) {
            manager.createNotificationChannel(android.app.NotificationChannel("linkos-notification-open","电脑打开通知",android.app.NotificationManager.IMPORTANCE_HIGH))
            val pending=android.app.PendingIntent.getActivity(app,7403,intent,android.app.PendingIntent.FLAG_CANCEL_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
            manager.notify(7403,androidx.core.app.NotificationCompat.Builder(app,"linkos-notification-open")
                .setSmallIcon(dev.linkos.app.R.drawable.ic_linkos).setContentTitle("在电脑中打开通知")
                .setContentText("点此确认投屏，在电脑中继续操作").setContentIntent(pending)
                .setVisibility(androidx.core.app.NotificationCompat.VISIBILITY_PRIVATE).setTimeoutAfter(120000).setAutoCancel(true).build())
        }
    }
    init {
        mirrorFiles // register completed receipts before the first mirror delivery arrives
        clipboardAccess.connect(clipboard)
        clipboardAccess.onMedia={uri,mime,copiedAt->mediaClipboard.capture(uri,mime,files,copiedAt)}
        scope.launch {while(isActive){delay(1000);controller.expirePairing();reverseDesktop.expire();audio.expire();chat.expire();clipboard.expire();peripherals.expire();screen.expire();screenVideo.expire();remoteNotifications.expire()}}
        scope.launch {remoteNotifications.state.collect {remoteNotificationAlerts.render(it)}}
        scope.launch {notifications.state.map {it.enabled}.distinctUntilChanged().collect {remoteNotifications.refreshConsent()}}
        scope.launch {remoteNotifications.state.map {it.supported && it.enabled}.distinctUntilChanged().collect {refreshConnectionActivity()}}
        scope.launch(Dispatchers.IO){try{mediaClipboard.cleanAbandoned();fileAccess.cleanAbandoned();refreshReceived()}catch(_:Exception){files.message("收件列表或临时媒体无法清理，请检查存储空间")}}
        scope.launch {files.state.collect {state->
            mediaClipboard.progress(state)
            if(state.phase=="completed" && state.direction=="receive") {
                withContext(Dispatchers.IO){refreshReceived()}
                receivedPresentation.completed(state,foreground)
            }
        }}
        scope.launch {screen.state.map {it.active}.distinctUntilChanged().collect {refreshConnectionActivity();automaticAudio.refresh()}}
        scope.launch {screenVideo.state.map {it.active}.distinctUntilChanged().collect {refreshConnectionActivity();automaticAudio.refresh()}}
        scope.launch {deviceName.collect { meshAudio.renamed() }}
        scope.launch {meshAudio.state.map {it.enabled || it.peers.isNotEmpty()}.distinctUntilChanged().collect {refreshConnectionActivity();automaticAudio.refresh()}}
        scope.launch {audio.state.map {it.active}.distinctUntilChanged().collect {refreshConnectionActivity()}}
        scope.launch {notifications.state.map {it.enabled && it.available}.distinctUntilChanged().collect {refreshConnectionActivity()}}
    }
    fun captureStarted(owner:Any,value:Boolean){if(value)captureOwners.add(owner)else captureOwners.remove(owner);refreshConnectionActivity()}
    fun refreshRemoteNotificationAlerts(){remoteNotificationAlerts.render(remoteNotifications.state.value)}
    private fun connectionActivity()=captureOwners.isNotEmpty() || foreground || running.value || meshAudio.state.value.enabled || audio.state.value.active || screen.state.value.active || screenVideo.state.value.active || (notifications.state.value.enabled && notifications.state.value.available) || (remoteNotifications.state.value.supported && remoteNotifications.state.value.enabled)
    fun foregroundStarted(owner:Any,value:Boolean){if(value)foregroundOwners.add(owner)else foregroundOwners.remove(owner);refreshConnectionActivity()}
    fun backgroundStarted(value:Boolean){running.value=value;refreshConnectionActivity()}
    private fun refreshConnectionActivity(){
        foregroundStop?.cancel();foregroundStop=null
        if(!controller.state.value.connectionEnabled) {
            controller.setAutomaticActive(false)
            peerListener.active(false)
            bluetoothPeerListener.active(false)
            return
        }
        if (connectionActivity()) {
            controller.setAutomaticActive(true)
            val policy = controller.state.value.policy
            peerListener.active(policy.wifi)
            bluetoothPeerListener.active(policy.bluetooth)
        } else foregroundStop = scope.launch {
            delay(500)
            if (!connectionActivity()) {
                controller.setAutomaticActive(false)
                peerListener.active(false)
                bluetoothPeerListener.active(false)
            }
        }
    }
    fun setConnectionEnabled(enabled:Boolean) {
        if(controller.state.value.connectionEnabled==enabled)return
        if(!preferences.edit().putBoolean("device-connection-enabled",enabled).commit()) {
            controller.message("无法保存本机连接设置")
            return
        }
        controller.setConnectionEnabled(enabled)
        refreshConnectionActivity()
    }
    fun setTransports(wifi:Boolean,bluetooth:Boolean){
        preferences.edit().putBoolean("wifi-enabled",wifi).putBoolean("bluetooth-enabled",bluetooth).apply()
        controller.setPolicy(controller.state.value.policy.copy(wifi=wifi,bluetooth=bluetooth))
        refreshConnectionActivity()
    }
    fun switchTransport(device:dev.linkos.core.TrustedComputer,bluetooth:Boolean,address:String=""){
        if(controller.switchTransport(device,bluetooth,address)) {
            val policy = controller.state.value.policy
            preferences.edit().putBoolean("wifi-enabled",policy.wifi).putBoolean("bluetooth-enabled",policy.bluetooth).apply()
        }
        refreshConnectionActivity()
    }
    fun setBackgroundEnabled(value:Boolean){preferences.edit().putBoolean("background-enabled",value).apply();backgroundEnabledMutable.value=value}
    fun setDeviceName(value:String){
        if(!PairingProtocol.validName(value)){controller.message("请输入较短的单行设备名称");return}
        scope.launch {nameSave.withLock {
            val saved=withContext(Dispatchers.IO){preferences.edit().putString("device-name",value).commit()}
            if(saved){deviceNameMutable.value=value;controller.ownNameChanged();controller.message("手机名称已保存")}
            else controller.message("名称无法保存，请检查存储")
        }}
    }
    fun setAutomatic(value:Boolean){preferences.edit().putBoolean("auto-receive",value).apply();automaticMutable.value=value}
    fun setClipboard(value:Boolean){runCatching {clipboard.setEnabled(value)}.onFailure {controller.message(it.message?:"剪贴板设置无法保存")}}
    fun setOtp(value:Boolean){preferences.edit().putBoolean("otp-enabled",value).apply();otpMutable.value=value}
    fun refreshReceived(){receivedMutable.value=fileAccess.received()}
    fun stopBackground(){setBackgroundEnabled(false);app.stopService(Intent(app,dev.linkos.app.chat.ChatService::class.java));backgroundStarted(false)}
}
