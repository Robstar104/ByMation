package com.bymation.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.bymation.ui.glass.liquidGlass
import com.bymation.ui.theme.ByTheme
import com.bymation.ui.theme.ByType
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Glas-Sheet (von unten einfahrendes Panel)
// ---------------------------------------------------------------------------

interface SheetScope {
    fun dismiss()
}

@Stable
class SheetController : SheetScope {
    internal var content by mutableStateOf<(@Composable ColumnScope.(SheetScope) -> Unit)?>(null)
    var visible by mutableStateOf(false)
        private set

    fun show(content: @Composable ColumnScope.(SheetScope) -> Unit) {
        this.content = content
        visible = true
    }

    override fun dismiss() {
        visible = false
    }
}

val LocalSheets = staticCompositionLocalOf<SheetController> { error("Kein SheetController") }

@Composable
fun SheetHost(controller: SheetController) {
    val colors = ByTheme.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(0f) }

    LaunchedEffect(controller.visible) { if (controller.visible) drag.snapTo(0f) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxSheetHeight = maxHeight * 0.9f
        AnimatedVisibility(controller.visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(colors.scrim)
                    .clickable(remember { MutableInteractionSource() }, indication = null) { controller.dismiss() },
            )
        }
        AnimatedVisibility(
            visible = controller.visible,
            enter = slideInVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(),
            exit = slideOutVertically(spring(stiffness = Spring.StiffnessMedium)) { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            BackHandler(enabled = controller.visible) { controller.dismiss() }
            val sheetTint = if (colors.isDark) Color(0xFF15142A).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.66f)
            Column(
                Modifier
                    .offset { IntOffset(0, drag.value.roundToInt()) }
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .liquidGlass(
                        shape = RoundedRectangle(36.dp),
                        tint = sheetTint,
                        blur = 26.dp,
                        refractionHeight = 22.dp,
                        refractionAmount = 40.dp,
                        chromaticAberration = false,
                    )
                    .clickable(remember { MutableInteractionSource() }, indication = null) {},
            ) {
                // Griff zum Herunterziehen
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = rememberDraggableState { delta ->
                                scope.launch { drag.snapTo((drag.value + delta).coerceAtLeast(0f)) }
                            },
                            onDragStopped = { velocity ->
                                if (drag.value > with(density) { 110.dp.toPx() } || velocity > 1800f) {
                                    controller.dismiss()
                                } else {
                                    drag.animateTo(0f, spring(dampingRatio = 0.7f))
                                }
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(width = 38.dp, height = 5.dp)
                            .background(colors.textTertiary, Capsule()),
                    )
                }
                controller.content?.invoke(this, controller)
            }
        }
    }
}

/** Standard-Kopfzeile eines Sheets mit Titel und Schließen-Knopf. */
@Composable
fun SheetHeader(title: String, onClose: () -> Unit, modifier: Modifier = Modifier, subtitle: String? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = 22.dp, end = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = ByType.title3, color = ByTheme.colors.text)
            if (subtitle != null) Text(subtitle, style = ByType.footnote, color = ByTheme.colors.textSecondary)
        }
        CircleIconButton(Icons.Rounded.Close, "Schließen", onClose, size = 34.dp)
    }
}

/** Einfache Rückfrage als Sheet. */
@Composable
fun ColumnScope.ConfirmSheetContent(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    destructive: Boolean = true,
) {
    SheetHeader(title, onCancel)
    Text(
        text,
        style = ByType.callout,
        color = ByTheme.colors.textSecondary,
        modifier = Modifier.padding(horizontal = 22.dp),
    )
    Spacer(Modifier.height(20.dp))
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        SecondaryButton("Abbrechen", onCancel, Modifier.weight(1f), color = ByTheme.colors.text)
        Spacer(Modifier.width(12.dp))
        if (destructive) {
            SecondaryButton(confirmLabel, onConfirm, Modifier.weight(1f), color = ByTheme.colors.danger)
        } else {
            PrimaryButton(confirmLabel, onConfirm, Modifier.weight(1f))
        }
    }
    Spacer(Modifier.height(10.dp))
}

// ---------------------------------------------------------------------------
// Toast (kurze Glas-Kapsel oben)
// ---------------------------------------------------------------------------

data class ToastData(val id: Long, val text: String, val icon: ImageVector?, val tint: Color?)

@Stable
class ToastController {
    var current by mutableStateOf<ToastData?>(null)
        internal set
    private var counter = 0L

    fun show(text: String, icon: ImageVector? = null, tint: Color? = null) {
        current = ToastData(++counter, text, icon, tint)
    }
}

val LocalToasts = staticCompositionLocalOf<ToastController> { error("Kein ToastController") }

@Composable
fun ToastHost(controller: ToastController) {
    val data = controller.current
    var last by remember { mutableStateOf<ToastData?>(null) }
    if (data != null) last = data
    LaunchedEffect(data?.id) {
        if (data != null) {
            delay(2600)
            if (controller.current?.id == data.id) controller.current = null
        }
    }
    Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = data != null,
            enter = slideInVertically(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)) { -it } +
                scaleIn(initialScale = 0.85f) + fadeIn(),
            exit = slideOutVertically { -it } + scaleOut(targetScale = 0.9f) + fadeOut(),
        ) {
            val shown = last ?: return@AnimatedVisibility
            Row(
                Modifier
                    .padding(top = 8.dp, start = 24.dp, end = 24.dp)
                    .widthIn(max = 420.dp)
                    .liquidGlass(Capsule(), refractionHeight = 12.dp, refractionAmount = 24.dp)
                    .clickable { controller.current = null }
                    .padding(horizontal = 18.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (shown.icon != null) {
                    Icon(shown.icon, null, tint = shown.tint ?: ByTheme.colors.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    shown.text,
                    style = ByType.callout.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                    color = ByTheme.colors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
