package com.bymation.ui.editor

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bymation.data.BatteryTrigger
import com.bymation.data.ChargerTrigger
import com.bymation.data.MatchMode
import com.bymation.data.MessageTrigger
import com.bymation.data.SenderMode
import com.bymation.data.TimeTrigger
import com.bymation.data.TimeWindow
import com.bymation.engine.KnownApps
import com.bymation.engine.MessageMatcher
import com.bymation.engine.NotificationParser
import com.bymation.ui.Describe
import com.bymation.ui.components.ChoiceChip
import com.bymation.ui.components.GlassCard
import com.bymation.ui.components.GlassTextField
import com.bymation.ui.components.LiquidSwitch
import com.bymation.ui.components.LocalSheets
import com.bymation.ui.components.SegmentedControl
import com.bymation.ui.components.Separator
import com.bymation.ui.components.StatusPill
import com.bymation.ui.components.Stepper
import com.bymation.ui.components.TagInput
import com.bymation.ui.components.TextButtonSmall
import com.bymation.ui.theme.ByTheme
import com.bymation.ui.theme.ByType
import com.kyant.shapes.Capsule

@Composable
fun EditorCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassCard(modifier.fillMaxWidth()) {
        if (title != null) {
            Text(title, style = ByType.headline, color = ByTheme.colors.text)
            Spacer(Modifier.height(12.dp))
        }
        content()
        if (footer != null) {
            Spacer(Modifier.height(10.dp))
            Text(footer, style = ByType.footnote, color = ByTheme.colors.textSecondary)
        }
    }
}

@Composable
fun OptionRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: @Composable () -> Unit,
) {
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = ByType.body, color = ByTheme.colors.text)
            if (subtitle != null) Text(subtitle, style = ByType.footnote, color = ByTheme.colors.textSecondary)
        }
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}

@Suppress("DEPRECATION")
private fun isInstalled(context: Context, packageName: String): Boolean = runCatching {
    context.packageManager.getPackageInfo(packageName, 0)
    true
}.getOrDefault(false)

// ---------------------------------------------------------------------------
// Nachricht empfangen
// ---------------------------------------------------------------------------

private val cooldownSteps = listOf(0, 1, 2, 5, 10, 15, 30, 60, 120, 240, 480, 720, 1440)

private fun cooldownLabel(minutes: Int) = when {
    minutes <= 0 -> "Aus"
    minutes < 60 -> "$minutes Min"
    minutes % 60 == 0 -> "${minutes / 60} Std"
    else -> "$minutes Min"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MessageTriggerEditor(trigger: MessageTrigger, onChange: (MessageTrigger) -> Unit) {
    val context = LocalContext.current
    val sheets = LocalSheets.current
    val colors = ByTheme.colors

    val quickApps = remember(trigger.apps) {
        val installed = KnownApps.messengers.filter { isInstalled(context, it.packageName) }
        val base = installed.ifEmpty { KnownApps.messengers.filter { it.packageName in DefaultMessengers } }
        val extra = trigger.apps
            .filter { pkg -> base.none { it.packageName == pkg } }
            .map { KnownApps.App(it, NotificationParser.appLabel(context, it)) }
        base + extra
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Quelle
        EditorCard(
            "Woher kommt die Nachricht?",
            footer = if (trigger.apps.isNotEmpty() || trigger.anyApp) {
                "Messenger-Antworten laufen über die „Antworten“-Funktion der Mitteilung. RCS-Chats: zusätzlich „Google Messages“ wählen."
            } else {
                null
            },
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip("SMS", trigger.sms, { onChange(trigger.copy(sms = !trigger.sms)) }, icon = Icons.Rounded.Sms)
                quickApps.forEach { app ->
                    val selected = app.packageName in trigger.apps
                    ChoiceChip(app.label, selected || trigger.anyApp, {
                        onChange(
                            trigger.copy(
                                apps = if (selected) trigger.apps - app.packageName else trigger.apps + app.packageName,
                            ),
                        )
                    })
                }
                ChoiceChip("Andere App", false, {
                    sheets.show {
                        AppPickerSheet(it, "App hinzufügen") { app ->
                            if (app.packageName !in trigger.apps) onChange(trigger.copy(apps = trigger.apps + app.packageName))
                        }
                    }
                }, icon = Icons.Rounded.Add)
            }
            Spacer(Modifier.height(6.dp))
            OptionRow("Jede App-Mitteilung", subtitle = "Reagiert auf Mitteilungen aller Apps") {
                LiquidSwitch(trigger.anyApp, { onChange(trigger.copy(anyApp = it)) })
            }
        }

        // Absender
        EditorCard("Von wem?") {
            SegmentedControl(
                listOf("Alle", "Nur von …", "Außer von …"),
                trigger.sender.mode.ordinal,
                { onChange(trigger.copy(sender = trigger.sender.copy(mode = SenderMode.entries[it]))) },
            )
            AnimatedVisibility(trigger.sender.mode != SenderMode.ALL) {
                Column(Modifier.padding(top = 12.dp)) {
                    TagInput(
                        tags = trigger.sender.entries,
                        onTagsChange = { onChange(trigger.copy(sender = trigger.sender.copy(entries = it))) },
                        placeholder = "Name oder Telefonnummer",
                    )
                    val pickContact = rememberContactPicker { name, number ->
                        val added = listOfNotNull(name?.takeIf { it.isNotBlank() }, number)
                        onChange(trigger.copy(sender = trigger.sender.copy(entries = (trigger.sender.entries + added).distinct())))
                    }
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Contacts, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                        TextButtonSmall("Aus Kontakten wählen", pickContact)
                    }
                }
            }
        }

        // Inhalt
        EditorCard("Was steht in der Nachricht?") {
            val modes = listOf(
                MatchMode.ANY to "Egal",
                MatchMode.CONTAINS to "Enthält",
                MatchMode.EQUALS to "Ist genau",
                MatchMode.STARTS_WITH to "Beginnt mit",
                MatchMode.REGEX to "Muster",
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                modes.forEach { (mode, label) ->
                    ChoiceChip(label, trigger.match.mode == mode, { onChange(trigger.copy(match = trigger.match.copy(mode = mode))) })
                }
            }
            AnimatedVisibility(trigger.match.mode != MatchMode.ANY) {
                Column(Modifier.padding(top = 12.dp)) {
                    TagInput(
                        tags = trigger.match.keywords,
                        onTagsChange = { onChange(trigger.copy(match = trigger.match.copy(keywords = it))) },
                        placeholder = when (trigger.match.mode) {
                            MatchMode.REGEX -> "z. B. ^(hi|hallo)\\b"
                            else -> "Wort oder Satz hinzufügen"
                        },
                    )
                    if (trigger.match.mode == MatchMode.REGEX) {
                        val invalid = trigger.match.keywords.filterNot(MessageMatcher::isValidRegex)
                        if (invalid.isNotEmpty()) {
                            Text(
                                "Ungültiges Muster: ${invalid.first()}",
                                style = ByType.footnote,
                                color = colors.danger,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    OptionRow("Groß-/Kleinschreibung ignorieren") {
                        LiquidSwitch(trigger.match.ignoreCase, { onChange(trigger.copy(match = trigger.match.copy(ignoreCase = it))) })
                    }
                    Text(
                        if (trigger.match.keywords.size > 1) "Reagiert, wenn einer der Begriffe passt." else "Mehrere Begriffe mit Komma trennen.",
                        style = ByType.footnote,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        // Ausprobieren
        var sample by remember { mutableStateOf("") }
        EditorCard("Ausprobieren") {
            GlassTextField(
                value = sample,
                onValueChange = { sample = it },
                placeholder = "Beispielnachricht eingeben …",
            )
            if (sample.isNotBlank()) {
                val hit = MessageMatcher.textMatches(trigger.match, sample)
                Spacer(Modifier.height(10.dp))
                StatusPill(
                    if (hit) "✓ Passt – ByMation würde reagieren" else "✕ Passt nicht – keine Reaktion",
                    if (hit) colors.success else colors.danger,
                )
            }
        }

        // Optionen
        EditorCard("Optionen") {
            OptionRow("In Gruppenchats reagieren", subtitle = "Sonst nur in Einzelchats") {
                LiquidSwitch(trigger.includeGroups, { onChange(trigger.copy(includeGroups = it)) })
            }
            Separator()
            OptionRow("Nur in einem Zeitraum", subtitle = trigger.window?.let { Describe.window(it) } ?: "Rund um die Uhr") {
                LiquidSwitch(trigger.window != null, { onChange(trigger.copy(window = if (it) TimeWindow() else null)) })
            }
            val window = trigger.window
            if (window != null) {
                Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TimeChip("Von", window.startMinute, Modifier.weight(1f)) {
                        sheets.show {
                            TimePickerSheet(it, "Beginn", window.startMinute / 60, window.startMinute % 60) { h, m ->
                                onChange(trigger.copy(window = window.copy(startMinute = h * 60 + m)))
                            }
                        }
                    }
                    TimeChip("Bis", window.endMinute, Modifier.weight(1f)) {
                        sheets.show {
                            TimePickerSheet(it, "Ende", window.endMinute / 60, window.endMinute % 60) { h, m ->
                                onChange(trigger.copy(window = window.copy(endMinute = h * 60 + m)))
                            }
                        }
                    }
                }
            }
            Separator()
            OptionRow("Pause pro Chat", subtitle = "Höchstens eine Reaktion pro Chat in dieser Zeit") {
                val index = cooldownSteps.indexOfFirst { it >= trigger.cooldownMinutes }.let { if (it < 0) cooldownSteps.lastIndex else it }
                Stepper(
                    cooldownLabel(trigger.cooldownMinutes),
                    onDecrement = { onChange(trigger.copy(cooldownMinutes = cooldownSteps[(index - 1).coerceAtLeast(0)])) },
                    onIncrement = { onChange(trigger.copy(cooldownMinutes = cooldownSteps[(index + 1).coerceAtMost(cooldownSteps.lastIndex)])) },
                )
            }
        }
    }
}

private val DefaultMessengers = setOf(
    "com.whatsapp",
    "org.telegram.messenger",
    "org.thoughtcrime.securesms",
    "com.google.android.apps.messaging",
)

@Composable
private fun TimeChip(label: String, minuteOfDay: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = ByTheme.colors
    Row(
        modifier
            .clip(Capsule())
            .background(colors.fieldFill)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(label, style = ByType.subhead, color = colors.textSecondary)
        Spacer(Modifier.width(8.dp))
        Text(Describe.minuteOfDay(minuteOfDay), style = ByType.headline, color = colors.accent)
    }
}

// ---------------------------------------------------------------------------
// Uhrzeit
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeTriggerEditor(trigger: TimeTrigger, onChange: (TimeTrigger) -> Unit) {
    val colors = ByTheme.colors
    val sheets = LocalSheets.current
    EditorCard {
        Text(
            Describe.time(trigger.hour, trigger.minute),
            style = ByType.largeTitle.copy(fontSize = 56.sp, lineHeight = 60.sp, fontWeight = FontWeight.SemiBold),
            color = colors.text,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(Capsule())
                .clickable {
                    sheets.show {
                        TimePickerSheet(it, "Uhrzeit", trigger.hour, trigger.minute) { h, m ->
                            onChange(trigger.copy(hour = h, minute = m))
                        }
                    }
                }
                .padding(vertical = 6.dp),
        )
        Text(
            "Tippen zum Ändern",
            style = ByType.footnote,
            color = colors.textTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        val names = listOf("M", "D", "M", "D", "F", "S", "S")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (1..7).forEach { day ->
                val active = day in trigger.days
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (active) colors.accent else colors.fieldFill)
                        .clickable {
                            val days = if (active) trigger.days - day else (trigger.days + day).sorted()
                            onChange(trigger.copy(days = days))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        names[day - 1],
                        style = ByType.subhead.copy(fontWeight = FontWeight.SemiBold),
                        color = if (active) colors.onAccent else colors.textSecondary,
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val presets = listOf("Täglich" to (1..7).toList(), "Werktags" to (1..5).toList(), "Wochenende" to listOf(6, 7))
            presets.forEach { (label, days) ->
                ChoiceChip(label, trigger.days.toSet() == days.toSet(), { onChange(trigger.copy(days = days)) })
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Laden & Akku
// ---------------------------------------------------------------------------

@Composable
fun ChargerTriggerEditor(trigger: ChargerTrigger, onChange: (ChargerTrigger) -> Unit) {
    EditorCard("Wenn das Ladegerät …", footer = "Läuft über einen kleinen Hintergrunddienst mit dauerhafter Mitteilung.") {
        SegmentedControl(
            listOf("verbunden wird", "getrennt wird"),
            if (trigger.connected) 0 else 1,
            { onChange(trigger.copy(connected = it == 0)) },
        )
    }
}

@Composable
fun BatteryTriggerEditor(trigger: BatteryTrigger, onChange: (BatteryTrigger) -> Unit) {
    val colors = ByTheme.colors
    EditorCard("Wenn der Akku …", footer = "Löst einmal aus, sobald der Wert überschritten wird.") {
        SegmentedControl(
            listOf("unter den Wert fällt", "den Wert erreicht"),
            if (trigger.below) 0 else 1,
            { onChange(trigger.copy(below = it == 0)) },
        )
        Spacer(Modifier.height(14.dp))
        Text(
            "${trigger.level} %",
            style = ByType.largeTitle.copy(fontSize = 48.sp, lineHeight = 52.sp, fontWeight = FontWeight.SemiBold),
            color = colors.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Slider(
            value = trigger.level.toFloat(),
            onValueChange = { onChange(trigger.copy(level = (it / 5).toInt() * 5)) },
            valueRange = 5f..100f,
            colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent,
                inactiveTrackColor = colors.fieldFill,
                activeTickColor = colors.accent,
                inactiveTickColor = colors.fieldFill,
            ),
        )
    }
}
