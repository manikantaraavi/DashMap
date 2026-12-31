package com.dashmap.app.garage

import java.time.LocalDate

/**
 * The records as lines of text: a kind, then its fields, with a tab between them. A line that cannot be read is left out and [Read.clean] says so, so one
 * damaged line never takes the others with it.
 */
object GarageText {
    class Read(val garage: Garage, val clean: Boolean)

    private const val HEADER = "dashmap-garage\t1"

    fun write(g: Garage): String = buildString {
        appendLine(HEADER)
        line("odometer", g.odometer)
        g.bike.run { line("bike", vin, engine, registration, bought?.toEpochDay(), colour) }
        g.parts.forEach { line("part", it.id, it.name, it.every.km, it.every.months, it.first?.km, it.first?.months, it.icon.name) }
        g.planned.forEach { line("planned", it.id, it.name, it.at.km, it.at.months, it.free) }
        g.services.forEach {
            line("service", it.id, it.title, it.km, it.day.toEpochDay(), it.cost, it.company, it.parts.joinToString(","), it.planned, it.note, it.file)
        }
        g.fills.forEach { line("fill", it.id, it.km, it.day.toEpochDay(), it.millilitres, it.cost, it.full) }
        g.papers.forEach { line("paper", it.id, it.name, it.expires?.toEpochDay(), it.file) }
    }

    fun read(text: String): Read {
        val lines = text.lines().filter { it.isNotEmpty() }
        // The parts and the plan come from the file: one the rider removed must not come back.
        var g = Garage(parts = emptyList(), planned = emptyList())
        if (lines.firstOrNull() != HEADER) return Read(Garage(), clean = false)
        var clean = true
        for (line in lines.drop(1)) {
            val next = runCatching { add(g, line.split('\t').map(::plain)) }.getOrNull()
            if (next == null) clean = false else g = next
        }
        return Read(g, clean)
    }

    private fun add(g: Garage, f: List<String>): Garage? = when (f[0]) {
        "odometer" -> g.copy(odometer = f[1].toInt())
        "bike" -> g.copy(bike = Bike(f[1], f[2], f[3], day(f[4]), f[5]))
        "part" -> g.copy(
            parts = g.parts + Part(
                f[1], f[2], Every(number(f[3]), number(f[4])), Every(number(f[5]), number(f[6])).takeIf { it != Every() }, PartIcon.valueOf(f[7]),
            ),
        )
        "planned" -> g.copy(planned = g.planned + Planned(f[1], f[2], Every(number(f[3]), number(f[4])), f[5].toBooleanStrict()))
        "service" -> g.copy(
            services = g.services + Service(
                f[1], f[2], f[3].toInt(), LocalDate.ofEpochDay(f[4].toLong()), number(f[5]), f[6].toBooleanStrict(),
                f[7].split(',').filter { it.isNotEmpty() }.toSet(), f[8].ifEmpty { null }, f[9], f[10].ifEmpty { null },
            ),
        )
        "fill" -> g.copy(
            fills = g.fills + Fill(f[1], f[2].toInt(), LocalDate.ofEpochDay(f[3].toLong()), f[4].toInt(), number(f[5]), f[6].toBooleanStrict()),
        )
        "paper" -> g.copy(papers = g.papers + Paper(f[1], f[2], day(f[3]), f[4].ifEmpty { null }))
        else -> null
    }

    private fun number(field: String): Int? = if (field.isEmpty()) null else field.toInt()

    private fun day(field: String): LocalDate? = if (field.isEmpty()) null else LocalDate.ofEpochDay(field.toLong())

    private fun StringBuilder.line(kind: String, vararg fields: Any?) {
        append(kind)
        for (field in fields) append('\t').append(safe(field?.toString().orEmpty()))
        append('\n')
    }

    private fun safe(s: String) = s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "\\r")

    private fun plain(s: String): String = buildString {
        var i = 0
        while (i < s.length) {
            val c = s[i++]
            if (c != '\\' || i == s.length) {
                append(c)
                continue
            }
            when (val code = s[i++]) {
                't' -> append('\t')
                'n' -> append('\n')
                'r' -> append('\r')
                else -> append(code)
            }
        }
    }
}
