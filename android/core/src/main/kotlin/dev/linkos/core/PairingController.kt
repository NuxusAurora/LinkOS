package dev.linkos.core

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

data class TrustedComputer(val deviceId: String, val deviceName: String, val publicKey: String, val endpoint: String, val lastSeen: Long, val alternateEndpoint: String = "")
interface ComputerStore {
    suspend fun list(): List<TrustedComputer>; suspend fun save(device: TrustedComputer); suspend fun remove(id: String)
    suspend fun rename(id:String,name:String){save(list().first {it.deviceId==id}.copy(deviceName=name))}
}
interface PhoneIdentity { fun publicKey(requireExisting: Boolean): ByteArray; fun sign(bytes: ByteArray): ByteArray }
sealed interface SessionFrame { data class Text(val value:String):SessionFrame; data class Binary(val value:ByteArray):SessionFrame }
interface SecureConnection {
    val observedEndpoint: String get() = ""
    val meshV1:Boolean get() = false
    val relayed:Boolean get() = false
    val reverseDesktopV1:Boolean get()=false
    val reverseDesktopHdV1:Boolean get()=false
    val reverseDesktopToolbar:Boolean get()=false
    val routeSwitchV1:Boolean get()=false
    val optionalModulesV1:Boolean get()=false
    val resumeFilesV1:Boolean get()=false
    val resumeOfferV1:Boolean get()=false
    val speedV1:Boolean get()=false
    val gamesV1:Boolean get()=false
    val peerNotificationsV1:Boolean get()=false
    val androidPeerV1:Boolean get()=false
    val mirrorV1:Boolean get()=false
    val contentV1:Boolean get()=false
    val transferWindowV1:Boolean get()=false
    val transferStreamV1:Boolean get()=false
    val queuedBytes:Long get()=0
    val nameSyncV1:Boolean get()=false
    val experienceV1:Boolean get()=false
    val callNotificationsV1:Boolean get()=false
    val serverPublicKey: ByteArray; suspend fun receive(): String; fun send(text: String); fun close()
    suspend fun receiveFrame():SessionFrame = SessionFrame.Text(receive())
    suspend fun flush() {}
    fun sendBinary(bytes:ByteArray) {error("此连接不支持文件传输")}
}
interface SessionExtension {
    fun connected(target:PairingTarget,connection:SecureConnection)
    fun replaced(target: PairingTarget, previous: SecureConnection, connection: SecureConnection) {
        disconnected(previous)
        connected(target, connection)
    }
    suspend fun frame(frame:SessionFrame)
    fun disconnected(connection:SecureConnection)
    fun removed(peerId:String) {}
    fun renamed(peerId:String,name:String) {}
}
interface PairingTransport { suspend fun open(target: PairingTarget): SecureConnection }
data class PairingState(val devices: List<TrustedComputer> = emptyList(), val connectedId: String? = null, val busy: Boolean = false, val loaded: Boolean = false, val message: String = "正在读取设备…", val policy: TransportPolicy = TransportPolicy(), val activeEndpoint: String = "", val automaticPaused: Boolean = false, val keySearching: Boolean = false, val localEndpoint:String="", val pairingQr:String="",val androidPeer:Boolean=false, val localBluetoothReady:Boolean=false, val bluetoothPairingQr:Boolean=false, val peerCode:String="", val meshEndpoints: Map<String,String> = emptyMap(), val pairingRevision: Int = 0,
    val connectingId: String? = null, val connectingName: String = "", val mobileNeighbours:Set<String> = emptySet(), val connectionEnabled:Boolean=true,
    val primaryRelayed: Boolean = false, val groupOnline: Set<String> = emptySet()) {
    fun isMobile(id:String) = if(id==connectedId) androidPeer else id in mobileNeighbours
    fun preferredOnline(ids: Set<String> = onlineIds) = devices.filter { it.deviceId in ids }.minWithOrNull(
        compareBy<TrustedComputer> { isMobile(it.deviceId) }.thenBy { it.deviceId!=connectedId })
    val primaryAndNeighbourIds: Set<String> get() = if (connectionEnabled) meshEndpoints.keys + listOfNotNull(connectedId) else emptySet()
    val onlineIds: Set<String> get() = if (connectionEnabled) meshEndpoints.keys + listOfNotNull(connectedId) +
        devices.mapNotNull { it.deviceId.takeIf(groupOnline::contains) } else emptySet()

    fun connectedTransport(id: String): String? {
        if (!connectionEnabled) return null
        if (id == connectedId) return if (primaryRelayed) "中继" else activeEndpoint.takeIf(String::isNotEmpty)?.let(UsbTransport::label).orEmpty()
        meshEndpoints[id]?.let { return UsbTransport.label(it) }
        return if (id in groupOnline && devices.any { it.deviceId == id }) "中继" else null
    }
}

class PairingController(private val store: ComputerStore, private val identity: PhoneIdentity, private val transport: PairingTransport, private val scope: CoroutineScope, private val cryptoDispatcher: CoroutineDispatcher = Dispatchers.IO, private val extension:SessionExtension? = null, initialPolicy: TransportPolicy = TransportPolicy(), private val keyResolver: PairingKeyResolver? = null, private val trustedResolver:TrustedDeviceResolver? = null, private val deviceName:()->String = {"我的手机"},private val onIncomingFailure:(Throwable)->Unit={}, private val softBus: SoftBusCore = SoftBusCore(), private val peerTicket: PeerPairingTicket = PeerPairingTicket(), meshEnabled: Boolean = false, private val meshBusiness: SessionExtension? = null, sharedChat: SharedChat? = null, meshAudio: ((String, SecureConnection) -> Unit)? = null, private val now: () -> Long = { System.currentTimeMillis()/1000 }) {
    private val mutable = MutableStateFlow(PairingState(policy = initialPolicy))
    val state = mutable.asStateFlow()
    private var generation = 0
    private var job: Job? = null
    private var retiringOwner: Job? = null
    private var lookupJob: Job? = null
    private var extraPairJob: Job? = null
    private var retainingForKey = false
    private var connection: SecureConnection? = null
    private var revoked: CompletableDeferred<Unit>? = null
    private var removing = false
    private var activeTarget: PairingTarget? = null
    private var meshWaiting: String? = null
    private var automaticActive = false
    private val mesh = if (meshEnabled) MeshLinks(scope, transport, identity, cryptoDispatcher, deviceName,
        canAccept = { automaticActive && !removing && !state.value.automaticPaused &&
            meshBusiness != null && connection == null && (activeTarget == null || meshWaiting == it) },
        acceptSocket = ::acceptRelayed, sharedChat = sharedChat, audioAccept = meshAudio,
        onDirectName = ::rememberNeighbourName,
        onLinksChanged = { endpoints, mobile -> mutable.value = state.value.copy(meshEndpoints = endpoints, mobileNeighbours = mobile) }) else null
    init {
        if (mesh != null) {
            if (sharedChat != null) scope.launch {
                sharedChat.state.map { it.online }.distinctUntilChanged().collect {
                    mutable.value = state.value.copy(groupOnline = it)
                }
            }
            scope.launch { state.collect { mesh.configure(automaticActive, it) } }
            scope.launch { while (isActive) { mesh.schedule(); mesh.tick(); delay(1_000) } }
        }
    }
    private val incomingPending=mutableSetOf<Job>()
    private val incomingPairings=mutableSetOf<Job>()
    private var offerGeneration=0
    private var offerWasPaused=false
    private var offerPending=false
    fun listening(endpoint:String) {
        if(endpoint.isNotEmpty()){PairingProtocol.validateEndpoint(endpoint);require(endpoint.startsWith("wss://"))}
        if (endpoint == state.value.localEndpoint) return
        if (!state.value.bluetoothPairingQr) cancelPairing()
        mutable.value = state.value.copy(localEndpoint = endpoint)
    }
    fun bluetoothListening(ready: Boolean) {
        if (ready == state.value.localBluetoothReady) return
        mutable.value = state.value.copy(localBluetoothReady = ready)
        if (!ready && state.value.bluetoothPairingQr) issuePairing(PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE)
    }
    fun showPairing() = showPairing(bluetooth = !state.value.policy.wifi || state.value.localEndpoint.isEmpty())
    fun showBluetoothPairing() = showPairing(bluetooth = true)
    private fun showPairing(bluetooth: Boolean) {
        if(!connectionAllowed())return
        val snapshot = state.value
        if (!snapshot.loaded) return
        if (!bluetooth && (!snapshot.policy.wifi || snapshot.localEndpoint.isEmpty())) {
            message("请连接同一 Wi-Fi 后重试")
            return
        }
        val endpoint = if (bluetooth) PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE else snapshot.localEndpoint
        offerWasPaused=state.value.automaticPaused
        if (!hasOnlineConnections()) disconnect()
        mutable.value = state.value.copy(bluetoothPairingQr = bluetooth)
        issuePairing(endpoint)
    }

    private fun issuePairing(endpoint: String) {
        val current = ++offerGeneration
        peerTicket.clear()
        offerPending = true
        scope.launch {
            try {
                val key=withContext(cryptoDispatcher){identity.publicKey(checkedDevices().isNotEmpty())}
                if (current != offerGeneration) return@launch
                val qr=peerTicket.create(deviceName(),PairingProtocol.fingerprint(key),endpoint,now(), endpoint.startsWith("wss://") && state.value.policy.bluetooth)
                offerPending=false
                val code = if (endpoint.startsWith("wss://")) java.security.SecureRandom().nextInt(100000).toString().padStart(5, '0') else ""
                mutable.value=state.value.copy(pairingQr=qr,peerCode=code,message="等待另一台设备扫码")
            } catch(e:CancellationException){throw e} catch(_:Exception){if(current==offerGeneration){cancelPairing();message("绑定二维码无法生成，请检查设备身份或连接通道")}}
        }
    }
    fun hidePairing(){offerGeneration++;offerPending=false;peerTicket.clear();mutable.value=state.value.copy(pairingQr="", peerCode="", bluetoothPairingQr=false)}
    fun cancelPairing() {
        if (!offerPending && state.value.pairingQr.isEmpty()) return
        incomingPairings.toList().forEach { it.cancel() }
        hidePairing()
        if (!offerWasPaused && state.value.automaticPaused) allowAutomatic()
    }
    fun expirePairing() {
        val snapshot = state.value
        if (offerPending || snapshot.pairingQr.isEmpty() || peerTicket.valid()) return
        // A consumed ticket may still be completing an authenticated incoming connection.
        if (incomingPending.isNotEmpty() && !peerTicket.expired()) return
        if (snapshot.bluetoothPairingQr) issuePairing(PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE)
        else { cancelPairing(); message("二维码已过期，请重新生成") }
    }

    /** Called only by the bounded TLS listener; authentication and trust stay in this owner. */
    fun incoming(raw:SecureConnection,source:String):Job = incoming(raw, source, bluetooth = false)
    fun incomingBluetooth(raw: SecureConnection, endpoint: String): Job = incoming(raw, endpoint, bluetooth = true)

    private fun incoming(raw:SecureConnection,source:String,bluetooth:Boolean):Job=scope.launch {
        fun listening() = automaticActive && !removing && if (bluetooth) {
            state.value.policy.bluetooth && state.value.localBluetoothReady
        } else {
            state.value.policy.wifi
        }
        val incomingJob=currentCoroutineContext().job
        incomingPending.add(incomingJob)
        var adopted:SecureConnection?=null
        var current=-1
        val invitation=offerGeneration
        val lifecycleGeneration=generation
        try {
            require(raw.androidPeerV1 && state.value.loaded && listening())
            val own=withContext(cryptoDispatcher){identity.publicKey(checkedDevices().isNotEmpty())}
            val ownId=PairingProtocol.fingerprint(own)
            val nonce=PeerPairingTicket.nonce()
            var newBinding = false
            val (peer, relay) = withTimeout(15_000) {
                raw.send("""{"v":1,"type":"challenge","server_id":"$ownId","challenge":"$nonce"}""")
                val auth=PeerPairingTicket.auth(raw.receive())
                require(withContext(cryptoDispatcher){PairingProtocol.verify(ownId,nonce,auth, allowMesh = mesh != null && raw.meshV1)})
                val publicKey=PairingProtocol.decode(auth.public_key)
                val id=PairingProtocol.fingerprint(publicKey);require(id!=ownId)
                if (auth.mode == "mesh_resume") {
                    val saved = checkedDevices().firstOrNull { it.deviceId == id }
                    require(saved != null && saved.publicKey == auth.public_key && !state.value.automaticPaused)
                    return@withTimeout saved.copy(deviceName = auth.name) to true
                }
                val endpoint = if (bluetooth) {
                    require(PairingProtocol.isAndroidPeerBluetooth(source))
                    PairingProtocol.validateEndpoint(source)
                    source
                } else {
                    PeerPairingTicket.endpoint(raw.receive(), source)
                }
                val devices=checkedDevices()
                val saved=devices.firstOrNull {it.deviceId==id}
                require(saved!=null || devices.size<64)
                if(auth.mode=="resume")require(saved!=null && saved.publicKey==auth.public_key && !state.value.automaticPaused)
                else {
                    require(auth.mode == "pair" && invitation == offerGeneration &&
                        peerTicket.consume(auth.token, bluetooth))
                    incomingPairings.add(incomingJob)
                    newBinding = true
                }
                val addresses = TransportPolicy.endpoints(saved?.endpoint.orEmpty(), saved?.alternateEndpoint.orEmpty(), endpoint)
                TrustedComputer(id,auth.name,auth.public_key,endpoint,now(),addresses.firstOrNull { it != endpoint }.orEmpty()) to false
            }
            require(listening())
            if (relay) {
                require(generation == lifecycleGeneration)
                incomingPending.remove(incomingJob)
                val endpoint = if (bluetooth) source else "wss://$source:53317/linkos"
                checkNotNull(mesh).serve(raw, peer, endpoint, outgoing = false) {
                    rememberNeighbourName(peer.deviceId, peer.deviceName)
                    raw.send(readyMessage(ownId))
                }
                return@launch
            }
            // A pause, new scan, transport change or newer authenticated session cancels late auth.
            require(generation==lifecycleGeneration || preferredIncoming(peer.deviceId,ownId))
            val existing=state.value.connectedId ?: activeTarget?.serverId
            val radioSwitch = !newBinding && samePeerRadioSwitch(peer.deviceId, peer.endpoint)
            val addToMesh = newBinding && mesh != null && raw.meshV1 && existing != null && existing != peer.deviceId
            require(existing == null || (existing == peer.deviceId && peer.deviceId < ownId) ||
                (radioSwitch && extraPairJob == null) || addToMesh)
            if(peer.publicKey==PairingProtocol.b64(own))error("不允许连接自身")
            store.save(peer)
            val saved=checkedDevices()
            ensureActive()
            require(listening())
            require(generation==lifecycleGeneration || preferredIncoming(peer.deviceId,ownId))
            if (radioSwitch) {
                raw.send(readyMessage(ownId))
                withTimeout(1_000) { raw.flush() }
                ensureActive()
                require(listening() && generation == lifecycleGeneration)
                require(connection == null || samePeerRadioSwitch(peer.deviceId, peer.endpoint))
            }
            incomingPending.remove(incomingJob)
            incomingPairings.remove(incomingJob)
            if (addToMesh) {
                hidePairing()
                mutable.value = state.value.copy(devices = saved, automaticPaused = false,
                    message = "已绑定 ${peer.deviceName}")
                raw.send(readyMessage(ownId))
                raw.flush()
                joinNeighbour(peer.deviceId)
                return@launch
            }
            val previous = connection?.takeIf { radioSwitch && samePeerRadioSwitch(peer.deviceId, peer.endpoint) }
            val socket=object:SecureConnection by raw {override val serverPublicKey=PairingProtocol.decode(peer.publicKey)}
            if (!radioSwitch) raw.send(readyMessage(ownId))
            val keepPeerOpen = previous != null && job != null
            closeConnection(replacing = previous, keepPeerOpen = keepPeerOpen)
            current=generation
            adopted=socket;connection=socket;job=incomingJob
            activeTarget=PairingTarget(peer.deviceName,peer.deviceId,peer.endpoint,alternateEndpoint=peer.alternateEndpoint)
            hidePairing();softBus.connected(peer.deviceId,peer.endpoint)
            attachPrimary(activeTarget!!, socket, previous, keepPeerOpen)
            mutable.value=state.value.copy(devices=saved,connectedId=peer.deviceId,activeEndpoint=peer.endpoint,primaryRelayed=false,busy = false, connectingId = null, connectingName = "",automaticPaused=false,androidPeer=true,message="已连接 · "+UsbTransport.label(peer.endpoint))
            if (socket.meshV1) joinNeighbour(peer.deviceId)
            if(socket.nameSyncV1)socket.send(PairingProtocol.encodeName(deviceName()))
            receiveSession(socket,peer.deviceId,current)
        } catch(e:CancellationException){throw e}
        catch(error:Exception){runCatching {onIncomingFailure(error)};if(current==generation)message("设备连接已结束，请检查网络或重新绑定")}
        finally {
            incomingPending.remove(incomingJob)
            incomingPairings.remove(incomingJob)
            adopted?.let {extension?.disconnected(it)};raw.close()
            if(current==generation){connection=null;activeTarget=null;publishPrimaryClosed()}
        }
    }

    private suspend fun rememberNeighbourName(peerId: String, name: String) {
        val saved = state.value.devices.firstOrNull { it.deviceId == peerId } ?: return
        if (saved.deviceName == name) return
        store.rename(peerId, name)
        val devices = checkedDevices()
        if (activeTarget?.serverId == peerId) activeTarget = activeTarget?.copy(name = name)
        extension?.renamed(peerId, name)
        mutable.value = state.value.copy(devices = devices)
    }

    private fun readyMessage(id: String) =
        """{"v":1,"type":"ready","server_id":"$id","session_id":"${PeerPairingTicket.nonce()}"}"""

    private suspend fun receiveSession(socket:SecureConnection,peerId:String,current:Int,business:SessionExtension?=extension) {
        while(true) {
            val frame=try {socket.receiveFrame()} catch(e:java.io.IOException) {
                if(e is javax.net.ssl.SSLException)throw SessionAuthenticationException("TLS 会话失败",e)
                if(e is java.net.ProtocolException || e is java.nio.charset.CharacterCodingException)throw SessionProtocolException("会话消息无效",e)
                throw TransportUnavailableException("通道已断开",e)
            }
            if (currentCoroutineContext().job === retiringOwner) continue
            ensureCurrent(socket,current)
            if(frame is SessionFrame.Text && socket.androidPeerV1 && frame.value=="{\"type\":\"revoke\"}") {
                val ownsRemoval=!removing
                if(ownsRemoval)removing=true
                try {
                    val pending=incomingPending.toList();pending.forEach {it.cancel()};pending.joinAll()
                    store.remove(peerId);extension?.removed(peerId)
                    val devices = checkedDevices()
                    mutable.value = state.value.copy(devices = devices, message = "对端已解除绑定")
                    socket.send("{\"type\":\"revoked\"}");socket.flush();revoked?.complete(Unit);activeTarget=null;return
                } finally {if(ownsRemoval)removing=false}
            }
            if(frame is SessionFrame.Text && frame.value=="{\"type\":\"revoked\"}") {
                revoked?.complete(Unit)
                if(generation==current){activeTarget=null;message("对端已解除绑定，请重新扫码")}
                return
            }
            if (frame is SessionFrame.Text && socket.routeSwitchV1 && frame.value in setOf("{\"type\":\"route_switch\",\"transport\":\"wifi\"}", "{\"type\":\"route_switch\",\"transport\":\"bluetooth\"}")) {
                ensureCurrent(socket,current)
                val bluetooth = frame.value.contains("bluetooth")
                val device = state.value.devices.firstOrNull { it.deviceId == peerId }
                if (device != null && (if (bluetooth) state.value.policy.bluetooth else state.value.policy.wifi)) {
                    switchTransport(device, bluetooth)
                }
                continue
            }
            if(frame is SessionFrame.Text && PairingProtocol.isName(frame.value)) {
                require(socket.nameSyncV1)
                val name=PairingProtocol.parseName(frame.value)
                ensureCurrent(socket,current)
                store.rename(peerId,name)
                val devices = checkedDevices()
                ensureCurrent(socket,current)
                activeTarget=activeTarget?.copy(name=name);extension?.renamed(peerId,name)
                mutable.value = state.value.copy(devices = devices)
                continue
            }
            if(business!=null)business.frame(frame) else error("不支持的会话消息")
        }
    }
    private fun acceptRelayed(id: String, socket: SecureConnection) {
        val peer = state.value.devices.firstOrNull { it.deviceId == id }
        if (peer == null || connection != null || activeTarget != null) { socket.close(); return }
        val target = PairingTarget(peer.deviceName, id, peer.endpoint, alternateEndpoint = peer.alternateEndpoint)
        val current = generation
        activeTarget = target
        job = scope.launch(start = CoroutineStart.LAZY) { runRelayed(target, current, socket) }
        job?.start()
    }

    private suspend fun useMesh(target: PairingTarget, current: Int, claim: () -> Int): Boolean {
        val service = mesh ?: return false
        if (meshBusiness == null || target.token.isNotEmpty() || generation != current || !automaticActive) return false
        meshWaiting = target.serverId
        val socket = try { service.connect(target.serverId) }
        catch (_: TimeoutCancellationException) { return false }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { return false }
        finally { if (meshWaiting == target.serverId) meshWaiting = null }
        if (generation != current) { socket.close(); return false }
        runRelayed(target, claim(), socket)
        return true
    }

    private suspend fun runRelayed(target: PairingTarget, current: Int, socket: SecureConnection) {
        val business = checkNotNull(meshBusiness)
        activeTarget = target
        connection = socket
        try {
            business.connected(target, socket)
            mutable.value = state.value.copy(connectedId = target.serverId, activeEndpoint = target.endpoint, primaryRelayed = true,
                busy = false, connectingId = null, connectingName = "", androidPeer = socket.androidPeerV1, message = "已连接 · 中继")
            receiveSession(socket, target.serverId, current, business)
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { /* Only this peer’s relayed session ended. */ }
        finally {
            business.disconnected(socket)
            socket.close()
            if (current == generation) {
                connection = null
                activeTarget = null
                publishPrimaryClosed("中继连接已断开")
            }
        }
    }

    private fun publishPrimaryClosed(detail: String = state.value.message) {
        val before = state.value
        val pairing = extraPairJob?.isActive == true || retainingForKey
        mutable.value = before.copy(connectedId = null, activeEndpoint = "", primaryRelayed = false, androidPeer = false,
            busy = pairing, connectingId = before.connectingId.takeIf { pairing },
            connectingName = if (pairing) before.connectingName else "",
            message = if (pairing) before.message else detail)
    }

    private suspend fun ensureCurrent(socket:SecureConnection,current:Int){currentCoroutineContext().ensureActive();check(generation==current && connection===socket)}
    private fun preferredIncoming(peerId:String,ownId:String)=ownId>peerId && (state.value.connectedId==peerId || activeTarget?.serverId==peerId)
    private fun samePeerRadioSwitch(peerId: String, endpoint: String): Boolean {
        val state = state.value
        return connection != null && state.connectedId == peerId && !state.primaryRelayed &&
            !UsbTransport.isUsb(state.activeEndpoint) && !UsbTransport.isUsb(endpoint) &&
            state.activeEndpoint.startsWith("bt://") != endpoint.startsWith("bt://")
    }

    private fun attachPrimary(target: PairingTarget, socket: SecureConnection, previous: SecureConnection?, keepPeerOpen: Boolean = false) {
        if (previous == null) {
            extension?.connected(target, socket)
        } else {
            try { extension?.replaced(target, previous, socket) }
            finally { if (!keepPeerOpen) previous.close() }
        }
    }

    // The remote dialer can finish consuming ready and close its old socket.
    // The old owner drains frames without dispatching or publishing any state.
    private fun retirePeerRoute(owner: Job) {
        retiringOwner = owner
        scope.launch {
            try { withTimeoutOrNull(3_000) { owner.join() } }
            finally {
                if (retiringOwner === owner) retiringOwner = null
                owner.cancel()
            }
        }
    }
    init {
        scope.launch {
            try {
                val devices = checkedDevices()
                mutable.value = state.value.copy(devices = devices, loaded = true, message = "等待设备连接")
            } catch (_: Exception) {
                mutable.value = state.value.copy(message = "信任数据库无法读取；已停止连接，请保留数据后处理")
            }
        }
    }
    fun setConnectionEnabled(enabled:Boolean) {
        if(state.value.connectionEnabled==enabled)return
        mutable.value=state.value.copy(connectionEnabled=enabled)
        if(enabled) {
            allowAutomatic()
        } else {
            automaticActive=false
            hidePairing()
            mesh?.configure(false,state.value)
            closeConnection()
            mutable.value=state.value.copy(automaticPaused=true,message="本机连接已关闭")
        }
    }

    private fun connectionAllowed():Boolean {
        if(state.value.connectionEnabled)return true
        message("请先开启本机连接")
        return false
    }

    fun setAutomaticActive(active: Boolean) {
        val enabled=active && state.value.connectionEnabled
        automaticActive = enabled
        mesh?.configure(enabled, state.value)
        if (!enabled && (connection != null || job?.isActive == true || retiringOwner != null || lookupJob?.isActive == true || extraPairJob?.isActive == true || incomingPending.isNotEmpty())) closeConnection()
    }
    fun allowAutomatic() {
        if(!state.value.connectionEnabled)return
        softBus.reset()
        mutable.value = state.value.copy(automaticPaused = false, message = "等待设备连接")
    }
    /** Refresh route quality for the next explicit connection. */
    fun networkAvailable(){softBus.networkChanged()}
    private suspend fun checkedDevices(): List<TrustedComputer> = store.list().also { devices ->
        require(devices.size <= 64 && devices.map { it.deviceId }.distinct().size == devices.size)
        devices.forEach { d ->
            require(PairingProtocol.validName(d.deviceName))
            require(PairingProtocol.fingerprint(PairingProtocol.publicKey(d.publicKey).encoded) == d.deviceId)
            PairingProtocol.validateEndpoint(d.endpoint)
            if (d.alternateEndpoint.isNotEmpty()) {
                PairingProtocol.validateEndpoint(d.alternateEndpoint)
                require(UsbTransport.kind(d.endpoint) != UsbTransport.kind(d.alternateEndpoint))
            }
        }
    }.toList()
    private fun hasOnlineConnections() =
        mesh != null && (state.value.meshEndpoints.isNotEmpty() || (connection != null && state.value.connectedId != null))

    /** Attach group services to a trusted neighbour selected for this connection. */
    fun joinNeighbour(id: String) {
        if (!automaticActive || !state.value.connectionEnabled || state.value.automaticPaused) return
        mesh?.configure(automaticActive, state.value)
        mesh?.retry(id)
    }

    fun joinDevice(device: TrustedComputer) {
        if(!connectionAllowed())return
        val saved = state.value.devices.firstOrNull { it.deviceId == device.deviceId } ?: return
        if (state.value.connectedId == saved.deviceId) return
        if (!hasOnlineConnections()) {
            resume(saved)
            return
        }
        if (saved.deviceId in state.value.meshEndpoints) return
        val target = PairingTarget(saved.deviceName, saved.deviceId, saved.endpoint,
            alternateEndpoint = saved.alternateEndpoint)
        if (state.value.policy.candidates(target).none { !UsbTransport.isUsb(it.endpoint) }) {
            message("请为此设备启用 Wi-Fi 或蓝牙")
            return
        }
        mutable.value = state.value.copy(automaticPaused = false, message = "已请求连接 ${saved.deviceName}")
        joinNeighbour(saved.deviceId)
    }

    fun pair(qr: String) {
        if(!connectionAllowed())return
        if (!state.value.loaded || removing || extraPairJob?.isActive == true || state.value.keySearching) return
        try {
            val target = PairingProtocol.parseQr(qr, now())
            if (UsbTransport.isUsb(target.endpoint)) {
                mutable.value = state.value.copy(policy = state.value.policy.copy(usb = true))
            }
            pairTarget(target)
        } catch (_: Exception) { message("二维码无效或已过期，请在对端重新生成") }
    }

    private fun pairTarget(target: PairingTarget) {
        if (hasOnlineConnections() && target.serverId != state.value.connectedId && !UsbTransport.isUsb(target.endpoint)) {
            pairAdditional(target)
        } else {
            allowAutomatic()
            connect(target)
        }
    }
    fun pairKey(input: String) {
        if(!connectionAllowed())return
        if (!state.value.loaded || removing || state.value.busy) return
        val key = try { PairingKeyProtocol.normalize(input) } catch (_: Exception) { message("请输入对方设备显示的 5 位配对码"); return }
        val resolver = keyResolver ?: run { message("此版本不支持配对码绑定"); return }
        val policy = state.value.policy
        if(!policy.wifi && !policy.bluetooth) { message("请先开启 Wi-Fi 或蓝牙通道"); return }
        val retain = hasOnlineConnections()
        if (!retain) disconnect()
        retainingForKey = retain
        val current = generation
        mutable.value = state.value.copy(busy = true, keySearching = true, message = "正在查找并验证设备…")
        val lookup = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val target = withTimeout(20_000) { resolver.resolve(key, policy) }
                ensureActive()
                PairingProtocol.validateTarget(target, now())
                if (current != generation) return@launch
                lookupJob = null
                retainingForKey = false
                mutable.value = state.value.copy(keySearching = false)
                pairTarget(target)
            } catch (_: TimeoutCancellationException) {
                if(current == generation) message("未找到设备，请检查配对码有效期、同一 Wi-Fi 或系统蓝牙配对")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if(current == generation) message("配对码错误、已过期或设备不可达；请重新生成并检查 Wi-Fi / 蓝牙")
            } finally {
                if (current == generation && lookupJob === currentCoroutineContext().job) {
                    lookupJob = null
                    retainingForKey = false
                    mutable.value = state.value.copy(busy = false, connectingId = null, connectingName = "", keySearching = false)
                }
            }
        }
        lookupJob = lookup
        lookup.start()
    }

    fun cancelPairingAttempt() {
        if (retainingForKey || extraPairJob != null) {
            retainingForKey = false
            lookupJob?.cancel()
            lookupJob = null
            extraPairJob?.cancel()
            extraPairJob = null
            mutable.value = state.value.copy(busy = false, connectingId = null, connectingName = "", keySearching = false, message = "已取消绑定")
        } else if (state.value.busy && (lookupJob != null || activeTarget != null)) {
            closeConnection()
            message("已取消连接")
        }
    }

    fun resume(device: TrustedComputer, address: String = device.endpoint) {
        if(!connectionAllowed())return
        if (!state.value.loaded || removing) return
        try {
            val saved = state.value.devices.first { it.deviceId == device.deviceId }
            if (state.value.connectedId == device.deviceId && address == device.endpoint) return
            val endpoints = TransportPolicy.endpoints(saved.endpoint, saved.alternateEndpoint, address)
            softBus.retry(saved.deviceId)
            mutable.value = state.value.copy(automaticPaused = false)
            connect(PairingTarget(saved.deviceName, saved.deviceId, endpoints.first(), alternateEndpoint = endpoints.getOrElse(1) { "" }))
        }
        catch (_: Exception) { message("地址无效，请输入 wss://局域网IPv4:53317/linkos 或选择已配对电脑的蓝牙地址") }
    }
    /** One explicit user command: select a route and replace the authenticated session. */
    fun switchUsb(device:TrustedComputer):Boolean {
        if(!connectionAllowed())return false
        if(!state.value.loaded || state.value.busy || removing)return false
        val saved=state.value.devices.firstOrNull {it.deviceId==device.deviceId}?:return false
        mutable.value=state.value.copy(policy=state.value.policy.copy(usb=true),automaticPaused=false)
        softBus.retry(saved.deviceId)
        connect(PairingTarget(saved.deviceName,saved.deviceId,UsbTransport.ENDPOINT,alternateEndpoint=saved.endpoint.takeUnless(UsbTransport::isUsb)?:""),preferredUsb=true)
        return true
    }
    fun switchTransport(device: TrustedComputer, bluetooth: Boolean, address: String = ""): Boolean {
        if(!connectionAllowed())return false
        if (!state.value.loaded || state.value.busy || removing) return false
        val saved = state.value.devices.firstOrNull { it.deviceId == device.deviceId } ?: return false
        val endpoints = try { TransportPolicy.endpoints(saved.endpoint, saved.alternateEndpoint, address) }
            catch (_: Exception) { message("连接地址无效"); return false }
        if (bluetooth && endpoints.none { it.startsWith("bt://") }) {
            message("请先选择已配对的蓝牙电脑"); return false
        }
        val previous = state.value.policy
        val policy = if (bluetooth) previous.copy(bluetooth = true) else previous.copy(wifi = true)
        if (state.value.connectedId == saved.deviceId && !UsbTransport.isUsb(state.value.activeEndpoint) && state.value.activeEndpoint.startsWith("bt://") == bluetooth && previous == policy) return true
        mutable.value = state.value.copy(policy = policy, automaticPaused = false)
        softBus.retry(saved.deviceId)
        connect(PairingTarget(saved.deviceName, saved.deviceId, endpoints.first(), alternateEndpoint = endpoints.getOrElse(1) { "" }), bluetooth)
        return true
    }
    fun setPolicy(policy: TransportPolicy) {
        val previous = state.value.policy
        if (previous == policy) return
        val target = activeTarget
        mutable.value = state.value.copy(policy = policy)
        if (!state.value.bluetoothPairingQr && !policy.wifi) cancelPairing()
        softBus.reset()
        if (extraPairJob != null || retainingForKey) cancelPairingAttempt()
        if(state.value.keySearching) {closeConnection(); message("配对码查找已取消；请重新输入配对码"); return}
        if (state.value.busy && target?.token?.isNotEmpty() == true) {
            closeConnection(); message("绑定已取消；请重新扫码或输入配对码"); return
        }
        // Explicit settings changes cancel pending work before selecting a new route.
        if (target != null && (state.value.busy || !policy.allows(state.value.activeEndpoint))) {
            closeConnection(); message("通道已变更，请手动连接")
        }
        if (!policy.wifi && !policy.bluetooth && !policy.usb) { closeConnection(); message("连接通道均已关闭") }
    }
    private fun connect(target: PairingTarget, preferredBluetooth: Boolean? = null, preferredUsb:Boolean=false) {
        if(!connectionAllowed())return
        val snapshot = state.value
        val handoff = preferredBluetooth != null && snapshot.connectedId == target.serverId &&
            !snapshot.primaryRelayed && !UsbTransport.isUsb(snapshot.activeEndpoint) &&
            snapshot.activeEndpoint.startsWith("bt://") != preferredBluetooth
        var retaining = handoff || snapshot.connectedId?.let { it != target.serverId } == true
        if (retaining) cancelPairingAttempt() else closeConnection(cancelIncoming=false)
        val candidates = state.value.policy.candidates(target)
        if (candidates.isEmpty() && !(target.token.isEmpty() && (meshBusiness != null || state.value.policy.wifi && trustedResolver!=null))) { message("没有已开启且有地址的通道，请开启 Wi-Fi 或蓝牙并设置地址"); return }
        if (!retaining) activeTarget = target
        var current = generation
        mutable.value = state.value.copy(busy = true, message = "正在验证设备身份…",
            connectingId = target.serverId, connectingName = target.name)
        val pending = scope.launch(start = CoroutineStart.LAZY) {
          val owner = currentCoroutineContext().job
          var replacedSocket: SecureConnection? = null
          fun claim(endpoint: String): Int {
              if (retaining) {
                  check(extraPairJob === owner && current == generation)
                  extraPairJob = null
                  replacedSocket = connection?.takeIf { handoff && samePeerRadioSwitch(target.serverId, endpoint) }
                  closeConnection(cancelIncoming=false, replacing=replacedSocket)
                  current = generation
                  job = owner
                  retaining = false
              }
              return current
          }
          // Only already trusted identities are eligible. Discovery cannot grant trust or permissions.
          val resolver = trustedResolver?.takeIf {
              target.token.isEmpty() && state.value.policy.wifi && preferredBluetooth != true
          }
          val race = preferredBluetooth == null && !preferredUsb && candidates.none { UsbTransport.isUsb(it.endpoint) } &&
              candidates.any { it.endpoint.startsWith("bt://") } &&
              (resolver != null || candidates.any { it.endpoint.startsWith("wss://") })
          suspend fun discover(): List<String> = if (resolver != null) {
            try {
                val values=withTimeout(2_500){resolver.resolve(target.serverId)}
                require(values.size<=8)
                values.distinct().onEach { require(it.startsWith("wss://")); PairingProtocol.validateEndpoint(it) }
            } catch(e:CancellationException) {if(e is TimeoutCancellationException) emptyList() else throw e}
            catch(_:Exception){emptyList()}
          } else emptyList()
          val discovered = if (race) emptyList() else discover()
          ensureActive()
          val routes=softBus.routes(target,state.value.policy,discovered).let { candidates ->
              if(handoff)candidates.filter { !UsbTransport.isUsb(it.endpoint) && it.endpoint.startsWith("bt://") == preferredBluetooth }
              else if(preferredUsb)candidates.sortedBy {!UsbTransport.isUsb(it.endpoint)}
              else if (preferredBluetooth == null) candidates else candidates.sortedBy { UsbTransport.isUsb(it.endpoint) || it.endpoint.startsWith("bt://") != preferredBluetooth }
          }
          if(routes.isEmpty()) {
              if (preferredBluetooth == null && !preferredUsb && useMesh(target, current) { claim(target.endpoint) }) return@launch
              if(generation==current) {
                  if (!retaining) activeTarget=null
                  mutable.value=state.value.copy(busy = false, connectingId = null, connectingName = "",message="暂未找到设备，请在设备可达后手动连接")
              }
              return@launch
          }
          val selected = if (race) try {
              val wifiRoutes = resolver?.let {
                  suspend { softBus.routes(target, state.value.policy, discover()).filter { it.endpoint.startsWith("wss://") } }
              }
              openPairingRoute(routes, transport, wifiRoutes)
          } catch (e: CancellationException) { throw e }
          catch (e: Exception) {
              if (e is TransportUnavailableException && target.token.isEmpty() &&
                  useMesh(target, current) { claim(target.endpoint) }) return@launch
              if (current == generation) {
                  if (!retaining) activeTarget = null
                  mutable.value = state.value.copy(busy = false, connectingId = null, connectingName = "", message = e.message ?: "连接失败")
              }
              return@launch
          } else null
          val attempts = selected?.let { listOf(it.first) + routes.filter { route ->
              UsbTransport.kind(route.endpoint) != UsbTransport.kind(it.first.endpoint) &&
                  route.endpoint != PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE
          } } ?: routes
          var resumeTarget = target
          var allowRelay = false
          for ((index, candidate) in attempts.withIndex()) {
            val route = candidate.copy(token = resumeTarget.token, expires = resumeTarget.expires)
            var opened: SecureConnection? = if (index == 0) selected?.second else null
            var credentialsSent = false
            var authenticated = false
            var attached = false
            var retry = false
            try {
                ensureActive()
                mutable.value = state.value.copy(busy = true, message = "正在连接并验证 · " + UsbTransport.label(route.endpoint))
                val verified = authenticateRoute(route, target, opened, onOpened = { socket ->
                    opened = socket
                    if (!retaining) connection = socket
                }, onCredentials = { credentialsSent = true })
                val socket = checkNotNull(opened)
                val (endpoint, addresses, saved) = verified
                claim(endpoint)
                connection = socket
                authenticated = true
                softBus.connected(target.serverId,endpoint)
                resumeTarget = target.copy(token = "", expires = 0,endpoint=addresses.first(),alternateEndpoint=addresses.getOrElse(1){""})
                activeTarget = resumeTarget
                attached = true; attachPrimary(route.copy(endpoint = endpoint), socket, replacedSocket)
                mutable.value = state.value.copy(devices = saved, connectedId = target.serverId, activeEndpoint = endpoint, primaryRelayed = false, busy = false, connectingId = null, connectingName = "", androidPeer=socket.androidPeerV1, message = "已连接 · "+UsbTransport.label(endpoint),
                    pairingRevision = state.value.pairingRevision + if (route.token.isNotEmpty()) 1 else 0)
                if(socket.meshV1 && !UsbTransport.isUsb(endpoint)) joinNeighbour(target.serverId)
                if(socket.nameSyncV1) socket.send(PairingProtocol.encodeName(deviceName()))
                receiveSession(socket,target.serverId,current)
            } catch (_: TimeoutCancellationException) {
                retry = !authenticated && !credentialsSent
                if (retry && generation == current) softBus.routeUnavailable(target.serverId,route.endpoint)
                if (generation == current) message("连接或身份验证超时，请检查对端与网络")
            } catch (e: CancellationException) { throw e }
            catch (error: Exception) {
                retry = !removing && !authenticated && !credentialsSent && error is TransportUnavailableException
                // A dropped authenticated route is still a better hint than an address that never opened.
                if (retry && !authenticated && generation == current) softBus.routeUnavailable(target.serverId,route.endpoint)
                if (generation == current) message(when(error) {
                    is TransportUnavailableException -> when {
                        route.endpoint == PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE -> error.message ?: "请检查两台设备的系统蓝牙配对"
                        authenticated -> "连接已断开，请手动连接"
                        retry -> "设备暂不可达，请手动连接"
                        else -> "验证未完成，请重试连接"
                    }
                    is SessionAuthenticationException -> "设备身份或 TLS 校验失败；已停止连接，请检查绑定"
                    is SessionProtocolException -> "会话协议或消息无效；已停止连接，请检查两端版本"
                    else -> "连接已结束或验证失败。请检查对端、网络、二维码有效期及是否已解绑"
                })
            } finally {
                if (attached) opened?.let { extension?.disconnected(it) }
                opened?.close()
                if (!retaining && generation == current) { connection = null; publishPrimaryClosed() }
            }
            allowRelay = retry && !authenticated
            if (selected != null && target.token.isNotEmpty() && !authenticated || !retry || generation != current || index == attempts.lastIndex) break
            message("当前通道不可用，正在尝试另一已开启通道；中断的文件需重新发送")
          }
          if (allowRelay && preferredBluetooth == null && !preferredUsb && useMesh(target, current) { claim(target.endpoint) }) return@launch
          if (!retaining && generation == current) activeTarget = null
        }
        if (retaining) {
            extraPairJob = pending
            pending.invokeOnCompletion {
                if (extraPairJob === pending) {
                    extraPairJob = null
                    mutable.value = state.value.copy(busy=false, connectingId=null, connectingName="")
                }
            }
        } else job = pending
        pending.start()
    }
    private data class VerifiedRoute(val endpoint: String, val addresses: List<String>, val devices: List<TrustedComputer>)

    private suspend fun authenticateRoute(
        route: PairingTarget, target: PairingTarget, selected: SecureConnection?,
        onOpened: (SecureConnection) -> Unit, onCredentials: () -> Unit
    ): VerifiedRoute {
        val devices = checkedDevices()
        require(route.token.isEmpty() || devices.any {it.deviceId==route.serverId} || devices.size<64) {"可信设备数量已达上限"}
        if (route.token.isEmpty()) require(devices.any { it.deviceId == route.serverId }) { "设备已解除绑定" }
        val key = withContext(cryptoDispatcher) { identity.publicKey(devices.isNotEmpty()) }
        val bluetoothInvite = route.endpoint == PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE
        val bluetoothPeer = bluetoothInvite || PairingProtocol.isAndroidPeerBluetooth(route.endpoint)
        val socket = selected ?: withTimeout(if (bluetoothInvite) 33_000L else 15_000L) { transport.open(route) }
        onOpened(socket)
        val endpoint = if (bluetoothInvite) {
            require(PairingProtocol.isAndroidPeerBluetooth(socket.observedEndpoint))
            PairingProtocol.validateEndpoint(socket.observedEndpoint)
            socket.observedEndpoint
        } else route.endpoint
        require(!bluetoothPeer || socket.androidPeerV1)
        // Transport guarantees certificate validation; enforce identity again at the domain boundary.
        require(PairingProtocol.fingerprint(socket.serverPublicKey) == route.serverId) { "设备身份不匹配" }
        withTimeout(15_000) {
            val challenge = PairingProtocol.fields(socket.receive())
            require(challenge.keys == setOf("v","type","server_id","challenge") && challenge["v"] == "1" && challenge["type"] == "challenge" && challenge["server_id"] == target.serverId)
            val nonce = challenge.getValue("challenge"); require(PairingProtocol.decode(nonce).size == 32)
            if (route.token.isNotEmpty()) require(route.expires > now()) { "绑定凭据已过期" }
            val name=deviceName();require(PairingProtocol.validName(name))
            val auth = AuthMessage(mode = if (route.token.isEmpty()) "resume" else "pair", public_key = PairingProtocol.b64(key), name = name, token = route.token)
            if (socket.androidPeerV1 && !bluetoothPeer) withTimeout(10_000) {
                while (state.value.localEndpoint.isEmpty()) delay(50)
            }
            val signature = withContext(cryptoDispatcher) { identity.sign(PairingProtocol.transcript(target.serverId, nonce, auth)) }
            onCredentials()
            socket.send(PairingProtocol.encode(auth.copy(signature = PairingProtocol.b64(signature))))
            if (socket.androidPeerV1 && !bluetoothPeer) socket.send(PeerPairingTicket.encodeEndpoint(state.value.localEndpoint))
            val ready = PairingProtocol.fields(socket.receive())
            require(ready.keys == setOf("v","type","server_id","session_id") && ready["v"] == "1" && ready["type"] == "ready" && ready["server_id"] == target.serverId)
            require(PairingProtocol.decode(ready.getValue("session_id")).size == 32)
        }
        val old = devices.find { it.deviceId == target.serverId }
        val addresses = TransportPolicy.endpoints(old?.endpoint.orEmpty(), old?.alternateEndpoint.orEmpty(),
            target.endpoint.takeUnless { it == PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE }.orEmpty(), target.alternateEndpoint.takeUnless { it == PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE }.orEmpty(), endpoint)
        currentCoroutineContext().ensureActive()
        require(!removing)
        store.save(TrustedComputer(target.serverId, old?.deviceName ?: target.name, PairingProtocol.b64(socket.serverPublicKey), addresses.first(), now(), addresses.getOrElse(1) { "" }))
        val saved = checkedDevices()
        currentCoroutineContext().ensureActive()
        return VerifiedRoute(endpoint, addresses, saved)
    }

    private fun pairAdditional(target: PairingTarget) {
        val routes = softBus.routes(target, state.value.policy, emptyList())
        if (routes.isEmpty()) {
            mutable.value = state.value.copy(busy = false, connectingId = null, connectingName = "", message = "没有可用的 Wi-Fi 或蓝牙通道")
            return
        }
        val pending = scope.launch(start = CoroutineStart.LAZY) {
            var selected: Pair<PairingTarget, SecureConnection>? = null
            try {
                if (routes.size == 2 && routes.any { it.endpoint.startsWith("wss://") } &&
                    routes.any { it.endpoint.startsWith("bt://") }) {
                    selected = openPairingRoute(routes, transport)
                }
                val candidates = selected?.let { listOf(it.first) } ?: routes
                for ((index, route) in candidates.withIndex()) {
                    var socket = selected?.second
                    var credentialsSent = false
                    try {
                        message("正在连接并验证 · " + UsbTransport.label(route.endpoint))
                        val verified = authenticateRoute(route, target, socket, onOpened = { socket = it },
                            onCredentials = { credentialsSent = true })
                        mutable.value = state.value.copy(devices = verified.devices, automaticPaused = false,
                            pairingRevision = state.value.pairingRevision + 1,
                            message = "已绑定 ${target.name}")
                        joinNeighbour(target.serverId)
                        return@launch
                    } catch (e: TransportUnavailableException) {
                        if (credentialsSent || index == candidates.lastIndex) throw e
                    } finally {
                        socket?.close()
                    }
                }
            } catch (_: TimeoutCancellationException) {
                message("连接或身份验证超时，原有设备连接继续使用")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message("绑定失败，请检查对端和连接通道")
            } finally {
                if (extraPairJob === currentCoroutineContext().job) {
                    extraPairJob = null
                    mutable.value = state.value.copy(busy = false, connectingId = null, connectingName = "")
                }
            }
        }
        extraPairJob = pending
        mutable.value = state.value.copy(busy = true, message = "正在验证设备身份…",
            connectingId = target.serverId, connectingName = target.name)
        pending.start()
    }

    fun disconnect() {
        hidePairing()
        mutable.value = state.value.copy(automaticPaused = true)
        closeConnection()
        message("设备连接已断开")
    }
    private fun closeConnection(cancelIncoming:Boolean=true, replacing: SecureConnection? = null, keepPeerOpen: Boolean = false) {
        if(cancelIncoming)incomingPending.toList().forEach {it.cancel()}
        connection?.takeUnless { it === replacing }?.let { (if (it.relayed) meshBusiness else extension)?.disconnected(it) }
        generation++
        retainingForKey = false
        lookupJob?.cancel()
        lookupJob = null
        extraPairJob?.cancel()
        extraPairJob = null
        retiringOwner?.cancel()
        retiringOwner = null
        job?.let { if (keepPeerOpen) retirePeerRoute(it) else it.cancel() }
        job = null
        connection?.takeUnless { it === replacing }?.close()
        connection = null
        activeTarget = null
        if (replacing == null) {
            mutable.value = state.value.copy(connectedId = null, activeEndpoint = "", primaryRelayed = false, busy = false, connectingId = null, connectingName = "", keySearching = false,androidPeer=false, message = "安全会话已断开；可信记录已保留")
        }
    }
    fun remove(id: String) {
        if (!state.value.loaded || removing) return
        removing = true
        val pending = incomingPending.toList() + listOfNotNull(extraPairJob, lookupJob)
        pending.forEach { it.cancel() }
        if(state.value.busy && activeTarget?.serverId==id) closeConnection()
        scope.launch {
            var remote = false
            try {
                pending.joinAll()
                val socket = if (state.value.connectedId == id) connection else null
                if (socket != null) {
                    val ack = CompletableDeferred<Unit>(); revoked = ack
                    try { socket.send("{\"type\":\"revoke\"}"); withTimeout(3000) { ack.await() }; remote = true }
                    catch (e: CancellationException) { if (e !is TimeoutCancellationException) throw e }
                    catch (_: Exception) { /* Local removal still proceeds. */ }
                }
                if (state.value.connectedId == id || socket != null) closeConnection()
                store.remove(id)
                softBus.retry(id)
                extension?.removed(id)
                val devices = checkedDevices()
                mutable.value = state.value.copy(devices = devices, message = if (remote) "双方已解除绑定" else "本机已移除；请同时在对端移除此设备")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { closeConnection(); message("无法删除可信记录；会话已关闭，请检查存储") }
            finally { revoked = null; removing = false }
        }
    }
    fun message(text: String) { mutable.value = state.value.copy(message = text) }
    fun ownNameChanged() {
        val socket=connection ?: return
        if(state.value.connectedId==null || !socket.nameSyncV1) return
        try {socket.send(PairingProtocol.encodeName(deviceName()))}
        catch(_:Exception){socket.close()}
    }
}
