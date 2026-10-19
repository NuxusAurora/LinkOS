package dev.linkos.app.scan

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dev.linkos.core.SelectedFile
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayInputStream
import java.io.File
import java.util.UUID

internal data class ScanState(
    val original: Bitmap? = null, val enhanced: Bitmap? = null,
    val showOriginal: Boolean = false, val busy: Boolean = false,
    val cameraPending: Boolean = false, val error: String = ""
)

/** Owns one private capture/processing session. No connection/controller is stored here. */
internal class ScanViewModel(app: Application, private val saved: SavedStateHandle) : AndroidViewModel(app) {
    private val name = saved.get<String>("session")?.takeIf { validSession(it) }
        ?: "scan-${UUID.randomUUID()}".also { saved["session"] = it }
    val directory = File(File(app.cacheDir, "document-scan"), name)
    val source = File(directory, "original.jpg")
    private val output = File(directory, "scan.png")
    private var preview: ScanImages.Preview? = null
    private val mutable = MutableStateFlow(ScanState(cameraPending = saved["camera"] ?: false))
    val state = mutable.asStateFlow()
    private var work: Job? = null

    init {
        synchronized(active) {
            active.add(name)
            directory.parentFile?.listFiles()?.filter { validSession(it.name) && it.name !in active }?.forEach(::cleanDirectory)
        }
        if (source.isFile && !state.value.cameraPending) process()
    }

    fun prepareCamera(): File {
        check(!state.value.busy && !state.value.cameraPending)
        clearImages()
        check(directory.isDirectory || directory.mkdirs())
        check(source.createNewFile())
        saved["camera"] = true
        mutable.value = ScanState(cameraPending = true)
        return source
    }

    fun cameraResult(success: Boolean) {
        saved["camera"] = false
        mutable.value = state.value.copy(cameraPending = false)
        if (success) process() else { clearImages(); mutable.value = ScanState(error = "已取消拍照") }
    }

    fun error(message: String) { mutable.value = state.value.copy(error = message) }
    fun selectOriginal(value: Boolean) { mutable.value = state.value.copy(showOriginal = value) }

    private fun process() {
        mutable.value = state.value.copy(busy = true, error = "")
        work = viewModelScope.launch {
            // Assign ownership inside the dispatcher, so cancellation during return also releases previews.
            var prepared: ScanImages.Preview? = null
            try {
                withContext(Dispatchers.Default) { prepared = ScanImages.process(source, output) }
                preview = prepared; prepared = null
                mutable.value = ScanState(original = preview!!.original, enhanced = preview!!.enhanced)
            } catch (e: CancellationException) { throw e }
            catch (_: OutOfMemoryError) { mutable.value = ScanState(error = "照片过大，内存不足，请重拍") }
            catch (_: Exception) { mutable.value = ScanState(error = "扫描处理失败，请重拍") }
            finally { prepared?.recycle() }
        }
    }

    /** Transfer owns immutable bytes, allowing the page/files to be closed immediately after enqueue. */
    fun send(deliver: (SelectedFile) -> Unit, onQueued: () -> Unit) {
        if (state.value.busy || state.value.enhanced == null) return
        mutable.value = state.value.copy(busy = true, error = "")
        work = viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    check(output.length() in 1..ScanImages.MAX_BYTES)
                    output.readBytes()
                }
                ensureActive()
                deliver(object : SelectedFile {
                    override val name = "LinkOS_Scan_${UUID.randomUUID()}.png"
                    override fun open() = ByteArrayInputStream(bytes)
                })
                onQueued()
            } catch (e: CancellationException) { throw e }
            catch (_: OutOfMemoryError) { error("内存不足，请稍后重试") }
            catch (e: Exception) { error(e.message ?: "发送失败，请重试") }
            finally { mutable.value = state.value.copy(busy = false) }
        }
    }

    private fun clearImages() {
        // Published bitmaps may still be used by Compose's render thread; let GC release them.
        preview = null
        mutable.value = ScanState()
        cleanDirectory(directory)
    }

    override fun onCleared() {
        work?.cancel(); clearImages()
        synchronized(active) { active.remove(name) }
    }

    companion object {
        private val active = mutableSetOf<String>()
        internal fun validSession(value: String) = Regex("scan-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}").matches(value)
        private fun cleanDirectory(directory: File) {
            listOf("original.jpg", "scan.png", "scan.part").forEach { File(directory, it).delete() }
            directory.delete()
        }
    }
}
