package com.bymation.engine

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.bymation.ByMationApp

/**
 * Liest eingehende Messenger-Mitteilungen (WhatsApp, Telegram, Signal, Google Messages …)
 * und reicht sie an die Automations-Engine weiter. Antworten gehen über die
 * "Antworten"-Aktion der Mitteilung zurück – ganz ohne Nachfrage.
 */
class MessageListenerService : NotificationListenerService() {

    private val seen = object : LinkedHashMap<String, Long>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?) = size > 200
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val app = application as? ByMationApp ?: return
        if (!app.engine.wantsNotificationsFrom(sbn.packageName)) return

        val notification = sbn.notification ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (sbn.isOngoing) return

        val parsed = NotificationParser.parse(this, sbn) ?: return
        val dedupeKey = "${sbn.key}|${parsed.messageTime}|${parsed.message.text}"
        synchronized(seen) {
            if (seen.containsKey(dedupeKey)) return
            seen[dedupeKey] = System.currentTimeMillis()
        }

        val key = sbn.key
        val channel = NotificationReplyChannel(
            appName = parsed.message.appName,
            replyAction = NotificationParser.findReplyAction(notification),
            markReadAction = NotificationParser.findMarkReadAction(notification),
            onDismiss = { runCatching { cancelNotification(key) } },
        )
        app.engine.onMessage(parsed.message, channel)
    }
}

object NotificationParser {

    data class Parsed(val message: IncomingMessage, val messageTime: Long)

    fun parse(context: Context, sbn: StatusBarNotification): Parsed? =
        parse(context, sbn.packageName, sbn.notification, sbn.postTime)

    fun parse(context: Context, packageName: String, notification: Notification, postTime: Long): Parsed? {
        val extras = notification.extras
        val appName = appLabel(context, packageName)

        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        if (style != null) {
            val last = style.messages.lastOrNull() ?: return null
            val person = last.person
            // Nachrichten ohne Absender stammen vom Nutzer selbst (z. B. unsere eigene Antwort).
            if (person == null) return null
            val user = style.user
            if (user.key != null && person.key == user.key) return null
            val userName = user.name?.toString()
            val senderName = person.name?.toString()?.takeIf { it.isNotBlank() }
                ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                ?: return null
            if (userName != null && senderName == userName) return null

            val text = last.text?.toString()?.trim().orEmpty()
            if (text.isEmpty()) return null
            val conversation = style.conversationTitle?.toString()
            val isGroup = style.isGroupConversation
            return Parsed(
                IncomingMessage(
                    channel = MessageChannel.APP,
                    packageName = packageName,
                    appName = appName,
                    sender = senderName,
                    text = text,
                    isGroup = isGroup,
                    conversationKey = "${packageName}:${conversation ?: senderName}",
                ),
                messageTime = last.timestamp,
            )
        }

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        if (title.isEmpty() || text.isEmpty()) return null
        return Parsed(
            IncomingMessage(
                channel = MessageChannel.APP,
                packageName = packageName,
                appName = appName,
                sender = title,
                text = text,
                isGroup = false,
                conversationKey = "${packageName}:$title",
            ),
            messageTime = postTime,
        )
    }

    fun findReplyAction(notification: Notification): Notification.Action? {
        val candidates = buildList {
            notification.actions?.let { addAll(it) }
            @Suppress("DEPRECATION")
            addAll(Notification.WearableExtender(notification).actions)
        }
        val withInput = candidates.filter { action ->
            action.remoteInputs?.any { it.allowFreeFormInput } == true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            withInput.firstOrNull { it.semanticAction == Notification.Action.SEMANTIC_ACTION_REPLY }?.let { return it }
        }
        return withInput.firstOrNull()
    }

    fun findMarkReadAction(notification: Notification): Notification.Action? {
        val actions = notification.actions ?: return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            actions.firstOrNull { it.semanticAction == Notification.Action.SEMANTIC_ACTION_MARK_AS_READ }?.let { return it }
        }
        return actions.firstOrNull { action ->
            val title = action.title?.toString()?.lowercase().orEmpty()
            action.remoteInputs.isNullOrEmpty() && ("gelesen" in title || "read" in title)
        }
    }

    private val labelCache = HashMap<String, String>()

    fun appLabel(context: Context, packageName: String): String = synchronized(labelCache) {
        labelCache.getOrPut(packageName) {
            KnownApps.byPackage[packageName]?.label ?: runCatching {
                val pm = context.packageManager
                val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(packageName, 0)
                }
                pm.getApplicationLabel(info).toString()
            }.getOrDefault(packageName)
        }
    }
}

/** Bekannte Messenger für die Schnellauswahl im Editor. */
object KnownApps {
    data class App(val packageName: String, val label: String)

    val messengers = listOf(
        App("com.whatsapp", "WhatsApp"),
        App("com.whatsapp.w4b", "WhatsApp Business"),
        App("org.telegram.messenger", "Telegram"),
        App("org.thoughtcrime.securesms", "Signal"),
        App("com.google.android.apps.messaging", "Google Messages"),
        App("com.samsung.android.messaging", "Samsung Nachrichten"),
        App("com.facebook.orca", "Messenger"),
        App("com.instagram.android", "Instagram"),
        App("ch.threema.app", "Threema"),
        App("com.discord", "Discord"),
        App("com.Slack", "Slack"),
        App("com.microsoft.teams", "Teams"),
        App("com.viber.voip", "Viber"),
        App("com.snapchat.android", "Snapchat"),
    )

    val byPackage = messengers.associateBy { it.packageName }
}
