package com.bymation.ui.editor

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bymation.data.Automation
import com.bymation.data.BatteryTrigger
import com.bymation.data.ChargerTrigger
import com.bymation.data.MessageTrigger
import com.bymation.data.ReplyAction
import com.bymation.data.TimeTrigger
import com.bymation.data.Trigger
import com.bymation.engine.Background
import com.bymation.engine.Permissions
import com.bymation.ui.screens.BackgroundSetupSheetContent
import com.bymation.engine.RunSummary
import com.bymation.ui.Describe
import com.bymation.ui.LocalApp
import com.bymation.ui.LocalNavigator
import com.bymation.ui.components.AppIcons
import com.bymation.ui.components.ConfirmSheetContent
import com.bymation.ui.components.GlassCard
import com.bymation.ui.components.GlassTextField
import com.bymation.ui.components.IconBadge
import com.bymation.ui.components.LiquidIconButton
import com.bymation.ui.components.LiquidPillButton
import com.bymation.ui.components.LiquidSwitch
import com.bymation.ui.components.LocalSheets
import com.bymation.ui.components.LocalToasts
import com.bymation.ui.components.PrimaryButton
import com.bymation.ui.components.SectionLabel
import com.bymation.ui.components.SecondaryButton
import com.bymation.ui.components.Separator
import com.bymation.ui.components.SheetHeader
import com.bymation.ui.components.TextButtonSmall
import com.bymation.ui.components.visual
import com.bymation.ui.theme.ByTheme
import com.bymation.ui.theme.ByType
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.launch

fun defaultTrigger(kind: TriggerKind): Trigger = when (kind) {
    TriggerKind.MESSAGE -> MessageTrigger(apps = listOf("com.whatsapp"))
    TriggerKind.TIME -> TimeTrigger()
    TriggerKind.CHARGER -> ChargerTrigger()
    TriggerKind.BATTERY -> BatteryTrigger()
}

fun newAutomation(kind: TriggerKind): Automation {
    val trigger = defaultTrigger(kind)
    val visual = trigger.visual()
    return Automation(
        name = "",
        icon = when (kind) {
            TriggerKind.MESSAGE -> "reply"
            TriggerKind.TIME -> "time"
            TriggerKind.CHARGER -> "power"
            TriggerKind.BATTERY -> "battery"
        },
        color = visual.color,
        trigger = trigger,
        actions = if (kind == TriggerKind.MESSAGE) listOf(ReplyAction()) else emptyList(),
    )
}

fun newShortcut(): Automation = Automation(name = "", icon = "bolt", color = (0..9).random())

// ---------------------------------------------------------------------------
// Inhalt
// ---------------------------------------------------------------------------

@Composable
fun EditorContent(state: EditorState) {
    val draft = state.draft
    val sheets = LocalSheets.current
    val scroll = rememberScrollState()
    val colors = ByTheme.colors

    val lastCount = remember(state) { intArrayOf(draft.actions.size) }
    LaunchedEffect(draft.actions.size) {
        if (draft.actions.size > lastCount[0]) scroll.animateScrollTo(scroll.maxValue)
        lastCount[0] = draft.actions.size
    }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(scroll)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 68.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Kopf: Symbol + Name
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                AppIcons.get(draft.icon),
                draft.color,
                size = 62.dp,
                cornerRadius = 20.dp,
                modifier = Modifier
                    .clip(RoundedRectangle(20.dp))
                    .clickable {
                        sheets.show {
                            IconPickerSheet(it, draft.icon, draft.color) { icon, color ->
                                state.update { a -> a.copy(icon = icon, color = color) }
                            }
                        }
                    },
            )
            Spacer(Modifier.width(14.dp))
            GlassTextField(
                value = draft.name,
                onValueChange = { name -> state.update { it.copy(name = name) } },
                placeholder = Describe.suggestName(draft),
                textStyle = ByType.title3,
            )
        }

        val trigger = draft.trigger
        if (trigger != null) {
            SectionLabel("Wenn")
            TriggerHeader(trigger, onChangeKind = { kind ->
                state.setTrigger(defaultTrigger(kind))
            })
            when (trigger) {
                is MessageTrigger -> MessageTriggerEditor(trigger) { state.setTrigger(it) }
                is TimeTrigger -> TimeTriggerEditor(trigger) { state.setTrigger(it) }
                is ChargerTrigger -> ChargerTriggerEditor(trigger) { state.setTrigger(it) }
                is BatteryTrigger -> BatteryTriggerEditor(trigger) { state.setTrigger(it) }
            }
            EditorCard {
                OptionRow("Automation aktiv", subtitle = "Läuft automatisch – ohne Rückfrage") {
                    LiquidSwitch(draft.enabled, { enabled -> state.update { it.copy(enabled = enabled) } })
                }
            }
        }

        SectionLabel("Dann")
        if (draft.actions.isEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedRectangle(24.dp))
                    .border(1.5.dp, colors.textTertiary, RoundedRectangle(24.dp))
                    .clickable { showActionPicker(sheets, state) }
                    .padding(28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Noch keine Aktion.\nTippe auf „Aktion hinzufügen“.",
                    style = ByType.callout,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
        draft.actions.forEachIndexed { index, action ->
            key(state.actionKeys.getOrElse(index) { index.toLong() }) {
                ActionCard(
                    action = action,
                    total = draft.actions.size,
                    messageContext = state.hasMessageTrigger,
                    onChange = { state.updateAction(index, it) },
                    onMove = { delta -> state.moveAction(index, delta) },
                    onRemove = { state.removeAction(index) },
                    modifier = Modifier.animateContentSize(),
                )
            }
        }
        SecondaryButton(
            "Aktion hinzufügen",
            onClick = { showActionPicker(sheets, state) },
            icon = Icons.Rounded.Add,
            modifier = Modifier.fillMaxWidth(),
        )

        if (!state.isNew) {
            Spacer(Modifier.height(8.dp))
            DeleteButton(state)
        }
    }
}

private fun showActionPicker(sheets: com.bymation.ui.components.SheetController, state: EditorState) {
    sheets.show { scope ->
        ActionPickerSheet(scope, state.hasMessageTrigger) { state.addAction(it) }
    }
}

@Composable
private fun TriggerHeader(trigger: Trigger, onChangeKind: (TriggerKind) -> Unit) {
    val sheets = LocalSheets.current
    val visual = trigger.visual()
    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(visual.icon, visual.color, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(Describe.triggerTitle(trigger), style = ByType.headline, color = ByTheme.colors.text)
                Describe.triggerDetail(trigger)?.let {
                    Text(it, style = ByType.footnote, color = ByTheme.colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            TextButtonSmall("Ändern", {
                sheets.show { scope -> TriggerPickerSheet(scope) { onChangeKind(it) } }
            })
        }
    }
}

@Composable
private fun DeleteButton(state: EditorState) {
    val app = LocalApp.current
    val sheets = LocalSheets.current
    val navigator = LocalNavigator.current
    val toasts = LocalToasts.current
    val what = if (state.isShortcut) "Kurzbefehl" else "Automation"
    val danger = ByTheme.colors.danger
    SecondaryButton(
        "$what löschen",
        onClick = {
            sheets.show { scope ->
                ConfirmSheetContent(
                    title = "$what löschen?",
                    text = "„${state.draft.name.ifBlank { Describe.suggestName(state.draft) }}“ wird endgültig entfernt.",
                    confirmLabel = "Löschen",
                    onConfirm = {
                        scope.dismiss()
                        app.automations.delete(state.draft.id)
                        navigator.pop()
                        toasts.show("$what gelöscht", Icons.Rounded.DeleteOutline, danger)
                    },
                    onCancel = scope::dismiss,
                )
            }
        },
        icon = Icons.Rounded.DeleteOutline,
        color = ByTheme.colors.danger,
        modifier = Modifier.fillMaxWidth(),
    )
}

// ---------------------------------------------------------------------------
// Schwebende Bedienelemente
// ---------------------------------------------------------------------------

@Composable
fun EditorChrome(state: EditorState) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val sheets = LocalSheets.current
    val toasts = LocalToasts.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = ByTheme.colors

    val smsPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    fun close() {
        if (state.isDirty) {
            sheets.show { sheet ->
                ConfirmSheetContent(
                    title = "Änderungen verwerfen?",
                    text = "Deine Änderungen gehen verloren.",
                    confirmLabel = "Verwerfen",
                    onConfirm = { sheet.dismiss(); navigator.pop() },
                    onCancel = sheet::dismiss,
                )
            }
        } else {
            navigator.pop()
        }
    }

    fun save() {
        var draft = state.draft
        if (draft.name.isBlank()) draft = draft.copy(name = Describe.suggestName(draft))
        val trigger = draft.trigger
        val error = when {
            draft.actions.isEmpty() -> "Füge mindestens eine Aktion hinzu"
            trigger is MessageTrigger && !trigger.sms && !trigger.anyApp && trigger.apps.isEmpty() ->
                "Wähle mindestens eine Quelle (SMS oder App)"
            draft.actions.any { it is ReplyAction && it.text.isBlank() } -> "Bitte gib einen Antworttext ein"
            trigger is TimeTrigger && trigger.days.isEmpty() -> "Wähle mindestens einen Wochentag"
            else -> null
        }
        if (error != null) {
            toasts.show(error, Icons.Rounded.ErrorOutline, colors.warning)
            return
        }
        app.automations.upsert(draft)
        navigator.pop()
        toasts.show(if (state.isNew) "„${draft.name}“ erstellt" else "Gespeichert", Icons.Rounded.CheckCircle, colors.success)

        // Fehlende Berechtigungen direkt nachfragen – danach einmalig den Hintergrundbetrieb.
        val permissions = Permissions.state(context)
        val needsSms = trigger is MessageTrigger && trigger.sms && !permissions.sms
        val needsListener = trigger is MessageTrigger && (trigger.anyApp || trigger.apps.isNotEmpty()) && !permissions.notificationAccess
        if (trigger != null && draft.enabled && !needsSms && !needsListener && !permissions.batteryUnrestricted &&
            Background.consumeSetupPrompt(context)
        ) {
            sheets.show { sheet -> BackgroundSetupSheetContent(sheet) }
        }
        if (trigger is MessageTrigger && draft.enabled) {
            if (needsSms) {
                smsPermissionLauncher.launch(Permissions.smsPermissions)
            } else if (needsListener) {
                sheets.show { sheet ->
                    SheetHeader("Zugriff auf Mitteilungen", sheet::dismiss)
                    Text(
                        "Damit ByMation auf WhatsApp & Co. antworten kann, braucht die App Zugriff auf deine Mitteilungen. " +
                            "Die Daten bleiben auf deinem Gerät.",
                        style = ByType.callout,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 22.dp),
                    )
                    Spacer(Modifier.height(18.dp))
                    PrimaryButton(
                        "Zugriff erlauben",
                        onClick = {
                            sheet.dismiss()
                            try {
                                context.startActivity(Permissions.notificationAccessIntent(context))
                            } catch (_: ActivityNotFoundException) {
                                context.startActivity(Permissions.notificationAccessFallbackIntent())
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    fun run() {
        val automation = state.draft
        scope.launch {
            val summary = app.engine.runNow(automation).await()
            showRunResult(sheets, automation, summary)
        }
    }

    BackHandler(enabled = !sheets.visible) { close() }

    Box(Modifier.fillMaxSize()) {
        // Oben: Schließen · Titel · Fertig
        Row(
            Modifier
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiquidIconButton(Icons.Rounded.Close, "Schließen", ::close)
            Text(
                when {
                    state.isNew && state.isShortcut -> "Neuer Kurzbefehl"
                    state.isNew -> "Neue Automation"
                    else -> state.draft.name.ifBlank { "Bearbeiten" }
                },
                style = ByType.headline,
                color = colors.text,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            )
            LiquidPillButton("Fertig", ::save, accent = true)
        }

        // Unten: Testen/Ausführen · Aktion hinzufügen
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiquidPillButton(
                if (state.isShortcut) "Ausführen" else "Testlauf",
                ::run,
                icon = if (state.isShortcut) Icons.Rounded.PlayArrow else Icons.Rounded.Science,
                height = 54.dp,
            )
            Spacer(Modifier.width(12.dp))
            LiquidIconButton(Icons.Rounded.Add, "Aktion hinzufügen", { showActionPicker(sheets, state) }, size = 54.dp, accent = true)
        }
    }
}

private fun showRunResult(
    sheets: com.bymation.ui.components.SheetController,
    automation: Automation,
    summary: RunSummary,
) {
    sheets.show { sheet ->
        val colors = ByTheme.colors
        SheetHeader(
            if (summary.success) "Erfolgreich ausgeführt" else "Mit Fehlern beendet",
            sheet::dismiss,
            subtitle = if (automation.trigger is MessageTrigger) "Testlauf mit Beispielnachricht – es wurde nichts verschickt" else null,
        )
        Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 22.dp)) {
            summary.steps.forEachIndexed { index, step ->
                if (index > 0) Separator()
                Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
                    androidx.compose.material3.Icon(
                        if (step.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        null,
                        tint = if (step.success) colors.success else colors.danger,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(step.summary, style = ByType.callout, color = colors.text)
                }
            }
        }
    }
}
