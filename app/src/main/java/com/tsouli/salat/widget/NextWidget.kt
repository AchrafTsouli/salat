package com.tsouli.salat.widget

import android.content.Context
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import androidx.glance.*
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.appwidget.*
import androidx.glance.action.clickable
import androidx.glance.action.actionStartActivity
import androidx.glance.unit.ColorProvider
import androidx.work.*
import com.tsouli.salat.MainActivity
import com.tsouli.salat.core.database.preferences
import com.tsouli.salat.core.datastore.value
import com.tsouli.salat.feature.schedule
import com.tsouli.salat.feature.hm
import com.tsouli.salat.scheduling.*
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

class NextWidget:GlanceAppWidget() {
    override val sizeMode=SizeMode.Responsive(setOf(DpSize(110.dp,55.dp),DpSize(240.dp,110.dp)))
    override suspend fun provideGlance(context:Context,id:GlanceId) {
        val p=context.preferences.data.first()
        val schedule=p.schedule()
        val now=Instant.now()
        val next=schedule.period(now).first{it.second.toInstant()>now}
        val theme=when(next.first){0->0xff253967;2->0xff10516c;3->0xff064e50;4->0xff612f47;else->0xff101932}
        provideContent {
            val large=LocalSize.current.width>=240.dp
            val white=ColorProvider(Color.White)
            Column(GlanceModifier.fillMaxSize().background(Color(theme)).clickable(actionStartActivity<MainActivity>()).padding(if(large)16.dp else 7.dp),
                verticalAlignment=Alignment.CenterVertically){
                if(large)Text(p.localized("Prochaine prière","الصلاة القادمة","Next prayer"),style=TextStyle(color=white,fontSize=13.sp))
                Text(p.prayerLabel(next.first)+"  "+next.second.hm(),style=TextStyle(color=white,fontSize=if(large)24.sp else 16.sp,fontWeight=FontWeight.Bold))
                if(large)Text(if(p.value("language")=="ar")schedule.place.arabic else schedule.place.name,style=TextStyle(color=white,fontSize=12.sp))
            }
        }
    }
}
class NextReceiver:GlanceAppWidgetReceiver() {
    override val glanceAppWidget=NextWidget()
    override fun onEnabled(context:Context){
        super.onEnabled(context)
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("widget",ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<Refresh>(15,TimeUnit.MINUTES).build())
    }
    override fun onDisabled(context:Context){
        WorkManager.getInstance(context).cancelUniqueWork("widget")
        super.onDisabled(context)
    }
}
class Refresh(private val ctx:Context,params:WorkerParameters):CoroutineWorker(ctx,params) {
    override suspend fun doWork():Result {
        NextWidget().updateAll(ctx)
        refreshExtraWidgets(ctx)
        return Result.success()
    }
}
suspend fun refreshWidget(ctx:Context) {
    if(AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx,NextReceiver::class.java)).isNotEmpty())NextWidget().updateAll(ctx)
    refreshExtraWidgets(ctx)
}

