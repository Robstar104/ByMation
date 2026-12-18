package com.bymation.engine

import android.content.Context
import androidx.core.content.edit

/**
 * Schutzmechanismen, damit Auto-Antworten nie außer Kontrolle geraten:
 *  - Pause pro Chat (z. B. höchstens eine Antwort alle 5 Minuten)
 *  - Doppelte Ereignisse (SMS + Messenger-Mitteilung derselben Nachricht) werden ignoriert
 *  - Echos der eigenen Antworten lösen keine neue Antwort aus
 *  - Globales Sicherheitslimit gegen Antwort-Schleifen zwischen zwei Bots
 */
class ReplyGuard(context: Context, private val clock: () -> Long = System::currentTimeMillis) {

    private val prefs = context.getSharedPreferences("reply_guard", Context.MODE_PRIVATE)
    private val recentEvents = LinkedHashMap<String, Long>()
    private val recentSent = ArrayDeque<Pair<String, Long>>()
    private val replyTimes = ArrayDeque<Long>()

    /** true, wenn dieselbe Nachricht für diese Automation gerade schon verarbeitet wurde. */
    @Synchronized
    fun isDuplicate(automationId: String, message: IncomingMessage): Boolean {
        val now = clock()
        recentEvents.entries.removeAll { now - it.value > DEDUPE_WINDOW_MS }
        val key = "$automationId|${message.text.trim().lowercase()}"
        if (recentEvents.containsKey(key)) return true
        recentEvents[key] = now
        return false
    }

    @Synchronized
    fun isCoolingDown(automationId: String, conversationKey: String, cooldownMinutes: Int): Boolean {
        if (cooldownMinutes <= 0) return false
        val last = prefs.getLong(cooldownKey(automationId, conversationKey), 0L)
        return clock() - last < cooldownMinutes * 60_000L
    }

    @Synchronized
    fun markHandled(automationId: String, conversationKey: String) {
        prefs.edit { putLong(cooldownKey(automationId, conversationKey), clock()) }
        if (prefs.all.size > 500) prune()
    }

    /** Ist die eingehende Nachricht nur das Echo einer eigenen Auto-Antwort? */
    @Synchronized
    fun isEchoOfOwnReply(text: String): Boolean {
        val now = clock()
        while (recentSent.isNotEmpty() && now - recentSent.first().second > ECHO_WINDOW_MS) recentSent.removeFirst()
        val normalized = text.trim().lowercase()
        return recentSent.any { it.first == normalized }
    }

    @Synchronized
    fun recordSent(text: String) {
        val now = clock()
        recentSent.addLast(text.trim().lowercase() to now)
        replyTimes.addLast(now)
    }

    /** Mehr als [MAX_REPLIES] Antworten in [LIMIT_WINDOW_MS] → Notbremse. */
    @Synchronized
    fun rateLimitReached(): Boolean {
        val now = clock()
        while (replyTimes.isNotEmpty() && now - replyTimes.first() > LIMIT_WINDOW_MS) replyTimes.removeFirst()
        return replyTimes.size >= MAX_REPLIES
    }

    fun clearCooldowns() = prefs.edit { clear() }

    private fun prune() {
        val now = clock()
        prefs.edit {
            prefs.all.forEach { (key, value) ->
                if (value is Long && now - value > 2 * 24 * 60 * 60_000L) remove(key)
            }
        }
    }

    private fun cooldownKey(automationId: String, conversationKey: String) = "$automationId|$conversationKey"

    private companion object {
        const val DEDUPE_WINDOW_MS = 30_000L
        const val ECHO_WINDOW_MS = 3 * 60_000L
        const val LIMIT_WINDOW_MS = 10 * 60_000L
        const val MAX_REPLIES = 30
    }
}
