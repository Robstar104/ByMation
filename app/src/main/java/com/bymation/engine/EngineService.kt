package com.bymation.engine

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.bymation.ByMationApp
import com.bymation.data.Automation
import com.bymation.data.BatteryTrigger
import com.bymation.data.ChargerTrigger

/**
 * Leichter Vordergrunddienst: Android liefert "Ladegerät verbunden" und Akkustand
 * nur an laufende Apps – dieser Dienst hält die Auslöser dafür wach.
 */
class EngineService : Service() {

    private var lastLevel: Int? = null
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val engine = (application as ByMationApp).engine
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> engine.onCharger(true)
                Intent.ACTION_POWER_DISCONNECTED -> engine.onCharger(false)
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    if (level < 0 || scale <= 0) return
                    val percent = level * 100 / scale
                    val previous = lastLevel
                    lastLevel = percent
                    if (previous != null) engine.onBatteryLevel(previous, percent)
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as ByMationApp
        val watching = app.automations.all.count { needsService(it) }
        val notification = Notifications.engineNotification(this, watching)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(this, Notifications.ENGINE_NOTIFICATION_ID, notification, type)
        } catch (e: Exception) {
            Log.w("ByMation", "Vordergrunddienst konnte nicht starten", e)
            stopSelf()
            return START_NOT_STICKY
        }
        if (!registered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
                addAction(Intent.ACTION_BATTERY_CHANGED)
            }
            ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            registered = true
        }
        return START_STICKY
    }

    override fun onDestroy() {
        if (registered) unregisterReceiver(receiver)
        registered = false
        super.onDestroy()
    }

    companion object {
        fun needsService(automation: Automation): Boolean =
            automation.enabled && (automation.trigger is ChargerTrigger || automation.trigger is BatteryTrigger)

        fun sync(context: Context, automations: List<Automation>, paused: Boolean) {
            val needed = !paused && automations.any(::needsService)
            val intent = Intent(context, EngineService::class.java)
            if (needed) {
                try {
                    ContextCompat.startForegroundService(context, intent)
                } catch (e: Exception) {
                    // z. B. ForegroundServiceStartNotAllowedException, wenn die App im Hintergrund ist.
                    Log.w("ByMation", "Dienst konnte nicht gestartet werden", e)
                }
            } else {
                context.stopService(intent)
            }
        }
    }
}
