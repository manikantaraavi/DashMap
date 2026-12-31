package com.dashmap.app.service

import com.dashmap.app.service.ScreenLock.Look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The looks of the lock screen by the time since the screen was lit (0.4.1, the owner's decision of 01/12/2026): as the phone has it for 5 s, the texts and the card faded from then
 * (the brightness still the phone's own, the thumb and the track in their full colour), a touch anywhere lights it again in the 5 s after the fade and only a touch on the track
 * after that, absolute black with the brightness at the minimum at 30 s, and every light begins all the times again. Pure, with the clock handed in.
 */
class LockScreenPhasesTest {
    private fun source(path: String) = java.io.File("src/main/java/com/dashmap/app/$path").readText()
    private fun String.between(start: String, end: String): String {
        val from = indexOf(start)
        assertTrue("`$start` is in the text", from >= 0)
        val to = indexOf(end, from + start.length)
        assertTrue("`$end` comes after it", to >= 0)
        return substring(from, to)
    }

    private val locked = 1_000_000L
    private fun ScreenLock.BrightnessRule.lookAfter(after: Long, dark: Boolean = false) = look(locked + after, dark)

    @Test
    fun `the log says the black going in and coming out, once each, with why and for how long`() {
        val track = ScreenLockLog.DimTrack()
        assertNull("not black: nothing to say", track.blackout(false, null, 0L))
        assertEquals("blackout on reason=idle", track.blackout(true, null, 30_000L))
        assertNull("the same again", track.blackout(true, null, 31_000L))
        assertEquals("blackout off reason=touch after=12s", track.blackout(false, ScreenLockLog.BRIGHT_TOUCH, 42_500L))
        assertNull(track.blackout(false, ScreenLockLog.BRIGHT_TOUCH, 43_000L))
        assertEquals("blackout on reason=idle", track.blackout(true, null, 80_000L))
        assertEquals("the way out says exit", "blackout off reason=exit after=5s", track.blackout(false, null, 85_000L))
        assertEquals("a touch anywhere in the free 5 s has its own word", "free-touch", ScreenLockLog.BRIGHT_FREE)
        assertEquals("brightness bright reason=free-touch", ScreenLockLog.brightnessLine("brightness", false, ScreenLockLog.BRIGHT_FREE))
    }

    // -- the three heights of the track, against burn-in -------------------------------------------------------------------------------------

    @Test
    fun `each light gives the next height, 1 then 2 then 3 then 1, and with the screen lit the track never moves`() {
        val rotation = ScreenLock.TrackRotation()
        assertEquals("three heights", 3, ScreenLock.TrackRotation.SLOTS)
        assertEquals("the first light of the rotation is the lowest, where the track always was", 0, rotation.lit())
        assertEquals(0, rotation.slot)
        assertEquals("reading it, or time passing, moves nothing", 0, rotation.slot)
        assertEquals(1, rotation.lit())
        assertEquals(2, rotation.lit())
        assertEquals("and round again", 0, rotation.lit())
        assertEquals(listOf(1, 2, 0, 1, 2, 0), List(6) { rotation.lit() })
        assertEquals(0, ScreenLock.TrackRotation().also { it.lit() }.slot)
    }

    @Test
    fun `a light by a finger on the track waits for the finger to leave, and the slot never changes under it`() {
        val rotation = ScreenLock.TrackRotation()
        assertEquals(0, rotation.lit())
        rotation.litOnRelease()
        assertEquals("the finger is down: the slot is where it was", 0, rotation.slot)
        assertTrue(rotation.pending)
        assertEquals("the finger left: the next height", 1, rotation.released())
        assertEquals(1, rotation.slot)
        assertFalse(rotation.pending)
        assertNull("once", rotation.released())
        assertEquals(1, rotation.slot)
        rotation.litOnRelease()
        rotation.litOnRelease()
        assertEquals("said twice before the finger leaves it is one move", 2, rotation.released())
        assertNull(rotation.released())
    }

    @Test
    fun `a drag that unlocks, or the mode ending, drops the wait and the track does not move`() {
        val rotation = ScreenLock.TrackRotation()
        rotation.lit()
        rotation.litOnRelease()
        rotation.cancelled()
        assertFalse(rotation.pending)
        assertNull("nothing waits any more", rotation.released())
        assertEquals("the slot stayed", 0, rotation.slot)
    }

    @Test
    fun `a light that comes while the finger is down is the one that moves the track, not a second one`() {
        val rotation = ScreenLock.TrackRotation()
        rotation.lit()
        rotation.litOnRelease()
        assertEquals("the pocket's light, say, moves it at once", 1, rotation.lit())
        assertNull("and the finger leaving has nothing left to move", rotation.released())
        assertEquals(1, rotation.slot)
        assertEquals("a release with no light on the touch (a lit screen) does not move it", null, ScreenLock.TrackRotation().released())
    }

    @Test
    fun `the spaces of the texts give way by the height there is, never the text, and the tight ones are no bigger than the roomy`() {
        val roomy = ScreenLock.TextGaps.ROOMY
        val tight = ScreenLock.TextGaps.TIGHT
        assertEquals("the screen as it was drawn", listOf(40f, 10f, 16f, true), listOf(roomy.topDp, roomy.headerDp, roomy.cardDp, roomy.blankLine))
        assertTrue(tight.topDp < roomy.topDp && tight.headerDp < roomy.headerDp && tight.cardDp < roomy.cardDp)
        assertTrue("the blank line goes with the tight ones", roomy.blankLine && !tight.blankLine)
        assertFalse("a room that is as tall as the texts fits", ScreenLock.TextGaps.overflows(contentPx = 1_400, roomPx = 1_400))
        assertFalse(ScreenLock.TextGaps.overflows(contentPx = 900, roomPx = 1_400))
        assertTrue("one pixel more and the spaces give way", ScreenLock.TextGaps.overflows(contentPx = 1_401, roomPx = 1_400))
        assertTrue("a room of nothing", ScreenLock.TextGaps.overflows(contentPx = 1, roomPx = 0))
    }

    @Test
    fun `the repair notice going up is no light for the track, in the pocket or out of it, and only the lights of the pocket move it`() {
        val far: Boolean? = false
        val pocket = PocketDark()
        val rotation = ScreenLock.TrackRotation()
        rotation.lit()
        // What the mode does with each change of the plan B: the ones that light the screen are a light for the track.
        fun told(change: PocketDark.Change?) { if (change != null && change.lit) rotation.lit() }
        var at = 0L
        while (at <= 5_000L) { told(pocket.light(0.5f, at, far)); at += 500L }
        assertTrue("the plan B is in", pocket.dark)
        assertEquals("going in is no light", 0, rotation.slot)
        told(pocket.notice(true, 6_000L))
        assertFalse("the notice took the plan B out", pocket.dark)
        assertEquals("and the track stays where it was: the notice is no light of the pocket", 0, rotation.slot)
        told(pocket.notice(false, 20_000L))
        assertEquals("going out is none either", 0, rotation.slot)
        // A notice with the plan B out.
        val out = PocketDark()
        told(out.notice(true, 0L))
        assertEquals(0, rotation.slot)
        // A light of the pocket still moves it, once.
        val night = PocketDark()
        var t = 0L
        while (t <= 5_000L) { night.light(0.5f, t, far); t += 500L }
        told(night.light(50f, 6_000L, far))
        assertEquals("the light coming back is a light", 1, rotation.slot)
    }

    @Test
    fun `one pass out of a pocket is one light however many signals it makes, and the window is 500 ms from the last light counted`() {
        assertEquals(500L, ScreenLock.LIGHT_WINDOW_MS)
        val lights = ScreenLock.LightDedup()
        assertTrue("the first signal (the proximity going far)", lights.counts(10_000L))
        assertFalse("the display on again, 40 ms later: the same pass", lights.counts(10_040L))
        assertFalse("and a third", lights.counts(10_499L))
        assertTrue("500 ms after the one counted is another pass", lights.counts(10_500L))
        assertFalse(lights.counts(10_700L))
        // The window runs from the light counted, not from the last signal heard: a stream cannot hold the count off for good.
        val stream = ScreenLock.LightDedup()
        val counted = (0L..3_000L step 100L).filter { stream.counts(it) }
        assertEquals(listOf(0L, 500L, 1_000L, 1_500L, 2_000L, 2_500L, 3_000L), counted)
        // The rotation moves once per pass.
        val rotation = ScreenLock.TrackRotation()
        rotation.lit()
        val pass = ScreenLock.LightDedup()
        for (signal in listOf(20_000L, 20_030L)) if (pass.counts(signal)) rotation.lit()
        assertEquals("the proximity and the display of one pass moved the track one height, not two", 1, rotation.slot)
        for (signal in listOf(60_000L, 60_200L)) if (pass.counts(signal)) rotation.lit()
        assertEquals("the next pass, one more", 2, rotation.slot)
        pass.reset()
        assertTrue("a new lock begins with nothing counted", pass.counts(60_300L))
        assertTrue("a clock that went back is not held off", ScreenLock.LightDedup().also { it.counts(5_000L) }.counts(4_000L))
    }
}
