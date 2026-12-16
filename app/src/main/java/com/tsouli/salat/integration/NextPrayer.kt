package com.tsouli.salat.integration

import android.content.*
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import android.content.pm.PackageManager
import com.tsouli.engine.*
import com.tsouli.salat.feature.schedule
import com.tsouli.salat.core.database.preferences
import com.tsouli.salat.core.datastore.value
import com.tsouli.salat.scheduling.*
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class NextPrayer : ContentProvider() {
    override fun onCreate()=true
    override fun getType(uri:Uri)="vnd.android.cursor.item/vnd.com.tsouli.salat.next"
    override fun insert(uri:Uri,values:ContentValues?):Uri?=throw UnsupportedOperationException()
    override fun update(uri:Uri,values:ContentValues?,selection:String?,args:Array<out String>?)=throw UnsupportedOperationException()
    override fun delete(uri:Uri,selection:String?,args:Array<out String>?)=throw UnsupportedOperationException()
    override fun query(uri:Uri,projection:Array<out String>?,selection:String?,args:Array<out String>?,sort:String?):MatrixCursor {
        val ctx=requireNotNull(context)
        if(ctx.packageManager.checkSignatures(Binder.getCallingUid(),android.os.Process.myUid())!=PackageManager.SIGNATURE_MATCH)
            throw SecurityException("Signature")
        require(uri.path=="/next")
        val p=runBlocking(Dispatchers.IO){ctx.preferences.data.first()}
        val s=p.schedule()
        val now=Instant.now()
        val next=s.period(now).first{it.second.toInstant()>now}
        val date=now.atZone(s.place.zoneAt(LocalDate.now())).toLocalDate()
        return MatrixCursor(arrayOf("prayer","time","silence","ramadan")).apply{
            if(p.value("setup")=="true")addRow(arrayOf<Any>(listOf("fajr","sunrise","dhuhr","asr","maghrib","isha")[next.first],
                next.second.toInstant().toEpochMilli(),if(Silence.until(ctx)>System.currentTimeMillis())1 else 0,
                if(date.lunar(p.value("shift","0").toInt()).month==9)1 else 0))
        }
    }
}
