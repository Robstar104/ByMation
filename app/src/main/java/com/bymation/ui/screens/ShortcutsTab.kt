package com.bymation.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bymation.RunShortcutActivity
import com.bymation.data.Automation
import com.bymation.ui.LocalApp
import com.bymation.ui.LocalNavigator
import com.bymation.ui.openEditor
import com.bymation.ui.components.AppIcons
import com.bymation.ui.components.EmptyState
import com.bymation.ui.components.IconBadge
import com.bymation.ui.components.LargeTitle
import com.bymation.ui.components.ListRow
import com.bymation.ui.components.LocalSheets
import com.bymation.ui.components.LocalToasts
import com.bymation.ui.components.PrimaryButton
import com.bymation.ui.components.Separator
import com.bymation.ui.components.ConfirmSheetContent
import com.bymation.ui.editor.newShortcut
import com.bymation.ui.glass.pressEffect
import com.bymation.ui.glass.tileSheen
import com.bymation.ui.theme.ByTheme
import com.bymation.ui.theme.ByType
import com.bymation.ui.theme.tileBrush
import com.bymation.ui.theme.tileColors
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class RunStatus { IDLE, RUNNING, DONE, FAILED }

@Composable
fun ShortcutsTab(contentPadding: PaddingValues) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val sheets = LocalSheets.current
    val all by app.automations.automations.collectAsStateWithLifecycle()
    val shortcuts = all.filter { it.isShortcut }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        contentPadding = contentPadding,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "title") {
            LargeTitle(
                "Kurzbefehle",
                subtitle = when (shortcuts.size) {
                    0 -> "Mehrere Aktionen, ein Tipp"
                    1 -> "1 Kurzbefehl"
                    else -> "${shortcuts.size} Kurzbefehle"
                },
            )
        }
        if (shortcuts.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                EmptyState(
                    icon = Icons.Rounded.GridView,
                    title = "Noch keine Kurzbefehle",
                    text = "Bündle Aktionen wie „Taschenlampe“, „SMS senden“ oder „Lautstärke“ und starte sie mit einem Tipp – auch direkt vom Startbildschirm.",
                    color = 0,
                    action = {
                        PrimaryButton("Kurzbefehl erstellen", { navigator.openEditor(newShortcut(), isNew = true) })
                    },
                )
            }
        }
        items(shortcuts, key = { it.id }) { shortcut ->
            ShortcutTile(
                shortcut = shortcut,
                onEdit = { navigator.openEditor(shortcut, isNew = false) },
                onMenu = { sheets.show { scope -> ShortcutMenu(shortcut, scope) } },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortcutTile(shortcut: Automation, onEdit: () -> Unit, onMenu: () -> Unit) {
    val app = LocalApp.current
    val toasts = LocalToasts.current
    val colors = ByTheme.colors
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(RunStatus.IDLE) }
    val shape = RoundedRectangle(26.dp)
    val interaction = remember { MutableInteractionSource() }
    val glow = tileColors(shortcut.color).second

    fun run() {
        if (status == RunStatus.RUNNING) return
        status = RunStatus.RUNNING
        scope.launch {
            val summary = app.engine.runNow(shortcut).await()
            status = if (summary.success) RunStatus.DONE else RunStatus.FAILED
            if (!summary.success) {
                toasts.show(summary.steps.firstOrNull { !it.success }?.summary ?: "Fehlgeschlagen", Icons.Rounded.ErrorOutline, colors.danger)
            }
            delay(1600)
            status = RunStatus.IDLE
        }
    }

    Box(
        Modifier
            .aspectRatio(1.32f)
            .pressEffect(interaction, 0.94f)
            .shadow(16.dp, shape, ambientColor = glow, spotColor = glow)
            .clip(shape)
            .background(tileBrush(shortcut.color))
            .tileSheen(shape)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = ::run,
                onLongClick = onMenu,
            )
            .padding(14.dp),
    ) {
        Icon(
            AppIcons.get(shortcut.icon),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(30.dp),
        )
        Box(Modifier.align(Alignment.TopEnd)) {
            AnimatedContent(
                status,
                transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.6f)) togetherWith fadeOut() },
                label = "status",
            ) { current ->
                when (current) {
                    RunStatus.RUNNING -> CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp).padding(2.dp),
                    )
                    RunStatus.DONE -> StatusDot(Icons.Rounded.Check)
                    RunStatus.FAILED -> StatusDot(Icons.Rounded.ErrorOutline)
                    RunStatus.IDLE -> Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.24f))
                            .clickable(onClick = onEdit),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, "Bearbeiten", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        Text(
            shortcut.name,
            style = ByType.headline.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

@Composable
private fun StatusDot(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(
        Modifier.size(28.dp).clip(CircleShape).background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Color.Black.copy(alpha = 0.75f), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.ShortcutMenu(
    shortcut: Automation,
    scope: com.bymation.ui.components.SheetScope,
) {
    val app = LocalApp.current
    val navigator = LocalNavigator.current
    val toasts = LocalToasts.current
    val sheets = LocalSheets.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val colors = ByTheme.colors
    val painter = rememberVectorPainter(AppIcons.get(shortcut.icon))

    Row(Modifier.padding(horizontal = 22.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(AppIcons.get(shortcut.icon), shortcut.color, size = 46.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(shortcut.name, style = ByType.title3, color = colors.text)
            Text(
                "${shortcut.actions.size} Aktion${if (shortcut.actions.size == 1) "" else "en"}",
                style = ByType.footnote,
                color = colors.textSecondary,
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 18.dp)) {
        ListRow("Ausführen", icon = Icons.Rounded.PlayArrow, iconColor = 3, onClick = {
            scope.dismiss()
            app.engine.runNow(shortcut)
            toasts.show("„${shortcut.name}“ läuft", Icons.Rounded.PlayArrow, colors.success)
        })
        Separator(inset = 44.dp)
        ListRow("Bearbeiten", icon = Icons.Rounded.Edit, iconColor = 1, onClick = {
            scope.dismiss()
            navigator.openEditor(shortcut, isNew = false)
        })
        Separator(inset = 44.dp)
        ListRow("Duplizieren", icon = Icons.Rounded.ContentCopy, iconColor = 9, onClick = {
            scope.dismiss()
            app.automations.duplicate(shortcut.id)
            toasts.show("Kopie erstellt", Icons.Rounded.ContentCopy)
        })
        Separator(inset = 44.dp)
        ListRow("Zum Startbildschirm", icon = Icons.AutoMirrored.Rounded.AddToHomeScreen, iconColor = 8, onClick = {
            scope.dismiss()
            val ok = pinShortcut(context, shortcut, painter, density)
            if (!ok) toasts.show("Dein Startbildschirm unterstützt das leider nicht", Icons.Rounded.ErrorOutline, colors.warning)
        })
        Separator(inset = 44.dp)
        ListRow("Löschen", icon = Icons.Rounded.DeleteOutline, iconColor = 6, titleColor = colors.danger, onClick = {
            sheets.show { confirm ->
                ConfirmSheetContent(
                    title = "Kurzbefehl löschen?",
                    text = "„${shortcut.name}“ wird endgültig entfernt.",
                    confirmLabel = "Löschen",
                    onConfirm = {
                        confirm.dismiss()
                        app.automations.delete(shortcut.id)
                    },
                    onCancel = confirm::dismiss,
                )
            }
        })
    }
}

/** Legt eine Verknüpfung auf dem Startbildschirm an, die den Kurzbefehl direkt startet. */
fun pinShortcut(context: Context, shortcut: Automation, painter: VectorPainter, density: Density): Boolean {
    if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
    val size = 432
    val bitmap = ImageBitmap(size, size)
    val canvas = androidx.compose.ui.graphics.Canvas(bitmap)
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, canvas, Size(size.toFloat(), size.toFloat())) {
        drawRect(tileBrush(shortcut.color))
        drawRect(
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                start = Offset.Zero,
                end = Offset(size * 0.7f, size.toFloat()),
            ),
        )
        val iconSize = size * 0.36f
        translate((size - iconSize) / 2f, (size - iconSize) / 2f) {
            with(painter) { draw(Size(iconSize, iconSize), colorFilter = ColorFilter.tint(Color.White)) }
        }
    }
    val intent = Intent(context, RunShortcutActivity::class.java)
        .setAction(Intent.ACTION_VIEW)
        .putExtra(RunShortcutActivity.EXTRA_ID, shortcut.id)
    val info = ShortcutInfoCompat.Builder(context, "run-${shortcut.id}")
        .setShortLabel(shortcut.name.take(24).ifBlank { "Kurzbefehl" })
        .setLongLabel(shortcut.name.ifBlank { "Kurzbefehl" })
        .setIcon(IconCompat.createWithAdaptiveBitmap(bitmap.asAndroidBitmap()))
        .setIntent(intent)
        .build()
    return ShortcutManagerCompat.requestPinShortcut(context, info, null)
}
