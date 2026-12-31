package com.dashmap.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HoldToStopTest {
    private fun hold(ms: Int, from: Float = 0f, held: Boolean = true) = (1..ms / 10).fold(from) { p, _ -> HoldToStop.next(p, held, 10f) }

    @Test
    fun `a tap is not a stop, a whole hold is`() {
        assertTrue(hold(150) < 0.25f)
        assertTrue(hold(600) < 1f)
        assertEquals(1f, hold(710), 0f)
    }

    @Test
    fun `let go early it empties, and two short presses do not add up to a stop`() {
        val rest = hold(300, from = hold(400), held = false)
        assertEquals(0f, rest, 0f)
        assertTrue(hold(400, from = rest) < 1f)
    }
}
