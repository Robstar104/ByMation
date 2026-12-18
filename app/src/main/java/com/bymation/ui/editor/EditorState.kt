package com.bymation.ui.editor

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bymation.data.Action
import com.bymation.data.Automation
import com.bymation.data.MessageTrigger
import com.bymation.data.ReplyAction
import com.bymation.data.Trigger

/** Bearbeitungszustand eines Kurzbefehls bzw. einer Automation (wird erst mit „Fertig“ gespeichert). */
@Stable
class EditorState(initial: Automation, val isNew: Boolean) {
    private val original = initial
    var draft by mutableStateOf(initial)
        private set

    /** Stabile Schlüssel für die Aktionsliste (für Animationen beim Verschieben). */
    val actionKeys = mutableStateListOf<Long>().apply { repeat(initial.actions.size) { add(nextKey++) } }

    val isDirty: Boolean get() = draft != original
    val isShortcut: Boolean get() = draft.trigger == null

    fun update(transform: (Automation) -> Automation) {
        draft = transform(draft)
    }

    fun setTrigger(trigger: Trigger) = update { it.copy(trigger = trigger) }

    inline fun <reified T : Trigger> updateTrigger(crossinline transform: (T) -> T) {
        val current = draft.trigger as? T ?: return
        setTrigger(transform(current))
    }

    fun addAction(action: Action) {
        update { it.copy(actions = it.actions + action) }
        actionKeys.add(nextKey++)
    }

    fun updateAction(index: Int, action: Action) = update { automation ->
        automation.copy(actions = automation.actions.toMutableList().also { if (index in it.indices) it[index] = action })
    }

    fun removeAction(index: Int) {
        if (index !in draft.actions.indices) return
        update { automation -> automation.copy(actions = automation.actions.toMutableList().also { it.removeAt(index) }) }
        actionKeys.removeAt(index)
    }

    fun moveAction(index: Int, delta: Int) {
        val target = index + delta
        if (index !in draft.actions.indices || target !in draft.actions.indices) return
        update { automation ->
            automation.copy(actions = automation.actions.toMutableList().also { it.add(target, it.removeAt(index)) })
        }
        actionKeys.add(target, actionKeys.removeAt(index))
    }

    val hasMessageTrigger: Boolean get() = draft.trigger is MessageTrigger
    val hasReply: Boolean get() = draft.actions.any { it is ReplyAction }

    private companion object {
        var nextKey = 1L
    }
}
