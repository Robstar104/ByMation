package com.bymation.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.bymation.ui.LocalNavigator
import com.bymation.ui.Screen
import com.bymation.ui.Tab
import com.bymation.ui.components.LiquidIconButton
import com.bymation.ui.components.LiquidTabBar
import com.bymation.ui.components.LocalSheets
import com.bymation.ui.editor.TriggerPickerSheet
import com.bymation.ui.editor.newAutomation
import com.bymation.ui.editor.newShortcut
import com.bymation.ui.openEditor
import com.bymation.ui.theme.ByTheme

@Composable
fun homeContentPadding(): PaddingValues {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return PaddingValues(start = 16.dp, end = 16.dp, top = top + 60.dp, bottom = bottom + 108.dp)
}

@Composable
fun HomeContent() {
    val navigator = LocalNavigator.current
    val padding = homeContentPadding()
    Crossfade(navigator.tab, animationSpec = tween(260), label = "tabs") { tab ->
        when (tab) {
            Tab.SHORTCUTS -> ShortcutsTab(padding)
            Tab.AUTOMATION -> AutomationsTab(padding)
            Tab.GALLERY -> GalleryTab(padding)
            Tab.LOG -> LogTab(padding)
        }
    }
}

@Composable
fun HomeChrome() {
    val navigator = LocalNavigator.current
    val sheets = LocalSheets.current
    val colors = ByTheme.colors
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(Modifier.fillMaxSize()) {
        // Weiche Kante oben, damit gescrollter Inhalt unter der Statusleiste verschwindet.
        Box(
            Modifier
                .fillMaxWidth()
                .height(statusTop + 28.dp)
                .background(Brush.verticalGradient(listOf(colors.bgTop.copy(alpha = 0.92f), colors.bgTop.copy(alpha = 0f)))),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(navBottom + 70.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, colors.bgBottom.copy(alpha = 0.55f)))),
        )

        Row(
            Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            AnimatedVisibility(
                navigator.tab == Tab.SHORTCUTS || navigator.tab == Tab.AUTOMATION,
                enter = fadeIn() + scaleIn(initialScale = 0.6f),
                exit = fadeOut() + scaleOut(targetScale = 0.6f),
            ) {
                Row {
                    LiquidIconButton(
                        Icons.Rounded.Add,
                        if (navigator.tab == Tab.SHORTCUTS) "Neuer Kurzbefehl" else "Neue Automation",
                        onClick = {
                            if (navigator.tab == Tab.SHORTCUTS) {
                                navigator.openEditor(newShortcut(), isNew = true)
                            } else {
                                sheets.show { scope ->
                                    TriggerPickerSheet(scope) { kind -> navigator.openEditor(newAutomation(kind), isNew = true) }
                                }
                            }
                        },
                        accent = true,
                    )
                    Spacer(Modifier.width(10.dp))
                }
            }
            LiquidIconButton(Icons.Rounded.Settings, "Einstellungen", { navigator.push(Screen.Settings) })
        }

        LiquidTabBar(
            tabs = Tab.entries,
            selected = navigator.tab,
            onSelect = { navigator.tab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
        )
    }
}
