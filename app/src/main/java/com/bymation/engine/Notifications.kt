package com.bymation.engine

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.bymation.MainActivity
import com.bymation.R
import java.util.concurrent.atomic.AtomicInteger

object Notifications {
    const val CHANNEL_AUTOMATIONS = "automations"
    const val CHANNEL_REPLIES = "auto_replies"
    const val CHANNEL_ENGINE = "engine"
    const val CHANNEL_OPEN = "open_requests"

    const val ENGINE_NOTIFICATION_ID = 1

    private val ids = AtomicInteger(1000)

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_AUTOMATIONS, "Automationen", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Mitteilungen, die deine Automationen anzeigen"
                },
                NotificationChannel(CHANNEL_REPLIES, "Auto-Antworten", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Info, wenn automatisch auf eine Nachricht geantwortet wurde"
                },
                NotificationChannel(CHANNEL_OPEN, "Apps & Links öffnen", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Wenn eine Automation im Hintergrund eine App oder einen Link öffnen möchte"
                },
                NotificationChannel(CHANNEL_ENGINE, "Dauerbetrieb", NotificationManager.IMPORTANCE_MIN).apply {
                    description = "Stumme Mitteilung, solange ByMation im Dauerbetrieb läuft"
                    setShowBadge(false)
                },
            ),
        )
    }

    fun canPost(context: Context): Boolean =
        android.os.Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun openAppIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun post(context: Context, id: Int, notification: Notification) {
        if (!canPost(context)) return
        @Suppress("MissingPermission")
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    fun showAutomationNotification(context: Context, title: String, text: String) {
        val notification = NotificationCompat.Builder(context, CHANNEL_AUTOMATIONS)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .build()
        post(context, ids.incrementAndGet(), notification)
    }

    fun showAutoReplyInfo(context: Context, automationName: String, detail: String) {
        val notification = NotificationCompat.Builder(context, CHANNEL_REPLIES)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle(automationName)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setContentIntent(openAppIntent(context))
            .setSilent(true)
            .setAutoCancel(true)
            .build()
        post(context, ids.incrementAndGet(), notification)
    }

    fun showTapToOpen(context: Context, label: String, intent: PendingIntent) {
        val notification = NotificationCompat.Builder(context, CHANNEL_OPEN)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle("Tippen zum Öffnen")
            .setContentText(label)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        post(context, ids.incrementAndGet(), notification)
    }

    fun engineNotification(context: Context): Notification =
        NotificationCompat.Builder(context, CHANNEL_ENGINE)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle("ByMation ist aktiv")
            .setContentText("Wartet still auf Nachrichten und Ereignisse")
            .setContentIntent(openAppIntent(context))
            .setShowWhen(false)
            .setLocalOnly(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_DEFERRED)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
}
