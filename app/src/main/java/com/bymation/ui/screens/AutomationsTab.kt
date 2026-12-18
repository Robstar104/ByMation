package com.bymation.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bymation.data.Automation
import com.bymation.data.MessageTrigger
import com.bymation.data.NotifyAction
import com.bymation.data.TimeTrigger
import com.bymation.engine.PermissionState
import com.bymation.ui.Describe
import com.bymation.ui.LocalApp
import com.bymation.ui.LocalNavigator
import com.bymation.ui.Screen
import com.bymation.ui.components.AppIcons
import com.bymation.ui.components.GlassCard
import com.bymation.ui.components.IconBadge
import com.bymation.ui.components.LargeTitle
import com.bymation.ui.components.LiquidSwitch
import com.bymation.ui.components.LocalSheets
import com.bymation.ui.components.PrimaryButton
import com.bymation.ui.components.SecondaryButton
import com.bymation.ui.components.TextButtonSmall
import com.bymation.ui.editor.TriggerKind
import com.bymation.ui.editor.TriggerPickerSheet
import com.bymation.ui.editor.newAutomation
import com.bymation.ui.glass.tileSheen
import com.bymation.ui.openEditor
import com.bymation.ui.theme.ByTheme
import com.bymation.ui.theme.ByType
import com.kyant.shapes.UnevenRoundedRectangle

@Composable
fun AutomationsTab(contentPadding: PaddingValues) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val all by app.automations.automations.collectAsStateWithLifecycle()
    val settings by app.settings.settings.collectAsStateWithLifecycle()
    val permissions by rememberPermissionState()
    val background by rememberBackgroundStatus()
    val automations = all.filter { !it.isShortcut }
    val active = automations.count { it.enabled }
    val missing = missingPermissions(automations, permissions)
    val runsInBackground = active > 0 && !settings.paused

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title") {
            LargeTitle(
                "Automation",
                subtitle = when {
                    automations.isEmpty() -> "Lass dein Telefon für dich arbeiten"
                    runsInBackground && missing.isEmpty() && background.ready ->
                        "$active von ${automations.size} aktiv · läuft im Hintergrund"
                    else -> "$active von ${automations.size} aktiv"
                },
            )
        }
        if (settings.paused) {
            item(key = "paused") {
                Banner(
                    icon = { Icon(Icons.Rounded.PauseCircle, null, tint = ByTheme.colors.warning, modifier = Modifier.size(26.dp)) },
                    title = "Alle Automationen pausiert",
                    text = "Es werden keine Auto-Antworten verschickt.",
                    action = "Fortsetzen",
                    onAction = { app.settings.update { it.copy(paused = false) } },
                )
            }
        }
        if (missing.isNotEmpty()) {
            item(key = "permissions") {
                Banner(
                    icon = { Icon(Icons.Rounded.WarningAmber, null, tint = ByTheme.colors.warning, modifier = Modifier.size(26.dp)) },
                    title = "Noch nicht startklar",
                    text = "Es fehlt: ${missing.joinToString()}.",
                    action = "Einrichten",
                    onAction = { navigator.push(Screen.Settings) },
                )
            }
        }
        if (runsInBackground && missing.isEmpty() && !background.ready) {
            item(key = "background") {
                Banner(
                    icon = { Icon(Icons.Rounded.AllInclusive, null, tint = ByTheme.colors.warning, modifier = Modifier.size(26.dp)) },
                    title = "Damit ByMation immer läuft",
                    text = if (background.openSteps == 1) {
                        "Noch 1 Einstellung, dann musst du die App nie wieder öffnen."
                    } else {
                        "Noch ${background.openSteps} Einstellungen, dann musst du die App nie wieder öffnen."
                    },
                    action = "Einrichten",
                    onAction = { navigator.push(Screen.Settings) },
                )
            }
        }
        if (automations.isEmpty()) {
            item(key = "hero") { AutoReplyHero() }
        }
        items(automations, key = { it.id }) { automation ->
            AutomationCard(automation)
        }
    }
}

private fun missingPermissions(automations: List<Automation>, state: PermissionState): List<String> {
    val enabled = automations.filter { it.enabled }
    val messages = enabled.mapNotNull { it.trigger as? MessageTrigger }
    return buildList {
        if (messages.any { it.sms } && !state.sms) add("SMS-Berechtigung")
        if (messages.any { it.anyApp || it.apps.isNotEmpty() } && !state.notificationAccess) add("Zugriff auf Mitteilungen")
        if (enabled.any { it.trigger is TimeTrigger } && !state.exactAlarms) add("Wecker & Erinnerungen")
        if (enabled.any { a -> a.actions.any { it is NotifyAction } } && !state.postNotifications) add("Mitteilungen anzeigen")
    }
}

@Composable
private fun Banner(
    icon: @Composable () -> Unit,
    title: String,
    text: String,
    action: String,
    onAction: () -> Unit,
) {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon()
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = ByType.headline, color = ByTheme.colors.text)
                Text(text, style = ByType.footnote, color = ByTheme.colors.textSecondary)
            }
            TextButtonSmall(action, onAction)
        }
    }
}

@Composable
private fun AutomationCard(automation: Automation) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val colors = ByTheme.colors
    val running by app.engine.running.collectAsStateWithLifecycle()
    val trigger = automation.trigger ?: return
    GlassCard(
        Modifier.fillMaxWidth(),
        onClick = { navigator.openEditor(automation, isNew = false) },
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(AppIcons.get(automation.icon), automation.color, size = 46.dp, cornerRadius = 15.dp)
            Spacer(Modifier.width(14.dp))
            Column(
                Modifier
                    .weight(1f)
                    .graphicsLayer { alpha = if (automation.enabled) 1f else 0.5f },
            ) {
                Text(
                    automation.name.ifBlank { Describe.suggestName(automation) },
                    style = ByType.headline,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    Describe.triggerTitle(trigger),
                    style = ByType.subhead,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Describe.triggerDetail(trigger)?.let {
                    Text(it, style = ByType.footnote, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        null,
                        tint = if (automation.id in running) colors.success else colors.accent,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        Describe.actionsSummary(automation),
                        style = ByType.footnote.copy(fontWeight = FontWeight.Medium),
                        color = colors.text.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            LiquidSwitch(automation.enabled, { app.automations.setEnabled(automation.id, it) })
        }
    }
}

/** Großer Einstieg, wenn noch keine Automation existiert – mit Chat-Illustration. */
@Composable
fun AutoReplyHero(modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    val sheets = LocalSheets.current
    GlassCard(modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        ChatIllustration()
        Spacer(Modifier.height(18.dp))
        Text("Automatisch antworten", style = ByType.title, color = ByTheme.colors.text)
        Spacer(Modifier.height(6.dp))
        Text(
            "ByMation erkennt den Inhalt eingehender SMS und Messenger-Nachrichten und antwortet sofort mit deinem Text – ganz ohne Nachfrage.",
            style = ByType.callout,
            color = ByTheme.colors.textSecondary,
        )
        Spacer(Modifier.height(18.dp))
        PrimaryButton(
            "Auto-Antwort einrichten",
            { navigator.openEditor(newAutomation(TriggerKind.MESSAGE), isNew = true) },
            Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        SecondaryButton(
            "Andere Automation",
            {
                sheets.show { scope ->
                    TriggerPickerSheet(scope) { kind -> navigator.openEditor(newAutomation(kind), isNew = true) }
                }
            },
            Modifier.fillMaxWidth(),
            icon = Icons.Rounded.Add,
        )
    }
}

@Composable
fun ChatIllustration(modifier: Modifier = Modifier) {
    val colors = ByTheme.colors
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Bubble(
            "Hey, wo bist du? 👀",
            incoming = true,
            background = Brush.linearGradient(
                listOf(colors.text.copy(alpha = 0.10f), colors.text.copy(alpha = 0.06f)),
            ),
            textColor = colors.text,
        )
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Column(horizontalAlignment = Alignment.End) {
                Bubble(
                    "Bin in 10 Minuten da! 🏃",
                    incoming = false,
                    background = Brush.linearGradient(colors.accentGradient),
                    textColor = Color.White,
                )
                Text(
                    "⚡ Automatisch gesendet",
                    style = ByType.caption.copy(letterSpacing = ByType.footnote.letterSpacing),
                    color = colors.accent,
                    modifier = Modifier.padding(top = 4.dp, end = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun Bubble(text: String, incoming: Boolean, background: Brush, textColor: Color) {
    val shape = if (incoming) {
        UnevenRoundedRectangle(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 6.dp)
    } else {
        UnevenRoundedRectangle(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 6.dp, bottomStart = 20.dp)
    }
    Text(
        text,
        style = ByType.callout.copy(fontWeight = FontWeight.Medium),
        color = textColor,
        modifier = Modifier
            .widthIn(max = 260.dp)
            .then(if (!incoming) Modifier.shadow(10.dp, shape, spotColor = ByTheme.colors.accent) else Modifier)
            .clip(shape)
            .background(background)
            .then(if (!incoming) Modifier.tileSheen(shape) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}
