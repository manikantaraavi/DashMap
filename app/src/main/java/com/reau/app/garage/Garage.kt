package com.reau.app.garage

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What a part's picture shows. */
enum class PartIcon { TOOL, CHAIN, DROP, SPEED, HEAT, FUEL }

/** How often: by distance, by time, or whichever comes first. */
data class Every(val km: Int? = null, val months: Int? = null)

/** Something looked after again and again. [first] is the first time's own distance, when the manual gives another one. */
data class Part(val id: String, val name: String, val every: Every, val first: Every? = null, val icon: PartIcon = PartIcon.TOOL)

/** A service of the bike's plan, done once. */
data class Planned(val id: String, val name: String, val at: Every, val free: Boolean = false)

/** A service that was done: [parts] and [planned] are the ids of what it covers, [file] is the invoice kept in the app's folder. */
data class Service(
    val id: String,
    val title: String,
    val km: Int,
    val day: LocalDate,
    val cost: Int? = null,
    val company: Boolean = true,
    val parts: Set<String> = emptySet(),
    val planned: String? = null,
    val note: String = "",
    val file: String? = null,
)

data class Fill(val id: String, val km: Int, val day: LocalDate, val millilitres: Int, val cost: Int? = null, val full: Boolean = true)

data class Paper(val id: String, val name: String, val expires: LocalDate? = null, val file: String? = null)

data class Bike(val vin: String = "", val engine: String = "", val registration: String = "", val bought: LocalDate? = null, val colour: String = "")

/** What is left until a part is due, in km or in days, whichever is closer to its end. [used] is 0 when just done and over 1 when late. */
data class Due(val left: Long, val inKm: Boolean, val used: Float) {
    val late: Boolean get() = left < 0
    val soon: Boolean get() = !late && used >= SOON

    private companion object {
        const val SOON = 0.9f
    }
}

/** km per litre: of each fill-up that ends a full tank, and of all of them together. */
data class Economy(val of: Map<String, Float>, val average: Float?)

/** The bike's records. Nothing here runs in the background: what is due is worked out when the screen is opened. */
data class Garage(
    val odometer: Int = 0,
    val parts: List<Part> = GarageDefaults.PARTS,
    val planned: List<Planned> = GarageDefaults.PLANNED,
    val services: List<Service> = emptyList(),
    val fills: List<Fill> = emptyList(),
    val papers: List<Paper> = emptyList(),
    val bike: Bike = Bike(),
) {
    /** When [part] is due next; null when it cannot be known: it was never logged, and its first time has gone by or the odometer is not set. */
    fun due(part: Part, today: LocalDate): Due? {
        val last = services.filter { part.id in it.parts }.maxWithOrNull(compareBy({ it.day }, { it.km }))
        if (last == null && odometer == 0) return null
        val every = if (last == null) part.first ?: part.every else part.every
        val byKm = every.km?.let { km ->
            val gone = odometer - (last?.km ?: 0)
            Due((km - gone).toLong(), true, gone.toFloat() / km)
        }
        val byTime = every.months?.let { months ->
            val from = last?.day ?: bike.bought ?: return@let null
            val end = from.plusMonths(months.toLong())
            Due(ChronoUnit.DAYS.between(today, end), false, ChronoUnit.DAYS.between(from, today).toFloat() / ChronoUnit.DAYS.between(from, end))
        }
        val due = listOfNotNull(byKm, byTime).maxByOrNull { it.used }
        return due?.takeIf { last != null || !it.late }
    }

    /** The part closest to its end, or the latest one. */
    fun urgent(today: LocalDate): Pair<Part, Due>? =
        parts.mapNotNull { part -> due(part, today)?.let { part to it } }.maxByOrNull { it.second.used }

    fun doneFor(plan: Planned): Service? = services.firstOrNull { it.planned == plan.id }

    /** Something is late, or a paper has run out or will within two weeks: the dot on the home screen. */
    fun needsYou(today: LocalDate): Boolean =
        parts.any { due(it, today)?.late == true } || papers.any { it.expires?.isBefore(today.plusDays(PAPER_DAYS)) == true }

    /** From one full tank to the next; what was filled in between without filling up counts in the litres. */
    fun economy(): Economy {
        val each = mutableMapOf<String, Float>()
        var from: Fill? = null
        var used = 0L
        var allKm = 0L
        var allUsed = 0L
        for (fill in fills.sortedWith(compareBy({ it.km }, { it.day }))) {
            val start = from
            if (start == null) {
                if (fill.full) from = fill
                continue
            }
            used += fill.millilitres
            if (!fill.full || fill.km <= start.km || used <= 0) continue
            val km = fill.km - start.km
            each[fill.id] = km * ML / used
            allKm += km
            allUsed += used
            from = fill
            used = 0
        }
        return Economy(each, if (allUsed > 0) allKm * ML / allUsed else null)
    }

    /** The fill-ups of the last 30 days. */
    fun lately(today: LocalDate): List<Fill> = fills.filter { it.day > today.minusDays(LATELY_DAYS) && it.day <= today }

    fun with(service: Service) = copy(services = services.put(service) { it.id }, odometer = maxOf(odometer, service.km))

    fun with(fill: Fill) = copy(fills = fills.put(fill) { it.id }, odometer = maxOf(odometer, fill.km))

    fun with(part: Part) = copy(parts = parts.put(part) { it.id })

    fun with(plan: Planned) = copy(planned = planned.put(plan) { it.id })

    fun with(paper: Paper) = copy(papers = papers.put(paper) { it.id })

    /** Without the record [id], whatever it is. A service that was logged stays when its part goes. */
    fun without(id: String) = copy(
        parts = parts.filter { it.id != id }, planned = planned.filter { it.id != id }, services = services.filter { it.id != id },
        fills = fills.filter { it.id != id }, papers = papers.filter { it.id != id },
    )

    /** The names of the invoices and papers in use; any other file in the folder is a leftover. */
    val files: Set<String> get() = (services.mapNotNull { it.file } + papers.mapNotNull { it.file }).toSet()

    private companion object {
        const val ML = 1000f
        const val PAPER_DAYS = 14L
        const val LATELY_DAYS = 30L

        /** In the place of the one with the same id, or at the end. */
        fun <T> List<T>.put(new: T, id: (T) -> String): List<T> =
            if (any { id(it) == id(new) }) map { if (id(it) == id(new)) new else it } else this + new
    }
}

/**
 * The Himalayan 450's own plan, from Royal Enfield's owner's manual for India (2023): the periodical maintenance table, pages 122 to 126, and the
 * free services. The rider can remove any of it and add more.
 */
object GarageDefaults {
    val PARTS = listOf(
        Part("chain", "Chain clean & lube", Every(500), icon = PartIcon.CHAIN),
        Part("oil", "Engine oil & filter", Every(10_000, 12), first = Every(500), icon = PartIcon.DROP),
        Part("air_filter", "Air filter", Every(10_000, 12)),
        Part("brake_pads", "Brake pads check", Every(5_000, 6), icon = PartIcon.SPEED),
        Part("valves", "Valve clearance", Every(20_000, 24), first = Every(10_000, 12)),
        Part("spark_plug", "Spark plug check", Every(20_000, 24)),
        Part("brake_fluid", "Brake fluid", Every(20_000, 24), icon = PartIcon.DROP),
        Part("coolant", "Coolant", Every(30_000, 36), icon = PartIcon.HEAT),
        Part("throttle", "Throttle body clean", Every(40_000, 48)),
    )

    val PLANNED = listOf(
        Planned("free_1", "1st service", Every(500), free = true),
        Planned("free_2", "2nd service", Every(5_000, 6), free = true),
        Planned("free_3", "3rd service", Every(10_000, 12), free = true),
        Planned("free_4", "4th service", Every(15_000, 18), free = true),
    )
}
