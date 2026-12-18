package com.bymation.engine

import com.bymation.data.MatchMode
import com.bymation.data.MessageTrigger
import com.bymation.data.SenderFilter
import com.bymation.data.SenderMode
import com.bymation.data.TextMatch
import com.bymation.data.TimeWindow

enum class MessageChannel { SMS, APP }

/** Eine eingehende Nachricht, egal ob per SMS oder aus einer Messenger-App. */
data class IncomingMessage(
    val channel: MessageChannel,
    /** Paketname der App (bei SMS null). */
    val packageName: String?,
    /** Anzeigename der Quelle, z. B. "SMS" oder "WhatsApp". */
    val appName: String,
    /** Anzeigename des Absenders (Kontaktname oder Nummer). */
    val sender: String,
    /** Telefonnummer bei SMS. */
    val address: String? = null,
    val text: String,
    val isGroup: Boolean = false,
    /** Eindeutiger Schlüssel für den Chat – Grundlage für die Pause pro Kontakt. */
    val conversationKey: String = "${packageName ?: "sms"}:${address ?: sender}",
    val time: Long = System.currentTimeMillis(),
)

/** Reine Logik ohne Android-Abhängigkeit – vollständig unit-getestet. */
object MessageMatcher {

    fun matches(trigger: MessageTrigger, message: IncomingMessage, minuteOfDay: Int): Boolean =
        sourceMatches(trigger, message) &&
            (trigger.includeGroups || !message.isGroup) &&
            senderMatches(trigger.sender, message) &&
            textMatches(trigger.match, message.text) &&
            inWindow(trigger.window, minuteOfDay)

    fun sourceMatches(trigger: MessageTrigger, message: IncomingMessage): Boolean = when (message.channel) {
        MessageChannel.SMS -> trigger.sms
        MessageChannel.APP -> trigger.anyApp || message.packageName in trigger.apps
    }

    fun wantsApp(trigger: MessageTrigger, packageName: String): Boolean =
        trigger.anyApp || packageName in trigger.apps

    fun senderMatches(filter: SenderFilter, message: IncomingMessage): Boolean {
        val entries = filter.entries.map { it.trim() }.filter { it.isNotEmpty() }
        if (filter.mode == SenderMode.ALL || entries.isEmpty()) return true
        val hit = entries.any { entry -> senderEntryMatches(entry, message) }
        return if (filter.mode == SenderMode.ONLY) hit else !hit
    }

    private fun senderEntryMatches(entry: String, message: IncomingMessage): Boolean {
        val entryDigits = entry.filter { it.isDigit() }
        val looksLikeNumber = entryDigits.length >= 5 && entry.all { it.isDigit() || it in "+-/() " }
        if (looksLikeNumber) {
            val candidates = listOfNotNull(message.address, message.sender)
            return candidates.any { candidate ->
                val digits = candidate.filter { it.isDigit() }
                digits.length >= 5 && phoneSuffix(digits) == phoneSuffix(entryDigits)
            }
        }
        return message.sender.contains(entry, ignoreCase = true) ||
            (message.address?.contains(entry, ignoreCase = true) == true)
    }

    /** Vergleicht nur die letzten Ziffern, damit "+49 151…" und "0151…" übereinstimmen. */
    private fun phoneSuffix(digits: String): String = digits.takeLast(9)

    fun textMatches(match: TextMatch, text: String): Boolean {
        if (match.mode == MatchMode.ANY) return true
        val keywords = match.keywords.map { it.trim() }.filter { it.isNotEmpty() }
        if (keywords.isEmpty()) return true
        val ignoreCase = match.ignoreCase
        val body = text.trim()
        return keywords.any { keyword ->
            when (match.mode) {
                MatchMode.ANY -> true
                MatchMode.CONTAINS -> body.contains(keyword, ignoreCase)
                MatchMode.EQUALS -> normalize(body).equals(normalize(keyword), ignoreCase)
                MatchMode.STARTS_WITH -> body.startsWith(keyword, ignoreCase)
                MatchMode.REGEX -> runCatching {
                    val options = if (ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet()
                    Regex(keyword, options).containsMatchIn(body)
                }.getOrDefault(false)
            }
        }
    }

    /** "Hallo!" soll für "ist genau" auch "hallo" treffen: Satzzeichen am Ende ignorieren. */
    private fun normalize(value: String): String =
        value.trim().trimEnd('!', '?', '.', ',', ';', ':', ' ').replace(Regex("\\s+"), " ")

    fun inWindow(window: TimeWindow?, minuteOfDay: Int): Boolean {
        window ?: return true
        val start = window.startMinute
        val end = window.endMinute
        return when {
            start == end -> true
            start < end -> minuteOfDay in start until end
            else -> minuteOfDay >= start || minuteOfDay < end
        }
    }

    fun isValidRegex(pattern: String): Boolean = runCatching { Regex(pattern) }.isSuccess
}
