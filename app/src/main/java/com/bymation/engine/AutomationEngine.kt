package com.bymation.engine

import android.content.Context
import com.bymation.data.Automation
import com.bymation.data.AutomationRepository
import com.bymation.data.BatteryTrigger
import com.bymation.data.ChargerTrigger
import com.bymation.data.LogEntry
import com.bymation.data.LogRepository
import com.bymation.data.MessageTrigger
import com.bymation.data.ReplyAction
import com.bymation.data.SendSmsAction
import com.bymation.data.SettingsRepository
import com.bymation.data.TimeTrigger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalTime

data class RunSummary(val success: Boolean, val steps: List<StepResult>)

/**
 * Herzstück der App: nimmt Ereignisse (Nachricht, Uhrzeit, Laden, Akku) entgegen,
 * sucht passende Automationen und führt deren Aktionen aus – ohne Rückfrage.
 */
class AutomationEngine(
    private val context: Context,
    private val automations: AutomationRepository,
    private val log: LogRepository,
    private val settings: SettingsRepository,
    isAppInForeground: () -> Boolean,
) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val guard = ReplyGuard(context)
    private val executor = ActionExecutor(context, guard, isAppInForeground)

    private val _running = MutableStateFlow<Set<String>>(emptySet())
    /** IDs der gerade laufenden Automationen (für Fortschrittsanzeigen). */
    val running: StateFlow<Set<String>> = _running.asStateFlow()

    private val paused get() = settings.value.paused

    // -----------------------------------------------------------------------
    // Nachrichten
    // -----------------------------------------------------------------------

    fun wantsSms(): Boolean = !paused && automations.all.any { a ->
        a.enabled && (a.trigger as? MessageTrigger)?.sms == true
    }

    fun wantsNotificationsFrom(packageName: String): Boolean = !paused && automations.all.any { a ->
        a.enabled && (a.trigger as? MessageTrigger)?.let { MessageMatcher.wantsApp(it, packageName) } == true
    }

    fun onMessage(message: IncomingMessage, channel: ReplyChannel?): Job =
        scope.launch { handleMessage(message, channel) }

    suspend fun handleMessage(message: IncomingMessage, channel: ReplyChannel?) {
        if (paused) return
        if (guard.isEchoOfOwnReply(message.text)) return
        val now = LocalTime.now()
        val minuteOfDay = now.hour * 60 + now.minute
        val matching = automations.all.filter { automation ->
            val trigger = automation.trigger as? MessageTrigger ?: return@filter false
            automation.enabled && MessageMatcher.matches(trigger, message, minuteOfDay)
        }
        for (automation in matching) {
            val trigger = automation.trigger as MessageTrigger
            if (guard.isDuplicate(automation.id, message)) continue
            if (guard.isCoolingDown(automation.id, message.conversationKey, trigger.cooldownMinutes)) continue
            val sendsMessages = automation.actions.any { it is ReplyAction || it is SendSmsAction }
            if (sendsMessages && guard.rateLimitReached()) {
                log.add(
                    LogEntry(
                        automationId = automation.id,
                        automationName = automation.name,
                        icon = automation.icon,
                        color = automation.color,
                        title = "Sicherheitslimit erreicht",
                        detail = "Zu viele automatische Antworten in kurzer Zeit – „${message.sender}“ wurde nicht beantwortet.",
                        success = false,
                    ),
                )
                continue
            }
            guard.markHandled(automation.id, message.conversationKey)
            execute(
                automation,
                RunContext(message = message, replyChannel = channel),
                title = "Nachricht von ${message.sender} · ${message.appName}",
            )
        }
    }

    // -----------------------------------------------------------------------
    // Uhrzeit, Laden, Akku
    // -----------------------------------------------------------------------

    fun onTimeTrigger(id: String, onDone: () -> Unit) {
        scope.launch {
            val automation = automations.get(id)
            val job = if (automation != null && automation.enabled && !paused && automation.trigger is TimeTrigger) {
                val trigger = automation.trigger
                scope.launch {
                    execute(automation, RunContext(), "Uhrzeit %02d:%02d".format(trigger.hour, trigger.minute))
                }
            } else {
                null
            }
            withTimeoutOrNull(8_000) { job?.join() }
            onDone()
        }
    }

    fun onCharger(connected: Boolean) {
        if (paused) return
        automations.all
            .filter { it.enabled && (it.trigger as? ChargerTrigger)?.connected == connected }
            .forEach { automation ->
                scope.launch {
                    execute(automation, RunContext(), if (connected) "Ladegerät verbunden" else "Ladegerät getrennt")
                }
            }
    }

    fun onBatteryLevel(previous: Int, current: Int) {
        if (paused || previous == current) return
        automations.all.filter { it.enabled && it.trigger is BatteryTrigger }.forEach { automation ->
            val trigger = automation.trigger as BatteryTrigger
            val crossed = if (trigger.below) {
                previous > trigger.level && current <= trigger.level
            } else {
                previous < trigger.level && current >= trigger.level
            }
            if (crossed) {
                scope.launch { execute(automation, RunContext(), "Akkustand $current %") }
            }
        }
    }

    // -----------------------------------------------------------------------
    // Manuell
    // -----------------------------------------------------------------------

    /** Startet einen Kurzbefehl (oder testet eine Automation) aus der App heraus. */
    fun runNow(automation: Automation, testMessage: String? = null): Deferred<RunSummary> = scope.async {
        val trigger = automation.trigger
        val run = if (trigger is MessageTrigger) {
            RunContext(
                message = IncomingMessage(
                    channel = MessageChannel.SMS,
                    packageName = null,
                    appName = "Test",
                    sender = "Testkontakt",
                    address = "+49 151 0000000",
                    text = testMessage ?: "Hallo, das ist eine Testnachricht",
                ),
                interactive = true,
                dryRun = true,
            )
        } else {
            RunContext(interactive = true)
        }
        val title = if (automation.isShortcut) "Manuell gestartet" else "Testlauf"
        execute(automation, run, title)
    }

    private suspend fun execute(automation: Automation, run: RunContext, title: String): RunSummary {
        _running.update { it + automation.id }
        try {
            val steps = if (automation.actions.isEmpty()) {
                listOf(StepResult(false, "Keine Aktionen hinterlegt"))
            } else {
                automation.actions.map { action -> executor.execute(action, run) }
            }
            val success = steps.all { it.success }
            automations.markRun(automation.id)
            log.add(
                LogEntry(
                    automationId = automation.id,
                    automationName = automation.name.ifBlank { "Ohne Namen" },
                    icon = automation.icon,
                    color = automation.color,
                    title = title,
                    detail = steps.joinToString("\n") { (if (it.success) "✓ " else "✕ ") + it.summary },
                    success = success,
                ),
            )
            val replied = run.message != null && !run.dryRun &&
                automation.actions.any { it is ReplyAction } && steps.any { it.success }
            if (replied && settings.value.notifyOnAutoReply) {
                Notifications.showAutoReplyInfo(
                    context,
                    automation.name.ifBlank { "Auto-Antwort" },
                    steps.firstOrNull { it.summary.startsWith("Antwort") }?.summary ?: "Automatisch geantwortet",
                )
            }
            return RunSummary(success, steps)
        } finally {
            _running.update { it - automation.id }
        }
    }

    fun resetCooldowns() = guard.clearCooldowns()
}
