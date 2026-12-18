package com.bymation.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

/**
 * Ein Kurzbefehl (ohne Auslöser, wird manuell gestartet) oder eine Automation
 * (mit Auslöser, läuft von selbst). Beides teilt sich dieselbe Aktionsliste.
 */
@Serializable
data class Automation(
    val id: String = newId(),
    val name: String = "",
    val icon: String = "bolt",
    val color: Int = 0,
    val enabled: Boolean = true,
    val trigger: Trigger? = null,
    val actions: List<Action> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val lastRunAt: Long? = null,
    val runCount: Int = 0,
) {
    val isShortcut: Boolean get() = trigger == null
}

// ---------------------------------------------------------------------------
// Auslöser
// ---------------------------------------------------------------------------

@Serializable
sealed interface Trigger

/** Eingehende SMS oder Nachricht aus einer Messenger-App. */
@Serializable
@SerialName("message")
data class MessageTrigger(
    val sms: Boolean = true,
    val apps: List<String> = emptyList(),
    val anyApp: Boolean = false,
    val sender: SenderFilter = SenderFilter(),
    val match: TextMatch = TextMatch(),
    val includeGroups: Boolean = false,
    /** Höchstens eine Ausführung pro Chat in diesem Zeitraum (0 = immer). */
    val cooldownMinutes: Int = 5,
    /** Nur innerhalb dieses Zeitfensters reagieren (null = immer). */
    val window: TimeWindow? = null,
) : Trigger

@Serializable
data class SenderFilter(
    val mode: SenderMode = SenderMode.ALL,
    val entries: List<String> = emptyList(),
)

@Serializable
enum class SenderMode { ALL, ONLY, EXCEPT }

@Serializable
data class TextMatch(
    val mode: MatchMode = MatchMode.ANY,
    val keywords: List<String> = emptyList(),
    val ignoreCase: Boolean = true,
)

@Serializable
enum class MatchMode { ANY, CONTAINS, EQUALS, STARTS_WITH, REGEX }

/** Minuten seit Mitternacht; darf über Mitternacht gehen (z. B. 22:00–07:00). */
@Serializable
data class TimeWindow(
    val startMinute: Int = 22 * 60,
    val endMinute: Int = 7 * 60,
)

/** Zu einer bestimmten Uhrzeit an ausgewählten Wochentagen (ISO: 1 = Montag … 7 = Sonntag). */
@Serializable
@SerialName("time")
data class TimeTrigger(
    val hour: Int = 7,
    val minute: Int = 0,
    val days: List<Int> = (1..7).toList(),
) : Trigger

@Serializable
@SerialName("charger")
data class ChargerTrigger(val connected: Boolean = true) : Trigger

@Serializable
@SerialName("battery")
data class BatteryTrigger(
    val level: Int = 20,
    val below: Boolean = true,
) : Trigger

// ---------------------------------------------------------------------------
// Aktionen
// ---------------------------------------------------------------------------

@Serializable
sealed interface Action

/** Antwortet direkt auf die auslösende Nachricht (SMS oder Messenger). */
@Serializable
@SerialName("reply")
data class ReplyAction(val text: String = "") : Action

@Serializable
@SerialName("mark_read")
data class MarkReadAction(val dismiss: Boolean = false) : Action

@Serializable
@SerialName("send_sms")
data class SendSmsAction(val number: String = "", val text: String = "") : Action

@Serializable
@SerialName("notify")
data class NotifyAction(val title: String = "", val text: String = "") : Action

@Serializable
@SerialName("speak")
data class SpeakAction(val text: String = "") : Action

@Serializable
@SerialName("wait")
data class WaitAction(val seconds: Int = 5) : Action

@Serializable
@SerialName("vibrate")
data class VibrateAction(val pattern: VibratePattern = VibratePattern.SHORT) : Action

@Serializable
enum class VibratePattern { SHORT, DOUBLE, LONG, HEARTBEAT }

@Serializable
@SerialName("flashlight")
data class FlashlightAction(val mode: ToggleMode = ToggleMode.TOGGLE) : Action

@Serializable
enum class ToggleMode { ON, OFF, TOGGLE }

@Serializable
@SerialName("volume")
data class VolumeAction(
    val stream: AudioStream = AudioStream.MEDIA,
    val percent: Int = 50,
) : Action

@Serializable
enum class AudioStream { MEDIA, RING, NOTIFICATION, ALARM }

@Serializable
@SerialName("ringer")
data class RingerAction(val mode: RingerMode = RingerMode.VIBRATE) : Action

@Serializable
enum class RingerMode { NORMAL, VIBRATE, SILENT }

@Serializable
@SerialName("open_app")
data class OpenAppAction(val packageName: String = "", val label: String = "") : Action

@Serializable
@SerialName("open_url")
data class OpenUrlAction(val url: String = "https://") : Action

@Serializable
@SerialName("webhook")
data class WebhookAction(
    val url: String = "https://",
    val method: HttpMethod = HttpMethod.POST,
    val body: String = "",
) : Action

@Serializable
enum class HttpMethod { GET, POST }

@Serializable
@SerialName("clipboard")
data class ClipboardAction(val text: String = "") : Action

// ---------------------------------------------------------------------------
// Verlauf & Einstellungen
// ---------------------------------------------------------------------------

@Serializable
data class LogEntry(
    val id: String = newId(),
    val time: Long = System.currentTimeMillis(),
    val automationId: String? = null,
    val automationName: String = "",
    val icon: String = "bolt",
    val color: Int = 0,
    val title: String = "",
    val detail: String = "",
    val success: Boolean = true,
)

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
data class AppSettings(
    val paused: Boolean = false,
    val notifyOnAutoReply: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val animatedBackground: Boolean = true,
    /** Dauerbetrieb: stumme Mitteilung hält ByMation zusätzlich aktiv (für Geräte, die Apps aggressiv beenden). */
    val keepAlive: Boolean = false,
)
