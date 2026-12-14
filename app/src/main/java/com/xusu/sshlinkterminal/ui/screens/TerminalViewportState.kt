package com.xusu.sshlinkterminal.ui.screens

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal data class TerminalPtySize(val cols: Int, val rows: Int)

@Stable
internal class TerminalViewportState(initialPtyCols: Int, initialPtyRows: Int) {
    var followBottom by mutableStateOf(true)
        private set

    private var ptySize = TerminalPtySize(initialPtyCols, initialPtyRows)

    fun onUserDragStarted() {
        followBottom = false
    }

    fun onListLayoutChanged(atBottom: Boolean, scrolling: Boolean) {
        // Programmatic scrolling and viewport resizing must never turn off following.
        if (atBottom && !scrolling) followBottom = true
    }

    fun followOutput() {
        followBottom = true
    }

    fun updatePtySize(cols: Int, viewportRows: Int, viewportOccluded: Boolean): TerminalPtySize? {
        // Seeded from the controller's actual PTY, even when a session opens with the IME visible.
        val nextSize = TerminalPtySize(cols, if (viewportOccluded) ptySize.rows else viewportRows)
        if (nextSize == ptySize) return null
        ptySize = nextSize
        return nextSize
    }
}
