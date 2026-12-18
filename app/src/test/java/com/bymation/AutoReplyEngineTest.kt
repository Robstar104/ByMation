package com.bymation

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.test.core.app.ApplicationProvider
import com.bymation.data.Automation
import com.bymation.data.MatchMode
import com.bymation.data.MessageTrigger
import com.bymation.data.ReplyAction
import com.bymation.data.TextMatch
import com.bymation.engine.IncomingMessage
import com.bymation.engine.MessageChannel
import com.bymation.engine.NotificationParser
import com.bymation.engine.NotificationReplyChannel
import com.bymation.engine.ReplyChannel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Prüft den kompletten Weg: Nachricht rein → Automation passt → Antwort raus. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AutoReplyEngineTest {

    private class RecordingChannel : ReplyChannel {
        val sent = mutableListOf<String>()
        override val description = "Test"
        override fun reply(context: Context, text: String) {
            sent += text
        }
    }

    private val app: ByMationApp get() = ApplicationProvider.getApplicationContext()

    private fun message(text: String, sender: String = "Anna", channel: MessageChannel = MessageChannel.APP) = IncomingMessage(
        channel = channel,
        packageName = if (channel == MessageChannel.APP) "com.whatsapp" else null,
        appName = if (channel == MessageChannel.APP) "WhatsApp" else "SMS",
        sender = sender,
        address = if (channel == MessageChannel.SMS) "+491511234567" else null,
        text = text,
    )

    @Before
    fun setUp() {
        app.automations.upsert(
            Automation(
                id = "where",
                name = "Wo bist du?",
                trigger = MessageTrigger(
                    sms = true,
                    apps = listOf("com.whatsapp"),
                    match = TextMatch(MatchMode.CONTAINS, listOf("wo bist du")),
                    cooldownMinutes = 5,
                ),
                actions = listOf(ReplyAction("Bin gleich da, {name}!")),
            ),
        )
    }

    @Test
    fun repliesAutomaticallyWhenContentMatches() = runBlocking {
        val channel = RecordingChannel()
        app.engine.handleMessage(message("Hey, wo bist du?"), channel)
        assertEquals(listOf("Bin gleich da, Anna!"), channel.sent)

        val entry = app.log.entries.value.first()
        assertTrue(entry.success)
        assertTrue(entry.detail.contains("Bin gleich da, Anna!"))
    }

    @Test
    fun ignoresNonMatchingMessagesAndOtherApps() = runBlocking {
        val channel = RecordingChannel()
        app.engine.handleMessage(message("Guten Morgen"), channel)
        app.engine.handleMessage(message("wo bist du").copy(packageName = "org.telegram.messenger"), channel)
        assertTrue(channel.sent.isEmpty())
    }

    @Test
    fun cooldownPreventsSpammingTheSameChat() = runBlocking {
        val channel = RecordingChannel()
        app.engine.handleMessage(message("wo bist du?"), channel)
        app.engine.handleMessage(message("WO BIST DU??"), channel)
        assertEquals(1, channel.sent.size)

        // Anderer Chat → eigene Pause.
        app.engine.handleMessage(message("wo bist du", sender = "Ben"), channel)
        assertEquals(listOf("Bin gleich da, Anna!", "Bin gleich da, Ben!"), channel.sent)
    }

    @Test
    fun ownReplyEchoDoesNotTriggerALoop() = runBlocking {
        app.automations.upsert(
            Automation(
                id = "all",
                name = "Alles",
                trigger = MessageTrigger(sms = true, apps = listOf("com.whatsapp"), cooldownMinutes = 0),
                actions = listOf(ReplyAction("Automatische Antwort")),
            ),
        )
        val channel = RecordingChannel()
        app.engine.handleMessage(message("Hallo", sender = "Bot"), channel)
        app.engine.handleMessage(message("Automatische Antwort", sender = "Bot"), channel)
        assertEquals(listOf("Automatische Antwort"), channel.sent)
    }

    @Test
    fun pausedEngineDoesNothing() = runBlocking {
        app.settings.update { it.copy(paused = true) }
        val channel = RecordingChannel()
        app.engine.handleMessage(message("wo bist du"), channel)
        assertTrue(channel.sent.isEmpty())
    }

    @Test
    fun disabledAutomationDoesNothing() = runBlocking {
        app.automations.setEnabled("where", false)
        val channel = RecordingChannel()
        app.engine.handleMessage(message("wo bist du"), channel)
        assertTrue(channel.sent.isEmpty())
    }

    @Test
    fun parsesMessengerNotificationAndRepliesViaRemoteInput() {
        val context: Context = app
        val replyIntent = PendingIntent.getBroadcast(
            context, 1, Intent("com.whatsapp.REPLY"),
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val remoteInput = androidx.core.app.RemoteInput.Builder("reply_text").setLabel("Antworten").build()
        val action = NotificationCompat.Action.Builder(0, "Antworten", replyIntent)
            .addRemoteInput(remoteInput)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .build()
        val me = Person.Builder().setName("Ich").setKey("me").build()
        val lena = Person.Builder().setName("Lena").setKey("lena").build()
        val notification: Notification = NotificationCompat.Builder(context, "test")
            .setSmallIcon(android.R.drawable.sym_def_app_icon)
            .setStyle(
                NotificationCompat.MessagingStyle(me)
                    .addMessage("Wo bist du gerade?", 1000L, lena),
            )
            .addAction(action)
            .build()

        val parsed = NotificationParser.parse(context, "com.whatsapp", notification, 1000L)
        assertNotNull(parsed)
        assertEquals("Lena", parsed!!.message.sender)
        assertEquals("Wo bist du gerade?", parsed.message.text)
        assertEquals("WhatsApp", parsed.message.appName)
        assertFalse(parsed.message.isGroup)

        val replyAction = NotificationParser.findReplyAction(notification)
        assertNotNull(replyAction)
        NotificationReplyChannel("WhatsApp", replyAction, null, null).reply(context, "Bin gleich da!")

        val broadcast = shadowOf(app).broadcastIntents.last { it.action == "com.whatsapp.REPLY" }
        val results = RemoteInput.getResultsFromIntent(broadcast)
        assertEquals("Bin gleich da!", results?.getCharSequence("reply_text")?.toString())
    }

    @Test
    fun ownMessagesInNotificationAreIgnored() {
        val me = Person.Builder().setName("Ich").setKey("me").build()
        val lena = Person.Builder().setName("Lena").setKey("lena").build()
        val notification = NotificationCompat.Builder(app, "test")
            .setSmallIcon(android.R.drawable.sym_def_app_icon)
            .setStyle(
                NotificationCompat.MessagingStyle(me)
                    .addMessage("Wo bist du?", 1000L, lena)
                    .addMessage("Bin gleich da!", 2000L, null as Person?),
            )
            .build()
        assertNull(NotificationParser.parse(app, "com.whatsapp", notification, 2000L))
    }
}
