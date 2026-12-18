package com.bymation.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import com.bymation.ByMationApp
import com.bymation.ui.editor.EditorState

enum class Tab(val label: String, val icon: ImageVector) {
    SHORTCUTS("Kurzbefehle", Icons.Rounded.GridView),
    AUTOMATION("Automation", Icons.Rounded.AutoMode),
    GALLERY("Galerie", Icons.Rounded.AutoAwesome),
    LOG("Verlauf", Icons.Rounded.History),
}

sealed interface Screen {
    data object Home : Screen
    class Editor(val state: EditorState) : Screen
    data object Settings : Screen
}

@Stable
class Navigator {
    val stack = mutableStateListOf<Screen>(Screen.Home)
    var tab by mutableStateOf(Tab.SHORTCUTS)

    val current: Screen get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1

    fun push(screen: Screen) {
        stack.add(screen)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }
}

fun Navigator.openEditor(automation: com.bymation.data.Automation, isNew: Boolean) {
    push(Screen.Editor(EditorState(automation, isNew)))
}

val LocalApp = staticCompositionLocalOf<ByMationApp> { error("Keine App") }
val LocalNavigator = staticCompositionLocalOf<Navigator> { error("Kein Navigator") }
