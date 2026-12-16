package com.tsouli.salat.core.database

import android.content.Context
import androidx.room.*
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

@Dao interface LogDao {
    @Query("SELECT * FROM prayer_log WHERE date BETWEEN :start AND :end")
    fun range(start:String,end:String):Flow<List<PrayerLog>>
    @Upsert suspend fun save(entry:PrayerLog)
    @Delete suspend fun remove(entry:PrayerLog)
}
@Database(entities=[PrayerLog::class], version=1)
abstract class SalatDb:RoomDatabase() { abstract fun logs():LogDao }

private val Context.preferences by preferencesDataStore("salat")
@Module @InstallIn(SingletonComponent::class)
object Storage {
    @Provides @Singleton fun db(@ApplicationContext context:Context) =
        Room.databaseBuilder(context,SalatDb::class.java,"salat.db").build()
    @Provides @Singleton fun settings(@ApplicationContext context:Context) = context.preferences
}
