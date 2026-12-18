package com.bymation.ui.screens

import android.content.Intent
import android.provider.Settings
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EnergySavingsLeaf
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.HourglassDisabled
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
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
import kotlinx.coroutines.delay
import com.bymation.engine.Background
import com.bymation.engine.BackgroundStatus
import com.bymation.engine.MessageListenerService
import com.bymation.engine.Permissions
import com.bymation.ui.LocalApp
import com.bymation.ui.LocalNavigator
import com.bymation.ui.Screen
import com.bymation.ui.components.GlassCard
import com.bymation.ui.components.IconBadge
import com.bymation.ui.components.ListRow
import com.bymation.ui.components.LiquidSwitch
import com.bymation.ui.components.LocalToasts
import com.bymation.ui.components.PrimaryButton
import com.bymation.ui.components.SecondaryButton
import com.bymation.ui.components.Separator
import com.bymation.ui.components.SheetHeader
import com.bymation.ui.components.SheetScope
import com.bymation.ui.components.StatusPill
import com.bymation.ui.editor.OptionRow
import com.bymation.ui.theme.ByTheme
import com.bymation.ui.theme.ByType
import com.kyant.shapes.Capsule

/** Hintergrund-Status, der sich beim Zurückkehren in die App und beim (Neu-)Verbinden aktualisiert. */
@Composable
fun rememberBackgroundStatus(): State<BackgroundStatus> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(Background.status(context)) }
    val connected by MessageListenerService.connected.collectAsStateWithLifecycle()
    LaunchedEffect(connected) { state.value = Background.status(context) }
    LaunchedEffect(Unit) {
        // Kurz nach dem App-Start verbindet Android den Mitteilungszugriff evtl. noch.
        if (state.value.listenerPending) {
            delay(Background.LISTENER_GRACE_MS)
            state.value = Background.status(context)
        }
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) state.value = Background.status(context)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return state
}

private fun stepsText(count: Int) = if (count == 1) "1 Schritt" else "$count Schritte"

/** Einstellungs-Abschnitt „Immer aktiv“: Checkliste plus Extra-Schutz. */
@Composable
fun BackgroundSection() {
    val app = LocalApp.current
    val context = LocalContext.current
    val toasts = LocalToasts.current
    val colors = ByTheme.colors
    val settings by app.settings.settings.collectAsStateWithLifecycle()
    val automations by app.automations.automations.collectAsStateWithLifecycle()
    val status by rememberBackgroundStatus()
    val active = automations.count { it.enabled && !it.isShortcut }
    val idle = active == 0 || settings.paused

    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
        // Kopf: Gesamtzustand
        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                Icons.Rounded.AllInclusive,
                when {
                    idle -> 9
                    status.ready -> 3
                    else -> 4
                },
                size = 44.dp,
                cornerRadius = 14.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        status.ready -> "Läuft dauerhaft im Hintergrund"
                        else -> "Noch ${stepsText(status.openSteps)}, damit ByMation immer läuft"
                    },
                    style = ByType.headline,
                    color = colors.text,
                )
                Text(
                    when {
                        settings.paused -> "Pausiert – im Hintergrund läuft gerade gar nichts"
                        active == 0 -> "Keine aktive Automation – im Hintergrund läuft gerade gar nichts"
                        else -> "Startet nach Neustart von selbst · prüft sich alle 6 Std."
                    },
                    style = ByType.footnote,
                    color = colors.textSecondary,
                )
            }
        }
        Separator(inset = 44.dp)
        CheckRow(
            Icons.Rounded.BatteryChargingFull, 3,
            "Akku nicht einschränken",
            "Sonst legt Android ByMation im Ruhemodus schlafen",
            done = status.batteryUnrestricted,
            actionLabel = "Erlauben",
        ) {
            context.open(Permissions.batteryIntent(context), Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        if (status.hibernationApplies) {
            Separator(inset = 44.dp)
            CheckRow(
                Icons.Rounded.HourglassDisabled, 1,
                "Nicht pausieren, wenn ungenutzt",
                "„App-Aktivität pausieren“ ausschalten – sonst nimmt Android nach einigen Monaten ohne Öffnen die Rechte weg",
                done = status.hibernationExempt,
                actionLabel = "Öffnen",
            ) {
                context.open(Background.hibernationIntent(context), Permissions.appDetailsIntent(context))
            }
        }
        if (status.listenerEnabled) {
            Separator(inset = 44.dp)
            CheckRow(
                Icons.Rounded.Forum, 2,
                "Mitteilungszugriff verbunden",
                when {
                    status.listenerConnected -> "WhatsApp, Telegram & Co. werden erkannt"
                    status.listenerPending -> "Wird gerade verbunden …"
                    else -> "Android hat die Verbindung getrennt"
                },
                done = status.listenerOk,
                doneLabel = "Verbunden",
                actionLabel = "Verbinden",
            ) {
                MessageListenerService.requestRebind(context)
                MessageListenerService.forceRebind(context)
                toasts.show("Verbindung wird neu aufgebaut", Icons.Rounded.CheckCircle, colors.success)
            }
        }
        status.oem?.let { oem ->
            Separator(inset = 44.dp)
            CheckRow(
                Icons.Rounded.RocketLaunch, 5,
                "${oem.title} (${status.manufacturer})",
                oem.hint,
                done = false,
                actionLabel = "Öffnen",
            ) {
                context.open(oem.intent, Permissions.appDetailsIntent(context))
            }
        }
        Separator(inset = 44.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Shield, 0, size = 30.dp, cornerRadius = 9.dp)
            Spacer(Modifier.width(14.dp))
            OptionRow(
                "Extra-Schutz",
                modifier = Modifier.weight(1f),
                subtitle = buildString {
                    append("Stumme Mitteilung signalisiert Android, dass ByMation gebraucht wird. ")
                    if (status.aggressiveDevice) {
                        append("Empfohlen für ${status.manufacturer}-Geräte.")
                    } else {
                        append("Nur nötig, wenn Automationen trotzdem ausbleiben.")
                    }
                },
            ) {
                LiquidSwitch(settings.keepAlive, { value -> app.settings.update { it.copy(keepAlive = value) } })
            }
        }
    }
    Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.Top) {
        Icon(
            Icons.Rounded.EnergySavingsLeaf,
            contentDescription = null,
            tint = colors.success,
            modifier = Modifier.padding(top = 1.dp, end = 6.dp).size(16.dp),
        )
        Text(
            buildString {
                append("Spart Akku: ByMation fragt nichts ständig ab. Android weckt die App nur, wenn eine Nachricht, ")
                append("ein Wecker oder ein Ladeereignis eintrifft – kein Standort, keine Dauerverbindung, kein Timer.")
                status.lastCheck?.let {
                    append(" Letzte Selbstprüfung: ")
                    append(
                        DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
                            .toString(),
                    )
                    append(".")
                }
            },
            style = ByType.footnote,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CheckRow(
    icon: ImageVector,
    color: Int,
    title: String,
    subtitle: String,
    done: Boolean,
    actionLabel: String,
    doneLabel: String = "Erledigt",
    onAction: () -> Unit,
) {
    val colors = ByTheme.colors
    ListRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        iconColor = color,
        onClick = if (done) null else onAction,
        trailing = {
            if (done) {
                StatusPill(doneLabel, colors.success)
            } else {
                Text(
                    actionLabel,
                    style = ByType.footnote.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.onAccent,
                    modifier = Modifier
                        .clip(Capsule())
                        .background(colors.accent)
                        .clickable(onClick = onAction)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        },
    )
}

/** Einmaliger Hinweis nach dem ersten Speichern einer Automation. */
@Composable
fun ColumnScope.BackgroundSetupSheetContent(sheet: SheetScope) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val colors = ByTheme.colors
    SheetHeader("Damit ByMation immer reagiert", sheet::dismiss)
    Text(
        "ByMation läuft unsichtbar im Hintergrund und braucht dabei kaum Akku – du musst die App nie wieder öffnen. " +
            "Damit Android sie nicht schlafen legt, nimm sie einmalig von der Akku-Optimierung aus.",
        style = ByType.callout,
        color = colors.textSecondary,
        modifier = Modifier.padding(horizontal = 22.dp),
    )
    Spacer(Modifier.height(18.dp))
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PrimaryButton(
            "Akku nicht einschränken",
            onClick = {
                sheet.dismiss()
                context.open(Permissions.batteryIntent(context), Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            },
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.BatteryChargingFull,
        )
        SecondaryButton(
            "Alle Hintergrund-Einstellungen",
            onClick = {
                sheet.dismiss()
                navigator.push(Screen.Settings)
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Spacer(Modifier.height(16.dp))
}
