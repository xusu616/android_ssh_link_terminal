package com.xusu.sshlinkterminal.ui.terminal

import org.junit.Assert.assertEquals
import org.junit.Test

class TerminalCursorRendererTest {
    @Test
    fun `proportional cursor mapping accounts for CJK and surrogate pairs`() {
        val text = "A中\uD83D\uDE00B"
        assertEquals(CursorTextPosition(1, 0), cursorTextPosition(text, 1))
        assertEquals(CursorTextPosition(1, 1), cursorTextPosition(text, 2))
        assertEquals(CursorTextPosition(2, 0), cursorTextPosition(text, 3))
        assertEquals(CursorTextPosition(4, 0), cursorTextPosition(text, 5))
        assertEquals(CursorTextPosition(5, 0), cursorTextPosition(text, 6))
        assertEquals(CursorTextPosition(5, 2), cursorTextPosition(text, 8))
    }

    @Test
    fun `cursor in an empty line still has a valid drawing position`() {
        assertEquals(CursorTextPosition(0, 0), cursorTextPosition("", 0))
        assertEquals(CursorTextPosition(0, 10), cursorTextPosition("", 10))
    }
}
