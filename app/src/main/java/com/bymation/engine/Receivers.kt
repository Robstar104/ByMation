package com.bymation.engine

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.bymation.ByMationApp
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Empfängt SMS direkt vom System und antwortet ohne Umweg. */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val app = context.applicationContext as ByMationApp
        if (!app.engine.wantsSms()) return

        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val subscriptionId = intent.extras?.let { extras ->
            when {
                extras.containsKey("android.telephony.extra.SUBSCRIPTION_INDEX") ->
                    extras.getInt("android.telephony.extra.SUBSCRIPTION_INDEX", -1)
                extras.containsKey("subscription") -> extras.getInt("subscription", -1)
                else -> -1
            }
        }?.takeIf { it >= 0 }

        // Mehrteilige SMS zusammensetzen.
        val messages = parts
            .filterNotNull()
            .groupBy { it.originatingAddress ?: it.displayOriginatingAddress ?: "" }
            .filterKeys { it.isNotBlank() }
            .map { (address, pieces) ->
                address to pieces.joinToString("") { it.messageBody ?: it.displayMessageBody ?: "" }
            }

        val pending = goAsync()
        app.engine.scope.launch {
            try {
                withTimeoutOrNull(9_000) {
                    messages.forEach { (address, body) ->
                        val name = Contacts.lookupName(context, address)
                        val message = IncomingMessage(
                            channel = MessageChannel.SMS,
                            packageName = null,
                            appName = "SMS",
                            sender = name ?: address,
                            address = address,
                            text = body,
                            conversationKey = "sms:${address.filter { it.isDigit() }.takeLast(9)}",
                        )
                        app.engine.handleMessage(message, SmsReplyChannel(address, subscriptionId))
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}

object Contacts {
    fun hasPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun lookupName(context: Context, number: String): String? {
        if (!hasPermission(context)) return null
        return runCatching {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            context.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }.getOrNull()
    }
}

/** Nach Neustart, App-Update oder Zeitumstellung alles neu einplanen – ohne dass man die App öffnen muss. */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as ByMationApp
        app.resync()
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                Background.recordCheck(app)
                if (!MessageListenerService.connected.value) MessageListenerService.requestRebind(app)
            }
        }
    }
}
