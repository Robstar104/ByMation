package com.bymation.ui

import com.bymation.data.Action
import com.bymation.data.Automation
import com.bymation.data.BatteryTrigger
import com.bymation.data.ChargerTrigger
import com.bymation.data.ClipboardAction
import com.bymation.data.FlashlightAction
import com.bymation.data.MarkReadAction
import com.bymation.data.MatchMode
import com.bymation.data.MessageTrigger
import com.bymation.data.NotifyAction
import com.bymation.data.OpenAppAction
import com.bymation.data.OpenUrlAction
import com.bymation.data.ReplyAction
import com.bymation.data.RingerAction
import com.bymation.data.SendSmsAction
import com.bymation.data.SenderMode
import com.bymation.data.SpeakAction
import com.bymation.data.TimeTrigger
import com.bymation.data.TimeWindow
import com.bymation.data.Trigger
import com.bymation.data.VibrateAction
import com.bymation.data.VolumeAction
import com.bymation.data.WaitAction
import com.bymation.data.WebhookAction
import com.bymation.engine.KnownApps
import com.bymation.engine.label

/** Menschenlesbare Beschreibungen für Listen und Karten. */
object Describe {

    private val dayShort = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")

    fun time(hour: Int, minute: Int) = "%02d:%02d".format(hour, minute)

    fun minuteOfDay(value: Int) = time(value / 60, value % 60)

    fun window(window: TimeWindow) = "${minuteOfDay(window.startMinute)}–${minuteOfDay(window.endMinute)}"

    fun days(days: List<Int>): String {
        val set = days.toSet()
        return when {
            set.size == 7 -> "Täglich"
            set == setOf(1, 2, 3, 4, 5) -> "Werktags"
            set == setOf(6, 7) -> "Am Wochenende"
            set.isEmpty() -> "Nie"
            else -> set.sorted().joinToString(", ") { dayShort[it - 1] }
        }
    }

    fun sources(trigger: MessageTrigger, appLabel: (String) -> String = { KnownApps.byPackage[it]?.label ?: it }): String {
        val parts = buildList {
            if (trigger.sms) add("SMS")
            if (trigger.anyApp) add("alle Apps") else trigger.apps.forEach { add(appLabel(it)) }
        }
        return when {
            parts.isEmpty() -> "Keine Quelle"
            parts.size <= 3 -> parts.joinToString(", ")
            else -> parts.take(2).joinToString(", ") + " +${parts.size - 2}"
        }
    }

    fun quoted(list: List<String>): String {
        val items = list.filter { it.isNotBlank() }
        val shown = items.take(2).joinToString(" oder ") { "„$it“" }
        return if (items.size > 2) "$shown …" else shown
    }

    /** Kurzer Satz, wann die Automation reagiert. */
    fun triggerTitle(trigger: Trigger): String = when (trigger) {
        is MessageTrigger -> {
            val keywords = trigger.match.keywords.filter { it.isNotBlank() }
            when {
                trigger.match.mode == MatchMode.ANY || keywords.isEmpty() -> "Bei jeder Nachricht"
                trigger.match.mode == MatchMode.CONTAINS -> "Wenn Nachricht ${quoted(keywords)} enthält"
                trigger.match.mode == MatchMode.EQUALS -> "Wenn Nachricht genau ${quoted(keywords)} ist"
                trigger.match.mode == MatchMode.STARTS_WITH -> "Wenn Nachricht mit ${quoted(keywords)} beginnt"
                else -> "Wenn Nachricht zum Muster passt"
            }
        }
        is TimeTrigger -> "${days(trigger.days)} um ${time(trigger.hour, trigger.minute)}"
        is ChargerTrigger -> if (trigger.connected) "Wenn das Ladegerät verbunden wird" else "Wenn das Ladegerät getrennt wird"
        is BatteryTrigger -> if (trigger.below) "Wenn der Akku unter ${trigger.level} % fällt" else "Wenn der Akku ${trigger.level} % erreicht"
    }

    /** Zusatzinfos (Quelle, Absender, Zeitraum). */
    fun triggerDetail(trigger: Trigger, appLabel: (String) -> String = { KnownApps.byPackage[it]?.label ?: it }): String? = when (trigger) {
        is MessageTrigger -> buildList {
            add(sources(trigger, appLabel))
            val senders = trigger.sender.entries.filter { it.isNotBlank() }
            when {
                trigger.sender.mode == SenderMode.ONLY && senders.isNotEmpty() -> add("nur ${senders.take(2).joinToString()}${if (senders.size > 2) " …" else ""}")
                trigger.sender.mode == SenderMode.EXCEPT && senders.isNotEmpty() -> add("außer ${senders.take(2).joinToString()}${if (senders.size > 2) " …" else ""}")
                else -> add("alle Absender")
            }
            trigger.window?.let { add(window(it)) }
        }.joinToString(" · ")
        else -> null
    }

    fun actionDetail(action: Action): String = when (action) {
        is ReplyAction -> action.text.ifBlank { "Kein Text" }.let { "„$it“" }
        is MarkReadAction -> if (action.dismiss) "und Mitteilung entfernen" else ""
        is SendSmsAction -> "an ${action.number.ifBlank { "?" }}"
        is NotifyAction -> action.title.ifBlank { action.text }
        is SpeakAction -> "„${action.text}“"
        is WaitAction -> "${action.seconds} Sekunden"
        is VibrateAction -> action.pattern.label()
        is FlashlightAction -> action.mode.label()
        is VolumeAction -> "${action.stream.label()} ${action.percent} %"
        is RingerAction -> action.mode.label()
        is OpenAppAction -> action.label.ifBlank { "Keine App gewählt" }
        is OpenUrlAction -> action.url
        is WebhookAction -> "${action.method} ${action.url}"
        is ClipboardAction -> "„${action.text}“"
    }

    fun actionsSummary(automation: Automation): String {
        val first = automation.actions.firstOrNull() ?: return "Keine Aktionen"
        val detail = actionDetail(first)
        val head = if (detail.isBlank()) first.label() else "${first.label()}: $detail"
        val more = automation.actions.size - 1
        return if (more > 0) "$head  +$more" else head
    }

    fun suggestName(automation: Automation): String {
        val trigger = automation.trigger
        val first = automation.actions.firstOrNull()
        return when {
            trigger is MessageTrigger && first is ReplyAction -> "Auto-Antwort"
            trigger is MessageTrigger -> "Bei Nachricht"
            trigger is TimeTrigger -> "Um ${time(trigger.hour, trigger.minute)}"
            trigger is ChargerTrigger -> if (trigger.connected) "Beim Laden" else "Ladegerät getrennt"
            trigger is BatteryTrigger -> "Akku ${trigger.level} %"
            first != null -> first.label()
            else -> "Neuer Kurzbefehl"
        }
    }
}
