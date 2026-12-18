package com.bymation.ui

import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bymation.ByMationApp
import com.bymation.ui.components.LocalSheets
import com.bymation.ui.components.LocalToasts
import com.bymation.ui.components.SheetController
import com.bymation.ui.components.SheetHost
import com.bymation.ui.components.ToastController
import com.bymation.ui.components.ToastHost
import com.bymation.ui.editor.EditorChrome
import com.bymation.ui.editor.EditorContent
import com.bymation.ui.glass.LiquidBackground
import com.bymation.ui.glass.LocalBackgroundBackdrop
import com.bymation.ui.glass.LocalScreenBackdrop
import com.bymation.ui.screens.HomeChrome
import com.bymation.ui.screens.HomeContent
import com.bymation.ui.screens.SettingsChrome
import com.bymation.ui.screens.SettingsContent
import com.bymation.ui.theme.ByMationTheme
import com.bymation.ui.theme.isDarkTheme
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * Aufbau in Ebenen (wie bei Liquid Glass):
 *  1. Bewegter Hintergrund  → Quelle für das Milchglas der Inhaltskarten
 *  2. Inhalt des Bildschirms → zusammen mit 1. Quelle für das schwebende Glas
 *  3. Schwebende Bedienelemente (Tab-Leiste, Knöpfe), Sheets und Toasts
 */
@Composable
fun AppRoot(app: ByMationApp, navigator: Navigator = remember { Navigator() }) {
    val settings by app.settings.settings.collectAsStateWithLifecycle()
    val dark = isDarkTheme(settings.theme)
    val sheets = remember { SheetController() }
    val toasts = remember { ToastController() }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    ByMationTheme(dark = dark) {
        val backgroundBackdrop = rememberLayerBackdrop()
        val screenBackdrop = rememberLayerBackdrop()
        CompositionLocalProvider(
            LocalApp provides app,
            LocalNavigator provides navigator,
            LocalSheets provides sheets,
            LocalToasts provides toasts,
            LocalBackgroundBackdrop provides backgroundBackdrop,
            LocalScreenBackdrop provides screenBackdrop,
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().layerBackdrop(screenBackdrop)) {
                    LiquidBackground(
                        Modifier.fillMaxSize().layerBackdrop(backgroundBackdrop),
                        animated = settings.animatedBackground,
                    )
                    AnimatedContent(
                        targetState = navigator.current,
                        transitionSpec = { screenTransition(navigator, initialState) },
                        label = "screens",
                    ) { screen ->
                        when (screen) {
                            Screen.Home -> HomeContent()
                            is Screen.Editor -> EditorContent(screen.state)
                            Screen.Settings -> SettingsContent()
                        }
                    }
                }
                AnimatedContent(
                    targetState = navigator.current,
                    transitionSpec = {
                        (fadeIn(tween(220, delayMillis = 80)) + scaleIn(initialScale = 0.92f))
                            .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.96f))
                    },
                    label = "chrome",
                ) { screen ->
                    when (screen) {
                        Screen.Home -> HomeChrome()
                        is Screen.Editor -> EditorChrome(screen.state)
                        Screen.Settings -> SettingsChrome()
                    }
                }
                SheetHost(sheets)
                ToastHost(toasts)
            }
        }
    }
}

private fun screenTransition(navigator: Navigator, initial: Screen): ContentTransform {
    val pushing = navigator.stack.contains(initial)
    val spec = spring<IntOffset>(dampingRatio = 0.9f, stiffness = 500f)
    return if (pushing) {
        (slideInHorizontally(spec) { it / 3 } + fadeIn(tween(220)))
            .togetherWith(slideOutHorizontally(spec) { -it / 8 } + fadeOut(tween(160)))
    } else {
        (slideInHorizontally(spec) { -it / 8 } + fadeIn(tween(220)))
            .togetherWith(slideOutHorizontally(spec) { it / 3 } + fadeOut(tween(160)))
    }
}
