package com.xusu.sshlinkterminal.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalViewportStateTest {
    @Test
    fun `IME resize and programmatic scrolling keep following during continuous output`() {
        val viewport = TerminalViewportState(80, 50)

        repeat(20) {
            viewport.onListLayoutChanged(atBottom = false, scrolling = false)
            assertTrue(viewport.followBottom)
            viewport.onListLayoutChanged(atBottom = false, scrolling = true)
            assertTrue(viewport.followBottom)
            viewport.onListLayoutChanged(atBottom = true, scrolling = false)
        }
        assertTrue(viewport.followBottom)
    }

    @Test
    fun `browsing history remains paused during keyboard animation and new output`() {
        val viewport = TerminalViewportState(80, 50)
        viewport.onUserDragStarted()
        viewport.onListLayoutChanged(atBottom = false, scrolling = true)
        viewport.onListLayoutChanged(atBottom = false, scrolling = false)

        repeat(20) {
            viewport.onListLayoutChanged(atBottom = false, scrolling = false)
            assertFalse(viewport.followBottom)
        }
    }

    @Test
    fun `fling does not resume following until it settles at the bottom`() {
        val viewport = TerminalViewportState(80, 50)
        viewport.onUserDragStarted()
        viewport.onListLayoutChanged(atBottom = true, scrolling = true)
        assertFalse(viewport.followBottom)

        viewport.onListLayoutChanged(atBottom = true, scrolling = false)
        assertTrue(viewport.followBottom)
    }

    @Test
    fun `return to bottom explicitly resumes following`() {
        val viewport = TerminalViewportState(80, 50)
        viewport.onUserDragStarted()
        assertFalse(viewport.followBottom)
        viewport.followOutput()
        assertTrue(viewport.followBottom)
    }

    @Test
    fun `opening a session with keyboard visible preserves the controllers actual PTY rows`() {
        val viewport = TerminalViewportState(80, 28)

        assertNull(viewport.updatePtySize(cols = 80, viewportRows = 12, viewportOccluded = true))
        assertEquals(
            TerminalPtySize(96, 28),
            viewport.updatePtySize(cols = 96, viewportRows = 12, viewportOccluded = true)
        )
        assertEquals(
            TerminalPtySize(96, 50),
            viewport.updatePtySize(cols = 96, viewportRows = 50, viewportOccluded = false)
        )
    }

    @Test
    fun `keyboard and overlay animation frames never resize an established PTY`() {
        val viewport = TerminalViewportState(80, 50)
        listOf(49, 44, 30, 20, 12, 18, 30, 40, 49).forEach { rows ->
            assertNull(viewport.updatePtySize(80, rows, viewportOccluded = true))
        }
        assertNull(viewport.updatePtySize(80, 50, viewportOccluded = false))
    }

    @Test
    fun `real viewport or font changes resize the PTY once after overlays close`() {
        val viewport = TerminalViewportState(80, 50)
        assertEquals(TerminalPtySize(110, 50), viewport.updatePtySize(110, 18, viewportOccluded = true))
        assertEquals(TerminalPtySize(110, 35), viewport.updatePtySize(110, 35, viewportOccluded = false))
        assertNull(viewport.updatePtySize(110, 35, viewportOccluded = false))
    }
}
