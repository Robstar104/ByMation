package com.bymation.engine

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.bymation.ByMationApp

/**
 * Dauerbetrieb: ein Vordergrunddienst ohne eigene Arbeit. Er macht nichts außer da zu sein –
 * kein Timer, kein Wakelock, keine Abfragen. Seine stumme Mitteilung signalisiert Android,
 * dass ByMation gebraucht wird, und schützt so vor Herstellern, die Hintergrund-Apps beenden.
 *
 * Er läuft nur, wenn der Nutzer ihn einschaltet oder wenn Ladegerät-/Akku-Automationen
 * ohne Mitteilungszugriff sonst nicht zuverlässig wären (siehe [BackgroundPlan]).
 */
class EngineService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as ByMationApp
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(this, Notifications.ENGINE_NOTIFICATION_ID, Notifications.engineNotification(this), type)
        } catch (e: Exception) {
            Log.w("ByMation", "Dauerbetrieb konnte nicht starten", e)
            running = false
            stopSelf()
            return START_NOT_STICKY
        }
        // Nach einem Neustart durch das System prüfen, ob der Dienst überhaupt noch gebraucht wird.
        if (!Background.plan(app).keepAliveService) {
            running = false
            stopSelf()
            return START_NOT_STICKY
        }
        running = true
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        super.onDestroy()
    }

    companion object {
        @Volatile
        var running: Boolean = false
            private set

        fun sync(context: Context, needed: Boolean) {
            val intent = Intent(context, EngineService::class.java)
            if (!needed) {
                if (running) context.stopService(intent)
                return
            }
            if (running) return
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                // Android erlaubt den Start aus dem Hintergrund nur mit Akku-Ausnahme. Die
                // Selbstprüfung und der nächste App-Start versuchen es erneut.
                Log.w("ByMation", "Dauerbetrieb konnte nicht gestartet werden", e)
            }
        }
    }
}
