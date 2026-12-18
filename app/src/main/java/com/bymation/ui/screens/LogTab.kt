package com.bymation.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bymation.data.LogEntry
import com.bymation.ui.LocalApp
import com.bymation.ui.components.AppIcons
import com.bymation.ui.components.ConfirmSheetContent
import com.bymation.ui.components.EmptyState
import com.bymation.ui.components.GlassCard
import com.bymation.ui.components.IconBadge
import com.bymation.ui.components.LargeTitle
import com.bymation.ui.components.LocalSheets
import com.bymation.ui.components.SectionLabel
import com.bymation.ui.components.Separator
import com.bymation.ui.components.StatusPill
import com.bymation.ui.components.TextButtonSmall
import com.bymation.ui.theme.ByTheme
import com.bymation.ui.theme.ByType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMANY)
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.GERMANY)

private fun LogEntry.date(): LocalDate = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate()

private fun dayLabel(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "Heute"
        today.minusDays(1) -> "Gestern"
        else -> date.format(dayFormat)
    }
}

@Composable
fun LogTab(contentPadding: PaddingValues) {
    val app = LocalApp.current
    val sheets = LocalSheets.current
    val entries by app.log.entries.collectAsStateWithLifecycle()
    val grouped = remember(entries) { entries.groupBy { it.date() } }

    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "title") {
            LargeTitle(
                "Verlauf",
                subtitle = if (entries.isEmpty()) "Alles, was automatisch passiert ist" else "${entries.size} Einträge",
                trailing = if (entries.isEmpty()) {
                    null
                } else {
                    {
                        TextButtonSmall("Leeren", {
                            sheets.show { scope ->
                                ConfirmSheetContent(
                                    title = "Verlauf leeren?",
                                    text = "Alle Einträge werden entfernt. Deine Automationen bleiben erhalten.",
                                    confirmLabel = "Leeren",
                                    onConfirm = { scope.dismiss(); app.log.clear() },
                                    onCancel = scope::dismiss,
                                )
                            }
                        })
                    }
                },
            )
        }
        if (entries.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Rounded.History,
                    title = "Noch nichts passiert",
                    text = "Hier siehst du, wann deine Automationen gelaufen sind – inklusive jeder automatischen Antwort.",
                    color = 9,
                )
            }
        }
        grouped.forEach { (date, dayEntries) ->
            item(key = "day-$date") { SectionLabel(dayLabel(date)) }
            item(key = "card-$date") {
                GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                    dayEntries.forEachIndexed { index, entry ->
                        if (index > 0) Separator(inset = 48.dp)
                        LogRow(entry)
                    }
                }
            }
        }
    }
}

@Composable
private fun LogRow(entry: LogEntry) {
    val colors = ByTheme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
        IconBadge(AppIcons.get(entry.icon), entry.color, size = 34.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    entry.automationName,
                    style = ByType.callout.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    Instant.ofEpochMilli(entry.time).atZone(ZoneId.systemDefault()).format(timeFormat),
                    style = ByType.footnote,
                    color = colors.textTertiary,
                )
            }
            Text(entry.title, style = ByType.footnote, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (entry.detail.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    entry.detail,
                    style = ByType.footnote,
                    color = colors.text.copy(alpha = 0.85f),
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!entry.success) {
                Spacer(Modifier.height(6.dp))
                StatusPill("Fehler", colors.danger)
            }
        }
    }
}
