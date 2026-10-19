package dev.linkos.app

import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class FileProviderIsolationDeviceTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun photoAndUpdateResolveToIndependentPrivateComponents() {
        val photo=context.packageManager.resolveContentProvider("${context.packageName}.photo",PackageManager.GET_META_DATA)!!
        val update=context.packageManager.resolveContentProvider("${context.packageName}.update",PackageManager.GET_META_DATA)!!
        assertNotEquals("Separate roots must not share one Android provider component",photo.name,update.name)
        for(provider in listOf(photo,update)) {
            assertFalse(provider.exported)
            assertTrue(provider.grantUriPermissions)
        }
    }

    @Test fun bothAuthoritiesOpenTheirOwnFilesAndRejectTheOtherRoot() {
        val suffix=UUID.randomUUID().toString()
        val photo=File(context.cacheDir,"system-photo/provider-$suffix.jpg")
        val update=File(context.cacheDir,"updates/provider-$suffix.apk")
        val expected=listOf("photo-$suffix","update-$suffix")
        try {
            listOf(photo,update).forEach {it.parentFile!!.mkdirs()}
            // Exercise the installed ContentResolver, not only static URI construction.
            for((index,file) in listOf(photo,update).withIndex()) {
                file.writeText(expected[index])
                val authority="${context.packageName}.${if(index==0) "photo" else "update"}"
                val uri=FileProvider.getUriForFile(context,authority,file)
                assertEquals(expected[index],context.contentResolver.openInputStream(uri)!!.bufferedReader().use {it.readText()})
                context.contentResolver.openOutputStream(uri,"wt")!!.use {it.write("written-$index".toByteArray())}
                assertEquals("written-$index",file.readText())
                val otherRoot=if(index==0) "updates" else "photo"
                val otherFile=if(index==0) update else photo
                val crossed=Uri.Builder().scheme("content").authority(authority).appendPath(otherRoot).appendPath(otherFile.name).build()
                try {
                    context.contentResolver.openFileDescriptor(crossed,"rw")?.use {fail("Cross-root access must fail: $authority")}
                    fail("Cross-root access must fail: $authority")
                } catch(_:IllegalArgumentException) {} catch(_:java.io.FileNotFoundException) {}
            }
        } finally {photo.delete();update.delete()}
    }
}
