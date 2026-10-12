package dev.linkos.app.pairing

import androidx.room.*
import androidx.room.migration.Migration
import dev.linkos.core.*
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory

// SQLite's default corruption handler deletes the database. Trust must fail closed instead.
class PreserveTrustOnCorruption : SupportSQLiteOpenHelper.Factory {
    override fun create(configuration: SupportSQLiteOpenHelper.Configuration): SupportSQLiteOpenHelper {
        val original = configuration.callback
        val callback = object : SupportSQLiteOpenHelper.Callback(original.version) {
            override fun onCreate(db: SupportSQLiteDatabase) = original.onCreate(db)
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = original.onUpgrade(db, oldVersion, newVersion)
            override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = original.onDowngrade(db, oldVersion, newVersion)
            override fun onConfigure(db: SupportSQLiteDatabase) = original.onConfigure(db)
            override fun onOpen(db: SupportSQLiteDatabase) = original.onOpen(db)
            override fun onCorruption(db: SupportSQLiteDatabase) { throw android.database.sqlite.SQLiteDatabaseCorruptException("可信记录损坏；保留原文件并拒绝连接") }
        }
        return FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(configuration.context).name(configuration.name).callback(callback).build())
    }
}

@Entity(tableName = "trusted_computers")
data class ComputerEntity(@PrimaryKey val deviceId: String, val deviceName: String, val publicKey: String, val endpoint: String, val lastSeen: Long, @ColumnInfo(defaultValue = "''") val alternateEndpoint: String = "")
@Dao
interface ComputerDao {
    @Query("SELECT * FROM trusted_computers ORDER BY deviceName") suspend fun list(): List<ComputerEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun save(device: ComputerEntity)
    @Query("DELETE FROM trusted_computers WHERE deviceId = :id") suspend fun remove(id: String)
    @Query("UPDATE trusted_computers SET deviceName = :name WHERE deviceId = :id") suspend fun rename(id:String,name:String):Int
}
@Database(entities = [ComputerEntity::class], version = 2, exportSchema = true)
abstract class TrustDatabase : RoomDatabase() {
    abstract fun computers(): ComputerDao
    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) { db.execSQL("ALTER TABLE trusted_computers ADD COLUMN alternateEndpoint TEXT NOT NULL DEFAULT ''") }
        }
    }
}
class RoomComputerStore(private val dao: ComputerDao) : ComputerStore {
    override suspend fun list() = dao.list().map { TrustedComputer(it.deviceId,it.deviceName,it.publicKey,it.endpoint,it.lastSeen,it.alternateEndpoint) }
    override suspend fun save(device: TrustedComputer) = dao.save(ComputerEntity(device.deviceId,device.deviceName,device.publicKey,device.endpoint,device.lastSeen,device.alternateEndpoint))
    override suspend fun remove(id: String) = dao.remove(id)
    override suspend fun rename(id:String,name:String){require(PairingProtocol.validName(name));check(dao.rename(id,name)==1)}
}
