package com.bymation

import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.bymation.data.AppSettings
import com.bymation.data.Automation
import com.bymation.data.BatteryTrigger
import com.bymation.data.ChargerTrigger
import com.bymation.data.MessageTrigger
import com.bymation.data.NotifyAction
import com.bymation.data.ReplyAction
import com.bymation.engine.Background
import com.bymation.engine.BackgroundPlan
import com.bymation.engine.EngineService
import com.bymation.engine.MessageListenerService
import com.bymation.engine.OemSettings
import com.bymation.engine.WatchdogJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNotificationListenerService
import java.util.concurrent.TimeUnit

/** Hintergrundbetrieb: nur das Nötigste läuft, und es repariert sich selbst. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackgroundTest {

    private val app: ByMationApp get() = ApplicationProvider.getApplicationContext()

    private fun automation(id: String, trigger: com.bymation.data.Trigger?, enabled: Boolean = true) = Automation(
        id = id,
        name = id,
        trigger = trigger,
        enabled = enabled,
        actions = listOf(NotifyAction("Test", "Test")),
    )

    private val reply = automation("reply", MessageTrigger(sms = true)).copy(actions = listOf(ReplyAction("Bin unterwegs")))
    private val charger = automation("charger", ChargerTrigger(connected = true))
    private val battery = automation("battery", BatteryTrigger(level = 20, below = true))
    private val shortcut = automation("shortcut", null)

    private fun enableListener() {
        Settings.Secure.putString(
            app.contentResolver,
            "enabled_notification_listeners",
            ComponentName(app, MessageListenerService::class.java).flattenToString(),
        )
    }

    private fun runCount(id: String) = app.automations.all.first { it.id == id }.runCount

    private fun awaitRunCount(id: String, expected: Int) {
        val deadline = System.currentTimeMillis() + 3_000
        while (runCount(id) < expected && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        Thread.sleep(150)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(expected, runCount(id))
    }

    private fun batteryIntent(percent: Int) = Intent(Intent.ACTION_BATTERY_CHANGED)
        .putExtra(BatteryManager.EXTRA_LEVEL, percent)
        .putExtra(BatteryManager.EXTRA_SCALE, 100)

    // ---------------------------------------------------------------------
    // Plan: nichts läuft auf Vorrat
    // ---------------------------------------------------------------------

    @Test
    fun withoutActiveAutomationsNothingRuns() {
        val plan = BackgroundPlan.compute(listOf(shortcut, charger.copy(enabled = false)), AppSettings(), listenerEnabled = false)
        assertEquals(BackgroundPlan(), plan)
    }

    @Test
    fun pausedStopsEverythingEvenWithExtraProtection() {
        val plan = BackgroundPlan.compute(listOf(reply, charger), AppSettings(paused = true, keepAlive = true), listenerEnabled = false)
        assertEquals(BackgroundPlan(), plan)
    }

    @Test
    fun messageRepliesNeedNoServiceAndNoReceivers() {
        val plan = BackgroundPlan.compute(listOf(reply), AppSettings(), listenerEnabled = true)
        assertFalse(plan.watchCharger)
        assertFalse(plan.watchBattery)
        assertFalse(plan.keepAliveService)
        assertTrue(plan.watchdog)
    }

    @Test
    fun chargerUsesLightReceiversWhenNotificationAccessKeepsProcessAlive() {
        val plan = BackgroundPlan.compute(listOf(charger), AppSettings(), listenerEnabled = true)
        assertTrue(plan.watchCharger)
        assertFalse(plan.watchBattery)
        assertFalse(plan.keepAliveService)
    }

    @Test
    fun batteryWithoutNotificationAccessNeedsKeepAliveService() {
        val plan = BackgroundPlan.compute(listOf(battery), AppSettings(), listenerEnabled = false)
        assertTrue(plan.watchBattery)
        assertTrue(plan.keepAliveService)
    }

    @Test
    fun extraProtectionOnlyRunsWhileSomethingIsActive() {
        assertTrue(BackgroundPlan.compute(listOf(reply), AppSettings(keepAlive = true), true).keepAliveService)
        assertFalse(BackgroundPlan.compute(listOf(shortcut), AppSettings(keepAlive = true), true).keepAliveService)
    }

    // ---------------------------------------------------------------------
    // Echte Abläufe in der App
    // ---------------------------------------------------------------------

    @Test
    fun chargerEventRunsAutomationWithoutOpeningTheApp() {
        enableListener()
        app.automations.upsert(charger)
        assertTrue(app.powerEvents.isWatchingCharger)
        assertFalse(app.powerEvents.isWatchingBattery)

        app.sendBroadcast(Intent(Intent.ACTION_POWER_CONNECTED))
        awaitRunCount("charger", 1)

        // Getrennt löst die "verbunden"-Automation nicht aus.
        app.sendBroadcast(Intent(Intent.ACTION_POWER_DISCONNECTED))
        awaitRunCount("charger", 1)
    }

    @Test
    fun batteryReceiverReactsOnlyToRealLevelChanges() {
        enableListener()
        app.automations.upsert(battery)
        assertTrue(app.powerEvents.isWatchingBattery)

        app.sendBroadcast(batteryIntent(21))
        app.sendBroadcast(batteryIntent(21)) // nur Temperatur/Spannung geändert
        app.sendBroadcast(batteryIntent(19)) // fällt unter 20 %
        awaitRunCount("battery", 1)
        app.sendBroadcast(batteryIntent(18)) // bleibt darunter – kein zweites Mal
        awaitRunCount("battery", 1)
    }

    @Test
    fun receiversAreRemovedWhenNoLongerNeeded() {
        enableListener()
        app.automations.upsert(charger)
        app.automations.upsert(battery)
        assertTrue(app.powerEvents.isWatchingCharger && app.powerEvents.isWatchingBattery)

        app.automations.setEnabled("battery", false)
        app.automations.setEnabled("charger", false)
        assertFalse(app.powerEvents.isWatchingCharger)
        assertFalse(app.powerEvents.isWatchingBattery)
    }

    @Test
    fun keepAliveServiceStartsOnlyWhenRequired() {
        enableListener()
        app.automations.upsert(charger)
        assertNull("Mit Mitteilungszugriff braucht Laden keinen Dienst", shadowOf(app).nextStartedService)

        app.settings.update { it.copy(keepAlive = true) }
        val started = shadowOf(app).nextStartedService
        assertNotNull(started)
        assertEquals(EngineService::class.java.name, started.component?.className)
    }

    @Test
    fun watchdogIsScheduledPersistentlyAndCancelledWhenIdle() {
        val scheduler = app.getSystemService(JobScheduler::class.java)
        assertNull(scheduler.getPendingJob(WatchdogJob.JOB_ID))

        app.automations.upsert(reply)
        val job = requireNotNull(scheduler.getPendingJob(WatchdogJob.JOB_ID))
        assertTrue(job.isPeriodic)
        assertTrue("Überlebt Neustarts", job.isPersisted)
        assertEquals(TimeUnit.HOURS.toMillis(6), job.intervalMillis)

        app.settings.update { it.copy(paused = true) }
        assertNull(scheduler.getPendingJob(WatchdogJob.JOB_ID))
    }

    @Test
    fun listenerTracksConnectionAndAsksForRebindWhenDropped() {
        enableListener()
        val service = Robolectric.buildService(MessageListenerService::class.java).create().get()
        service.onListenerConnected()
        assertTrue(MessageListenerService.connected.value)

        val before = ShadowNotificationListenerService.getRebindRequestCount()
        service.onListenerDisconnected()
        assertFalse(MessageListenerService.connected.value)
        assertEquals(before + 1, ShadowNotificationListenerService.getRebindRequestCount())
    }

    @Test
    fun forceRebindNeverLeavesTheListenerDisabled() {
        enableListener()
        MessageListenerService.forceRebind(app)
        val state = app.packageManager.getComponentEnabledSetting(ComponentName(app, MessageListenerService::class.java))
        assertTrue(state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
    }

    @Test
    fun statusCountsOpenSteps() {
        val power = app.getSystemService(PowerManager::class.java)
        shadowOf(power).setIgnoringBatteryOptimizations(app.packageName, false)
        val before = Background.status(app)
        assertFalse(before.batteryUnrestricted)
        assertTrue(before.openSteps >= 1)

        shadowOf(power).setIgnoringBatteryOptimizations(app.packageName, true)
        val after = Background.status(app)
        assertTrue(after.batteryUnrestricted)
        assertEquals(before.openSteps - 1, after.openSteps)
    }

    @Test
    fun setupPromptIsShownOnlyOnce() {
        assertTrue(Background.consumeSetupPrompt(app))
        assertFalse(Background.consumeSetupPrompt(app))
    }

    // ---------------------------------------------------------------------
    // Hersteller
    // ---------------------------------------------------------------------

    @Test
    fun knowsAggressiveManufacturers() {
        assertTrue(OemSettings.isAggressive("Xiaomi"))
        assertTrue(OemSettings.isAggressive("unknown", brand = "POCO"))
        assertTrue(OemSettings.isAggressive("samsung"))
        assertFalse(OemSettings.isAggressive("Google", brand = "google"))
        assertTrue(OemSettings.candidatesFor("HUAWEI").isNotEmpty())
        assertTrue(OemSettings.candidatesFor("Google").isEmpty())
    }

    @Test
    fun findsInstalledAutostartPage() {
        assertNull(OemSettings.find(app, "Xiaomi", "Xiaomi"))

        val component = ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
        val appInfo = ApplicationInfo().apply { packageName = component.packageName }
        shadowOf(app.packageManager).installPackage(
            PackageInfo().apply {
                packageName = component.packageName
                applicationInfo = appInfo
            },
        )
        shadowOf(app.packageManager).addOrUpdateActivity(
            ActivityInfo().apply {
                packageName = component.packageName
                name = component.className
                applicationInfo = appInfo
                exported = true
            },
        )
        val target = OemSettings.find(app, "Xiaomi", "Redmi")
        assertNotNull(target)
        assertEquals(component, target!!.intent.component)
        assertNull("Andere Hersteller bekommen keine Xiaomi-Seite", OemSettings.find(app, "Google", "google"))
    }
}
