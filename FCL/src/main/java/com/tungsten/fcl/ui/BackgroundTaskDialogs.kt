package com.tungsten.fcl.ui

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

data class HiddenTaskDialog(
    val id: Long,
    val title: String,
    val speedText: String,
    val dialog: TaskDialog
)

/**
 * Tracks TaskDialog instances that the user minimized ("Ẩn") so they keep running
 * with live listeners intact and can be restored or canceled from the Zalith2 Task Drawer.
 */
object BackgroundTaskDialogs {
    private val idCounter = AtomicLong(0L)
    private val _hidden = MutableStateFlow<List<HiddenTaskDialog>>(emptyList())
    val hidden: StateFlow<List<HiddenTaskDialog>> = _hidden.asStateFlow()

    @JvmStatic
    fun hide(dialog: TaskDialog, title: String, speedText: String) {
        _hidden.update { current ->
            val existing = current.firstOrNull { it.dialog === dialog }
            if (existing != null) {
                current.map {
                    if (it.dialog === dialog) it.copy(title = title, speedText = speedText) else it
                }
            } else {
                current + HiddenTaskDialog(
                    id = idCounter.incrementAndGet(),
                    title = title,
                    speedText = speedText,
                    dialog = dialog
                )
            }
        }
        runCatching { dialog.hide() }
    }

    @JvmStatic
    fun updateTitle(dialog: TaskDialog, title: String) {
        if (_hidden.value.none { it.dialog === dialog }) return
        _hidden.update { current ->
            current.map { if (it.dialog === dialog) it.copy(title = title) else it }
        }
    }

    @JvmStatic
    fun updateSpeed(dialog: TaskDialog, speedText: String) {
        if (_hidden.value.none { it.dialog === dialog }) return
        _hidden.update { current ->
            current.map { if (it.dialog === dialog) it.copy(speedText = speedText) else it }
        }
    }

    @JvmStatic
    fun restore(dialog: TaskDialog) {
        remove(dialog)
        runCatching { dialog.show() }
    }

    @JvmStatic
    fun remove(dialog: TaskDialog) {
        if (_hidden.value.none { it.dialog === dialog }) return
        _hidden.update { current -> current.filterNot { it.dialog === dialog } }
    }

    @JvmStatic
    fun clearForContext(context: Context) {
        val toRemove = _hidden.value.filter { it.dialog.ownerContext === context }
        if (toRemove.isEmpty()) return
        _hidden.update { current -> current.filterNot { it.dialog.ownerContext === context } }
        toRemove.forEach { entry ->
            runCatching { entry.dialog.dismiss() }
        }
    }
}
