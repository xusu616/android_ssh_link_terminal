package com.xusu.sshlinkterminal.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalCursorTest {
    @Test
    fun `cursor shares the cell snapshot and follows printing movement and empty prompt rows`() {
        val emulator = AnsiEmulator(initialCols = 40, initialRows = 8)
        assertEquals(TerminalCursor(0, 0), emulator.snapshotState().cursor)
        emulator.feedText("abc\r\n")
        val snapshot = emulator.snapshotState()
        assertEquals(TerminalCursor(1, 0), snapshot.cursor)
        assertEquals("", snapshot.lines[snapshot.cursor.lineIndex].plainText)
        emulator.feedText("\u001B[2;4H")
        assertEquals(TerminalCursor(1, 3), emulator.snapshotState().cursor)
    }

    @Test
    fun `cursor row accounts for primary scrollback but not alternate screen history`() {
        val emulator = AnsiEmulator(initialCols = 40, initialRows = 8)
        repeat(20) { emulator.feedText("line-$it\r\n") }
        val primary = emulator.snapshotState()
        assertEquals(primary.lines.lastIndex, primary.cursor.lineIndex)
        emulator.feedText("\u001B[?1049halt")
        assertEquals(TerminalCursor(0, 3), emulator.snapshotState().cursor)
        emulator.feedText("\u001B[?1049l")
        assertEquals(primary.cursor, emulator.snapshotState().cursor)
    }

    @Test
    fun `chunk split cursor visibility commands hide and restore the cursor`() {
        val replies = mutableListOf<String>()
        val emulator = AnsiEmulator(onTerminalResponse = { replies += it })
        emulator.feedText("\u001B[?2")
        assertTrue(emulator.snapshotState().cursor.visible)
        emulator.feedText("5l\u001B[?25\$p")
        assertFalse(emulator.snapshotState().cursor.visible)
        emulator.feedText("\u001B[?25h\u001B[?25\$p")
        assertTrue(emulator.snapshotState().cursor.visible)
        assertEquals(listOf("\u001B[?25;2\$y", "\u001B[?25;1\$y"), replies)
    }

    @Test
    fun `remote applications can choose block underline and bar with or without blinking`() {
        val emulator = AnsiEmulator()
        val shapes = listOf(TerminalCursorShape.BLOCK, TerminalCursorShape.BLOCK,
            TerminalCursorShape.UNDERLINE, TerminalCursorShape.UNDERLINE,
            TerminalCursorShape.BAR, TerminalCursorShape.BAR)
        shapes.forEachIndexed { index, expected ->
            val style = index + 1
            emulator.feedText("\u001B[$style q")
            val cursor = emulator.snapshotState().cursor
            assertEquals(expected, cursor.shape)
            assertEquals(style % 2 == 1, cursor.blinking)
        }
        emulator.feedText("\u001B[?12h")
        assertTrue(emulator.snapshotState().cursor.blinking)
        emulator.feedText("\u001B[?12l")
        assertFalse(emulator.snapshotState().cursor.blinking)
    }

    @Test
    fun `wide glyphs use a two column block and pending autowrap stays inside the last cell`() {
        val emulator = AnsiEmulator(initialCols = 20, initialRows = 8)
        emulator.feedText("中\u001B[1;1H")
        assertEquals(2, emulator.snapshotState().cursor.widthColumns)
        emulator.clear()
        emulator.feedText("a".repeat(20))
        assertEquals(TerminalCursor(0, 19), emulator.snapshotState().cursor)
        emulator.feedText("z")
        assertEquals(TerminalCursor(1, 1), emulator.snapshotState().cursor)
    }

    @Test
    fun `new transport restores cursor appearance without erasing terminal contents`() {
        val emulator = AnsiEmulator()
        emulator.feedText("saved output\u001B[?25l\u001B[6 q")
        val oldLines = emulator.snapshotLines()
        emulator.resetCursorAppearance()
        val cursor = emulator.snapshotState().cursor
        assertTrue(cursor.visible)
        assertTrue(cursor.blinking)
        assertEquals(TerminalCursorShape.BLOCK, cursor.shape)
        assertEquals(oldLines, emulator.snapshotLines())
    }
}
