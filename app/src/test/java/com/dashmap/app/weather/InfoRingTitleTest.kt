package com.dashmap.app.weather

import com.dashmap.app.service.DayNight
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The info ring's pages as words for the title of the dash's gold band (P31 Título): the same pages and the same choice of them as the ring,
 * written in the three languages within what the dash's street field holds (19 characters, Latin-1), and with the pages that are not words
 * (the phone's signal and GPS, and the sky now) never among them; the phone's battery is one of them. The place's clock is 2026-10-26 12:07, offset 0.
 */
class InfoRingTitleTest {
    private val languages = mapOf("en" to "values", "pt" to "values-pt", "es" to "values-es")
    private val ringWords = RingWords(
        "em", "min", "até", "chovendo", "sem chuva", "trovoada", "UV", "IQAr",
        skyClear = "limpo", skyPartly = "nuvens", skyCloudy = "nublado", skyFog = "neblina", skyDrizzle = "garoa", skyRain = "chuva", skySnow = "neve",
    )
    private val now = LocalDateTime.parse("2026-10-26T12:07")
    private val nowMs = now.toEpochSecond(ZoneOffset.UTC) * 1000

    /** A place where the forecast has real quarters of an hour, so the minutes come exact (and a Brazilian one where they come as "~20"). */
    private val exactPlace = DayNight.Place(40.0, -100.0)
    private val roundedPlace = DayNight.Place(-23.5, -46.6)

    private fun strings(folder: String): Map<String, String> =
        Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(File("src/main/res/$folder/strings.xml").readText()).associate { it.groupValues[1] to it.groupValues[2] }

    /** The title words of a language, read from its strings.xml. */
    private fun words(folder: String): TitleWords {
        val s = strings(folder)
        fun t(name: String) = s.getValue("title_$name")
        return TitleWords(
            t("rain_now"), t("rain_until"), t("rain_soon"), t("thunder_now"), t("thunder_soon"), t("wind"), t("temps"), t("temps_now"),
            t("uv_high"), t("uv_very_high"), t("uv_extreme"), t("sunset"), t("sunrise"), t("air"), t("battery"), t("battery_charging"),
        )
    }

    private fun current(code: Int? = 1, gusts: Double? = null, rainMm: Double? = 0.0) = CurrentWeather(
        24.0, null, null, rainMm, code, 8.0, null, gusts, null, null, true, timeIso = "2026-10-26T12:00",
    )

    private fun q(end: String, mm: Double = 0.0, code: Int? = null) = MinutelyWeather("2026-10-26T$end", mm, code, null)

    private val ends = listOf("12:00", "12:15", "12:30", "12:45", "13:00", "13:15", "13:30", "13:45")
    private val dry = ends.map { q(it) }

    private fun day(sunrise: String? = null, sunset: String? = null) =
        DailyWeather("2026-10-26", 31.0, 22.0, null, null, sunrise, sunset, null, null, null, null)

    private fun forecast(
        minutely: List<MinutelyWeather> = dry,
        current: CurrentWeather? = current(),
        hourly: List<HourlyWeather> = emptyList(),
        daily: List<DailyWeather> = listOf(day()),
    ) = PointForecast(current, hourly, daily, minutely, 0)

    private fun titlePages(
        f: PointForecast,
        options: RingOptions = factory,
        place: DayNight.Place = exactPlace,
        units: WeatherUnits = WeatherUnits(),
        air: AirQuality? = null,
        phone: PhoneReadings = PhoneReadings(),
    ) = InfoRing.titlePages(WeatherKeeper.Snapshot(f, nowMs, air), nowMs, 0L, place, units, ringWords, options, phone)

    /** What the title would say of [f], most urgent first, in the language of [folder]. */
    private fun said(
        f: PointForecast,
        folder: String = "values-pt",
        options: RingOptions = factory,
        place: DayNight.Place = exactPlace,
        units: WeatherUnits = WeatherUnits(),
        air: AirQuality? = null,
        phone: PhoneReadings = PhoneReadings(),
    ): List<String> = titlePages(f, options, place, units, air, phone).mapNotNull { InfoRingTitle.text(it, words(folder)) }

    /** What a new install ticks: the rain, the wind and the storm (the ring's own default is every kind). */
    private val factory = RingOptions(data = RingData.DEFAULT)

    private fun everything() = RingOptions(data = RingData.ALL)

    private fun hour(uv: Double) = HourlyWeather("2026-10-26T12:00", 25.0, null, null, uv)

    /** [mm] of rain in every quarter, or only in the one ending at 12:00 (it stops after). */
    private fun raining(mm: Double, untilNext: Boolean) = forecast(
        minutely = if (untilNext) dry.map { if (it.timeIso.endsWith("12:00")) q("12:00", mm) else it } else ends.map { q(it, mm) },
        current = current(rainMm = mm * 4),
    )

    // The choice of the pages is the ring's.

    private fun busy() = forecast(
        current = current(gusts = 60.0),
        minutely = dry.map { if (it.timeIso.endsWith("12:45")) q("12:45", 0.4) else it },
        hourly = listOf(hour(9.0)),
        daily = listOf(day(sunset = "2026-10-26T12:50")),
    )

    @Test
    fun `the pages of the title are the ring's pages, in its order, less the ones that are not words`() {
        val ring = InfoRing.pages(busy(), AirQuality(154, null, null, null), now, true, WeatherUnits(), ringWords)
        val title = titlePages(busy(), everything(), air = AirQuality(154, null, null, null))
        assertEquals(ring.filter { it.kind in InfoRingTitle.KINDS }, title)
        assertTrue("the ring has the sky and the title does not", RingKind.SKY in ring.map { it.kind } && RingKind.SKY !in title.map { it.kind })
        assertEquals(title.map { it.level }, title.map { it.level }.sorted())
    }

    @Test
    fun `the data the rider ticked decide the title as they decide the ring, and the factory's three are rain, wind and storm`() {
        assertEquals(listOf(RingKind.WIND_ALERT, RingKind.RAIN_SOON), titlePages(busy()).map { it.kind })
        assertEquals(listOf(RingKind.RAIN_SOON), titlePages(busy(), RingOptions(data = RingData.RAIN.bit)).map { it.kind })
        assertEquals(listOf(RingKind.WIND_ALERT), titlePages(busy(), RingOptions(data = RingData.WIND.bit)).map { it.kind })
        assertEquals(emptyList<RingKind>(), titlePages(busy(), RingOptions(data = 0)).map { it.kind })
    }

    private fun phone(percent: Int, charging: Boolean = false) =
        PhoneReadings(BatteryDetail(percent, charging, saver = false), LinkReading(LinkKind.WIFI), GpsReading(5, 4f, 90f, 10f))

    private val batteryOnly = RingOptions(data = RingData.BATTERY.bit)

    @Test
    fun `the battery is a page only when the rider ticked it, and not without a reading`() {
        assertEquals("not among the factory's pages", emptyList<String>(), said(forecast(), phone = phone(85)))
        assertEquals("ticked but the phone gave no reading", emptyList<String>(), said(forecast(), "values-pt", batteryOnly))
    }

    @Test
    fun `the battery takes its turn among the weather pages by its urgency, as in the ring`() {
        val options = RingOptions(data = RingData.BATTERY.bit or RingData.TEMPS.bit)
        val normal = titlePages(forecast(), options, phone = phone(80))
        assertEquals(setOf(RingKind.TEMPS, RingKind.BATTERY), normal.map { it.kind }.toSet())
        val rotation = InfoRingRotation()
        val seen = (0 until 2).map { rotation.pick(normal, it * 7_000L)!!.kind }
        assertEquals("the battery is one of the turns", setOf(RingKind.TEMPS, RingKind.BATTERY), seen.toSet())
        val critical = titlePages(forecast(), options, phone = phone(5))
        assertEquals("a critical battery is a danger page, as in the ring", 1, critical.first { it.kind == RingKind.BATTERY }.level)
        val turn = InfoRingRotation().turn(critical, 0L)!!
        assertEquals("the danger page is the danger of the turns", listOf(RingKind.BATTERY), turn.danger.map { it.kind })
        assertEquals("five turns of it, then one of the other page", List(5) { RingKind.BATTERY } + RingKind.TEMPS, (0L until 6L).map { turn.at(it).kind })
        val ring = InfoRing.pages(forecast(), null, now, true, WeatherUnits(), ringWords, phone(5)).filter { it.kind in InfoRingTitle.KINDS && RingData.shown(options.data, RingData.of(it.kind)) }
        assertEquals(ring, critical)
        assertEquals("low is level 2", 2, titlePages(forecast(), options, phone = phone(15)).first { it.kind == RingKind.BATTERY }.level)
    }

    @Test
    fun `with no usable forecast the battery still says its level, as the ring's phone cards do`() {
        val pages = InfoRing.titlePages(null, nowMs, 0L, exactPlace, WeatherUnits(), ringWords, batteryOnly, phone(40))
        assertEquals(listOf("Battery 40%"), pages.mapNotNull { InfoRingTitle.text(it, words("values")) })
    }

    @Test
    fun `no usable forecast, no pages, and the phone is not even asked`() {
        assertEquals(emptyList<RingPage>(), InfoRing.titlePages(null, nowMs, 0L, exactPlace, WeatherUnits(), ringWords, everything()))
        val old = WeatherKeeper.Snapshot(busy(), nowMs - WeatherKeeper.USABLE_MS - 1)
        assertEquals(emptyList<RingPage>(), InfoRing.titlePages(old, nowMs, 0L, exactPlace, WeatherUnits(), ringWords, everything()))
    }

    // The room in the dash's street field.

    private fun page(kind: RingKind, icon: RingIcon, tone: RingTone, line: List<String>, extra: List<String> = emptyList()) =
        RingPage(kind, 2, icon, tone, line.map { RingText(it, false) }, extra = extra)

    /** Every page the title says, with the longest numbers it can have. */
    private fun worstCases(): List<RingPage> = listOf(
        page(RingKind.RAIN_SOON, RingIcon.RAIN, RingTone.RAIN, listOf("em", "~60", "min")),
        page(RingKind.RAIN_NOW, RingIcon.RAIN, RingTone.RAIN, listOf("até", "~60", "min")),
        page(RingKind.RAIN_NOW, RingIcon.RAIN, RingTone.RAIN, listOf("chovendo")),
        page(RingKind.THUNDER, RingIcon.THUNDER, RingTone.DANGER, listOf("em", "~60", "min")),
        page(RingKind.THUNDER, RingIcon.THUNDER, RingTone.DANGER, listOf("trovoada")),
    ) + listOf(
        page(RingKind.WIND_DANGER, RingIcon.WIND, RingTone.DANGER, listOf("120", "km/h")),
        page(RingKind.WIND_ALERT, RingIcon.WIND, RingTone.ALERT, listOf("100", "mph")),
        page(RingKind.WIND_ATTENTION, RingIcon.WIND, RingTone.ATTENTION, listOf("44", "km/h")),
        page(RingKind.TEMPS, RingIcon.THERMOMETER, RingTone.NONE, listOf("-30/-40°"), extra = listOf("-30", "-40")),
        page(RingKind.TEMPS, RingIcon.THERMOMETER, RingTone.NONE, listOf("-30°")),
        page(RingKind.UV, RingIcon.UV, RingTone.UV_HIGH, listOf("UV", "7")),
        page(RingKind.UV, RingIcon.UV, RingTone.UV_VERY_HIGH, listOf("UV", "10")),
        page(RingKind.UV, RingIcon.UV, RingTone.UV_EXTREME, listOf("UV", "11")),
        page(RingKind.SUN, RingIcon.SUNSET, RingTone.NONE, listOf("em", "59", "min"), extra = listOf("23:59")),
        page(RingKind.SUN, RingIcon.SUNRISE, RingTone.NONE, listOf("em", "59", "min"), extra = listOf("23:59")),
        page(RingKind.AIR, RingIcon.AIR, RingTone.AIR_HAZARDOUS, listOf("IQAr", "500")),
        RingPage(RingKind.BATTERY, 4, RingIcon.BATTERY, RingTone.NONE, listOf(RingText("carregando", false)), BatteryDetail(100, charging = true, saver = false)),
        RingPage(RingKind.BATTERY, 4, RingIcon.BATTERY, RingTone.NONE, listOf(RingText("na bateria", false)), BatteryDetail(100, charging = false, saver = false)),
    )

    private fun snake(names: List<String>) = names.map { n -> n.replace(Regex("([A-Z])")) { "_" + it.value.lowercase() } }
}
