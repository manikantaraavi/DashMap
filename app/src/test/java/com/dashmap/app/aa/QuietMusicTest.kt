package com.dashmap.app.aa

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuietMusicTest {
    private var now = 0L
    private val quiet = QuietMusic { now }

    @Test
    fun `music that starts with the session is not wanted`() = assertTrue(quiet.watch(playing = false))

    @Test
    fun `music the rider was already hearing is left alone`() = assertFalse(quiet.watch(playing = true))

    @Test
    fun `music that played when the session dropped may come back with it, but not on the next ride`() {
        quiet.ended(playing = true)
        now = 10_000
        assertFalse(quiet.watch(playing = false))
        now = QuietMusic.SAME_RIDE_MS + 1
        assertTrue(quiet.watch(playing = false))
    }

    @Test
    fun `a session that ended in silence stays silent`() {
        quiet.ended(playing = false)
        now = 5_000
        assertTrue(quiet.watch(playing = false))
    }
}
