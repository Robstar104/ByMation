package com.bymation.engine

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.bymation.data.Action
import com.bymation.data.AudioStream
import com.bymation.data.ClipboardAction
import com.bymation.data.FlashlightAction
import com.bymation.data.HttpMethod
import com.bymation.data.MarkReadAction
import com.bymation.data.NotifyAction
import com.bymation.data.OpenAppAction
import com.bymation.data.OpenUrlAction
import com.bymation.data.ReplyAction
import com.bymation.data.RingerAction
import com.bymation.data.RingerMode
import com.bymation.data.SendSmsAction
import com.bymation.data.SpeakAction
import com.bymation.data.ToggleMode
import com.bymation.data.VibrateAction
import com.bymation.data.VibratePattern
import com.bymation.data.VolumeAction
import com.bymation.data.WaitAction
import com.bymation.data.WebhookAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/** Alles, was eine Ausführung über ihren Auslöser weiß. */
data class RunContext(
    val message: IncomingMessage? = null,
    val replyChannel: ReplyChannel? = null,
    /** Vom Nutzer im Vordergrund gestartet (App kann Apps/Links direkt öffnen). */
    val interactive: Boolean = false,
    /** Testlauf: Antworten werden nur simuliert, nicht verschickt. */
    val dryRun: Boolean = false,
)

/** Ergebnis einer einzelnen Aktion, für den Verlauf. */
data class StepResult(val success: Boolean, val summary: String)

class ActionExecutor(
    private val context: Context,
    private val guard: ReplyGuard,
    private val isAppInForeground: () -> Boolean,
) {

    suspend fun execute(action: Action, run: RunContext): StepResult = try {
        perform(action, run)
    } catch (e: SecurityException) {
        StepResult(false, "Berechtigung fehlt: ${e.message ?: action.label()}")
    } catch (e: Exception) {
        StepResult(false, e.message ?: "${action.label()} fehlgeschlagen")
    }

    private fun text(value: String, run: RunContext) =
        Variables.apply(value, run.message, batteryPercent())

    private suspend fun perform(action: Action, run: RunContext): StepResult = when (action) {
        is ReplyAction -> reply(action, run)
        is MarkReadAction -> {
            val channel = run.replyChannel ?: error("Nur bei Nachrichten aus Apps verfügbar")
            if (run.dryRun) StepResult(true, "Testlauf: würde als gelesen markieren")
            else if (channel.markRead(context, action.dismiss)) StepResult(true, "Als gelesen markiert")
            else StepResult(false, "Die App bietet kein „Als gelesen markieren“ an")
        }
        is SendSmsAction -> {
            val body = text(action.text, run)
            val numbers = action.number.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
            require(numbers.isNotEmpty()) { "Keine Telefonnummer angegeben" }
            if (run.dryRun) {
                StepResult(true, "Testlauf: SMS an ${numbers.joinToString()} – „$body“")
            } else {
                numbers.forEach { Sms.send(context, it, body) }
                guard.recordSent(body)
                StepResult(true, "SMS an ${numbers.joinToString()}: „$body“")
            }
        }
        is NotifyAction -> {
            val title = text(action.title, run).ifBlank { "ByMation" }
            val body = text(action.text, run)
            Notifications.showAutomationNotification(context, title, body)
            StepResult(true, "Mitteilung: $title")
        }
        is SpeakAction -> {
            val spoken = text(action.text, run)
            speak(spoken)
            StepResult(true, "Vorgelesen: „$spoken“")
        }
        is WaitAction -> {
            delay(action.seconds.coerceIn(0, 3600) * 1000L)
            StepResult(true, "${action.seconds} s gewartet")
        }
        is VibrateAction -> {
            vibrate(action.pattern)
            StepResult(true, "Vibriert")
        }
        is FlashlightAction -> {
            val on = setTorch(action.mode)
            StepResult(true, if (on) "Taschenlampe an" else "Taschenlampe aus")
        }
        is VolumeAction -> {
            val audio = context.getSystemService(AudioManager::class.java)
            val stream = when (action.stream) {
                AudioStream.MEDIA -> AudioManager.STREAM_MUSIC
                AudioStream.RING -> AudioManager.STREAM_RING
                AudioStream.NOTIFICATION -> AudioManager.STREAM_NOTIFICATION
                AudioStream.ALARM -> AudioManager.STREAM_ALARM
            }
            val max = audio.getStreamMaxVolume(stream)
            audio.setStreamVolume(stream, (max * action.percent.coerceIn(0, 100) / 100f).roundToInt(), 0)
            StepResult(true, "Lautstärke ${action.stream.label()} auf ${action.percent} %")
        }
        is RingerAction -> {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (action.mode == RingerMode.SILENT && !nm.isNotificationPolicyAccessGranted) {
                error("Für „Lautlos“ wird Zugriff auf „Bitte nicht stören“ benötigt")
            }
            val audio = context.getSystemService(AudioManager::class.java)
            audio.ringerMode = when (action.mode) {
                RingerMode.NORMAL -> AudioManager.RINGER_MODE_NORMAL
                RingerMode.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
                RingerMode.SILENT -> AudioManager.RINGER_MODE_SILENT
            }
            StepResult(true, "Klingelmodus: ${action.mode.label()}")
        }
        is OpenAppAction -> {
            val intent = context.packageManager.getLaunchIntentForPackage(action.packageName)
                ?: error("App „${action.label.ifBlank { action.packageName }}“ nicht gefunden")
            launch(intent, "${action.label} öffnen")
            StepResult(true, "${action.label} geöffnet")
        }
        is OpenUrlAction -> {
            val url = text(action.url, run).trim()
            require(url.length > 8) { "Kein Link angegeben" }
            launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)), url)
            StepResult(true, "Link geöffnet: $url")
        }
        is WebhookAction -> webhook(action, run)
        is ClipboardAction -> {
            val value = text(action.text, run)
            withContext(Dispatchers.Main) {
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("ByMation", value))
            }
            StepResult(true, "In Zwischenablage kopiert")
        }
    }

    private fun reply(action: ReplyAction, run: RunContext): StepResult {
        val body = text(action.text, run).trim()
        require(body.isNotEmpty()) { "Antworttext ist leer" }
        if (run.dryRun) return StepResult(true, "Testlauf: Antwort wäre „$body“")
        val channel = run.replyChannel ?: error("„Antworten“ funktioniert nur bei Nachrichten-Automationen")
        guard.recordSent(body)
        channel.reply(context, body)
        val to = run.message?.let { "${it.sender} (${it.appName})" } ?: "Absender"
        return StepResult(true, "Antwort an $to: „$body“")
    }

    private fun launch(intent: Intent, label: String) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (isAppInForeground() || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            context.startActivity(intent)
        } else {
            // Android blockiert Starts aus dem Hintergrund – stattdessen eine antippbare Mitteilung.
            val pending = PendingIntent.getActivity(
                context, label.hashCode(), intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            Notifications.showTapToOpen(context, label, pending)
        }
    }

    private fun batteryPercent(): Int? = runCatching {
        context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }.getOrNull()?.takeIf { it in 0..100 }

    private fun vibrate(pattern: VibratePattern) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
        val timings = when (pattern) {
            VibratePattern.SHORT -> longArrayOf(0, 120)
            VibratePattern.DOUBLE -> longArrayOf(0, 90, 120, 90)
            VibratePattern.LONG -> longArrayOf(0, 800)
            VibratePattern.HEARTBEAT -> longArrayOf(0, 70, 110, 140, 500, 70, 110, 140)
        }
        vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
    }

    private suspend fun setTorch(mode: ToggleMode): Boolean {
        val camera = context.getSystemService(CameraManager::class.java)
        val id = camera.cameraIdList.firstOrNull { id ->
            camera.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: error("Dieses Gerät hat keine Taschenlampe")
        val target = when (mode) {
            ToggleMode.ON -> true
            ToggleMode.OFF -> false
            ToggleMode.TOGGLE -> !(currentTorchState(camera, id) ?: false)
        }
        camera.setTorchMode(id, target)
        return target
    }

    private suspend fun currentTorchState(camera: CameraManager, cameraId: String): Boolean? =
        withTimeoutOrNull(600) {
            suspendCancellableCoroutine { cont ->
                val handler = Handler(Looper.getMainLooper())
                val callback = object : CameraManager.TorchCallback() {
                    override fun onTorchModeChanged(id: String, enabled: Boolean) {
                        if (id == cameraId && cont.isActive) {
                            camera.unregisterTorchCallback(this)
                            cont.resume(enabled)
                        }
                    }
                }
                camera.registerTorchCallback(callback, handler)
                cont.invokeOnCancellation { camera.unregisterTorchCallback(callback) }
            }
        }

    private suspend fun speak(text: String) {
        if (text.isBlank()) return
        withContext(Dispatchers.Main) {
            var tts: TextToSpeech? = null
            val ready = withTimeoutOrNull(5_000) {
                suspendCancellableCoroutine { cont ->
                    tts = TextToSpeech(context) { status -> if (cont.isActive) cont.resume(status == TextToSpeech.SUCCESS) }
                }
            } ?: false
            val engine = tts ?: return@withContext
            try {
                if (!ready) error("Sprachausgabe ist nicht verfügbar")
                engine.language = Locale.getDefault()
                withTimeoutOrNull(60_000) {
                    suspendCancellableCoroutine { cont ->
                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) = Unit
                            override fun onDone(utteranceId: String?) { if (cont.isActive) cont.resume(Unit) }
                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) { if (cont.isActive) cont.resume(Unit) }
                        })
                        engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), "bymation")
                    }
                }
            } finally {
                engine.shutdown()
            }
        }
    }

    private suspend fun webhook(action: WebhookAction, run: RunContext): StepResult = withContext(Dispatchers.IO) {
        val url = text(action.url, run).trim()
        require(url.startsWith("http://") || url.startsWith("https://")) { "Ungültige URL" }
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.requestMethod = action.method.name
            connection.setRequestProperty("User-Agent", "ByMation")
            if (action.method == HttpMethod.POST) {
                val body = text(action.body, run)
                val json = body.trimStart().startsWith("{") || body.trimStart().startsWith("[")
                connection.doOutput = true
                connection.setRequestProperty(
                    "Content-Type",
                    if (json) "application/json; charset=utf-8" else "text/plain; charset=utf-8",
                )
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            StepResult(code in 200..299, "${action.method} $url → HTTP $code")
        } finally {
            connection.disconnect()
        }
    }
}

// ---------------------------------------------------------------------------
// Beschriftungen (auch von der Oberfläche genutzt)
// ---------------------------------------------------------------------------

fun Action.label(): String = when (this) {
    is ReplyAction -> "Antworten"
    is MarkReadAction -> "Als gelesen markieren"
    is SendSmsAction -> "SMS senden"
    is NotifyAction -> "Mitteilung anzeigen"
    is SpeakAction -> "Text vorlesen"
    is WaitAction -> "Warten"
    is VibrateAction -> "Vibrieren"
    is FlashlightAction -> "Taschenlampe"
    is VolumeAction -> "Lautstärke einstellen"
    is RingerAction -> "Klingelmodus"
    is OpenAppAction -> "App öffnen"
    is OpenUrlAction -> "Link öffnen"
    is WebhookAction -> "Webhook senden"
    is ClipboardAction -> "In Zwischenablage"
}

fun AudioStream.label(): String = when (this) {
    AudioStream.MEDIA -> "Medien"
    AudioStream.RING -> "Klingelton"
    AudioStream.NOTIFICATION -> "Mitteilungen"
    AudioStream.ALARM -> "Wecker"
}

fun RingerMode.label(): String = when (this) {
    RingerMode.NORMAL -> "Ton"
    RingerMode.VIBRATE -> "Vibration"
    RingerMode.SILENT -> "Lautlos"
}

fun ToggleMode.label(): String = when (this) {
    ToggleMode.ON -> "Ein"
    ToggleMode.OFF -> "Aus"
    ToggleMode.TOGGLE -> "Umschalten"
}

fun VibratePattern.label(): String = when (this) {
    VibratePattern.SHORT -> "Kurz"
    VibratePattern.DOUBLE -> "Doppelt"
    VibratePattern.LONG -> "Lang"
    VibratePattern.HEARTBEAT -> "Herzschlag"
}
