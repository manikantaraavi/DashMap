package com.dashmap.app.weather

import com.dashmap.app.service.DayNight
import java.io.File
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The moon on the app's weather screen: night is by the forecast's sunrise and sunset of that date, else by the sun at the saved place, else day. */
class WeatherNightTest {
    private fun day(date: String, rise: String?, set: String?) = DailyWeather(
        dateIso = date, tempMaxC = 30.0, tempMinC = 20.0, precipitationProbabilityMaxPercent = null, uvIndexMax = null,
        sunriseIso = rise, sunsetIso = set, daylightDurationSec = null, windSpeedMaxKmh = null, windGustsMaxKmh = null, weatherCode = null,
    )

    private val today = listOf(day("2026-12-02", "2026-12-02T05:20", "2026-12-02T18:40"))

    @Test
    fun `before the sunrise and from the sunset on is night, between them day`() {
        assertTrue(WeatherNight.isNight("2026-12-02T03:00", today, null, null))
        assertTrue(WeatherNight.isNight("2026-12-02T05:00", today, null, null))
        assertFalse(WeatherNight.isNight("2026-12-02T05:20", today, null, null))
        assertFalse(WeatherNight.isNight("2026-12-02T12:00", today, null, null))
        assertFalse(WeatherNight.isNight("2026-12-02T18:39", today, null, null))
        assertTrue("the sunset itself is already night", WeatherNight.isNight("2026-12-02T18:40", today, null, null))
        assertTrue(WeatherNight.isNight("2026-12-02T23:00", today, null, null))
    }

    @Test
    fun `each hour goes by the sun of its own date`() {
        val two = today + day("2026-12-03", "2026-12-03T05:21", "2026-12-03T18:41")
        assertFalse(WeatherNight.isNight("2026-12-03T05:30", two, null, null))
        assertTrue(WeatherNight.isNight("2026-12-03T05:00", two, null, null))
    }

    @Test
    fun `with no sunrise of that date the sun at the saved place answers, and with no place it is day`() {
        // São Paulo, UTC-3: midnight is night and noon is day, in December.
        val place = DayNight.Place(-23.5, -46.6)
        val offset = -3 * 3600
        assertTrue(WeatherNight.isNight("2026-12-02T00:00", emptyList(), place, offset))
        assertFalse(WeatherNight.isNight("2026-12-02T12:00", emptyList(), place, offset))
        assertFalse("no place, no moon", WeatherNight.isNight("2026-12-02T00:00", emptyList(), null, offset))
        assertFalse("no offset, no moon", WeatherNight.isNight("2026-12-02T00:00", emptyList(), place, null))
        assertFalse("a sunrise with no sunset is not enough", WeatherNight.isNight("2026-12-02T02:00", listOf(day("2026-12-02", "2026-12-02T05:20", null)), null, null))
    }

    @Test
    fun `a time that is not a time is day`() {
        assertFalse(WeatherNight.isNight("", today, null, null))
        assertFalse(WeatherNight.isNight("not a time", today, null, null))
    }

    @Test
    fun `the place's now is the phone's clock at the forecast's offset`() {
        val noonUtc = LocalDateTime.of(2026, 12, 2, 12, 0).toEpochSecond(java.time.ZoneOffset.UTC) * 1000
        assertEquals(LocalDateTime.of(2026, 12, 2, 9, 0), WeatherNight.placeNow(-3 * 3600, noonUtc))
        assertEquals(LocalDateTime.of(2026, 12, 2, 17, 30), WeatherNight.placeNow(5 * 3600 + 1800, noonUtc))
    }
}
