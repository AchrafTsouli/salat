package com.tsouli.salat.core.database

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName="prayer_log", primaryKeys=["date","prayer"])
data class PrayerLog(val date:String, val prayer:Int, val status:String)

@Entity(tableName="dhikr_progress", primaryKeys=["date","groupId","entryId"])
data class DhikrProgress(val date:String, val groupId:Int, val entryId:Int, val count:Int)

@Entity(tableName="dhikr_favorite", primaryKeys=["entryId"])
data class DhikrFavorite(val entryId:Int)

@Entity(tableName="tasbih_session", primaryKeys=["date"])
data class TasbihSession(val date:String, val count:Int)

@Dao interface LogDao {
    @Query("SELECT * FROM prayer_log WHERE date BETWEEN :start AND :end")
    fun range(start:String,end:String):Flow<List<PrayerLog>>
    @Query("SELECT * FROM prayer_log")
    suspend fun all():List<PrayerLog>
    @Upsert suspend fun save(entry:PrayerLog)
    @Delete suspend fun remove(entry:PrayerLog)
}

@Dao interface DhikrDao {
    @Query("SELECT * FROM dhikr_progress WHERE date = :date")
    fun progressForDate(date:String):Flow<List<DhikrProgress>>
    @Query("SELECT * FROM dhikr_progress")
    suspend fun allProgress():List<DhikrProgress>
    @Upsert suspend fun saveProgress(entry:DhikrProgress)
    @Query("DELETE FROM dhikr_progress WHERE date = :date AND groupId = :groupId")
    suspend fun resetGroup(date:String, groupId:Int)
    @Query("SELECT entryId FROM dhikr_favorite")
    fun favorites():Flow<List<Int>>
    @Query("SELECT entryId FROM dhikr_favorite")
    suspend fun allFavorites():List<Int>
    @Upsert suspend fun addFavorite(fav:DhikrFavorite)
    @Query("DELETE FROM dhikr_favorite WHERE entryId = :entryId")
    suspend fun removeFavorite(entryId:Int)
}

@Dao interface TasbihDao {
    @Query("SELECT * FROM tasbih_session WHERE date BETWEEN :start AND :end ORDER BY date ASC")
    fun range(start:String,end:String):Flow<List<TasbihSession>>
    @Query("SELECT * FROM tasbih_session WHERE date = :date")
    suspend fun getDay(date:String):TasbihSession?
    @Query("SELECT * FROM tasbih_session ORDER BY date ASC")
    suspend fun all():List<TasbihSession>
    @Upsert suspend fun save(entry:TasbihSession)
    @Query("DELETE FROM tasbih_session")
    suspend fun clearAll()
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `dhikr_progress` (`date` TEXT NOT NULL, `groupId` INTEGER NOT NULL, `entryId` INTEGER NOT NULL, `count` INTEGER NOT NULL, PRIMARY KEY(`date`, `groupId`, `entryId`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `dhikr_favorite` (`entryId` INTEGER NOT NULL, PRIMARY KEY(`entryId`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `tasbih_session` (`date` TEXT NOT NULL, `count` INTEGER NOT NULL, PRIMARY KEY(`date`))")
    }
}

@Database(
    entities=[PrayerLog::class, DhikrProgress::class, DhikrFavorite::class, TasbihSession::class],
    version=2
)
abstract class SalatDb:RoomDatabase() {
    abstract fun logs():LogDao
    abstract fun dhikr():DhikrDao
    abstract fun tasbih():TasbihDao
}

val Context.preferences by preferencesDataStore("salat")

@dagger.hilt.EntryPoint @InstallIn(SingletonComponent::class)
interface DbEntryPoint {
    fun db():SalatDb
}

fun Context.salatDb():SalatDb =
    dagger.hilt.android.EntryPointAccessors.fromApplication(applicationContext, DbEntryPoint::class.java).db()

@Module @InstallIn(SingletonComponent::class)
object Storage {
    @Provides @Singleton fun db(@ApplicationContext context:Context) =
        Room.databaseBuilder(context,SalatDb::class.java,"salat.db")
            .addMigrations(MIGRATION_1_2)
            .build()
    @Provides @Singleton fun settings(@ApplicationContext context:Context) = context.preferences
}
