package com.bymation.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.edit
import com.bymation.ByMationApp
import com.bymation.data.Automation
import com.bymation.data.TimeTrigger
import java.time.ZonedDateTime

/** Plant Uhrzeit-Automationen über den AlarmManager (auch im Ruhemodus). */
object Scheduler {

    private const val ACTION_ALARM = "com.bymation.action.TIME_TRIGGER"
    private const val PREFS = "scheduler"
    private const val KEY_IDS = "scheduled_ids"

    /** Nächster Zeitpunkt nach [now], an dem der Auslöser feuert (reine Logik, getestet). */
    fun nextOccurrence(trigger: TimeTrigger, now: ZonedDateTime): ZonedDateTime? {
        val days = trigger.days.filter { it in 1..7 }.toSet()
        if (days.isEmpty()) return null
        var candidate = now.withHour(trigger.hour.coerceIn(0, 23))
            .withMinute(trigger.minute.coerceIn(0, 59))
            .withSecond(0)
            .withNano(0)
        if (!candidate.isAfter(now)) candidate = candidate.plusDays(1)
        repeat(8) {
            if (candidate.dayOfWeek.value in days) return candidate
            candidate = candidate.plusDays(1)
        }
        return null
    }

    fun sync(context: Context, automations: List<Automation>, paused: Boolean) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previous = prefs.getStringSet(KEY_IDS, emptySet()).orEmpty()

        val active = if (paused) emptyList() else automations.filter { it.enabled && it.trigger is TimeTrigger }
        val activeIds = active.map { it.id }.toSet()

        (previous - activeIds).forEach { id -> alarmManager.cancel(pendingIntent(context, id)) }

        val now = ZonedDateTime.now()
        active.forEach { automation ->
            val next = nextOccurrence(automation.trigger as TimeTrigger, now) ?: return@forEach
            val at = next.toInstant().toEpochMilli()
            val intent = pendingIntent(context, automation.id)
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (exact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
            }
        }
        prefs.edit { putStringSet(KEY_IDS, activeIds) }
    }

    private fun pendingIntent(context: Context, id: String): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
            .setAction(ACTION_ALARM)
            .setData(Uri.parse("bymation://alarm/$id"))
        return PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    class AlarmReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val id = intent.data?.lastPathSegment ?: return
            val app = context.applicationContext as ByMationApp
            val pending = goAsync()
            app.engine.onTimeTrigger(id) {
                app.resync()
                pending.finish()
            }
        }
    }
}
