package com.bymation.ui.editor

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.bymation.data.Action
import com.bymation.data.ClipboardAction
import com.bymation.data.FlashlightAction
import com.bymation.data.MarkReadAction
import com.bymation.data.NotifyAction
import com.bymation.data.OpenAppAction
import com.bymation.data.OpenUrlAction
import com.bymation.data.ReplyAction
import com.bymation.data.RingerAction
import com.bymation.data.SendSmsAction
import com.bymation.data.SpeakAction
import com.bymation.data.VibrateAction
import com.bymation.data.VolumeAction
import com.bymation.data.WaitAction
import com.bymation.data.WebhookAction
import com.bymation.engine.label
import com.bymation.ui.components.AppIcons
import com.bymation.ui.components.GlassTextField
import com.bymation.ui.components.IconBadge
import com.bymation.ui.components.ListRow
import com.bymation.ui.components.PrimaryButton
import com.bymation.ui.components.SectionLabel
import com.bymation.ui.components.Separator
import com.bymation.ui.components.SheetHeader
import com.bymation.ui.components.SheetScope
import com.bymation.ui.components.visual
import com.bymation.ui.theme.ByTheme
import com.bymation.ui.theme.TilePalette
import com.bymation.ui.theme.tileBrush
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------------
// Auslöser wählen
// ---------------------------------------------------------------------------

enum class TriggerKind(val title: String, val subtitle: String, val icon: ImageVector, val color: Int) {
    MESSAGE("Nachricht empfangen", "Automatisch auf SMS, WhatsApp & Co. antworten", Icons.AutoMirrored.Rounded.Chat, 1),
    TIME("Uhrzeit", "Täglich oder an bestimmten Wochentagen", Icons.Rounded.Schedule, 4),
    CHARGER("Ladegerät", "Beim Verbinden oder Trennen", Icons.Rounded.Power, 3),
    BATTERY("Akkustand", "Wenn der Akku einen Wert erreicht", Icons.Rounded.BatteryAlert, 6),
}

@Composable
fun ColumnScope.TriggerPickerSheet(scope: SheetScope, onPick: (TriggerKind) -> Unit) {
    SheetHeader("Neue Automation", scope::dismiss, subtitle = "Wann soll etwas passieren?")
    Column(Modifier.padding(horizontal = 14.dp).padding(bottom = 16.dp)) {
        TriggerKind.entries.forEachIndexed { index, kind ->
            if (index > 0) Separator(inset = 56.dp)
            ListRow(
                title = kind.title,
                subtitle = kind.subtitle,
                icon = kind.icon,
                iconColor = kind.color,
                onClick = { scope.dismiss(); onPick(kind) },
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Aktion hinzufügen
// ---------------------------------------------------------------------------

data class ActionSpec(val category: String, val description: String, val create: () -> Action) {
    val sample: Action = create()
}

val ActionCatalog = listOf(
    ActionSpec("Nachrichten", "Antwortet automatisch auf die eingegangene Nachricht") { ReplyAction() },
    ActionSpec("Nachrichten", "Markiert den Chat in der App als gelesen") { MarkReadAction() },
    ActionSpec("Nachrichten", "Schickt eine SMS an eine Nummer") { SendSmsAction() },
    ActionSpec("Hinweise", "Zeigt eine eigene Mitteilung an") { NotifyAction(title = "ByMation") },
    ActionSpec("Hinweise", "Liest einen Text laut vor") { SpeakAction() },
    ActionSpec("Hinweise", "Lässt das Telefon vibrieren") { VibrateAction() },
    ActionSpec("Gerät", "Schaltet die Taschenlampe") { FlashlightAction() },
    ActionSpec("Gerät", "Stellt die Lautstärke ein") { VolumeAction() },
    ActionSpec("Gerät", "Ton, Vibration oder Lautlos") { RingerAction() },
    ActionSpec("Apps & Web", "Startet eine installierte App") { OpenAppAction() },
    ActionSpec("Apps & Web", "Öffnet eine Webseite") { OpenUrlAction() },
    ActionSpec("Apps & Web", "Sendet eine HTTP-Anfrage (z. B. Smart Home)") { WebhookAction() },
    ActionSpec("Apps & Web", "Kopiert Text in die Zwischenablage") { ClipboardAction() },
    ActionSpec("Ablauf", "Wartet, bevor es weitergeht") { WaitAction() },
)

@Composable
fun ColumnScope.ActionPickerSheet(scope: SheetScope, messageContext: Boolean, onPick: (Action) -> Unit) {
    var query by remember { mutableStateOf("") }
    SheetHeader("Aktion hinzufügen", scope::dismiss)
    GlassTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = "Aktionen durchsuchen",
        modifier = Modifier.padding(horizontal = 16.dp),
        trailing = { Icon(Icons.Rounded.Search, null, tint = ByTheme.colors.textTertiary) },
    )
    val specs = ActionCatalog
        .filter { messageContext || it.category != "Nachrichten" || it.sample is SendSmsAction }
        .filter {
            query.isBlank() || it.sample.label().contains(query, true) || it.description.contains(query, true)
        }
    LazyColumn(
        Modifier.fillMaxWidth().weight(1f, fill = false),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 20.dp),
    ) {
        specs.groupBy { it.category }.forEach { (category, items) ->
            item(key = "h-$category") { SectionLabel(category, Modifier.padding(top = 8.dp)) }
            items.forEachIndexed { index, spec ->
                item(key = spec.sample.label()) {
                    if (index > 0) Separator(inset = 44.dp)
                    val visual = spec.sample.visual()
                    ListRow(
                        title = spec.sample.label(),
                        subtitle = spec.description,
                        icon = visual.icon,
                        iconColor = visual.color,
                        onClick = { scope.dismiss(); onPick(spec.create()) },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Symbol & Farbe
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.IconPickerSheet(
    scope: SheetScope,
    icon: String,
    color: Int,
    onChange: (icon: String, color: Int) -> Unit,
) {
    var currentIcon by remember { mutableStateOf(icon) }
    var currentColor by remember { mutableStateOf(color) }
    SheetHeader("Symbol & Farbe", scope::dismiss)
    Column(
        Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp),
    ) {
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
            IconBadge(AppIcons.get(currentIcon), currentColor, size = 76.dp, cornerRadius = 24.dp)
        }
        SectionLabel("Farbe")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(vertical = 8.dp),
        ) {
            TilePalette.indices.forEach { index ->
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(tileBrush(index))
                        .then(
                            if (index == currentColor) {
                                Modifier.border(3.dp, ByTheme.colors.text.copy(alpha = 0.85f), CircleShape)
                            } else {
                                Modifier
                            },
                        )
                        .clickable {
                            currentColor = index
                            onChange(currentIcon, index)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (index == currentColor) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
        SectionLabel("Symbol")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
        ) {
            AppIcons.catalog.forEach { (key, vector) ->
                val selected = key == currentIcon
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedRectangle(14.dp))
                        .background(if (selected) ByTheme.colors.accent else ByTheme.colors.fieldFill)
                        .clickable {
                            currentIcon = key
                            onChange(key, currentColor)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(vector, key, tint = if (selected) Color.White else ByTheme.colors.text, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// App wählen
// ---------------------------------------------------------------------------

data class InstalledApp(val packageName: String, val label: String, val icon: ImageBitmap?)

suspend fun loadLaunchableApps(context: Context): List<InstalledApp> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    @Suppress("DEPRECATION")
    pm.queryIntentActivities(intent, 0)
        .distinctBy { it.activityInfo.packageName }
        .filter { it.activityInfo.packageName != context.packageName }
        .map { info ->
            InstalledApp(
                packageName = info.activityInfo.packageName,
                label = info.loadLabel(pm).toString(),
                icon = runCatching { info.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull(),
            )
        }
        .sortedBy { it.label.lowercase() }
}

@Composable
fun ColumnScope.AppPickerSheet(scope: SheetScope, title: String, onPick: (InstalledApp) -> Unit) {
    val context = LocalContext.current
    val apps by produceState<List<InstalledApp>?>(null) { value = loadLaunchableApps(context) }
    var query by remember { mutableStateOf("") }
    SheetHeader(title, scope::dismiss)
    GlassTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = "Apps durchsuchen",
        modifier = Modifier.padding(horizontal = 16.dp),
        trailing = { Icon(Icons.Rounded.Search, null, tint = ByTheme.colors.textTertiary) },
    )
    val list = apps
    if (list == null) {
        Text(
            "Apps werden geladen …",
            color = ByTheme.colors.textSecondary,
            modifier = Modifier.padding(24.dp),
        )
        return
    }
    val filtered = list.filter { query.isBlank() || it.label.contains(query, true) }
    LazyColumn(
        Modifier.fillMaxWidth().weight(1f, fill = false),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
    ) {
        items(filtered, key = { it.packageName }) { app ->
            ListRow(
                title = app.label,
                leading = { AppIconImage(app) },
                onClick = { scope.dismiss(); onPick(app) },
            )
            Separator(inset = 44.dp)
        }
        if (filtered.isEmpty()) {
            item { Text("Keine passende App", color = ByTheme.colors.textSecondary, modifier = Modifier.padding(8.dp)) }
        }
    }
}

@Composable
fun AppIconImage(app: InstalledApp, modifier: Modifier = Modifier) {
    val bitmap = app.icon
    if (bitmap != null) Image(bitmap, null, modifier.size(32.dp)) else Spacer(modifier.size(32.dp))
}

// ---------------------------------------------------------------------------
// Uhrzeit
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColumnScope.TimePickerSheet(
    scope: SheetScope,
    title: String,
    hour: Int,
    minute: Int,
    onPick: (hour: Int, minute: Int) -> Unit,
) {
    val state = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = true)
    val colors = ByTheme.colors
    SheetHeader(title, scope::dismiss)
    Column(
        Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TimePicker(
            state = state,
            colors = TimePickerDefaults.colors(
                clockDialColor = colors.fieldFill,
                clockDialSelectedContentColor = colors.onAccent,
                selectorColor = colors.accent,
                containerColor = Color.Transparent,
                timeSelectorSelectedContainerColor = colors.accent.copy(alpha = 0.22f),
                timeSelectorSelectedContentColor = colors.text,
            ),
        )
        PrimaryButton(
            "Übernehmen",
            onClick = {
                onPick(state.hour, state.minute)
                scope.dismiss()
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(18.dp))
    }
}

// ---------------------------------------------------------------------------
// Kontakt wählen (ohne Kontakte-Berechtigung: Android gibt nur den gewählten Eintrag frei)
// ---------------------------------------------------------------------------

@Composable
fun rememberContactPicker(onPicked: (name: String?, number: String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode != Activity.RESULT_OK || uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ),
                null, null, null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val number = cursor.getString(0).orEmpty()
                    val name = cursor.getString(1)
                    if (number.isNotBlank()) onPicked(name, number)
                }
            }
        }
    }
    return {
        runCatching {
            launcher.launch(
                Intent(Intent.ACTION_PICK).setType(ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE),
            )
        }
    }
}
