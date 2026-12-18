package com.bymation

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.bymation.data.AutomationRepository
import com.bymation.data.LogRepository
import com.bymation.data.SettingsRepository
import com.bymation.engine.AutomationEngine
import com.bymation.engine.Background
import com.bymation.engine.MessageListenerService
import com.bymation.engine.Notifications
import com.bymation.engine.PowerEvents
import com.bymation.engine.Scheduler

class ByMationApp : Application() {

    lateinit var automations: AutomationRepository
        private set
    lateinit var log: LogRepository
        private set
    lateinit var settings: SettingsRepository
        private set
    lateinit var engine: AutomationEngine
        private set
    lateinit var powerEvents: PowerEvents
        private set

    @Volatile
    private var startedActivities = 0
    val isInForeground: Boolean get() = startedActivities > 0

    override fun onCreate() {
        super.onCreate()
        val dir = filesDir
        automations = AutomationRepository(dir) { resync() }
        log = LogRepository(dir)
        settings = SettingsRepository(dir) { resync() }
        engine = AutomationEngine(this, automations, log, settings) { isInForeground }
        powerEvents = PowerEvents(this) { engine }

        Notifications.createChannels(this)
        MessageListenerService.ensureEnabled(this)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) { startedActivities++ }
            override fun onActivityStopped(activity: Activity) { startedActivities = (startedActivities - 1).coerceAtLeast(0) }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
        resync()
    }

    /**
     * Wecker, Empfänger, Dauerbetrieb und Selbstprüfung an den aktuellen Stand anpassen.
     * Läuft bei jedem Prozessstart, nach Neustart/Update und wenn sich Automationen ändern.
     */
    fun resync() {
        if (!::powerEvents.isInitialized) return
        Scheduler.sync(this, automations.all, settings.value.paused)
        Background.sync(this)
    }
}
