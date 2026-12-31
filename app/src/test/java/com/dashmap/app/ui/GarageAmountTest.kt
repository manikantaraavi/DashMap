package com.dashmap.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GarageAmountTest {
    @Test
    fun `litres are read with a dot or a comma and shown back the same`() {
        assertEquals(9_800, millilitres("9.8"))
        assertEquals(9_800, millilitres("9,8"))
        assertEquals("9.8", litresOf(9_800))
        assertEquals("10", litresOf(10_000))
        for (bad in listOf("", ".", "0", "1.2.3", "500")) assertNull(bad, millilitres(bad))
    }
}
