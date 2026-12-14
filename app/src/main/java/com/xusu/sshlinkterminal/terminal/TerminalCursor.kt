package com.xusu.sshlinkterminal.terminal

enum class TerminalCursorShape { BLOCK, UNDERLINE, BAR }

/** Immutable cursor metadata travels with the same snapshot as the terminal cells. */
data class TerminalCursor(
    val lineIndex: Int,
    val column: Int,
    val visible: Boolean = true,
    val blinking: Boolean = true,
    val shape: TerminalCursorShape = TerminalCursorShape.BLOCK,
    val widthColumns: Int = 1
)
