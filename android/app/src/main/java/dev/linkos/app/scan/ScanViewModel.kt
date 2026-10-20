package dev.linkos.app.scan

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dev.linkos.core.SelectedFile
import dev.linkos.core.DocumentGeometry
import dev.linkos.core.DocumentWarp
import dev.linkos.core.PaperPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayInputStream
import java.io.File
import java.util.UUID

internal data class ScanState(
    val original: Bitmap? = null, val enhanced: Bitmap? = null,
    val showOriginal: Boolean = false, val busy: Boolean = false,
    val cameraPending: Boolean = false, val error: String = "",
    val geometry: DocumentGeometry? = null, val draft: DocumentGeometry? = null,
    val curved: Boolean = false, val enhance: Boolean = true, val detected: Boolean = true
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
        if (source.isFile && !state.value.cameraPending) {
            val geometry = saved.get<FloatArray>("geometry")?.let { runCatching { DocumentGeometry.unpack(it).also { g -> DocumentWarp(g) } }.getOrNull() }
            process(geometry, saved["enhance"] ?: true)
        }
    }

    fun prepareCamera(): File {
        check(!state.value.busy && !state.value.cameraPending)
        clearImages()
        saved.remove<FloatArray>("geometry"); saved.remove<Boolean>("enhance")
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

    fun edit(curved: Boolean) {
        if (state.value.busy || state.value.geometry == null) return
        mutable.value = state.value.copy(draft = if (curved) state.value.geometry else state.value.geometry!!.straight(), curved = curved, showOriginal = false, error = "")
    }
    fun move(index: Int, x: Double, y: Double) {
        val s = state.value; val draft = s.draft ?: return
        if (s.busy) return
        runCatching { draft.moved(index, PaperPoint(x.coerceIn(0.0, 1.0), y.coerceIn(0.0, 1.0)), s.curved) }
            .onSuccess { mutable.value = s.copy(draft = it, error = "") }
    }
    fun resetDraft() { if (!state.value.busy && state.value.draft != null) mutable.value = state.value.copy(draft = DocumentGeometry.full(), error = "") }
    fun cancelEdit() { if (!state.value.busy) mutable.value = state.value.copy(draft = null, error = "") }
    fun applyDraft() {
        val s = state.value; val draft = s.draft ?: return
        if (s.busy) return
        try { DocumentWarp(draft) } catch (e: IllegalArgumentException) { error(e.message ?: "请重新调整边界"); return }
        process(draft, s.enhance)
    }
    fun toggleEnhance() {
        val s = state.value
        if (!s.busy && s.geometry != null && s.draft == null) process(s.geometry, !s.enhance)
    }

    private fun process(geometry: DocumentGeometry? = null, enhance: Boolean = true) {
        if (state.value.busy) return
        val detected = if (geometry != null && state.value.draft == null) state.value.detected else null
        mutable.value = state.value.copy(busy = true, error = "")
        work = viewModelScope.launch {
            // Assign ownership inside the dispatcher, so cancellation during return also releases previews.
            var prepared: ScanImages.Preview? = null
            try {
                withContext(Dispatchers.Default) { prepared = ScanImages.process(source, output, geometry, enhance) }
                preview = prepared; prepared = null
                saved["geometry"] = preview!!.geometry.packed(); saved["enhance"] = enhance
                mutable.value = ScanState(original = preview!!.original, enhanced = preview!!.enhanced, geometry = preview!!.geometry, enhance = enhance, detected = detected ?: preview!!.detected)
            } catch (e: CancellationException) { throw e }
            catch (_: OutOfMemoryError) { mutable.value = state.value.copy(busy = false, error = "照片过大，内存不足，请重试") }
            catch (_: Exception) { mutable.value = state.value.copy(busy = false, error = if (state.value.enhanced == null) "处理失败，请重拍" else "处理失败，已保留上次结果") }
            finally { prepared?.recycle() }
        }
    }

    /** Transfer owns immutable bytes, allowing the page/files to be closed immediately after enqueue. */
    fun send(deliver: (SelectedFile) -> Unit, onQueued: () -> Unit) {
        if (state.value.busy || state.value.enhanced == null || state.value.draft != null) return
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
