package dev.linkos.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.linkos.app.transfer.ReceivedFile
import dev.linkos.core.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    pairing: PairingState,
    chat: ChatState,
    files: List<ReceivedFile>,
    onSend: (String) -> Boolean,
    onCopy: (String) -> Unit,
    onPick: (Boolean) -> Unit,
    onOpen: (ReceivedFile) -> Unit,
    onConnection: () -> Unit,
    transfer: TransferState,
    receivedFilesRequest: Int = 0,
    shared: SharedChatState = SharedChatState(),
    onSwitchPeer: (TrustedComputer) -> Unit = {},
    onPickShared:(Boolean)->Unit = {},
    onTakePhoto:(Boolean)->Unit = {},
    onSendShared: (String) -> Boolean = { false },
    onCancelConnection: () -> Unit = {},
) {
    var drafts by rememberSaveable { mutableStateOf(android.os.Bundle()) }
    var sharedDraft by rememberSaveable { mutableStateOf("") }
    var sharedError by remember { mutableStateOf(false) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var attachments by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var handledFilesRequest by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(receivedFilesRequest) {
        if (receivedFilesRequest != handledFilesRequest) {
            tab = 2
            attachments = false
            handledFilesRequest = receivedFilesRequest
        }
    }

    val connecting = pairing.connectingId != null || pairing.connectingName.isNotBlank()
    val preferred=pairing.preferredOnline()
    val peer=pairing.devices.firstOrNull { it.deviceId==chosen } ?: preferred
        ?: pairing.devices.firstOrNull { it.deviceId==pairing.connectingId } ?: pairing.devices.firstOrNull()
    val peerId=peer?.deviceId
    LaunchedEffect(peerId, chosen, peerId in pairing.onlineIds) {
        if(chosen==null && peer!=null && peerId in pairing.onlineIds && peerId!=pairing.connectedId && !connecting) onSwitchPeer(peer)
    }
    val draft=drafts.getString(peerId.orEmpty()).orEmpty()
    fun setDraft(value:String){drafts=android.os.Bundle(drafts).apply {if(value.isEmpty())remove(peerId.orEmpty()) else putString(peerId.orEmpty(),value)}}
    val messages = chat.messages.filter { it.peerId == peerId }
    val showShared = tab == 1
    val typing = WindowInsets.isImeVisible
    val directReady = peerId != null && pairing.connectedId == peerId && chat.connectedId == peerId
    val attachmentReady = directReady && transfer.connectedId == peerId && !transfer.active
    val textReady = if (showShared) shared.online.isNotEmpty() else !connecting || pairing.connectedId != null
    val sendReady = if (showShared) shared.online.isNotEmpty() else directReady
    val text = if (showShared) sharedDraft else draft
    val placeholder = when {
        showShared && shared.online.isEmpty() -> "等待组网设备上线"
        !showShared && !directReady -> "连接后可发送消息"
        else -> "输入消息"
    }

    Column(Modifier.fillMaxSize()) {
        PhoneHeader("聊天", prominent = true)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            if (!typing) {
                key(tab) {
                    ChatPeerSwitcher(pairing, peer, connecting, showShared, shared, onConnection, onCancelConnection) { device ->
                        attachments = false
                        if (device == null) {
                            tab = 1
                        } else {
                            chosen = device.deviceId
                            tab = 0
                            if (pairing.connectedId != device.deviceId) onSwitchPeer(device)
                        }
                    }
                }
                ChatTabs(tab) { selected ->
                    tab = selected
                    attachments = false
                }
            }
            if (showShared && sharedError) Text("消息未发送，请重试", color = MaterialTheme.colorScheme.error)
            val empty = when (tab) {
                1 -> shared.messages.isEmpty()
                2 -> files.isEmpty() && (transfer.phase != "completed" || transfer.location.isEmpty())
                else -> messages.isEmpty()
            }
            if (empty) {
                val (symbol, title, description) = when (tab) {
                    1 -> Triple("chat", "还没有共享消息",
                        if (shared.members.isEmpty()) "等待组网设备上线" else "发送消息，和在线成员共享")
                    2 -> Triple("folder", "暂无收到的文件", "")
                    else -> Triple("chat", "还没有消息",
                        if (directReady) "发送消息开始聊天" else "连接完成后，就可以和设备互传消息和文件")
                }
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ChatEmptyState(symbol, title, description, compact = typing)
                }
            } else {
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (tab) {
                        1 -> items(shared.messages, key = { "shared-${it.sender}-${it.id}" }) { message ->
                            val sent = message.sender == null
                            val status = if (sent) {
                                val delivered = message.delivery.values.count { it == "delivered" }
                                "$delivered / ${message.delivery.size} 台已送达"
                            } else pairing.devices.firstOrNull { it.deviceId == message.sender }?.deviceName ?: "对端"
                            ChatBubble(message.text, status, sent)
                        }
                        2 -> {
                            items(files, key = { "file-${it.uri}" }) { file ->
                                OutlinedButton(onClick = { onOpen(file) }, modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.fillMaxWidth()) {
                                        Text(file.name)
                                        Text(fileSize(file.size), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            if (transfer.phase == "completed" && transfer.location.isNotEmpty()) {
                                item { Text(transfer.location, style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                        else -> items(messages, key = { "message-${it.id}" }) { message ->
                            val status = if (message.outgoing) when (message.status) {
                                "delivered" -> "已送达"
                                "failed" -> "未送达"
                                else -> "发送中"
                            } else pairing.devices.firstOrNull { it.deviceId == message.peerId }?.deviceName ?: "对端"
                            ChatBubble(message.text, status, message.outgoing, onCopy = { onCopy(message.text) })
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val canAttach=if(showShared)shared.online.isNotEmpty() else attachmentReady
                val pick=if(showShared)onPickShared else onPick
                Box {
                    ChatComposerButton(
                        "添加图片、视频或文件", canAttach, arrow = false,
                        onClick = { attachments = true },
                    )
                    DropdownMenu(expanded = attachments && canAttach, onDismissRequest = { attachments = false }) {
                        DropdownMenuItem(text = { Text("拍照") }, onClick = { attachments=false; onTakePhoto(showShared) })
                        DropdownMenuItem(text = { Text("图片和视频") }, onClick = { attachments = false; pick(true) })
                        DropdownMenuItem(text = { Text("文件") }, onClick = { attachments = false; pick(false) })
                    }
                }
                if (textReady) {
                    OutlinedTextField(
                        text,
                        onValueChange = { value ->
                            if (value.toByteArray().size <= 2048) {
                                if (showShared) sharedDraft = value else setDraft(value)
                            }
                        },
                        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.weight(1f).semantics { contentDescription = "消息输入" },
                        shape = RoundedCornerShape(14.dp),
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            disabledContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                    )
                } else {
                    Surface(
                        Modifier.weight(1f).semantics(mergeDescendants = true) {
                            contentDescription = "消息输入"
                            disabled()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Box(Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp),
                            contentAlignment = Alignment.CenterStart) {
                            Text(placeholder, style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                ChatComposerButton("发送", sendReady && ChatProtocol.validText(text), arrow = true) {
                    if (showShared) {
                        sharedError = !onSendShared(sharedDraft)
                        if (!sharedError) sharedDraft = ""
                    } else if (onSend(draft)) {
                        setDraft("")
                        tab = 0
                    }
                }
            }
        }
    }
}

private data class MovingChatRow(val device: TrustedComputer?, val offset: Float)

@Composable
private fun ChatPeerSwitcher(
    pairing: PairingState, peer: TrustedComputer?, connecting: Boolean, showShared: Boolean,
    shared: SharedChatState, onManage: () -> Unit, onCancel: () -> Unit,
    onSelect: (TrustedComputer?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf<MovingChatRow?>(null) }
    var top by remember { mutableFloatStateOf(0f) }
    val currentSelect by rememberUpdatedState(onSelect)
    val currentPairing by rememberUpdatedState(pairing)
    BackHandler(expanded) { expanded = false }
    Box(Modifier.fillMaxWidth().zIndex(1f).onGloballyPositioned { top = it.positionInRoot().y }) {
        Column {
            ChatConnectionCard(pairing, peer, connecting, {
                if (moving == null) expanded = !expanded
            }, onCancel, shared.takeIf { showShared }, if (expanded || moving != null) "收起" else "切换",
                onAdd = onManage.takeIf { peer == null && !connecting && !showShared })
            AnimatedVisibility(
                expanded, enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = tween(230)) + fadeOut(tween(170)),
            ) {
                Column(Modifier.heightIn(max = (LocalConfiguration.current.screenHeightDp * .42f).dp)
                    .verticalScroll(rememberScrollState())) {
                    val devices = pairing.devices.sortedBy { pairing.isMobile(it.deviceId) }
                    // The current row already occupies the top position.
                    val choices: List<TrustedComputer?> = devices.filter { showShared || it.deviceId != peer?.deviceId } +
                        if (showShared) emptyList() else listOf(null)
                    choices.forEach { option ->
                        key(option?.deviceId) {
                            var y by remember { mutableFloatStateOf(0f) }
                            val leaving = moving?.let { it.device?.deviceId == option?.deviceId } == true
                            Box(Modifier.onGloballyPositioned { y = it.positionInRoot().y }.alpha(if (leaving) 0f else 1f)) {
                                ChatConnectionCard(pairing, option, false, {
                                    if (expanded && moving == null) {
                                        moving = MovingChatRow(option, (y - top).coerceAtLeast(0f))
                                        expanded = false
                                    }
                                }, onCancel, shared.takeIf { option == null }, "选择", optionRow = true)
                            }
                        }
                    }
                }
            }
        }
        moving?.let { selection ->
            val offset = remember(selection) { Animatable(selection.offset) }
            LaunchedEffect(selection) {
                offset.animateTo(0f, tween(250))
                val device = selection.device
                if (device == null) currentSelect(null)
                else currentPairing.devices.firstOrNull { it.deviceId == device.deviceId }?.let(currentSelect)
                moving = null
            }
            Box(Modifier.offset { IntOffset(0, offset.value.roundToInt()) }.clearAndSetSemantics {}) {
                ChatConnectionCard(pairing, selection.device, false, {}, {}, shared.takeIf { selection.device == null },
                    "切换", optionRow = true)
            }
        }
    }
}

@Composable
private fun ChatConnectionCard(
    pairing: PairingState,
    peer: TrustedComputer?,
    connecting: Boolean,
    onManage: () -> Unit,
    onCancel: () -> Unit,
    shared: SharedChatState?,
    actionLabel: String,
    optionRow: Boolean = false,
    onAdd: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val pendingDevice = pairing.devices.firstOrNull { it.deviceId == pairing.connectingId }
    val pendingName = pairing.connectingName.ifBlank { pendingDevice?.deviceName ?: "设备" }
    val connected = peer!=null && pairing.connectedId==peer.deviceId
    val connectingOnly = shared == null && connecting && !connected &&
        (peer == null || pairing.connectingId == null || pairing.connectingId == peer.deviceId)
    val meshEndpoint = peer?.deviceId?.let { pairing.meshEndpoints[it] }
    val online = shared?.online?.isNotEmpty() ?: (connected || !connectingOnly && meshEndpoint != null)
    val title = when {
        shared != null -> "共享会话"
        connected -> peer?.deviceName ?: "当前设备"
        connectingOnly -> pendingName
        else -> peer?.deviceName ?: "未连接设备"
    }
    val detail = when {
        shared != null -> "${shared.online.size} / ${shared.members.size} 台在线"
        connected && pairing.message == "已连接 · 中继" -> pairing.message
        connected -> "已连接".let { if (pairing.activeEndpoint.isNotBlank()) "$it · ${UsbTransport.label(pairing.activeEndpoint)}" else it }
        connectingOnly -> pairing.message.takeIf { it.startsWith("正在") } ?: "正在连接并验证"
        pairing.automaticPaused -> "连接已暂停"
        meshEndpoint != null -> "组网在线 · ${UsbTransport.label(meshEndpoint)}"
        optionRow -> "离线"
        peer != null && peer.deviceId != pairing.connectedId && pairing.connectedId != null -> "离线"
        else -> pairing.message.takeUnless { it == "等待设备连接" } ?: "等待设备连接"
    }
    Surface(
        onClick = onManage,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ChatIconTile(
                    if (shared != null) "chat" else if (peer != null && pairing.isMobile(peer.deviceId)) "phone" else "device",
                    Modifier.size(48.dp),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (connectingOnly) CircularProgressIndicator(Modifier.size(13.dp), strokeWidth = 2.dp)
                        if (online) Canvas(Modifier.size(6.dp)) { drawCircle(colors.primary) }
                        Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
                if (connectingOnly) OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) { Text("取消") }
                else if (onAdd != null) TextButton(onClick = onAdd) { Text("连接设备") }
                else Text(actionLabel, color = colors.primary, style = MaterialTheme.typography.labelLarge)

            }
            if (shared == null && connecting && connected) {
                HorizontalDivider(Modifier.padding(top = 6.dp), color = colors.surfaceContainerLow)
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(Modifier.size(13.dp), strokeWidth = 2.dp)
                    Text("正在连接 $pendingName", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) { Text("取消") }
                }
            }
        }
    }
}

@Composable
private fun ChatTabs(selected: Int, onSelect: (Int) -> Unit) {
    TabRow(
        selectedTabIndex = selected,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.primary,
        divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
    ) {
        listOf("消息", "共享会话", "收到的文件").forEachIndexed { index, label ->
            Tab(
                selected = selected == index,
                onClick = { onSelect(index) },
                modifier = Modifier.heightIn(min = 48.dp),
                text = { Text(label, textAlign = TextAlign.Center) },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ChatIconTile(symbol: String, modifier: Modifier = Modifier) {
    Surface(
        modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.primary,
    ) {
        Box(contentAlignment = Alignment.Center) { PhoneSymbol(symbol) }
    }
}

@Composable
private fun ChatEmptyState(symbol: String, title: String, description: String, compact: Boolean) {
    Column(
        Modifier.padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!compact) ChatIconTile(symbol, Modifier.size(66.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center)
        if (!compact && description.isNotBlank()) {
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ChatBubble(text: String, status: String, sent: Boolean, onCopy: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (sent) Arrangement.End else Arrangement.Start) {
        Surface(
            Modifier.widthIn(max = 340.dp),
            shape = RoundedCornerShape(16.dp),
            color = if (sent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(text)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(status, style = MaterialTheme.typography.labelSmall)
                    if (onCopy != null) TextButton(onClick = onCopy, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("复制")
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatComposerButton(label: String, enabled: Boolean, arrow: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(width = 48.dp, height = 56.dp).semantics { contentDescription = label },
        shape = RoundedCornerShape(12.dp),
        color = when {
            !enabled -> colors.surfaceVariant.copy(alpha = .5f)
            arrow -> phoneActionBlue()
            else -> colors.primaryContainer
        },
        contentColor = when {
            !enabled -> colors.onSurfaceVariant.copy(alpha = .68f)
            arrow -> colors.onPrimary
            else -> colors.primary
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            val ink = LocalContentColor.current
            Canvas(Modifier.size(20.dp)) {
                val x = size.width / 2
                val y = size.height / 2
                val reach = size.minDimension * .34f
                val stroke = 2.dp.toPx()
                drawLine(ink, Offset(x, y - reach), Offset(x, y + reach), stroke, StrokeCap.Round)
                if (arrow) {
                    drawLine(ink, Offset(x - reach * .8f, y - reach * .2f), Offset(x, y - reach), stroke, StrokeCap.Round)
                    drawLine(ink, Offset(x + reach * .8f, y - reach * .2f), Offset(x, y - reach), stroke, StrokeCap.Round)
                } else {
                    drawLine(ink, Offset(x - reach, y), Offset(x + reach, y), stroke, StrokeCap.Round)
                }
            }
        }
    }
}
