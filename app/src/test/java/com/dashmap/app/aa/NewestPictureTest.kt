package com.dashmap.app.aa

import org.junit.Assert.assertEquals
import org.junit.Test

class NewestPictureTest {
    private val given = mutableListOf<Pair<Int, Boolean>>()
    private val newest = NewestPicture(100) { buffer, drawn -> given += buffer to drawn }

    @Test
    fun `thirty a second become ten, and every buffer is given back`() {
        repeat(30) { newest.take(it, it * 33L) }
        assertEquals(8, given.count { it.second }) // every fourth, at 33 ms each
        newest.tick(5_000)
        assertEquals((0 until 30).toList(), given.map { it.first })
    }

    @Test
    fun `the last picture is shown though no other comes`() {
        newest.take(1, 0)
        newest.take(2, 30)
        assertEquals(listOf(1 to true), given)
        assertEquals(70L, newest.waitMs(30, 1_000))
        newest.tick(100)
        assertEquals(listOf(1 to true, 2 to true), given)
        assertEquals(1_000L, newest.waitMs(100, 1_000))
    }

    @Test
    fun `a buffer of a decoder that is gone is not given back`() {
        newest.take(1, 0)
        newest.take(2, 30)
        newest.forget()
        newest.tick(500)
        assertEquals(listOf(1 to true), given)
    }
}
