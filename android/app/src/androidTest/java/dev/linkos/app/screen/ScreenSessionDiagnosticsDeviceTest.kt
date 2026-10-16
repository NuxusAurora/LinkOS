package dev.linkos.app.screen

import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.net.SocketException
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ScreenSessionDiagnosticsDeviceTest {
    @Test fun disconnectEvidenceIsBoundedAndDoesNotPersistSocketAddresses() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val directory=File(context.cacheDir,"diagnostics-test-${UUID.randomUUID()}").apply{mkdirs()}
        val isolated=object:ContextWrapper(context){override fun getFilesDir()=directory}
        try {
            repeat(40){ScreenSessionDiagnostics.record(isolated,"transport_failed",error=SocketException("Software caused connection abort at wss://192.0.2.1:53317/private-secret"))}
            val file=File(directory,"screen-session-diagnostics.json")
            val text=file.readText();val rows=JSONArray(text)
            assertEquals(32,rows.length())
            assertTrue(file.length()<32_768)
            assertFalse(text.contains("192.0.2.1"));assertFalse(text.contains("private-secret"));assertFalse(text.contains("wss://"))
            assertEquals("connection_aborted",rows.getJSONObject(31).getString("networkErrors"))
            assertFalse(rows.getJSONObject(31).getBoolean("locallyClosing"))
            assertTrue(rows.getJSONObject(31).getJSONObject("environment").has("importance"))
        } finally {directory.deleteRecursively()}
    }
    @Test fun unavailablePrivateStorageDoesNotThrowIntoTransportCleanup() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val file=File(context.cacheDir,"diagnostics-unavailable-${UUID.randomUUID()}").apply{writeText("fixture")}
        val isolated=object:ContextWrapper(context){override fun getFilesDir()=file}
        try {ScreenSessionDiagnostics.record(isolated,"cleanup",error=SocketException("Socket closed"),locallyClosing=true)}
        finally {file.delete()}
    }
}
