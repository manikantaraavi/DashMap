package com.reau.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.reau.app.R
import com.reau.app.garage.Bike
import com.reau.app.garage.Every
import com.reau.app.garage.Fill
import com.reau.app.garage.Garage
import com.reau.app.garage.Paper
import com.reau.app.garage.Part
import com.reau.app.garage.PartIcon
import com.reau.app.garage.Planned
import com.reau.app.garage.Service
import java.io.Serializable
import java.time.LocalDate
import java.util.UUID

/** Which form is open: a new record, or the one called [id]. [part] and [plan] are what a new service is for. */
data class Sheet(val kind: Kind, val id: String? = null, val part: String? = null, val plan: String? = null) : Serializable {
    enum class Kind { ODOMETER, SERVICE, PART, PLAN, FILL, PAPER, BIKE }

    private companion object {
        const val serialVersionUID = 1L
    }
}

private const val KM_DIGITS = 7
private const val COST_DIGITS = 8
private const val MONTH_DIGITS = 3
private const val LITRE_LENGTH = 6
private const val DAY_MS = 86_400_000L
private const val ML = 1000

private fun digits(typed: String, most: Int) = typed.filter { it in '0'..'9' }.take(most)

/** "9.8" or "9,8" as millilitres; null when it is not an amount. */
internal fun millilitres(typed: String): Int? =
    typed.replace(',', '.').toBigDecimalOrNull()?.movePointRight(3)?.toInt()?.takeIf { it in 1..100 * ML }

internal fun litresOf(millilitres: Int): String = millilitres.toBigDecimal().movePointLeft(3).stripTrailingZeros().toPlainString()

private fun id() = UUID.randomUUID().toString()

@Composable
internal fun GarageSheet(sheet: Sheet, g: Garage, today: LocalDate, actions: GarageActions, open: (Sheet) -> Unit, close: () -> Unit) {
    val save: ((Garage) -> Garage) -> Unit = {
        actions.change(it)
        close()
    }
    when (sheet.kind) {
        Sheet.Kind.ODOMETER -> OdometerForm(g, save, close)
        Sheet.Kind.SERVICE -> ServiceForm(sheet, g, today, actions, save, open, close)
        Sheet.Kind.PART -> PartForm(g.parts.firstOrNull { it.id == sheet.id }, save, close)
        Sheet.Kind.PLAN -> PlanForm(g.planned.firstOrNull { it.id == sheet.id }, save, close)
        Sheet.Kind.FILL -> FillForm(g.fills.firstOrNull { it.id == sheet.id }, g, today, save, close)
        Sheet.Kind.PAPER -> PaperForm(g.papers.firstOrNull { it.id == sheet.id }, actions, save, close)
        Sheet.Kind.BIKE -> BikeForm(g.bike, save, close)
    }
}

@Composable
private fun OdometerForm(g: Garage, save: ((Garage) -> Garage) -> Unit, close: () -> Unit) {
    var km by rememberSaveable { mutableStateOf(if (g.odometer == 0) "" else g.odometer.toString()) }
    val typed = km.toIntOrNull()
    Form(R.string.garage_odometer, typed != null, { save { it.copy(odometer = typed ?: it.odometer) } }, close) {
        Digits(km, R.string.garage_field_km, KM_DIGITS) { km = it }
    }
}

@Composable
private fun ServiceForm(
    sheet: Sheet, g: Garage, today: LocalDate, actions: GarageActions, save: ((Garage) -> Garage) -> Unit, open: (Sheet) -> Unit, close: () -> Unit,
) {
    val old = g.services.firstOrNull { it.id == sheet.id }
    val plan = g.planned.firstOrNull { it.id == sheet.plan }
    val part = g.parts.firstOrNull { it.id == sheet.part }
    // A service of the plan comes with the manual's list for its distance ticked; the rider unticks what was not done.
    val asked = plan?.at?.km?.let { km -> g.askedAt(km).map { it.id } } ?: listOfNotNull(part?.id)
    val general = stringResource(R.string.garage_general)
    var title by rememberSaveable { mutableStateOf(old?.title ?: plan?.name ?: part?.name ?: general) }
    var km by rememberSaveable { mutableStateOf((old?.km ?: g.odometer.takeIf { it > 0 })?.toString().orEmpty()) }
    var day by rememberSaveable { mutableStateOf(old?.day ?: today) }
    var cost by rememberSaveable { mutableStateOf(old?.cost?.toString().orEmpty()) }
    var company by rememberSaveable { mutableStateOf(old?.company ?: (part == null)) }
    var parts by rememberSaveable { mutableStateOf(ArrayList(old?.parts ?: asked)) }
    var note by rememberSaveable { mutableStateOf(old?.note.orEmpty()) }
    var file by rememberSaveable { mutableStateOf(old?.file) }
    val at = km.toIntOrNull()
    Form(
        R.string.garage_log_service, at != null && title.isNotBlank(),
        {
            val new = Service(
                old?.id ?: id(), title.trim(), at ?: 0, day, cost.toIntOrNull(), company, parts.toSet(), old?.planned ?: plan?.id, note.trim(), file,
            )
            save { it.with(new) }
        },
        close, delete = old?.let { { save { g -> g.without(it.id) } } },
    ) {
        if (part != null) {
            hintOf(part.id)?.let { Quiet(stringResource(it)) }
            TextButton({ open(Sheet(Sheet.Kind.PART, id = part.id)) }) { Text(stringResource(R.string.garage_edit_part)) }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            Choice(R.string.garage_company, company, Modifier.weight(1f)) { company = true }
            Choice(R.string.garage_diy, !company, Modifier.weight(1f)) { company = false }
        }
        Words(title, R.string.garage_field_title) { title = it }
        Digits(km, R.string.garage_field_km, KM_DIGITS) { km = it }
        Day(R.string.garage_field_day, day, today) { day = it }
        Digits(cost, R.string.garage_field_cost, COST_DIGITS) { cost = it }
        Quiet(stringResource(if (plan != null) R.string.garage_field_covers_manual else R.string.garage_field_covers))
        Column {
            g.parts.forEach { one ->
                Tick(one.name, one.id in parts) { on -> parts = ArrayList(if (on) parts + one.id else parts - one.id) }
            }
        }
        Words(note, R.string.garage_field_note) { note = it }
        Attach(file, actions) { file = it }
    }
}

/** What the manual adds about a part. */
private fun hintOf(part: String): Int? = when (part) {
    "chain" -> R.string.garage_hint_chain
    "air_filter" -> R.string.garage_hint_air_filter
    "throttle" -> R.string.garage_hint_throttle
    "battery" -> R.string.garage_hint_battery
    "clutch_play" -> R.string.garage_hint_clutch
    else -> null
}

@Composable
private fun PartForm(old: Part?, save: ((Garage) -> Garage) -> Unit, close: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var km by rememberSaveable { mutableStateOf(old?.every?.km?.toString().orEmpty()) }
    var months by rememberSaveable { mutableStateOf(old?.every?.months?.toString().orEmpty()) }
    var icon by rememberSaveable { mutableStateOf(old?.icon ?: PartIcon.TOOL) }
    val every = every(km, months)
    Form(
        if (old == null) R.string.garage_add_part else R.string.garage_edit, name.isNotBlank() && every != Every(),
        {
            // The manual's first time belongs to the manual's interval: another interval counts from its own.
            val new = Part(old?.id ?: id(), name.trim(), every, old?.let { if (it.every == every) it.first else null }, icon)
            save { it.with(new) }
        },
        close, delete = old?.let { { save { g -> g.without(it.id) } } },
    ) {
        Words(name, R.string.garage_field_name) { name = it }
        Digits(km, R.string.garage_field_every_km, KM_DIGITS) { km = it }
        Digits(months, R.string.garage_field_every_months, MONTH_DIGITS) { months = it }
        Quiet(stringResource(R.string.garage_field_one_of))
        Quiet(stringResource(R.string.garage_field_icon))
        PartIcon.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                row.forEach { one -> Picture(one, one == icon, Modifier.weight(1f)) { icon = one } }
            }
        }
    }
}

@Composable
private fun PlanForm(old: Planned?, save: ((Garage) -> Garage) -> Unit, close: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var km by rememberSaveable { mutableStateOf(old?.at?.km?.toString().orEmpty()) }
    var months by rememberSaveable { mutableStateOf(old?.at?.months?.toString().orEmpty()) }
    val at = every(km, months)
    Form(
        if (old == null) R.string.garage_add_plan else R.string.garage_edit, name.isNotBlank() && at != Every(),
        {
            val new = Planned(old?.id ?: id(), name.trim(), at, old?.free ?: false)
            save { it.with(new) }
        },
        close, delete = old?.let { { save { g -> g.without(it.id) } } },
    ) {
        Words(name, R.string.garage_field_name) { name = it }
        Digits(km, R.string.garage_field_at_km, KM_DIGITS) { km = it }
        Digits(months, R.string.garage_field_at_months, MONTH_DIGITS) { months = it }
        Quiet(stringResource(R.string.garage_field_one_of))
    }
}

/** 0 is no interval: it would be due for ever. */
private fun every(km: String, months: String) = Every(km.toIntOrNull()?.takeIf { it > 0 }, months.toIntOrNull()?.takeIf { it > 0 })

@Composable
private fun FillForm(old: Fill?, g: Garage, today: LocalDate, save: ((Garage) -> Garage) -> Unit, close: () -> Unit) {
    var km by rememberSaveable { mutableStateOf(old?.km?.toString().orEmpty()) }
    var litres by rememberSaveable { mutableStateOf(old?.millilitres?.let(::litresOf).orEmpty()) }
    var cost by rememberSaveable { mutableStateOf(old?.cost?.toString().orEmpty()) }
    var day by rememberSaveable { mutableStateOf(old?.day ?: today) }
    var full by rememberSaveable { mutableStateOf(old?.full ?: true) }
    val at = km.toIntOrNull()
    val amount = millilitres(litres)
    Form(
        if (old == null) R.string.garage_add_fill else R.string.garage_edit, at != null && amount != null,
        {
            val new = Fill(old?.id ?: id(), at ?: 0, day, amount ?: 0, cost.toIntOrNull(), full)
            save { it.with(new) }
        },
        close, delete = old?.let { { save { g -> g.without(it.id) } } },
    ) {
        Digits(km, R.string.garage_field_km, KM_DIGITS) { km = it }
        if (old == null && g.odometer > 0) Quiet(stringResource(R.string.garage_odometer) + ": " + stringResource(R.string.garage_km, grouped(g.odometer)))
        OutlinedTextField(
            litres, { typed -> litres = typed.filter { it in '0'..'9' || it == '.' || it == ',' }.take(LITRE_LENGTH) },
            Modifier.fillMaxWidth().testTag("litres"), singleLine = true, shape = RoundedCornerShape(18.dp),
            label = { Text(stringResource(R.string.garage_field_litres)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        Digits(cost, R.string.garage_field_cost, COST_DIGITS) { cost = it }
        Day(R.string.garage_field_day, day, today) { day = it }
        Tick(stringResource(R.string.garage_field_full), full) { full = it }
        Quiet(stringResource(R.string.garage_field_full_help))
    }
}

@Composable
private fun PaperForm(old: Paper?, actions: GarageActions, save: ((Garage) -> Garage) -> Unit, close: () -> Unit) {
    val insurance = stringResource(R.string.garage_insurance)
    var name by rememberSaveable { mutableStateOf(old?.name ?: insurance) }
    var ends by rememberSaveable { mutableStateOf(old?.expires) }
    var file by rememberSaveable { mutableStateOf(old?.file) }
    Form(
        if (old == null) R.string.garage_add_paper else R.string.garage_edit, name.isNotBlank(),
        {
            val new = Paper(old?.id ?: id(), name.trim(), ends, file)
            save { it.with(new) }
        },
        close, delete = old?.let { { save { g -> g.without(it.id) } } },
    ) {
        Words(name, R.string.garage_field_name) { name = it }
        Day(R.string.garage_field_ends, ends, null) { ends = it }
        Attach(file, actions) { file = it }
    }
}

@Composable
private fun BikeForm(old: Bike, save: ((Garage) -> Garage) -> Unit, close: () -> Unit) {
    var registration by rememberSaveable { mutableStateOf(old.registration) }
    var vin by rememberSaveable { mutableStateOf(old.vin) }
    var engine by rememberSaveable { mutableStateOf(old.engine) }
    var bought by rememberSaveable { mutableStateOf(old.bought) }
    var colour by rememberSaveable { mutableStateOf(old.colour) }
    Form(R.string.garage_bike, true, { save { it.copy(bike = Bike(vin.trim(), engine.trim(), registration.trim(), bought, colour.trim())) } }, close) {
        Words(registration, R.string.garage_registration) { registration = it }
        Words(vin, R.string.garage_vin) { vin = it }
        Words(engine, R.string.garage_engine) { engine = it }
        Day(R.string.garage_bought, bought, LocalDate.now()) { bought = it }
        Words(colour, R.string.garage_colour) { colour = it }
    }
}

/** A form in Android's own dialog. Deleting asks for a second touch on the same button. */
@Composable
private fun Form(
    @StringRes title: Int, ready: Boolean, onSave: () -> Unit, close: () -> Unit, delete: (() -> Unit)? = null, fields: @Composable ColumnScope.() -> Unit,
) {
    var sure by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = close,
        confirmButton = { TextButton(onSave, Modifier.testTag("save"), enabled = ready) { Text(stringResource(R.string.garage_save)) } },
        dismissButton = { TextButton(close) { Text(stringResource(R.string.garage_cancel)) } },
        title = { Text(stringResource(title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                fields()
                if (delete != null) {
                    TextButton({ if (sure) delete() else sure = true }) {
                        Icon(painterResource(R.drawable.ic_ms_delete), null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            stringResource(if (sure) R.string.garage_delete_sure else R.string.garage_delete), Modifier.padding(start = 8.dp),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun Words(value: String, @StringRes label: Int, onChange: (String) -> Unit) = OutlinedTextField(
    value, onChange, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(18.dp), label = { Text(stringResource(label)) },
)

@Composable
private fun Digits(value: String, @StringRes label: Int, most: Int, onChange: (String) -> Unit) = OutlinedTextField(
    value, { onChange(digits(it, most)) }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(18.dp),
    label = { Text(stringResource(label)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
)

@Composable
private fun Tick(text: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox, onValueChange = onChange).heightIn(min = 48.dp),
    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Checkbox(on, null)
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun Modifier.choice(on: Boolean, onClick: () -> Unit): Modifier {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    return border(if (on) 2.dp else 1.dp, if (on) scheme.primary else scheme.outline, shape)
        .selectable(on, role = Role.RadioButton, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 8.dp)
}

@Composable
private fun Choice(@StringRes text: Int, on: Boolean, modifier: Modifier, onClick: () -> Unit) = Box(modifier.choice(on, onClick), Alignment.Center) {
    Text(stringResource(text), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun Picture(icon: PartIcon, on: Boolean, modifier: Modifier, onClick: () -> Unit) = Box(modifier.choice(on, onClick), Alignment.Center) {
    val name = when (icon) {
        PartIcon.TOOL -> R.string.garage_icon_tool
        PartIcon.CHAIN -> R.string.garage_icon_chain
        PartIcon.DROP -> R.string.garage_icon_drop
        PartIcon.SPEED -> R.string.garage_icon_speed
        PartIcon.HEAT -> R.string.garage_icon_heat
        PartIcon.FUEL -> R.string.garage_icon_fuel
    }
    Icon(painterResource(pictureOf(icon)), stringResource(name), Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurface)
}

/** A day, picked in a calendar; none later than [latest] when there is one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Day(@StringRes label: Int, day: LocalDate?, latest: LocalDate?, onDay: (LocalDate) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Quiet(stringResource(label), Modifier.weight(1f))
        TextButton({ open = true }) { Text(if (day == null) stringResource(R.string.garage_field_no_day) else shown(day)) }
    }
    if (!open) return
    // The calendar counts in milliseconds of UTC days.
    val state = rememberDatePickerState(initialSelectedDateMillis = (day ?: LocalDate.now()).toEpochDay() * DAY_MS)
    val picked = state.selectedDateMillis?.let { LocalDate.ofEpochDay(Math.floorDiv(it, DAY_MS)) }
    DatePickerDialog(
        onDismissRequest = { open = false },
        confirmButton = {
            TextButton(
                {
                    picked?.let(onDay)
                    open = false
                },
                enabled = picked != null && (latest == null || picked <= latest),
            ) { Text(stringResource(R.string.garage_ok)) }
        },
        dismissButton = { TextButton({ open = false }) { Text(stringResource(R.string.garage_cancel)) } },
    ) { DatePicker(state) }
}

/** An invoice or a paper: a photo or a PDF that is already on the phone. */
@Composable
private fun Attach(file: String?, actions: GarageActions, onFile: (String?) -> Unit) {
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { from -> if (from != null) actions.keep(from, onFile) }
    if (file == null) {
        TextButton({ pick.launch(arrayOf("image/*", "application/pdf")) }) {
            Icon(painterResource(R.drawable.ic_ms_add), null)
            Text(stringResource(R.string.garage_attach), Modifier.padding(start = 8.dp))
        }
        return
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.garage_attached), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
        TextButton({ actions.view(file) }) { Text(stringResource(R.string.garage_open)) }
        TextButton({ onFile(null) }) { Text(stringResource(R.string.garage_remove_file)) }
    }
}
