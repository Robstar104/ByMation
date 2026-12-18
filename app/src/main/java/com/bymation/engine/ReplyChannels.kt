package com.bymation.engine

import android.annotation.SuppressLint
import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.telephony.SmsManager

/** Weg, auf dem eine Antwort an den Absender zurückgeschickt wird. */
interface ReplyChannel {
    val description: String
    fun reply(context: Context, text: String)
    /** @return true, wenn die Nachricht als gelesen markiert werden konnte. */
    fun markRead(context: Context, dismiss: Boolean): Boolean = false
}

object Sms {
    @Suppress("DEPRECATION")
    private fun manager(context: Context, subscriptionId: Int?): SmsManager {
        val base = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            SmsManager.getDefault()
        }
        if (subscriptionId == null || subscriptionId < 0) return base
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            base.createForSubscriptionId(subscriptionId)
        } else {
            SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
        }
    }

    @SuppressLint("MissingPermission")
    fun send(context: Context, number: String, text: String, subscriptionId: Int? = null) {
        require(number.isNotBlank()) { "Keine Telefonnummer angegeben" }
        require(text.isNotBlank()) { "Kein Text angegeben" }
        val manager = manager(context, subscriptionId)
        val parts = manager.divideMessage(text)
        if (parts.size > 1) {
            manager.sendMultipartTextMessage(number, null, parts, null, null)
        } else {
            manager.sendTextMessage(number, null, text, null, null)
        }
    }
}

/** Antwortet per SMS – auf Dual-SIM-Geräten über dieselbe SIM, auf der die Nachricht ankam. */
class SmsReplyChannel(private val address: String, private val subscriptionId: Int?) : ReplyChannel {
    override val description = "SMS an $address"
    override fun reply(context: Context, text: String) = Sms.send(context, address, text, subscriptionId)
}

/**
 * Antwortet über die "Antworten"-Schaltfläche einer Messenger-Mitteilung
 * (WhatsApp, Telegram, Signal, …) – ohne die App öffnen zu müssen.
 */
class NotificationReplyChannel(
    private val appName: String,
    private val replyAction: Notification.Action?,
    private val markReadAction: Notification.Action?,
    private val onDismiss: (() -> Unit)?,
) : ReplyChannel {

    override val description = "Antwort über $appName"

    val canReply: Boolean get() = replyAction != null

    override fun reply(context: Context, text: String) {
        val action = replyAction
            ?: error("$appName bietet für diese Mitteilung keine Antworten-Funktion")
        val inputs = action.remoteInputs ?: error("$appName bietet keine Texteingabe an")
        val intent = Intent().addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        val results = Bundle()
        inputs.forEach { results.putCharSequence(it.resultKey, text) }
        RemoteInput.addResultsToIntent(inputs, intent, results)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            RemoteInput.setResultsSource(intent, RemoteInput.SOURCE_FREE_FORM_INPUT)
        }
        action.actionIntent.send(context, 0, intent)
    }

    override fun markRead(context: Context, dismiss: Boolean): Boolean {
        var done = false
        markReadAction?.let {
            runCatching { it.actionIntent.send() }.onSuccess { done = true }
        }
        if (dismiss && onDismiss != null) {
            onDismiss.invoke()
            done = true
        }
        return done
    }
}
