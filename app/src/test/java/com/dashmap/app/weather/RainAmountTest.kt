package com.dashmap.app.weather

import com.dashmap.app.service.DayNight
import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** How much rain is written and when a line has a pill: the one rule of the Clima screen's pills. */
class RainAmountTest {
    private val pt = Locale.forLanguageTag("pt-BR")
    private val en = Locale.US
    private val es = Locale.forLanguageTag("es")

    @Test
    fun `less than a tenth of a millimetre is no rain and nothing is written`() {
        assertNull(RainAmount.pill(0.05, pt)?.written)
        assertNull(RainAmount.pill(0.0, pt)?.written)
        assertNull(RainAmount.pill(0.0999, pt)?.written)
        assertNull(RainAmount.pill(null, pt)?.written)
        assertNull(RainAmount.pill(Double.NaN, pt)?.written)
        assertNull(RainAmount.number(Double.POSITIVE_INFINITY, pt))
        assertFalse(RainAmount.isRain(0.09))
        assertTrue(RainAmount.isRain(0.1))
    }

    @Test
    fun `below ten it has one decimal, from ten none`() {
        assertEquals("0,1 mm", RainAmount.pill(0.1, pt)?.written)
        assertEquals("0,4 mm", RainAmount.pill(0.4, pt)?.written)
        assertEquals("8,2 mm", RainAmount.pill(8.2, pt)?.written)
        assertEquals("8,3 mm", RainAmount.pill(8.25, pt)?.written)
        assertEquals("9,9 mm", RainAmount.pill(9.94, pt)?.written)
        assertEquals("10 mm", RainAmount.pill(10.0, pt)?.written)
        assertEquals("10 mm", RainAmount.pill(9.96, pt)?.written)
        assertEquals("14 mm", RainAmount.pill(14.2, pt)?.written)
        assertEquals("31 mm", RainAmount.pill(31.0, pt)?.written)
        assertEquals("120 mm", RainAmount.pill(120.0, pt)?.written)
    }

    @Test
    fun `the decimal sign is the language's`() {
        assertEquals("4,2", RainAmount.number(4.2, pt))
        assertEquals("4,2", RainAmount.number(4.2, es))
        assertEquals("4.2", RainAmount.number(4.2, en))
        assertEquals("4.2", RainAmount.number(4.2, Locale.ROOT))
        assertEquals("14", RainAmount.number(14.0, pt))
    }

    @Test
    fun `a line with rain has a pill with the amount and a dry line has none`() {
        val rain = checkNotNull(RainAmount.pill(2.4, pt))
        assertEquals("2,4", rain.number)
        assertEquals("2,4 mm", rain.written)
        assertEquals("0,1 mm", RainAmount.pill(0.1, pt)?.written)
        assertEquals("12 mm", RainAmount.pill(12.0, pt)?.written)
        assertEquals("2.4 mm", RainAmount.pill(2.4, en)?.written)
        assertNull(RainAmount.pill(0.0, pt))
        assertNull(RainAmount.pill(0.09, pt))
        assertNull(RainAmount.pill(null, pt))
        assertNull(RainAmount.pill(Double.NaN, pt))
    }
}
