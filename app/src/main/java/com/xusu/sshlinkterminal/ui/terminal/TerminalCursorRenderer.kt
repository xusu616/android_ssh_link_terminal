package com.xusu.sshlinkterminal.ui.terminal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.xusu.sshlinkterminal.terminal.AnsiEmulator
import com.xusu.sshlinkterminal.terminal.TerminalCursor
import com.xusu.sshlinkterminal.terminal.TerminalCursorShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** Cursor animation and drawing are independent of glyph rendering, ready for future styles/trails. */
@Composable
internal fun rememberTerminalCursorVisible(sessionId: String?, cursor: TerminalCursor?): State<Boolean> {
    val visible = remember(sessionId) { mutableStateOf(false) }
    LaunchedEffect(sessionId, cursor) {
        visible.value = cursor?.visible == true
        if (cursor == null || !cursor.visible || !cursor.blinking) return@LaunchedEffect
        while (isActive) {
            delay(600L)
            visible.value = !visible.value
        }
    }
    return visible
}

internal data class CursorTextPosition(val charIndex: Int, val extraColumns: Int)

/** Maps SSH display columns to UTF-16 indices when the user chooses proportional text. */
internal fun cursorTextPosition(text: String, column: Int): CursorTextPosition {
    var charIndex = 0
    var displayColumn = 0
    while (charIndex < text.length && displayColumn < column) {
        val surrogatePair = Character.isHighSurrogate(text[charIndex]) &&
            charIndex + 1 < text.length && Character.isLowSurrogate(text[charIndex + 1])
        val width = if (surrogatePair || AnsiEmulator.isWideChar(text[charIndex])) 2 else 1
        if (displayColumn + width > column) break
        displayColumn += width
        charIndex += if (surrogatePair) 2 else 1
    }
    return CursorTextPosition(charIndex, column - displayColumn)
}

internal fun DrawScope.drawTerminalCursor(
    cursor: TerminalCursor,
    xPx: Float,
    cellWidthPx: Float,
    color: Color = Color(0xFFE2E8F0)
) {
    val width = cellWidthPx * cursor.widthColumns
    val stroke = 2.dp.toPx()
    when (cursor.shape) {
        TerminalCursorShape.BLOCK -> drawRect(color.copy(alpha = 0.45f), Offset(xPx, 0f), Size(width, size.height))
        TerminalCursorShape.UNDERLINE -> drawRect(color, Offset(xPx, size.height - stroke), Size(width, stroke))
        TerminalCursorShape.BAR -> drawRect(color, Offset(xPx, 0f), Size(stroke, size.height))
    }
}
