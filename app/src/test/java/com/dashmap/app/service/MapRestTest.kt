package com.dashmap.app.service

import com.dashmap.app.aa.NavGuidance
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapRestTest {
    private val road = MapRest.Road()
    private var now = 0L

    /** The turn at [meters], heard each second for [seconds]. */
    private fun ride(meters: Int, seconds: Int = 1, turn: Int = 4, active: Boolean = true, rerouting: Boolean = false) = repeat(seconds) {
        now += 1_000
        road.onGuidance(NavGuidance(active, rerouting, maneuverType = turn, distanceToManeuverMeters = meters), now)
    }

    private fun rests(kmh: Double? = 60.0, press: Long = MapRest.NEVER) = road.mayRest(kmh, press, now)

    @Test
    fun `it rests on a long stretch, and is live three kilometres before the turn`() {
        ride(9_000, seconds = 30)
        assertTrue(rests())
        ride(3_001)
        assertTrue(rests())
        ride(2_999)
        assertFalse(rests())
    }

    @Test
    fun `the faster the bike, the sooner it is live, two minutes before the turn`() {
        ride(4_500, seconds = 30)
        assertTrue(rests(kmh = 130.0))
        assertFalse(rests(kmh = 140.0))
    }

    @Test
    fun `what is not known is live`() {
        assertFalse("nothing heard yet", rests())
        ride(9_000, seconds = 30)
        assertFalse("no speed", rests(kmh = null))
        now += MapRest.STALE_MS + 1
        assertFalse("nothing heard for a while", rests())
        ride(-1, seconds = 30)
        assertFalse("no distance", rests())
        ride(9_000, seconds = 30, active = false)
        assertFalse("no route", rests())
        ride(9_000, seconds = 30, rerouting = true)
        assertFalse("a new route is being made", rests())
    }

    @Test
    fun `it stays live for twenty seconds after a turn, another road or a press`() {
        ride(9_000, seconds = 30)
        ride(12_000)
        assertFalse("another turn", rests())
        ride(11_900, seconds = 21)
        assertTrue(rests())
        ride(11_800, turn = 5)
        assertFalse("another maneuver", rests())
        ride(11_700, seconds = 21, turn = 5)
        assertTrue(rests())
        assertFalse("a press", rests(press = now - 5_000))
        assertTrue("an old press", rests(press = now - 20_001))
    }
}
