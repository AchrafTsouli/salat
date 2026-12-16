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
import kotlinx.coroutines.flow.first

@Entity(tableName="prayer_log", primaryKeys=["date","prayer"])
data class PrayerLog(val date:String, val prayer:Int, val status:String)

@Entity(tableName="dhikr_progress", primaryKeys=["date","groupId","entryId"])
data class DhikrProgress(val date:String, val groupId:Int, val entryId:Int, val count:Int)

@Entity(tableName="dhikr_favorite", primaryKeys=["entryId"])
data class DhikrFavorite(val entryId:Int)

@Entity(tableName="tasbih_session", primaryKeys=["date"])
data class TasbihSession(val date:String, val count:Int)

@Entity(tableName="fast_log", primaryKeys=["date"])
data class FastLog(val date:String, val kind:String, val status:String, val tarawih:Boolean = false)

@Entity(tableName="qada_counter", primaryKeys=["prayer"])
data class QadaCounter(val prayer:Int, val count:Int)

@Entity(tableName="khatm_plan", primaryKeys=["id"])
data class KhatmPlan(
    val id:Int = 1,
    val startDate:String,
    val endDate:String,
    val currentPage:Int = 0,
    val reminderEnabled:Boolean = false
)

@Entity(tableName="hifz_item", primaryKeys=["verseId"])
data class HifzItem(
    val verseId:Int,
    val surah:Int,
    val ayah:Int,
    val level:Int = 0,
    val nextReview:String
)

@Entity(tableName="bookmark", primaryKeys=["verseId"])
data class Bookmark(val verseId:Int, val color:Int, val date:String)

@Entity(tableName="reading_position", primaryKeys=["id"])
data class ReadingPosition(val id:Int = 1, val verseId:Int, val updatedAt:Long)

@Entity(tableName="reading_log", primaryKeys=["date","page"])
data class ReadingLog(val date:String, val page:Int)

@Dao interface LogDao {
    @Query("SELECT * FROM prayer_log WHERE date BETWEEN :start AND :end")
    fun range(start:String,end:String):Flow<List<PrayerLog>>
    @Query("SELECT * FROM prayer_log ORDER BY date DESC")
    fun allFlow():Flow<List<PrayerLog>>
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

@Dao interface FastDao {
    @Query("SELECT * FROM fast_log WHERE date BETWEEN :start AND :end ORDER BY date ASC")
    fun range(start:String, end:String):Flow<List<FastLog>>
    @Query("SELECT * FROM fast_log WHERE kind = :kind ORDER BY date ASC")
    fun byKind(kind:String):Flow<List<FastLog>>
    @Query("SELECT * FROM fast_log")
    suspend fun all():List<FastLog>
    @Upsert suspend fun save(entry:FastLog)
    @Query("DELETE FROM fast_log WHERE date = :date")
    suspend fun remove(date:String)
}

@Dao interface QadaDao {
    @Query("SELECT * FROM qada_counter")
    fun allFlow():Flow<List<QadaCounter>>
    @Query("SELECT * FROM qada_counter")
    suspend fun all():List<QadaCounter>
    @Upsert suspend fun save(entry:QadaCounter)
}

@Dao interface KhatmDao {
    @Query("SELECT * FROM khatm_plan WHERE id = 1")
    fun plan():Flow<KhatmPlan?>
    @Query("SELECT * FROM khatm_plan WHERE id = 1")
    suspend fun getPlan():KhatmPlan?
    @Upsert suspend fun save(plan:KhatmPlan)
    @Query("DELETE FROM khatm_plan")
    suspend fun clear()
}

@Dao interface HifzDao {
    @Query("SELECT * FROM hifz_item ORDER BY nextReview ASC, verseId ASC")
    fun allFlow():Flow<List<HifzItem>>
    @Query("SELECT * FROM hifz_item")
    suspend fun all():List<HifzItem>
    @Upsert suspend fun save(item:HifzItem)
    @Query("DELETE FROM hifz_item WHERE verseId = :verseId")
    suspend fun remove(verseId:Int)
}

@Dao interface QuranUserDao {
    @Query("SELECT * FROM bookmark ORDER BY date DESC, verseId ASC")
    fun bookmarks():Flow<List<Bookmark>>
    @Query("SELECT * FROM bookmark")
    suspend fun allBookmarks():List<Bookmark>
    @Upsert suspend fun saveBookmark(b:Bookmark)
    @Query("DELETE FROM bookmark WHERE verseId = :verseId")
    suspend fun removeBookmark(verseId:Int)

    @Query("SELECT * FROM reading_position WHERE id = 1")
    fun position():Flow<ReadingPosition?>
    @Query("SELECT * FROM reading_position WHERE id = 1")
    suspend fun getPosition():ReadingPosition?
    @Upsert suspend fun savePosition(pos:ReadingPosition)

    @Query("SELECT * FROM reading_log ORDER BY date DESC")
    fun readingLogs():Flow<List<ReadingLog>>
    @Query("SELECT * FROM reading_log")
    suspend fun allReadingLogs():List<ReadingLog>
    @Upsert suspend fun saveReadingLog(log:ReadingLog)
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `dhikr_progress` (`date` TEXT NOT NULL, `groupId` INTEGER NOT NULL, `entryId` INTEGER NOT NULL, `count` INTEGER NOT NULL, PRIMARY KEY(`date`, `groupId`, `entryId`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `dhikr_favorite` (`entryId` INTEGER NOT NULL, PRIMARY KEY(`entryId`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `tasbih_session` (`date` TEXT NOT NULL, `count` INTEGER NOT NULL, PRIMARY KEY(`date`))")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `fast_log` (`date` TEXT NOT NULL, `kind` TEXT NOT NULL, `status` TEXT NOT NULL, `tarawih` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`date`))")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `qada_counter` (`prayer` INTEGER NOT NULL, `count` INTEGER NOT NULL, PRIMARY KEY(`prayer`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `khatm_plan` (`id` INTEGER NOT NULL, `startDate` TEXT NOT NULL, `endDate` TEXT NOT NULL, `currentPage` INTEGER NOT NULL, `reminderEnabled` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `hifz_item` (`verseId` INTEGER NOT NULL, `surah` INTEGER NOT NULL, `ayah` INTEGER NOT NULL, `level` INTEGER NOT NULL, `nextReview` TEXT NOT NULL, PRIMARY KEY(`verseId`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `bookmark` (`verseId` INTEGER NOT NULL, `color` INTEGER NOT NULL, `date` TEXT NOT NULL, PRIMARY KEY(`verseId`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `reading_position` (`id` INTEGER NOT NULL, `verseId` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `reading_log` (`date` TEXT NOT NULL, `page` INTEGER NOT NULL, PRIMARY KEY(`date`, `page`))")
    }
}

@Database(
    entities=[
        PrayerLog::class, DhikrProgress::class, DhikrFavorite::class, TasbihSession::class,
        FastLog::class, QadaCounter::class, KhatmPlan::class, HifzItem::class,
        Bookmark::class, ReadingPosition::class, ReadingLog::class
    ],
    version=4
)
abstract class SalatDb:RoomDatabase() {
    abstract fun logs():LogDao
    abstract fun dhikr():DhikrDao
    abstract fun tasbih():TasbihDao
    abstract fun fasts():FastDao
    abstract fun qada():QadaDao
    abstract fun khatm():KhatmDao
    abstract fun hifz():HifzDao
    abstract fun quranUser():QuranUserDao
}

val Context.preferences by preferencesDataStore("salat")

@dagger.hilt.EntryPoint @InstallIn(SingletonComponent::class)
interface DbEntryPoint {
    fun db():SalatDb
}

fun Context.salatDb():SalatDb =
    dagger.hilt.android.EntryPointAccessors.fromApplication(applicationContext, DbEntryPoint::class.java).db()

/** One-time lossless migration of Quran bookmarks, reading position, and reading logs from DataStore to Room. */
suspend fun migrateQuranDataStoreToRoom(store: androidx.datastore.core.DataStore<Preferences>, db: SalatDb) {
    val prefs = store.data.first()
    if (prefs[stringPreferencesKey("migrated_quran_room")] == "true") return
    val dao = db.quranUser()
    // 1. Reading position
    val verse = prefs[stringPreferencesKey("verse")]?.toIntOrNull()
    if (verse != null && dao.getPosition() == null) {
        dao.savePosition(ReadingPosition(1, verse.coerceIn(1, 6236), System.currentTimeMillis()))
    }
    // 2. Bookmarks ("bookmark<id>" = "<color>/<date>")
    prefs.asMap().forEach { (k, v) ->
        val name = k.name
        val str = v as? String ?: return@forEach
        if (name.startsWith("bookmark") && str.isNotBlank()) {
            val id = name.removePrefix("bookmark").toIntOrNull()
            val parts = str.split('/')
            if (id != null && parts.size == 2) {
                dao.saveBookmark(Bookmark(id, parts[0].toIntOrNull() ?: 0, parts[1]))
            }
        } else if (name.startsWith("read-") && str == "true") {
            // Format: read-YYYY-MM-DD-<page>
            val rest = name.removePrefix("read-")
            val lastDash = rest.lastIndexOf('-')
            if (lastDash > 0) {
                val date = rest.substring(0, lastDash)
                val page = rest.substring(lastDash + 1).toIntOrNull()
                if (page != null && page in 1..604) {
                    dao.saveReadingLog(ReadingLog(date, page))
                }
            }
        }
    }
    store.edit { it[stringPreferencesKey("migrated_quran_room")] = "true" }
}

@Module @InstallIn(SingletonComponent::class)
object Storage {
    @Provides @Singleton fun db(@ApplicationContext context:Context) =
        Room.databaseBuilder(context,SalatDb::class.java,"salat.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .build()
    @Provides @Singleton fun settings(@ApplicationContext context:Context) = context.preferences
}
