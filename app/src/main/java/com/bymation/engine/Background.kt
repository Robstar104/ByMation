package com.bymation.engine

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.bymation.ByMationApp
import com.bymation.data.AppSettings
import com.bymation.data.Automation
import com.bymation.data.BatteryTrigger
import com.bymation.data.ChargerTrigger
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Was im Hintergrund nötig ist – abgeleitet aus den eingeschalteten Automationen.
 *
 * Grundsatz: Nichts läuft auf Vorrat und nichts fragt ständig nach. SMS, Mitteilungen und Wecker
 * weckt Android selbst. ByMation registriert nur, was eine eingeschaltete Automation wirklich braucht.
 */
data class BackgroundPlan(
    /** Ladegerät verbunden/getrennt beobachten. */
    val watchCharger: Boolean = false,
    /** Akkustand beobachten. */
    val watchBattery: Boolean = false,
    /** Dauerbetrieb-Dienst mit stummer Mitteilung. */
    val keepAliveService: Boolean = false,
    /** Selbstprüfung alle paar Stunden. */
    val watchdog: Boolean = false,
) {
    companion object {
        fun compute(automations: List<Automation>, settings: AppSettings, listenerEnabled: Boolean): BackgroundPlan {
            if (settings.paused) return BackgroundPlan()
            val active = automations.filter { it.enabled && it.trigger != null }
            if (active.isEmpty()) return BackgroundPlan()
            val charger = active.any { it.trigger is ChargerTrigger }
            val battery = active.any { it.trigger is BatteryTrigger }
            // Ist der Mitteilungszugriff an, hält Android den Prozess ohnehin am Leben – dann reichen
            // leichte, dynamische Empfänger. Ohne ihn brauchen Ladegerät & Akku den Dauerbetrieb.
            val keepAlive = settings.keepAlive || ((charger || battery) && !listenerEnabled)
            return BackgroundPlan(
                watchCharger = charger,
                watchBattery = battery,
                keepAliveService = keepAlive,
                watchdog = true,
            )
        }
    }
}

/**
 * Ladegerät- und Akku-Ereignisse. Android verschickt sie nur an laufende Apps, deshalb werden die
 * Empfänger dynamisch registriert – und nur, solange eine Automation sie braucht.
 */
class PowerEvents(private val context: Context, private val engine: () -> AutomationEngine) {

    private var chargerRegistered = false
    private var batteryRegistered = false

    @Volatile
    private var lastLevel: Int? = null

    private val chargerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> engine().onCharger(true)
                Intent.ACTION_POWER_DISCONNECTED -> engine().onCharger(false)
            }
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val percent = batteryPercent(intent) ?: return
            val previous = lastLevel
            // Das System meldet auch Spannungs- und Temperaturänderungen – die interessieren nicht.
            if (percent == previous) return
            lastLevel = percent
            if (previous != null) engine().onBatteryLevel(previous, percent)
        }
    }

    val isWatchingCharger: Boolean get() = chargerRegistered
    val isWatchingBattery: Boolean get() = batteryRegistered

    @Synchronized
    fun sync(plan: BackgroundPlan) {
        if (plan.watchCharger != chargerRegistered) {
            if (plan.watchCharger) {
                register(chargerReceiver, IntentFilter().apply {
                    addAction(Intent.ACTION_POWER_CONNECTED)
                    addAction(Intent.ACTION_POWER_DISCONNECTED)
                })
            } else {
                runCatching { context.unregisterReceiver(chargerReceiver) }
            }
            chargerRegistered = plan.watchCharger
        }
        if (plan.watchBattery != batteryRegistered) {
            if (plan.watchBattery) {
                lastLevel = null
                register(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            } else {
                runCatching { context.unregisterReceiver(batteryReceiver) }
                lastLevel = null
            }
            batteryRegistered = plan.watchBattery
        }
    }

    private fun register(receiver: BroadcastReceiver, filter: IntentFilter) {
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    companion object {
        fun batteryPercent(intent: Intent): Int? {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level < 0 || scale <= 0) return null
            return level * 100 / scale
        }
    }
}

/** Was der Nutzer einmal einstellen sollte, damit Android ByMation dauerhaft laufen lässt. */
data class BackgroundStatus(
    /** Akku-Optimierung aus („Nicht eingeschränkt“). */
    val batteryUnrestricted: Boolean,
    /** Gibt es auf diesem Gerät das automatische Pausieren ungenutzter Apps (Android 11+)? */
    val hibernationApplies: Boolean,
    /** „App-Aktivität pausieren, wenn sie nicht verwendet wird“ ist aus. */
    val hibernationExempt: Boolean,
    val listenerEnabled: Boolean,
    val listenerConnected: Boolean,
    /** Prozess läuft erst seit Sekunden – Android ist womöglich noch beim Verbinden. */
    val listenerPending: Boolean = false,
    /** Hersteller-Einstellung (Autostart & Co.), falls das Gerät eine hat. */
    val oem: OemSettings.Target?,
    /** Hersteller, der Apps im Hintergrund bekanntermaßen aggressiv beendet. */
    val aggressiveDevice: Boolean,
    val manufacturer: String,
    val lastCheck: Long?,
) {
    val hibernationOk: Boolean get() = !hibernationApplies || hibernationExempt
    val listenerOk: Boolean get() = !listenerEnabled || listenerConnected || listenerPending

    /** Offene Pflicht-Schritte. Die Hersteller-Einstellung lässt sich nicht auslesen und zählt nicht mit. */
    val openSteps: Int get() = listOf(batteryUnrestricted, hibernationOk, listenerOk).count { !it }
    val ready: Boolean get() = openSteps == 0
}

object Background {

    private const val PREFS = "background"
    private const val KEY_LAST_CHECK = "last_check"
    private const val KEY_PROMPT_SHOWN = "prompt_shown"
    const val LISTENER_GRACE_MS = 10_000L

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun plan(app: ByMationApp): BackgroundPlan =
        BackgroundPlan.compute(app.automations.all, app.settings.value, Permissions.listenerEnabled(app))

    /** Hintergrund an den aktuellen Stand anpassen: Empfänger, Dauerbetrieb, Selbstprüfung. */
    fun sync(app: ByMationApp) {
        val plan = plan(app)
        app.powerEvents.sync(plan)
        EngineService.sync(app, plan.keepAliveService)
        WatchdogJob.sync(app, plan.watchdog)
    }

    fun status(context: Context): BackgroundStatus {
        val power = context.getSystemService(PowerManager::class.java)
        val hibernationApplies = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val lastCheck = prefs(context).getLong(KEY_LAST_CHECK, 0L).takeIf { it > 0 }
        val processAge = SystemClock.uptimeMillis() - Process.getStartUptimeMillis()
        return BackgroundStatus(
            batteryUnrestricted = power?.isIgnoringBatteryOptimizations(context.packageName) == true,
            hibernationApplies = hibernationApplies,
            hibernationExempt = hibernationApplies && isHibernationExempt(context),
            listenerEnabled = Permissions.listenerEnabled(context),
            listenerConnected = MessageListenerService.connected.value,
            listenerPending = processAge in 0 until LISTENER_GRACE_MS,
            oem = OemSettings.find(context),
            aggressiveDevice = OemSettings.isAggressive(Build.MANUFACTURER, Build.BRAND),
            manufacturer = OemSettings.displayName(Build.MANUFACTURER),
            lastCheck = lastCheck,
        )
    }

    private fun isHibernationExempt(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { context.packageManager.isAutoRevokeWhitelisted }.getOrDefault(false)
        } else {
            true
        }

    /** Öffnet die Seite mit „App-Aktivität pausieren, wenn sie nicht verwendet wird“. */
    fun hibernationIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Intent.ACTION_AUTO_REVOKE_PERMISSIONS, Uri.fromParts("package", context.packageName, null))
        } else {
            Permissions.appDetailsIntent(context)
        }

    fun recordCheck(context: Context, time: Long = System.currentTimeMillis()) {
        prefs(context).edit { putLong(KEY_LAST_CHECK, time) }
    }

    /** Den Einrichtungs-Hinweis nach dem ersten Speichern nur einmal zeigen. */
    fun consumeSetupPrompt(context: Context): Boolean {
        val prefs = prefs(context)
        if (prefs.getBoolean(KEY_PROMPT_SHOWN, false)) return false
        prefs.edit { putBoolean(KEY_PROMPT_SHOWN, true) }
        return true
    }
}

/**
 * Selbstprüfung alle ~6 Stunden. Android bündelt den Lauf mit anderen Aufgaben, er dauert
 * Millisekunden: Wecker neu planen, Dauerbetrieb prüfen und einen hängenden
 * Mitteilungszugriff neu verbinden.
 */
class WatchdogJob : JobService() {

    private val handler = Handler(Looper.getMainLooper())

    override fun onStartJob(params: JobParameters): Boolean {
        val app = application as ByMationApp
        app.resync()
        Background.recordCheck(app)
        if (!Permissions.listenerEnabled(app) || MessageListenerService.connected.value) return false

        // Zugriff ist erlaubt, aber nicht verbunden: erst sanft, dann mit Nachdruck neu verbinden.
        MessageListenerService.requestRebind(app)
        handler.postDelayed({
            if (!MessageListenerService.connected.value) MessageListenerService.forceRebind(app)
            jobFinished(params, false)
        }, REBIND_GRACE_MS)
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        handler.removeCallbacksAndMessages(null)
        return false
    }

    companion object {
        const val JOB_ID = 7301
        val INTERVAL_MS = TimeUnit.HOURS.toMillis(6)
        private val FLEX_MS = TimeUnit.HOURS.toMillis(2)
        private const val REBIND_GRACE_MS = 20_000L

        fun sync(context: Context, enabled: Boolean) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            val pending = scheduler.getPendingJob(JOB_ID)
            if (!enabled) {
                if (pending != null) scheduler.cancel(JOB_ID)
                return
            }
            if (pending != null && pending.intervalMillis == INTERVAL_MS) return
            val job = JobInfo.Builder(JOB_ID, ComponentName(context, WatchdogJob::class.java))
                .setPeriodic(INTERVAL_MS, FLEX_MS)
                .setPersisted(true)
                .build()
            try {
                scheduler.schedule(job)
            } catch (e: Exception) {
                Log.w("ByMation", "Selbstprüfung konnte nicht geplant werden", e)
            }
        }
    }
}

/**
 * Viele Hersteller haben eigene Energiesparer, die Apps trotz Android-Ausnahme beenden oder
 * deren Start nach einem Neustart blockieren. Hier stehen die bekannten Einstellungsseiten.
 */
object OemSettings {

    data class Target(
        val title: String,
        val hint: String,
        val intent: Intent,
    )

    private data class Candidate(val brands: Set<String>, val title: String, val hint: String, val components: List<ComponentName>)

    private fun c(pkg: String, cls: String) = ComponentName(pkg, cls)

    private val candidates = listOf(
        Candidate(
            setOf("xiaomi", "redmi", "poco"),
            "Autostart erlauben",
            "Schalte „Autostart“ für ByMation ein. Sonst startet MIUI/HyperOS die App nach einem Neustart nicht.",
            listOf(c("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
        ),
        Candidate(
            setOf("huawei"),
            "App-Start: Manuell verwalten",
            "Stelle ByMation auf „Manuell verwalten“ und aktiviere alle drei Schalter.",
            listOf(
                c("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                c("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"),
                c("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
            ),
        ),
        Candidate(
            setOf("honor"),
            "App-Start: Manuell verwalten",
            "Stelle ByMation auf „Manuell verwalten“ und aktiviere alle drei Schalter.",
            listOf(
                c("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                c("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            ),
        ),
        Candidate(
            setOf("oppo", "realme", "oneplus"),
            "Automatischen Start erlauben",
            "Erlaube ByMation den automatischen Start und den Start durch andere Apps.",
            listOf(
                c("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                c("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
                c("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
                c("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
            ),
        ),
        Candidate(
            setOf("vivo", "iqoo"),
            "Hintergrundaktivität erlauben",
            "Erlaube ByMation den Autostart und hohen Akkuverbrauch im Hintergrund.",
            listOf(
                c("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                c("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
                c("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
            ),
        ),
        Candidate(
            setOf("samsung"),
            "Nie schlafende Apps",
            "Akku → Hintergrundnutzungslimits → „Nie schlafende Apps“ → ByMation hinzufügen.",
            listOf(
                c("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
                c("com.samsung.android.sm", "com.samsung.android.sm.battery.ui.BatteryActivity"),
                c("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
            ),
        ),
        Candidate(
            setOf("asus"),
            "Autostart erlauben",
            "Erlaube ByMation im Mobile Manager den automatischen Start.",
            listOf(
                c("com.asus.mobilemanager", "com.asus.mobilemanager.autostart.AutoStartActivity"),
                c("com.asus.mobilemanager", "com.asus.mobilemanager.entry.FunctionActivity"),
            ),
        ),
        Candidate(
            setOf("letv", "leeco"),
            "Autostart erlauben",
            "Erlaube ByMation den automatischen Start.",
            listOf(c("com.letv.android.letvsafe", "com.letv.android.letvsafe.AutobootManageActivity")),
        ),
    )

    /** Hersteller laut dontkillmyapp.com, die Hintergrund-Apps besonders gern beenden. */
    private val aggressive = setOf(
        "xiaomi", "redmi", "poco", "huawei", "honor", "oppo", "realme", "oneplus", "vivo", "iqoo",
        "samsung", "meizu", "asus", "wiko", "lenovo", "letv", "leeco", "tecno", "infinix", "itel",
        "blackview", "unihertz", "sony", "nokia",
    )

    private fun normalize(value: String?): String = value.orEmpty().trim().lowercase(Locale.ROOT)

    fun isAggressive(manufacturer: String?, brand: String? = null): Boolean =
        normalize(manufacturer) in aggressive || normalize(brand) in aggressive

    fun displayName(manufacturer: String?): String =
        manufacturer.orEmpty().trim().replaceFirstChar { it.titlecase(Locale.ROOT) }

    /** Einstellungsseiten für einen Hersteller, ohne zu prüfen, ob sie installiert sind. */
    fun candidatesFor(manufacturer: String?, brand: String? = null): List<ComponentName> {
        val keys = setOf(normalize(manufacturer), normalize(brand))
        return candidates.filter { candidate -> candidate.brands.any { it in keys } }.flatMap { it.components }
    }

    /** Erste Einstellungsseite des Herstellers, die es auf diesem Gerät wirklich gibt. */
    fun find(context: Context, manufacturer: String? = Build.MANUFACTURER, brand: String? = Build.BRAND): Target? {
        val keys = setOf(normalize(manufacturer), normalize(brand))
        val pm = context.packageManager
        for (candidate in candidates.filter { c -> c.brands.any { it in keys } }) {
            for (component in candidate.components) {
                val intent = Intent().setComponent(component)
                val info = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.resolveActivity(intent, 0)
                    }
                }.getOrNull()
                if (info?.activityInfo?.exported == true) return Target(candidate.title, candidate.hint, intent)
            }
        }
        return null
    }
}
