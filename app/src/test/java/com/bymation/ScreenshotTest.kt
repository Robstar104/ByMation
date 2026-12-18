package com.bymation

import androidx.compose.ui.test.junit4.createComposeRule
import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.os.PowerManager
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.bymation.data.LogEntry
import com.bymation.data.Templates
import com.bymation.data.ThemeMode
import com.bymation.ui.AppRoot
import com.bymation.ui.Navigator
import com.bymation.ui.Screen
import com.bymation.ui.Tab
import com.bymation.ui.openEditor
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowBuild

/**
 * Rendert die wichtigsten Bildschirme als PNG (build/outputs/roborazzi),
 * um das Liquid-Glass-Design ohne Gerät prüfen zu können.
 * Ausführen: ./gradlew :app:recordRoborazziDebug
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h860dp-xxhdpi")
class ScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val app: ByMationApp get() = ApplicationProvider.getApplicationContext()

    private fun seed(dark: Boolean, withData: Boolean = true) {
        backgroundReady(true)
        app.settings.update { it.copy(theme = if (dark) ThemeMode.DARK else ThemeMode.LIGHT, animatedBackground = false) }
        if (!withData) return
        val wanted = listOf(
            "Bin am Fahren", "Wo bist du?", "Nachtruhe", "Guten Morgen", "Akku schwach",
            "Taschenlampe", "Fokus-Modus", "Bin unterwegs", "Smart-Home Webhook",
        )
        Templates.filter { it.title in wanted }.forEach { template ->
            val automation = template.build()
            app.automations.upsert(if (automation.name == "Nachtruhe") automation.copy(enabled = false) else automation)
        }
        val now = System.currentTimeMillis()
        val reply = app.automations.all.first { it.name == "Bin am Fahren" }
        app.log.add(
            LogEntry(
                time = now - 60 * 60_000,
                automationId = reply.id,
                automationName = reply.name,
                icon = reply.icon,
                color = reply.color,
                title = "Nachricht von Lena · WhatsApp",
                detail = "✓ Antwort an Lena (WhatsApp): „Ich fahre gerade Auto 🚗 und melde mich, sobald ich angekommen bin.“",
            ),
        )
        app.log.add(
            LogEntry(
                time = now - 20 * 60_000,
                automationName = "Wo bist du?",
                icon = "place",
                color = 3,
                title = "Nachricht von Papa · SMS",
                detail = "✓ Antwort an Papa (SMS): „Bin unterwegs – in ca. 10 Minuten da! 🏃“",
            ),
        )
        app.log.add(
            LogEntry(
                time = now - 5 * 60_000,
                automationName = "Taschenlampe",
                icon = "flash",
                color = 4,
                title = "Manuell gestartet",
                detail = "✕ Dieses Gerät hat keine Taschenlampe",
                success = false,
            ),
        )
    }

    /** Hintergrund-Einstellungen wie auf einem fertig eingerichteten Gerät. */
    private fun backgroundReady(ready: Boolean) {
        shadowOf(app.getSystemService(PowerManager::class.java)).setIgnoringBatteryOptimizations(app.packageName, ready)
        shadowOf(app.packageManager).setAutoRevokeWhitelisted(ready)
    }

    /** Simuliert ein Xiaomi-Gerät mit Autostart-Seite. */
    private fun xiaomiDevice() {
        ShadowBuild.setManufacturer("Xiaomi")
        ShadowBuild.setBrand("Redmi")
        val component = ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
        val appInfo = ApplicationInfo().apply { packageName = component.packageName }
        shadowOf(app.packageManager).installPackage(PackageInfo().apply { packageName = component.packageName; applicationInfo = appInfo })
        shadowOf(app.packageManager).addOrUpdateActivity(
            ActivityInfo().apply {
                packageName = component.packageName
                name = component.className
                applicationInfo = appInfo
                exported = true
            },
        )
    }

    private fun show(navigator: Navigator) {
        compose.setContent { AppRoot(app, navigator) }
        compose.waitForIdle()
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun shortcutsDark() {
        seed(dark = true)
        show(Navigator())
        capture("01_kurzbefehle_dunkel")
    }

    @Test
    fun automationsDark() {
        seed(dark = true)
        show(Navigator().apply { tab = Tab.AUTOMATION })
        capture("02_automation_dunkel")
    }

    @Test
    fun automationsEmptyLight() {
        seed(dark = false, withData = false)
        show(Navigator().apply { tab = Tab.AUTOMATION })
        capture("03_automation_leer_hell")
    }

    @Test
    fun editorAutoReplyDark() {
        seed(dark = true)
        val automation = app.automations.all.first { it.name == "Wo bist du?" }
        show(Navigator().apply { openEditor(automation, isNew = false) })
        capture("04_editor_auto_antwort_dunkel")
    }

    @Test
    fun editorAutoReplyLight() {
        seed(dark = false)
        val automation = app.automations.all.first { it.name == "Bin am Fahren" }
        show(Navigator().apply { openEditor(automation, isNew = false) })
        capture("05_editor_auto_antwort_hell")
    }

    @Test
    fun galleryLight() {
        seed(dark = false)
        show(Navigator().apply { tab = Tab.GALLERY })
        capture("06_galerie_hell")
    }

    @Test
    fun logDark() {
        seed(dark = true)
        show(Navigator().apply { tab = Tab.LOG })
        capture("07_verlauf_dunkel")
    }

    @Test
    fun settingsLight() {
        seed(dark = false)
        show(Navigator().apply { push(Screen.Settings) })
        capture("08_einstellungen_hell")
    }

    @Test
    fun triggerSheetDark() {
        seed(dark = true)
        show(Navigator().apply { tab = Tab.AUTOMATION })
        compose.onNodeWithContentDescription("Neue Automation").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        capture("09_neue_automation_dunkel")
    }

    @Test
    fun backgroundChecklistOpenDark() {
        seed(dark = true)
        backgroundReady(false)
        xiaomiDevice()
        show(Navigator().apply { push(Screen.Settings) })
        capture("11_immer_aktiv_offen_dunkel")
    }

    @Test
    fun setupPromptAfterSaveDark() {
        seed(dark = true, withData = false)
        backgroundReady(false)
        val template = Templates.first { it.title == "Lade-Bestätigung" }
        show(Navigator().apply { tab = Tab.AUTOMATION; openEditor(template.build(), isNew = true) })
        compose.onNodeWithText("Fertig").performClick()
        compose.mainClock.advanceTimeBy(1_500)
        capture("12_hinweis_nach_speichern_dunkel")
    }

    @Test
    fun shortcutsLight() {
        seed(dark = false)
        show(Navigator())
        capture("10_kurzbefehle_hell")
    }
}
