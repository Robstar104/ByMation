package com.bymation.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.bymation.data.Action
import com.bymation.data.AudioStream
import com.bymation.data.ClipboardAction
import com.bymation.data.FlashlightAction
import com.bymation.data.HttpMethod
import com.bymation.data.MarkReadAction
import com.bymation.data.NotifyAction
import com.bymation.data.OpenAppAction
import com.bymation.data.OpenUrlAction
import com.bymation.data.ReplyAction
import com.bymation.data.RingerAction
import com.bymation.data.RingerMode
import com.bymation.data.SendSmsAction
import com.bymation.data.SpeakAction
import com.bymation.data.ToggleMode
import com.bymation.data.VibrateAction
import com.bymation.data.VibratePattern
import com.bymation.data.VolumeAction
import com.bymation.data.WaitAction
import com.bymation.data.WebhookAction
import com.bymation.engine.Variables
import com.bymation.engine.label
import com.bymation.ui.components.ChoiceChip
import com.bymation.ui.components.CircleIconButton
import com.bymation.ui.components.GlassCard
import com.bymation.ui.components.GlassTextField
import com.bymation.ui.components.GlassTextFieldValue
import com.bymation.ui.components.IconBadge
import com.bymation.ui.components.LiquidSwitch
import com.bymation.ui.components.LocalSheets
import com.bymation.ui.components.SegmentedControl
import com.bymation.ui.components.StatusPill
import com.bymation.ui.components.Stepper
import com.bymation.ui.components.visual
import com.bymation.ui.theme.ByTheme
import com.bymation.ui.theme.ByType
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle

@Composable
fun ActionCard(
    action: Action,
    total: Int,
    messageContext: Boolean,
    onChange: (Action) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visual = action.visual()
    GlassCard(modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(visual.icon, visual.color, size = 32.dp)
            Spacer(Modifier.width(12.dp))
            Text(action.label(), style = ByType.headline, color = ByTheme.colors.text, modifier = Modifier.weight(1f))
            if (total > 1) {
                CircleIconButton(Icons.Rounded.KeyboardArrowUp, "Nach oben", { onMove(-1) }, size = 30.dp)
                Spacer(Modifier.width(6.dp))
                CircleIconButton(Icons.Rounded.KeyboardArrowDown, "Nach unten", { onMove(1) }, size = 30.dp)
                Spacer(Modifier.width(6.dp))
            }
            CircleIconButton(Icons.Rounded.Close, "Entfernen", onRemove, size = 30.dp)
        }
        Spacer(Modifier.height(12.dp))
        ActionBody(action, messageContext, onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionBody(action: Action, messageContext: Boolean, onChange: (Action) -> Unit) {
    val colors = ByTheme.colors
    val sheets = LocalSheets.current
    when (action) {
        is ReplyAction -> {
            if (!messageContext) {
                StatusPill("Nur mit dem Auslöser „Nachricht empfangen“", colors.warning)
                Spacer(Modifier.height(10.dp))
            }
            VariableTextField(
                value = action.text,
                onValueChange = { onChange(action.copy(text = it)) },
                placeholder = "z. B. Bin gerade unterwegs – ich melde mich später!",
                messageContext = messageContext,
            )
        }
        is MarkReadAction -> {
            Text(
                "Markiert den Chat in WhatsApp & Co. als gelesen (falls die App das anbietet).",
                style = ByType.footnote,
                color = colors.textSecondary,
            )
            OptionRow("Mitteilung zusätzlich entfernen") {
                LiquidSwitch(action.dismiss, { onChange(action.copy(dismiss = it)) })
            }
        }
        is SendSmsAction -> {
            val pick = rememberContactPicker { _, number ->
                val numbers = action.number.split(',').map { it.trim() }.filter { it.isNotEmpty() } + number
                onChange(action.copy(number = numbers.distinct().joinToString(", ")))
            }
            GlassTextField(
                value = action.number,
                onValueChange = { onChange(action.copy(number = it)) },
                placeholder = "Telefonnummer (mehrere mit Komma)",
                keyboardType = KeyboardType.Phone,
                trailing = { CircleIconButton(Icons.Rounded.Contacts, "Kontakt wählen", pick, size = 30.dp) },
            )
            Spacer(Modifier.height(10.dp))
            VariableTextField(
                value = action.text,
                onValueChange = { onChange(action.copy(text = it)) },
                placeholder = "Nachricht",
                messageContext = messageContext,
            )
        }
        is NotifyAction -> {
            GlassTextField(action.title, { onChange(action.copy(title = it)) }, placeholder = "Titel")
            Spacer(Modifier.height(10.dp))
            VariableTextField(action.text, { onChange(action.copy(text = it)) }, "Text", messageContext)
        }
        is SpeakAction -> VariableTextField(action.text, { onChange(action.copy(text = it)) }, "Was soll vorgelesen werden?", messageContext)
        is ClipboardAction -> VariableTextField(action.text, { onChange(action.copy(text = it)) }, "Text für die Zwischenablage", messageContext)
        is WaitAction -> {
            val steps = listOf(1, 2, 3, 5, 10, 15, 30, 45, 60, 120, 300, 600, 1800, 3600)
            val index = steps.indexOfFirst { it >= action.seconds }.let { if (it < 0) steps.lastIndex else it }
            OptionRow("Dauer") {
                Stepper(
                    if (action.seconds < 60) "${action.seconds} s" else "${action.seconds / 60} Min",
                    onDecrement = { onChange(action.copy(seconds = steps[(index - 1).coerceAtLeast(0)])) },
                    onIncrement = { onChange(action.copy(seconds = steps[(index + 1).coerceAtMost(steps.lastIndex)])) },
                )
            }
        }
        is VibrateAction -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VibratePattern.entries.forEach { pattern ->
                ChoiceChip(pattern.label(), action.pattern == pattern, { onChange(action.copy(pattern = pattern)) })
            }
        }
        is FlashlightAction -> SegmentedControl(
            ToggleMode.entries.map { it.label() },
            action.mode.ordinal,
            { onChange(action.copy(mode = ToggleMode.entries[it])) },
        )
        is VolumeAction -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioStream.entries.forEach { stream ->
                    ChoiceChip(stream.label(), action.stream == stream, { onChange(action.copy(stream = stream)) })
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${action.percent} %",
                    style = ByType.headline,
                    color = colors.text,
                    modifier = Modifier.width(60.dp),
                )
                Slider(
                    value = action.percent.toFloat(),
                    onValueChange = { onChange(action.copy(percent = (it / 5).toInt() * 5)) },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accent,
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.fieldFill,
                    ),
                )
            }
        }
        is RingerAction -> {
            SegmentedControl(
                RingerMode.entries.map { it.label() },
                action.mode.ordinal,
                { onChange(action.copy(mode = RingerMode.entries[it])) },
            )
            if (action.mode == RingerMode.SILENT) {
                Text(
                    "Benötigt Zugriff auf „Bitte nicht stören“ (Einstellungen → Berechtigungen).",
                    style = ByType.footnote,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        is OpenAppAction -> Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedRectangle(16.dp))
                .background(colors.fieldFill)
                .clickable {
                    sheets.show {
                        AppPickerSheet(it, "App wählen") { app ->
                            onChange(action.copy(packageName = app.packageName, label = app.label))
                        }
                    }
                }
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                action.label.ifBlank { "App auswählen" },
                style = ByType.body,
                color = if (action.label.isBlank()) colors.textTertiary else colors.text,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = colors.textTertiary)
        }
        is OpenUrlAction -> GlassTextField(
            action.url,
            { onChange(action.copy(url = it)) },
            placeholder = "https://",
            keyboardType = KeyboardType.Uri,
        )
        is WebhookAction -> {
            SegmentedControl(
                HttpMethod.entries.map { it.name },
                action.method.ordinal,
                { onChange(action.copy(method = HttpMethod.entries[it])) },
            )
            Spacer(Modifier.height(10.dp))
            GlassTextField(action.url, { onChange(action.copy(url = it)) }, placeholder = "https://", keyboardType = KeyboardType.Uri)
            if (action.method == HttpMethod.POST) {
                Spacer(Modifier.height(10.dp))
                VariableTextField(
                    action.body,
                    { onChange(action.copy(body = it)) },
                    "Inhalt, z. B. {\"text\": \"{nachricht}\"}",
                    messageContext,
                )
            }
        }
    }
}

/** Textfeld mit antippbaren Variablen wie {name} oder {uhrzeit}. */
@Composable
fun VariableTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    messageContext: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = ByTheme.colors
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    LaunchedEffect(value) {
        if (value != field.text) field = TextFieldValue(value, TextRange(value.length))
    }
    Column(modifier) {
        GlassTextFieldValue(
            value = field,
            onValueChange = {
                field = it
                if (it.text != value) onValueChange(it.text)
            },
            placeholder = placeholder,
            singleLine = false,
            minLines = 2,
        )
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Variables.all.filter { messageContext || !it.messageOnly }.forEach { variable ->
                Text(
                    "+ ${variable.label}",
                    style = ByType.footnote.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accent,
                    modifier = Modifier
                        .clip(Capsule())
                        .background(colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.10f))
                        .clickable {
                            val start = field.selection.min.coerceIn(0, field.text.length)
                            val end = field.selection.max.coerceIn(0, field.text.length)
                            val text = field.text.replaceRange(start, end, variable.token)
                            field = TextFieldValue(text, TextRange(start + variable.token.length))
                            onValueChange(text)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}
