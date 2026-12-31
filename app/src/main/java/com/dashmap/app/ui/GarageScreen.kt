package com.dashmap.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dashmap.app.R
import com.dashmap.app.garage.Due
import com.dashmap.app.garage.Every
import com.dashmap.app.garage.Fill
import com.dashmap.app.garage.Garage
import com.dashmap.app.garage.Part
import com.dashmap.app.garage.PartIcon
import com.dashmap.app.garage.Service
import com.dashmap.app.ui.components.glass
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs

class GarageActions(
    val change: ((Garage) -> Garage) -> Unit = {},
    val keep: (Uri, (String) -> Unit) -> Unit = { _, _ -> },
    val view: (String) -> Unit = {},
    val backup: () -> Unit = {},
    val restore: () -> Unit = {},
)

private enum class Tab(val title: Int) {
    SERVICE(R.string.garage_tab_service), FUEL(R.string.garage_tab_fuel), PAPERS(R.string.garage_tab_papers)
}

/** Rows in one pane of glass: a long list is cut in several, since one pane is drawn as one picture. */
private const val ROWS = 8
private const val BARS = 6
private val TALLEST = 96.dp
private const val DAYS_A_MONTH = 30.44
private const val MONTHS_FROM_DAYS = 60

internal fun grouped(n: Number): String = NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN")).format(n)

internal fun rupees(n: Number): String = "₹" + grouped(n)

internal fun shown(day: LocalDate): String = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

internal fun oneDecimal(n: Float): String = String.format(Locale.US, "%.1f", n)

@DrawableRes
internal fun pictureOf(icon: PartIcon): Int = when (icon) {
    PartIcon.TOOL -> R.drawable.ic_ms_build
    PartIcon.CHAIN -> R.drawable.ic_ms_link
    PartIcon.DROP -> R.drawable.ic_ms_water_drop
    PartIcon.SPEED -> R.drawable.ic_ms_speed
    PartIcon.HEAT -> R.drawable.ic_ms_thermostat
    PartIcon.FUEL -> R.drawable.ic_ms_local_gas_station
}

/** The bike's services, fuel and papers. Everything is on this phone, and nothing of it runs while the screen is closed. */
@Composable
fun GarageScreen(garage: Garage?, actions: GarageActions, onBack: () -> Unit) = OverMap {
    var tab by rememberSaveable { mutableStateOf(Tab.SERVICE) }
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }
    val list = rememberLazyListState()
    val today = LocalDate.now()
    val form = sheet
    if (garage != null && form != null) {
        BackHandler { sheet = null }
        key(form) { GarageSheet(form, garage, today, actions, { sheet = it }) { sheet = null } }
        return@OverMap
    }
    Column(Modifier.fillMaxSize().widthIn(max = WIDE)) {
        TopBar(stringResource(R.string.garage_title)) {
            RoundButton(R.drawable.ic_ms_arrow_back, R.string.action_done, onBack, Modifier.testTag("done"))
        }
        if (garage == null) {
            Text(stringResource(R.string.garage_opening), Modifier.padding(vertical = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        LazyColumn(Modifier.weight(1f), list, contentPadding = PaddingValues(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { Odometer(garage.odometer) { sheet = Sheet(Sheet.Kind.ODOMETER) } }
            item { Tabs(tab) { tab = it } }
            when (tab) {
                Tab.SERVICE -> services(garage, today, actions) { sheet = it }
                Tab.FUEL -> fuel(garage, today) { sheet = it }
                Tab.PAPERS -> papers(garage, today, actions) { sheet = it }
            }
        }
    }
}

@Composable
private fun Odometer(km: Int, onUpdate: () -> Unit) = Card {
    Row(Modifier.padding(12.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Badge(R.drawable.ic_ms_speed)
        Column(Modifier.weight(1f)) {
            Quiet(stringResource(if (km == 0) R.string.garage_odometer_first else R.string.garage_odometer))
            Text(stringResource(R.string.garage_km, grouped(km)), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        Chip(R.string.garage_update, Modifier.testTag("odometer"), strong = km == 0, onUpdate)
    }
}

/** One of a few to choose from: the chosen one is lit. The tabs and the forms look the same. */
@Composable
internal fun Modifier.picked(on: Boolean, role: Role, onClick: () -> Unit): Modifier =
    clip(RoundedCornerShape(20.dp)).background(if (on) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f) else Color.Transparent)
        .selectable(on, role = role, onClick = onClick).heightIn(min = 48.dp)

@Composable
private fun Tabs(now: Tab, onTab: (Tab) -> Unit) = Row(Modifier.fillMaxWidth().glass(26.dp, tint()).padding(6.dp).selectableGroup()) {
    val scheme = MaterialTheme.colorScheme
    Tab.entries.forEach { tab ->
        val on = tab == now
        Box(
            Modifier.weight(1f).picked(on, Role.Tab) { onTab(tab) }.testTag("tab_${tab.name}"),
            Alignment.Center,
        ) {
            Text(stringResource(tab.title), style = MaterialTheme.typography.titleSmall, color = if (on) scheme.onSurface else scheme.onSurfaceVariant)
        }
    }
}

private fun LazyListScope.services(g: Garage, today: LocalDate, actions: GarageActions, open: (Sheet) -> Unit) {
    g.urgent(today)?.let { (part, due) ->
        item {
            Card(R.string.garage_next) {
                Column(Modifier.padding(12.dp), Arrangement.spacedBy(12.dp)) {
                    Text(part.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(words(due), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                    Bar(due, Modifier.fillMaxWidth())
                    Wide(R.drawable.ic_ms_check_circle, R.string.garage_mark_done, strong = true) { open(Sheet(Sheet.Kind.SERVICE, part = part.id)) }
                }
            }
        }
    }
    item {
        Card(R.string.garage_plan) {
            g.planned.forEach { plan ->
                val done = g.doneFor(plan)
                Line(
                    if (done != null) R.drawable.ic_ms_check_circle else R.drawable.ic_ms_build, plan.name,
                    if (done != null) doneOn(done) else at(plan.at),
                    tag = if (plan.free) stringResource(R.string.garage_free) else null,
                    onClick = { open(if (done != null) Sheet(Sheet.Kind.SERVICE, id = done.id) else Sheet(Sheet.Kind.PLAN, id = plan.id)) },
                ) {
                    when {
                        done == null -> Chip(R.string.garage_mark) { open(Sheet(Sheet.Kind.SERVICE, plan = plan.id)) }
                        done.file != null -> Chip(R.string.garage_invoice) { actions.view(done.file) }
                    }
                }
            }
            Wide(R.drawable.ic_ms_add, R.string.garage_add_plan) { open(Sheet(Sheet.Kind.PLAN)) }
        }
    }
    item {
        Card(R.string.garage_parts) {
            Quiet(stringResource(R.string.garage_parts_note), Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            Wide(R.drawable.ic_ms_add, R.string.garage_add_part) { open(Sheet(Sheet.Kind.PART)) }
        }
    }
    // One pane for each interval, the most frequent first; what only has months comes last.
    g.parts.groupBy { it.every }.toList().sortedBy { (often, _) -> often.km ?: Int.MAX_VALUE }.forEach { (often, parts) ->
        parts.chunked(ROWS).forEachIndexed { n, some ->
            item {
                Card {
                    if (n == 0) {
                        Text(
                            every(often), Modifier.padding(12.dp).semantics { heading() }, MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    some.forEach { part -> PartLine(part, g, today) { open(Sheet(Sheet.Kind.SERVICE, part = part.id)) } }
                }
            }
        }
    }
    item { Card { Wide(R.drawable.ic_ms_check_circle, R.string.garage_log_service, strong = true) { open(Sheet(Sheet.Kind.SERVICE)) } } }
    long(R.string.garage_log, R.string.garage_log_empty, g.services.sortedWith(compareByDescending<Service> { it.day }.thenByDescending { it.km })) { service ->
        val facts = listOfNotNull(
            shown(service.day), stringResource(R.string.garage_km, grouped(service.km)), service.cost?.let(::rupees),
        )
        Line(
            R.drawable.ic_ms_build, service.title, facts.joinToString(" · "),
            tag = stringResource(if (service.company) R.string.garage_company else R.string.garage_diy),
            onClick = { open(Sheet(Sheet.Kind.SERVICE, id = service.id)) },
        ) {
            service.file?.let { file -> Chip(R.string.garage_invoice) { actions.view(file) } }
        }
    }
}

/** One part: a touch logs it. */
@Composable
private fun PartLine(part: Part, g: Garage, today: LocalDate, onClick: () -> Unit) {
    val due = g.due(part, today)
    val last = g.lastDone(part)?.let { shown(it.day) + " · " + stringResource(R.string.garage_km, grouped(it.km)) }
    Line(pictureOf(part.icon), part.name, last, onClick) {
        Column(horizontalAlignment = Alignment.End) {
            Text(
                if (due == null) stringResource(R.string.garage_not_logged) else words(due),
                style = MaterialTheme.typography.titleSmall, color = colorOf(due), textAlign = TextAlign.End,
            )
            if (due != null) Bar(due, Modifier.padding(top = 4.dp).widthIn(max = 72.dp).fillMaxWidth())
        }
    }
}

@Composable
private fun doneOn(service: Service): String =
    listOf(stringResource(R.string.garage_done), shown(service.day), stringResource(R.string.garage_km, grouped(service.km))).joinToString(" · ")

private fun LazyListScope.fuel(g: Garage, today: LocalDate, open: (Sheet) -> Unit) {
    val economy = g.economy()
    val fills = g.fills.sortedWith(compareByDescending<Fill> { it.day }.thenByDescending { it.km })
    item {
        Card(R.string.garage_economy) {
            Column(Modifier.padding(12.dp), Arrangement.spacedBy(16.dp)) {
                val average = economy.average
                Text(
                    if (average == null) stringResource(R.string.garage_economy_none) else stringResource(R.string.garage_economy_value, oneDecimal(average)),
                    style = if (average == null) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Bars(fills.mapNotNull { economy.of[it.id] }.take(BARS).reversed())
            }
        }
    }
    item {
        val lately = g.lately(today)
        Card {
            Row(Modifier.fillMaxWidth().padding(12.dp)) {
                Fact(R.string.garage_spent, rupees(lately.sumOf { (it.cost ?: 0).toLong() }), Modifier.weight(1f))
                val litres = oneDecimal(lately.sumOf { it.millilitres.toLong() } / 1000f)
                Fact(R.string.garage_filled, stringResource(R.string.garage_litres, litres), Modifier.weight(1f))
            }
            Wide(R.drawable.ic_ms_add, R.string.garage_add_fill, strong = true) { open(Sheet(Sheet.Kind.FILL)) }
        }
    }
    long(R.string.garage_fills, R.string.garage_fills_empty, fills) { fill ->
        val facts = listOfNotNull(stringResource(R.string.garage_litres, oneDecimal(fill.millilitres / 1000f)), fill.cost?.let(::rupees))
        Line(
            R.drawable.ic_ms_local_gas_station, facts.joinToString(" · "), shown(fill.day) + " · " + stringResource(R.string.garage_km, grouped(fill.km)),
            onClick = { open(Sheet(Sheet.Kind.FILL, id = fill.id)) },
        ) {
            val here = economy.of[fill.id]
            if (here != null) {
                Text(
                    stringResource(R.string.garage_economy_value, oneDecimal(here)), style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                Quiet(stringResource(if (fill.full) R.string.garage_full else R.string.garage_part_tank))
            }
        }
    }
}

private fun LazyListScope.papers(g: Garage, today: LocalDate, actions: GarageActions, open: (Sheet) -> Unit) {
    item {
        Card(R.string.garage_papers) {
            if (g.papers.isEmpty()) Quiet(stringResource(R.string.garage_papers_empty), Modifier.padding(12.dp))
            g.papers.forEach { paper ->
                val over = paper.expires?.isBefore(today) == true
                val ends = paper.expires?.let { stringResource(if (over) R.string.garage_expired else R.string.garage_expires, shown(it)) }
                Line(R.drawable.ic_ms_description, paper.name, ends, bad = over, onClick = { open(Sheet(Sheet.Kind.PAPER, id = paper.id)) }) {
                    paper.file?.let { file -> Chip(R.string.garage_open) { actions.view(file) } }
                }
            }
            Wide(R.drawable.ic_ms_add, R.string.garage_add_paper) { open(Sheet(Sheet.Kind.PAPER)) }
        }
    }
    item {
        Card(R.string.garage_bike) {
            val none = stringResource(R.string.garage_empty_value)
            Told(R.string.garage_registration, g.bike.registration.ifEmpty { none })
            Told(R.string.garage_vin, g.bike.vin.ifEmpty { none })
            Told(R.string.garage_engine, g.bike.engine.ifEmpty { none })
            Told(R.string.garage_bought, g.bike.bought?.let(::shown) ?: none)
            Told(R.string.garage_colour, g.bike.colour.ifEmpty { none })
            Wide(R.drawable.ic_ms_tune, R.string.garage_edit) { open(Sheet(Sheet.Kind.BIKE)) }
        }
    }
    item {
        Card(R.string.garage_backup) {
            Quiet(stringResource(R.string.garage_backup_help), Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            Wide(R.drawable.ic_ms_share, R.string.garage_backup_save, onClick = actions.backup)
            Wide(R.drawable.ic_ms_sync, R.string.garage_backup_restore) { open(Sheet(Sheet.Kind.RESTORE)) }
        }
    }
    item {
        Card(R.string.garage_reference) {
            REFERENCE.forEach { (name, value) -> Told(name, stringResource(value)) }
            Quiet(stringResource(R.string.garage_reference_note), Modifier.padding(12.dp))
        }
    }
}

private val REFERENCE = listOf(
    R.string.garage_ref_tyres to R.string.garage_ref_tyres_value,
    R.string.garage_ref_tyre_size to R.string.garage_ref_tyre_size_value,
    R.string.garage_ref_chain to R.string.garage_ref_chain_value,
    R.string.garage_ref_oil to R.string.garage_ref_oil_value,
    R.string.garage_ref_coolant to R.string.garage_ref_coolant_value,
    R.string.garage_ref_fork to R.string.garage_ref_fork_value,
    R.string.garage_ref_brake to R.string.garage_ref_brake_value,
    R.string.garage_ref_plug to R.string.garage_ref_plug_value,
    R.string.garage_ref_fuel to R.string.garage_ref_fuel_value,
    R.string.garage_ref_battery to R.string.garage_ref_battery_value,
    R.string.garage_ref_torque to R.string.garage_ref_torque_value,
    R.string.garage_ref_warranty to R.string.garage_ref_warranty_value,
)

/** A list that may grow for years: the first pane carries the title, and only the panes on the screen are drawn. */
private fun <T> LazyListScope.long(@StringRes title: Int, @StringRes empty: Int, all: List<T>, row: @Composable (T) -> Unit) {
    if (all.isEmpty()) {
        item { Card(title) { Quiet(stringResource(empty), Modifier.padding(12.dp)) } }
        return
    }
    val panes = all.chunked(ROWS)
    items(panes.size) { n -> Card(if (n == 0) title else null) { panes[n].forEach { row(it) } } }
}

@Composable
internal fun Card(@StringRes title: Int? = null, rows: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().glass(32.dp, tint()).padding(8.dp)) {
    if (title != null) {
        Text(
            stringResource(title), Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface,
        )
    }
    rows()
}

/** A record: a touch on it opens it, and what is at its [end] does its own thing. */
@Composable
private fun Line(
    @DrawableRes icon: Int, title: String, under: String?, onClick: () -> Unit, tag: String? = null, bad: Boolean = false, end: @Composable () -> Unit,
) = Row(
    Modifier.press(onClick = onClick).fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 12.dp, vertical = 10.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) {
    val scheme = MaterialTheme.colorScheme
    Badge(icon)
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
        if (tag != null) Text(tag, style = MaterialTheme.typography.bodySmall, color = scheme.tertiary)
        if (under != null) Text(under, style = MaterialTheme.typography.bodyMedium, color = if (bad) scheme.error else scheme.onSurfaceVariant)
    }
    Box(Modifier.widthIn(max = 132.dp)) { end() }
}

@Composable
private fun Told(@StringRes name: Int, value: String) = Row(
    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(16.dp),
) {
    Quiet(stringResource(name), Modifier.weight(2f))
    Text(value, Modifier.weight(3f), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.End)
}

@Composable
private fun Fact(@StringRes name: Int, value: String, modifier: Modifier) = Column(modifier.semantics(mergeDescendants = true) {}) {
    Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
    Quiet(stringResource(name))
}

@Composable
internal fun Quiet(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** A small button at the end of a row. */
@Composable
internal fun Chip(@StringRes text: Int, modifier: Modifier = Modifier, strong: Boolean = false, onClick: () -> Unit) =
    Chip(stringResource(text), modifier, strong, onClick)

@Composable
internal fun Chip(text: String, modifier: Modifier = Modifier, strong: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.press(onClick = onClick).background(if (strong) scheme.primary else scheme.onSurface.copy(alpha = 0.10f), RoundedCornerShape(20.dp))
            .heightIn(min = 48.dp).padding(horizontal = 18.dp),
        Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = if (strong) scheme.onPrimary else scheme.onSurface)
    }
}

@Composable
internal fun Wide(
    @DrawableRes icon: Int, @StringRes text: Int, modifier: Modifier = Modifier, strong: Boolean = false, enabled: Boolean = true, bad: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val ink = if (strong) scheme.onPrimary else if (bad) scheme.error else scheme.onSurface
    Row(
        modifier.padding(4.dp).press(enabled, onClick).fillMaxWidth()
            .background(if (strong) scheme.primary.copy(alpha = if (enabled) 1f else 0.5f) else scheme.onSurface.copy(alpha = 0.10f), RoundedCornerShape(26.dp))
            .heightIn(min = 56.dp).padding(horizontal = 20.dp),
        Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, tint = ink)
        Text(stringResource(text), style = MaterialTheme.typography.titleMedium, color = ink)
    }
}

/** How much of the interval is used up. The words beside it say the same, so a screen reader skips it. */
@Composable
private fun Bar(due: Due, modifier: Modifier) = Box(
    modifier.clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
) {
    Box(Modifier.fillMaxWidth(due.used.coerceIn(0.02f, 1f)).heightIn(min = 6.dp).background(colorOf(due)))
}

/** km per litre of the last fill-ups, the newest at the end. */
@Composable
private fun Bars(values: List<Float>) {
    if (values.isEmpty()) return
    val scheme = MaterialTheme.colorScheme
    val most = values.max()
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.Bottom) {
        values.forEachIndexed { n, value ->
            val newest = n == values.lastIndex
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(oneDecimal(value), style = MaterialTheme.typography.bodySmall, color = if (newest) scheme.onSurface else scheme.onSurfaceVariant)
                Box(
                    Modifier.padding(top = 4.dp).fillMaxWidth().height(TALLEST * (value / most))
                        .background(if (newest) scheme.primary else scheme.onSurface.copy(alpha = 0.18f), RoundedCornerShape(10.dp)),
                )
            }
        }
    }
}

@Composable
private fun colorOf(due: Due?): Color = when {
    due == null -> MaterialTheme.colorScheme.onSurfaceVariant
    due.late -> MaterialTheme.colorScheme.error
    due.soon -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.tertiary
}

/** "In 1,267 km", "Late by 12 days": days up to two months, then months. */
@Composable
private fun words(due: Due): String {
    val far = abs(due.left)
    return when {
        far == 0L -> stringResource(R.string.garage_due_now)
        due.inKm -> stringResource(if (due.late) R.string.garage_late_km else R.string.garage_in_km, grouped(far))
        far < MONTHS_FROM_DAYS -> pluralStringResource(if (due.late) R.plurals.garage_late_days else R.plurals.garage_in_days, far.toInt(), far.toInt())
        else -> stringResource(if (due.late) R.string.garage_late_months else R.string.garage_in_months, (far / DAYS_A_MONTH).toInt())
    }
}

@Composable
private fun every(e: Every): String = said(e, R.string.garage_every_km, R.string.garage_every_months, R.string.garage_every_both)

@Composable
private fun at(e: Every): String = said(e, R.string.garage_at_km, R.string.garage_at_months, R.string.garage_at_both)

@Composable
private fun said(e: Every, @StringRes km: Int, @StringRes months: Int, @StringRes both: Int): String {
    val far = e.km
    val long = e.months
    return when {
        far != null && long != null -> stringResource(both, grouped(far), long)
        far != null -> stringResource(km, grouped(far))
        long != null -> stringResource(months, long)
        else -> ""
    }
}
