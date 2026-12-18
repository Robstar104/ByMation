package com.bymation.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bymation.BuildConfig
import com.bymation.data.ThemeMode
import com.bymation.engine.PermissionState
import com.bymation.engine.Permissions
import com.bymation.ui.LocalApp
import com.bymation.ui.LocalNavigator
import com.bymation.ui.components.GlassCard
import com.bymation.ui.components.LargeTitle
import com.bymation.ui.components.LiquidIconButton
import com.bymation.ui.components.LiquidSwitch
import com.bymation.ui.components.ListRow
import com.bymation.ui.components.LocalToasts
import com.bymation.ui.components.SectionLabel
import com.bymation.ui.components.SegmentedControl
import com.bymation.ui.components.Separator
import com.bymation.ui.components.StatusPill
import com.bymation.ui.components.TextButtonSmall
import com.bymation.ui.editor.OptionRow
import com.bymation.ui.theme.ByTheme
import com.bymation.ui.theme.ByType
import com.kyant.shapes.Capsule

/** Berechtigungsstatus, der sich beim Zurückkehren in die App automatisch aktualisiert. */
@Composable
fun rememberPermissionState(): MutableState<PermissionState> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(Permissions.state(context)) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) state.value = Permissions.state(context)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return state
}

private fun Context.open(intent: Intent, fallback: Intent? = null) {
    try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        fallback?.let { runCatching { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    } catch (_: SecurityException) {
        fallback?.let { runCatching { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }
}

@Composable
fun SettingsContent() {
    val app = LocalApp.current
    val toasts = LocalToasts.current
    val context = LocalContext.current
    val colors = ByTheme.colors
    val settings by app.settings.settings.collectAsStateWithLifecycle()
    val permissionState = rememberPermissionState()
    val permissions = permissionState.value

    fun refresh() {
        permissionState.value = Permissions.state(context)
    }

    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        refresh()
        if (result.values.any { !it }) context.open(Permissions.appDetailsIntent(context))
    }
    val singleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refresh()
        if (!granted) context.open(Permissions.appDetailsIntent(context))
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 64.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LargeTitle("Einstellungen", subtitle = "Berechtigungen, Darstellung & mehr")

        GlassCard(Modifier.fillMaxWidth()) {
            OptionRow(
                "Automationen aktiv",
                subtitle = if (settings.paused) "Pausiert – es läuft nichts automatisch" else "Alles läuft automatisch, ohne Rückfrage",
            ) {
                LiquidSwitch(!settings.paused, { active -> app.settings.update { it.copy(paused = !active) } })
            }
        }

        SectionLabel("Berechtigungen")
        GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
            PermissionRow(Icons.Rounded.Sms, 3, "SMS empfangen & senden", "Für Auto-Antworten per SMS", permissions.sms) {
                smsLauncher.launch(Permissions.smsPermissions)
            }
            Separator(inset = 44.dp)
            PermissionRow(Icons.Rounded.Forum, 1, "Zugriff auf Mitteilungen", "Für WhatsApp, Telegram, Signal & Co.", permissions.notificationAccess) {
                context.open(Permissions.notificationAccessIntent(context), Permissions.notificationAccessFallbackIntent())
            }
            Separator(inset = 44.dp)
            PermissionRow(Icons.Rounded.NotificationsActive, 6, "Mitteilungen anzeigen", "Für Hinweise deiner Automationen", permissions.postNotifications) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    singleLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    context.open(Permissions.appNotificationSettingsIntent(context))
                }
            }
            Separator(inset = 44.dp)
            PermissionRow(Icons.Rounded.Alarm, 4, "Wecker & Erinnerungen", "Uhrzeit-Automationen minutengenau", permissions.exactAlarms) {
                context.open(Permissions.exactAlarmIntent(context), Permissions.appDetailsIntent(context))
            }
            Separator(inset = 44.dp)
            PermissionRow(
                Icons.Rounded.BatteryChargingFull, 2, "Akku nicht einschränken",
                "Empfohlen, damit Antworten zuverlässig rausgehen", permissions.batteryUnrestricted,
            ) {
                context.open(Permissions.batteryIntent(context), Permissions.appDetailsIntent(context))
            }
            Separator(inset = 44.dp)
            PermissionRow(Icons.Rounded.Contacts, 0, "Kontakte (optional)", "Namen statt Nummern bei SMS", permissions.contacts) {
                singleLauncher.launch(Manifest.permission.READ_CONTACTS)
            }
            Separator(inset = 44.dp)
            PermissionRow(
                Icons.Rounded.DoNotDisturbOn, 8, "Bitte nicht stören (optional)",
                "Für den Klingelmodus „Lautlos“", permissions.doNotDisturb,
            ) {
                context.open(Permissions.doNotDisturbIntent(), Permissions.appDetailsIntent(context))
            }
        }
        Row(Modifier.padding(horizontal = 6.dp)) {
            Text(
                "Lässt sich ein Schalter nicht aktivieren? Android sperrt manche Einstellungen bei Apps außerhalb des Play Stores. " +
                    "Öffne dann App-Info → ⋮ → „Eingeschränkte Einstellungen zulassen“.",
                style = ByType.footnote,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
        }
        TextButtonSmall("App-Info öffnen", { context.open(Permissions.appDetailsIntent(context)) })

        SectionLabel("Darstellung")
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Erscheinungsbild", style = ByType.body, color = colors.text)
            Spacer(Modifier.height(10.dp))
            SegmentedControl(
                listOf("System", "Hell", "Dunkel"),
                settings.theme.ordinal,
                { index -> app.settings.update { it.copy(theme = ThemeMode.entries[index]) } },
            )
            Spacer(Modifier.height(8.dp))
            Separator()
            OptionRow("Bewegter Hintergrund", subtitle = "Sanft fließende Farben hinter dem Glas") {
                LiquidSwitch(settings.animatedBackground, { value -> app.settings.update { it.copy(animatedBackground = value) } })
            }
        }

        SectionLabel("Auto-Antworten")
        GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            OptionRow("Info nach Auto-Antwort", subtitle = "Leise Mitteilung, wenn automatisch geantwortet wurde") {
                LiquidSwitch(settings.notifyOnAutoReply, { value -> app.settings.update { it.copy(notifyOnAutoReply = value) } })
            }
            Separator()
            ListRow(
                "Pausen zurücksetzen",
                subtitle = "Erlaubt sofort wieder Antworten an alle Chats",
                icon = Icons.Rounded.RestartAlt,
                iconColor = 9,
                onClick = {
                    app.engine.resetCooldowns()
                    toasts.show("Pausen zurückgesetzt", Icons.Rounded.CheckCircle, colors.success)
                },
            )
        }

        SectionLabel("Datenschutz")
        GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            ListRow(
                "Alles bleibt auf deinem Gerät",
                subtitle = "ByMation hat keinen Server und kein Konto. Nachrichten werden nur lokal ausgewertet. " +
                    "Version ${BuildConfig.VERSION_NAME}",
                icon = Icons.Rounded.Lock,
                iconColor = 3,
            )
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    color: Int,
    title: String,
    subtitle: String,
    granted: Boolean,
    onRequest: () -> Unit,
) {
    val colors = ByTheme.colors
    ListRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        iconColor = color,
        onClick = if (granted) null else onRequest,
        trailing = {
            if (granted) {
                StatusPill("Erlaubt", colors.success)
            } else {
                Text(
                    "Erlauben",
                    style = ByType.footnote.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.onAccent,
                    modifier = Modifier
                        .clip(Capsule())
                        .background(colors.accent)
                        .clickable(onClick = onRequest)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        },
    )
}

@Composable
fun SettingsChrome() {
    val navigator = LocalNavigator.current
    val sheets = com.bymation.ui.components.LocalSheets.current
    BackHandler(enabled = !sheets.visible) { navigator.pop() }
    Box(Modifier.fillMaxSize()) {
        LiquidIconButton(
            Icons.AutoMirrored.Rounded.ArrowBack,
            "Zurück",
            { navigator.pop() },
            modifier = Modifier.statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
