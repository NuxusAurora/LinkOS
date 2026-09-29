package dev.linkos.app.pairing

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class TrustMigrationDeviceTest {
    @Test fun versionOneRecordsSurviveAndBothAddressesPersist() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "linkos-migration-${UUID.randomUUID()}.db"
        val endpoint = "wss://192.168.1.2:53317/linkos"
        var room: TrustDatabase? = null
        try {
            context.openOrCreateDatabase(name, 0, null).use { sqlite ->
                sqlite.execSQL("CREATE TABLE trusted_computers (deviceId TEXT NOT NULL PRIMARY KEY, deviceName TEXT NOT NULL, publicKey TEXT NOT NULL, endpoint TEXT NOT NULL, lastSeen INTEGER NOT NULL)")
                sqlite.execSQL("INSERT INTO trusted_computers VALUES (?, ?, ?, ?, ?)", arrayOf<Any>("saved-id", "Saved PC", "saved-public-key", endpoint, 123L))
                sqlite.version = 1
            }
            fun open() = Room.databaseBuilder(context, TrustDatabase::class.java, name)
                .openHelperFactory(PreserveTrustOnCorruption()).addMigrations(TrustDatabase.MIGRATION_1_2).build()
            room = open()
            val old = room.computers().list().single()
            assertEquals("saved-id", old.deviceId); assertEquals("saved-public-key", old.publicKey)
            assertEquals(endpoint, old.endpoint); assertEquals(123L, old.lastSeen); assertEquals("", old.alternateEndpoint)
            val bt = "bt://02:12:34:56:78:9A/linkos"
            room.computers().save(old.copy(alternateEndpoint = bt))
            room.close(); room = open()
            assertEquals(old.copy(alternateEndpoint = bt), room.computers().list().single())
        } finally { room?.close(); context.deleteDatabase(name) }
    }
}
