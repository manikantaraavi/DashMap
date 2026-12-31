package com.dashmap.app.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatterySaverPaceTest {
    private val profile = ManeuverProfile()

    @Test
    fun `the saver is full only close to the turn, and does not flip at the edge`() {
        val tiers = listOf(900, 420, 399, 420, 449, 451, 420).map { profile.onSample(it, saver = true) }
        val full = QualityTier.FULL
        val low = QualityTier.REDUCED
        assertEquals(listOf(low, low, full, full, full, low, low), tiers)
    }

    @Test
    fun `at a hundred the full pace begins thirty seconds before the turn`() {
        assertEquals(QualityTier.REDUCED, profile.onSample(900, saver = true, kmh = 100.0))
        assertEquals(QualityTier.FULL, profile.onSample(830, saver = true, kmh = 100.0))
    }

    @Test
    fun `without the saver the rule is as it was`() {
        assertNull(profile.onSample(null))
        assertEquals(QualityTier.FULL, profile.onSample(900))
    }
}
