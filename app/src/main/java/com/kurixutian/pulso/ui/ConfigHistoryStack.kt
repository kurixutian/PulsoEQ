package com.kurixutian.pulso.ui

import com.kurixutian.pulso.engine.math.PulsoDspConfig

/**
 * Pure-Kotlin bounded Undo/Redo stack (`maxDepth = 20`) for committed DSP snapshots.
 * Clears redo history whenever a new edit is pushed.
 */
class ConfigHistoryStack(private val maxDepth: Int = DEFAULT_MAX_DEPTH) {
    private val undoStack = ArrayDeque<PulsoDspConfig>()
    private val redoStack = ArrayDeque<PulsoDspConfig>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoSize: Int get() = undoStack.size
    val redoSize: Int get() = redoStack.size

    fun recordBeforeChange(previous: PulsoDspConfig, next: PulsoDspConfig) {
        if (previous == next) return
        if (undoStack.lastOrNull() == previous) {
            redoStack.clear()
            return
        }
        undoStack.addLast(previous)
        while (undoStack.size > maxDepth) undoStack.removeFirst()
        redoStack.clear()
    }

    fun undo(current: PulsoDspConfig): PulsoDspConfig? {
        if (undoStack.isEmpty()) return null
        val prev = undoStack.removeLast()
        redoStack.addLast(current)
        while (redoStack.size > maxDepth) redoStack.removeFirst()
        return prev
    }

    fun redo(current: PulsoDspConfig): PulsoDspConfig? {
        if (redoStack.isEmpty()) return null
        val next = redoStack.removeLast()
        undoStack.addLast(current)
        while (undoStack.size > maxDepth) undoStack.removeFirst()
        return next
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }

    companion object {
        const val DEFAULT_MAX_DEPTH = 20
    }
}
