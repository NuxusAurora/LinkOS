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
    @Test fun largeDirectoryPagesStayUnderTextLimitWithoutMissingFiles(){
        assertTrue(Environment.isExternalStorageManager())
        val folders=SharedStorageFolders(context){true};val peer="d".repeat(64)
        val directory=File(Environment.getExternalStorageDirectory(),"LinkOSPagingTest").apply {mkdirs()}
        val files=(0 until 65).map {File(directory,"%03d-中文名称很长的文件.txt".format(it)).apply {writeText("fixture $it")}}
        try {
            val root=folders.roots(peer).first {it.name=="手机共享存储"}
            var rootOffset=0;var entry:FolderEntry?=null
            do {val(page,next)=folders.list(peer,root.id,rootOffset);entry=page.find {it.name==directory.name}?:entry;if(next==null)break;rootOffset=next}while(true)
            assertNotNull(entry)
            val names=mutableListOf<String>();var offset=0;var pages=0
            do {
                val(page,next)=folders.list(peer,entry!!.id,offset)
                assertTrue(page.isNotEmpty());assertTrue(page.size<50)
                assertTrue(dev.linkos.core.PeripheralProtocol.listingJson("b".repeat(32),page,next).toByteArray(Charsets.UTF_8).size<=4096)
                names+=page.map {it.name};pages++
                if(next==null)break
                assertTrue(next>offset);offset=next
            }while(true)
            assertTrue(pages>1);assertEquals(files.map {it.name}.sorted(),names)
        }finally {files.forEach {it.delete()};directory.delete();folders.clear()}
    }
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
