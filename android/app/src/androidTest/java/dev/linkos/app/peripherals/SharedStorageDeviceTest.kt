package dev.linkos.app.peripherals

import android.os.Environment
import android.system.Os
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SharedStorageDeviceTest {
    private val context=InstrumentationRegistry.getInstrumentation().targetContext
    private fun rejected(block:()->Unit){try{block();fail("Access should be rejected")}catch(_:FolderFailure){}}
    @Test fun sharedStorageIsReadOnlyPeerBoundAndRevocable() {
        assertTrue("Requires test-only MANAGE_EXTERNAL_STORAGE app-op",Environment.isExternalStorageManager())
        var enabled=true
        val folders=SharedStorageFolders(context){enabled}
        val peer="d".repeat(64);val other="e".repeat(64)
        val root=folders.roots(peer).first {it.name=="手机共享存储"}
        val directory=File(Environment.getExternalStorageDirectory(),"LinkOSFolderTest").apply {mkdirs()}
        val source=File(directory,"sample.txt").apply {writeText("phone original")}
        val escape=File(directory,"escape")
        try {
            // Emulated shared-storage FUSE can reject symlinks; exercise canonical containment
            // with a real private-storage link in that case, without granting a private root.
            val link=File(context.cacheDir,"folder-test-escape")
            try {
                Os.symlink(context.filesDir.absolutePath,link.absolutePath)
                val checked=SharedStorageFolders::class.java.getDeclaredMethod("checked",File::class.java,File::class.java).apply {isAccessible=true}
                try {checked.invoke(folders,Environment.getExternalStorageDirectory(),link);fail("Escaped root accepted")}
                catch(e:java.lang.reflect.InvocationTargetException){assertTrue(e.cause is FolderFailure)}
            }finally {link.delete()}
            val entry=folders.list(peer,root.id,0).first.single {it.name==directory.name}
            val androidEntry=folders.list(peer,root.id,0).first.firstOrNull {it.name=="Android"}
            if(androidEntry!=null)assertFalse(folders.list(peer,androidEntry.id,0).first.any {it.name in setOf("data","obb")})
            val rows=folders.list(peer,entry.id,0).first
            assertFalse(rows.any {it.name=="escape"})
            val file=rows.single {it.name=="sample.txt"}
            val (uri,_)=folders.file(peer,file.id)
            val selected=dev.linkos.app.transfer.AndroidFileAccess(context).selected(uri)
            assertEquals("phone original",selected.open().bufferedReader().use {it.readText()})
            rejected {folders.file(other,file.id)}
            rejected {folders.list(other,entry.id,0)}
            enabled=false
            rejected {folders.file(peer,file.id)}
            assertTrue(folders.roots(peer).isEmpty())
            assertEquals("phone original",source.readText())
            enabled=true;folders.clear()
            rejected {folders.file(peer,file.id)}
        }finally {escape.delete();source.delete();directory.delete();folders.clear()}
    }
}
