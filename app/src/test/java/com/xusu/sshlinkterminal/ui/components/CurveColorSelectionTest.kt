package com.xusu.sshlinkterminal.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class CurveColorSelectionTest {
    @Test
    fun `opening the ring preserves extracted photo colors exactly`() {
        listOf(0xFF4285F4, 0xFF34A853, 0xFF8B72CE, 0xFFC76C8C, 0xFFD89532,
            0xFF000000, 0xFF808080, 0xFFFFFFFF, 0xFF123456).forEach {
            assertEquals(it.toInt(), CurveColorSelection.fromArgb(it.toInt()).argb)
        }
    }

    @Test
    fun `white end of the outer ring preserves the selected hue for later adjustments`() {
        val blue = CurveColorSelection(240f, 0f, 0.8f)
        val white = blue.copy(whiteness = 1f)
        assertEquals(0xFFFFFFFF.toInt(), white.argb)
        assertEquals(blue, white.copy(whiteness = 0f))
        assertEquals(0xFFFF8080.toInt(), CurveColorSelection(0f, 0.5f).argb)
    }
}
