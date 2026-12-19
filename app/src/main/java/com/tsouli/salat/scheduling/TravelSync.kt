package com.tsouli.salat.scheduling

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.work.*
import com.tsouli.engine.direction
import com.tsouli.salat.core.database.preferences
import com.tsouli.salat.core.datastore.value
import com.tsouli.salat.feature.placePrefs
import com.tsouli.salat.feature.schedule
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Low-power background city shift detector:
 * Checks cached/network/fused location every 6 hours without waking GPS hardware.
 * When the user has moved more than 25 km from the saved prayer location, automatically updates
 * city, coordinates, timezone, calculation method, alarms, live notification, and widgets.
 */
class TravelCityWorker(
    private val ctx: Context,
    params: WorkerParameters
) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val p = ctx.preferences.data.first()
        if (p.value("autoTravel", "true") != "true") return@withContext Result.success()
        val fine = ctx.checkSelfPermission(ACCESS_FINE_LOCATION) == PERMISSION_GRANTED
        val coarse = ctx.checkSelfPermission(ACCESS_COARSE_LOCATION) == PERMISSION_GRANTED
        if (!fine && !coarse) return@withContext Result.success()

        val lm = ctx.getSystemService(LocationManager::class.java) ?: return@withContext Result.success()
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= 31 && lm.allProviders.contains(LocationManager.FUSED_PROVIDER)) add(LocationManager.FUSED_PROVIDER)
            if (lm.allProviders.contains(LocationManager.NETWORK_PROVIDER)) add(LocationManager.NETWORK_PROVIDER)
            if (fine && lm.allProviders.contains(LocationManager.GPS_PROVIDER)) add(LocationManager.GPS_PROVIDER)
        }
        val loc: Location = providers
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
            ?: return@withContext Result.success()

        val currentPlace = p.schedule().place
        val movedKm = currentPlace.direction(loc.latitude, loc.longitude).km
        if (movedKm < 25.0) return@withContext Result.success()

        val updates = ctx.placePrefs(loc.latitude, loc.longitude, "gps", p)
        val updatedPrefs = ctx.preferences.edit { prefs ->
            updates.forEach { (k, v) -> prefs[stringPreferencesKey(k)] = v }
        }
        Planner.sync(ctx, updatedPrefs)
        com.tsouli.salat.widget.refreshWidget(ctx)
        val newLabel = updates["gpsLabel"] ?: "الموقع الجديد"
        ctx.notice(940, "تم تحديث المدينة تلقائياً", "$newLabel · تم ضبط مواقيت الصلاة", route = "prayer")
        Result.success()
    }
}

object TravelSync {
    private const val WORK_NAME = "salat_travel_city_sync"

    fun syncSchedule(ctx: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(ctx)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val req = PeriodicWorkRequestBuilder<TravelCityWorker>(6, TimeUnit.HOURS).build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
    }
}
