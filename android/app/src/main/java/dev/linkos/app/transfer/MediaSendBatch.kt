package dev.linkos.app.transfer

import android.net.Uri
import dev.linkos.app.LinkRuntime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal class MediaSendBatch(private val runtime: LinkRuntime, private val scope: CoroutineScope) {
    private var job: Job? = null
    val active get() = job?.isActive == true

    fun send(uris: List<Uri>, shared: Boolean, recipients: Set<String>) {
        check(!active) { "请等待本批文件发送完成" }
        require(uris.size in 2..ImagePickerContract.MAX_ITEMS) { "一次最多选择 ${ImagePickerContract.MAX_ITEMS} 项" }
        check(recipients.isNotEmpty()) { "原会话已结束" }
        job = scope.launch {
            runtime.foregroundStarted(this@MediaSendBatch, true)
            var sent = 0
            var remaining = recipients
            try {
                for (uri in uris) {
                    val file = withContext(Dispatchers.IO) { runtime.fileAccess.selected(uri) }
                    if (shared) {
                        val chat = runtime.sharedChat
                        val id = chat.sendFile(remaining) { file }
                        val result = withTimeoutOrNull(FILE_TIMEOUT_MS) {
                            chat.state.first { state ->
                                state.messages.none { it.id == id && "sending" in it.delivery.values }
                            }.messages.firstOrNull { it.id == id }
                        }
                        remaining = result?.delivery.orEmpty().filterValues { it == "delivered" }.keys
                        check(remaining.isNotEmpty()) { "未确认文件送达" }
                    } else {
                        val result = withTimeoutOrNull(FILE_TIMEOUT_MS) {
                            runtime.files.sendToAndWait(recipients.single(), file)
                        }
                        checkNotNull(result) { "等待接收超时" }
                        check(result.phase == "completed") { result.detail }
                    }
                    sent++
                }
                if (remaining != recipients) runtime.controller.message("部分设备未接收全部照片或视频")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val failure = e.message ?: "无法发送所选照片或视频"
                val detail = if (sent == 0) failure else "已发送 $sent/${uris.size} 项，$failure"
                runtime.files.message(detail)
                runtime.controller.message(detail)
            } finally {
                runtime.foregroundStarted(this@MediaSendBatch, false)
            }
        }
    }

    private companion object { const val FILE_TIMEOUT_MS = 7_200_000L }
}
