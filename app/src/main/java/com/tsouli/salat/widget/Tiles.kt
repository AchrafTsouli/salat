package com.tsouli.salat.widget

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.tsouli.salat.MainActivity
import com.tsouli.salat.core.database.*
import com.tsouli.salat.feature.*
import com.tsouli.salat.scheduling.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.time.Instant

class TasbihTile : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch { refreshTile() }
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            TasbihOps.increment(applicationContext, applicationContext.preferences, applicationContext.salatDb())
            refreshTile()
        }
    }

    private suspend fun refreshTile() {
        val p = applicationContext.preferences.data.first()
        val st = p.tasbihState()
        withContext(Dispatchers.Main) {
            qsTile?.apply {
                state = Tile.STATE_ACTIVE
                label = "${p.localized("Tasbih", "تسبيح", "Tasbih")} · ${st.count}"
                if (Build.VERSION.SDK_INT >= 29) {
                    subtitle = "${st.count} / ${st.currentTarget}"
                }
                updateTile()
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

class NextPrayerTile : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            val p = applicationContext.preferences.data.first()
            val now = Instant.now()
            val next = p.schedule().period(now).first { it.second.toInstant() > now }
            val name = p.prayerLabel(next.first)
            val hm = next.second.hm()
            withContext(Dispatchers.Main) {
                qsTile?.apply {
                    state = Tile.STATE_ACTIVE
                    label = "$name · $hm"
                    if (Build.VERSION.SDK_INT >= 29) {
                        subtitle = p.localized("Prochaine prière", "الصلاة القادمة", "Next prayer")
                    }
                    updateTile()
                }
            }
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 920, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
