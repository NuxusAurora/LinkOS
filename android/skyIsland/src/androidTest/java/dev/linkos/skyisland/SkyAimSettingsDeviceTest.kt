package dev.linkos.skyisland

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SkyAimSettingsDeviceTest {
    @Test fun default_percentage_persists_and_corrupt_or_oversized_values_reset_safely() {
        val folder=File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,"aim-settings-test")
        folder.deleteRecursively()
        try {
            val settings=SkyAimSettings(folder);assertEquals(100,settings.load())
            settings.save(175);assertEquals(175,SkyAimSettings(folder).load())
            assertTrue(runCatching{settings.save(0)}.isFailure);assertEquals(175,settings.load())
            val file=File(folder,"aim.json")
            for(text in listOf("{}","{\"v\":1,\"sensitivity\":4000}","{\"v\":1,\"sensitivity\":100.0}","{\"v\":1,\"sensitivity\":100,\"other\":1}","x".repeat(1025))){file.writeText(text);assertEquals(100,settings.load())}
            settings.save(100);assertEquals(100,settings.load())
        }finally{folder.deleteRecursively()}
    }
}
