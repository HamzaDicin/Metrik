package com.metrik.app.ui.calculators

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoorFront
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.metrik.app.R
import com.metrik.app.ui.calculators.form.CalcOutput
import com.metrik.app.ui.calculators.form.ChoiceSpec
import com.metrik.app.ui.calculators.form.FieldKind
import com.metrik.app.ui.calculators.form.FieldSpec
import com.metrik.app.ui.calculators.form.FormState
import com.metrik.app.ui.calculators.form.OpeningText
import com.metrik.app.ui.calculators.form.ResultRow
import com.metrik.app.ui.calculators.form.ResultUnit
import com.metrik.app.ui.common.currentLocale
import com.metrik.app.ui.common.formatNumber
import com.metrik.domain.calculator.common.CalcWarning
import com.metrik.domain.calculator.common.FieldError
import com.metrik.domain.calculator.common.Problem
import com.metrik.domain.calculator.convert.AreaUnit
import com.metrik.domain.calculator.convert.Converter
import com.metrik.domain.calculator.convert.LengthUnit
import com.metrik.domain.calculator.convert.VolumeUnit
import com.metrik.domain.calculator.convert.WeightUnit
import com.metrik.domain.model.UnitSystem
import java.util.Locale

/** Length units offered in every unit badge. */
val INPUT_LENGTH_UNITS = listOf(LengthUnit.MM, LengthUnit.CM, LengthUnit.M, LengthUnit.IN, LengthUnit.FT)

// ---- choices -------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoiceGroup(choice: ChoiceSpec, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(choice.label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            choice.options.forEach { opt ->
                FilterChip(
                    selected = opt.value == selected,
                    onClick = { onSelect(opt.value) },
                    // Labels may take the option value as an argument (e.g. "Ø%1$s").
                    label = { Text(stringResource(opt.label, opt.value)) },
                )
            }
        }
    }
}

// ---- numeric fields ----------------------------------------------------------

@Composable
fun UnitBadge(unit: LengthUnit, onChange: (LengthUnit) -> Unit, units: List<LengthUnit> = INPUT_LENGTH_UNITS) {
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { open = true },
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Row(Modifier.padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(unit.symbol, style = MaterialTheme.typography.labelLarge)
                Icon(Icons.Filled.ArrowDropDown, stringResource(R.string.change_unit), Modifier.size(18.dp))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            units.forEach { u ->
                DropdownMenuItem(text = { Text(u.symbol) }, onClick = { open = false; onChange(u) })
            }
        }
    }
}

@Composable
fun NumberField(
    field: FieldSpec,
    form: FormState,
    error: String?,
    onValue: (String) -> Unit,
    onUnit: (LengthUnit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val unit = form.unit(field.id) ?: field.metricUnit
    OutlinedTextField(
        value = form[field.id],
        onValueChange = { text -> onValue(text.filter { it.isDigit() || it == '.' || it == ',' || it == '-' }) },
        label = { Text(stringResource(field.label), maxLines = 1) },
        singleLine = true,
        isError = error != null,
        supportingText = when {
            error != null -> ({ Text(error) })
            field.helper != null -> ({ Text(stringResource(field.helper)) })
            else -> null
        },
        suffix = when {
            field.kind == FieldKind.LENGTH -> null
            field.suffix != null -> ({ Text(field.suffix) })
            else -> null
        },
        trailingIcon = if (field.kind == FieldKind.LENGTH) ({ Box(Modifier.padding(end = 6.dp)) { UnitBadge(unit, onUnit) } }) else null,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (field.kind == FieldKind.INTEGER) KeyboardType.Number else KeyboardType.Decimal,
            imeAction = ImeAction.Next,
        ),
        modifier = modifier,
    )
}

/** Localized message for a validation error, with range bounds in the field's current unit. */
@Composable
fun errorText(e: FieldError, field: FieldSpec?, form: FormState): String {
    val locale = currentLocale()
    return when (e.problem) {
        Problem.NOT_A_NUMBER -> stringResource(R.string.err_number)
        Problem.MUST_BE_POSITIVE -> stringResource(R.string.err_positive)
        Problem.MUST_NOT_BE_NEGATIVE -> stringResource(R.string.err_not_negative)
        Problem.MUST_BE_WHOLE_NUMBER -> stringResource(R.string.err_whole)
        Problem.TOO_LARGE_FOR_MEMBER -> stringResource(R.string.err_too_large)
        Problem.OUT_OF_RANGE -> {
            var min = e.min ?: 0.0
            var max = e.max ?: 0.0
            var suffix = field?.suffix?.let { " $it" }.orEmpty()
            if (field?.kind == FieldKind.LENGTH) {
                val unit = form.unit(field.id) ?: field.metricUnit
                min = Converter.convert(min, field.domainUnit, unit)
                max = Converter.convert(max, field.domainUnit, unit)
                suffix = " ${unit.symbol}"
            }
            stringResource(R.string.err_range, formatNumber(min, locale, 3), formatNumber(max, locale, 3) + suffix)
        }
    }
}

// ---- openings -------------------------------------------------------------

@Composable
fun OpeningsEditor(
    form: FormState,
    errors: List<FieldError>,
    onUnit: (LengthUnit) -> Unit,
    onAdd: (door: Boolean) -> Unit,
    onUpdate: (Int, OpeningText) -> Unit,
    onRemove: (Int) -> Unit,
) {
    val unit = form.unit(FormState.OPENING_UNIT) ?: LengthUnit.M
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.openings_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                UnitBadge(unit, onUnit, listOf(LengthUnit.CM, LengthUnit.M, LengthUnit.IN, LengthUnit.FT))
            }
            if (form.openings.isEmpty()) {
                Text(stringResource(R.string.openings_empty), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            form.openings.forEachIndexed { i, o ->
                fun err(id: String) = errors.firstOrNull { it.field == "$id[$i]" }
                val we = err("openingWidth")
                val he = err("openingHeight")
                val ce = err("openingCount")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                    SmallNumber(o.width, stringResource(R.string.field_opening_width), we?.let { errorText(it, null, form) }, Modifier.weight(1f)) { onUpdate(i, o.copy(width = it)) }
                    SmallNumber(o.height, stringResource(R.string.field_opening_height), he?.let { errorText(it, null, form) }, Modifier.weight(1f)) { onUpdate(i, o.copy(height = it)) }
                    SmallNumber(o.count, stringResource(R.string.field_opening_count), ce?.let { errorText(it, null, form) }, Modifier.weight(0.7f), KeyboardType.Number) { onUpdate(i, o.copy(count = it)) }
                    IconButton(onClick = { onRemove(i) }, modifier = Modifier.padding(top = 8.dp)) {
                        Icon(Icons.Outlined.Delete, stringResource(R.string.action_remove_opening))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onAdd(true) }) {
                    Icon(Icons.Outlined.DoorFront, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.action_add_door))
                }
                OutlinedButton(onClick = { onAdd(false) }) {
                    Icon(Icons.Outlined.Window, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.action_add_window))
                }
            }
        }
    }
}

@Composable
private fun SmallNumber(value: String, label: String, error: String?, modifier: Modifier, type: KeyboardType = KeyboardType.Decimal, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { t -> onChange(t.filter { it.isDigit() || it == '.' || it == ',' }) },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = type, imeAction = ImeAction.Next),
        modifier = modifier,
    )
}

// ---- results -------------------------------------------------------------

private fun ResultUnit.decimals(): Int = when (this) {
    ResultUnit.M3, ResultUnit.TONNE, ResultUnit.FACTOR -> 3
    ResultUnit.M2, ResultUnit.M, ResultUnit.PER_M2, ResultUnit.KG_PER_M -> 2
    ResultUnit.KG, ResultUnit.LITRE -> 1
    else -> 0
}

@Composable
fun unitLabel(unit: ResultUnit): String = when (unit) {
    ResultUnit.M3 -> "m³"
    ResultUnit.M2 -> "m²"
    ResultUnit.M -> "m"
    ResultUnit.KG -> "kg"
    ResultUnit.TONNE -> "t"
    ResultUnit.LITRE -> "L"
    ResultUnit.PER_M2 -> "/m²"
    ResultUnit.KG_PER_M -> "kg/m"
    ResultUnit.FACTOR -> "×"
    ResultUnit.BAGS -> stringResource(R.string.unit_bags)
    ResultUnit.PIECES -> stringResource(R.string.unit_pieces)
    ResultUnit.BARS -> stringResource(R.string.unit_bars)
    ResultUnit.BUCKETS -> stringResource(R.string.unit_buckets)
    ResultUnit.BOXES -> stringResource(R.string.unit_boxes)
    ResultUnit.SHEETS -> stringResource(R.string.unit_sheets)
    ResultUnit.TRUCKS -> stringResource(R.string.unit_trucks)
}

/** "2,45 m³" in the app language. */
@Composable
fun formatResult(row: ResultRow, locale: Locale = currentLocale()): String =
    formatNumber(row.value, locale, row.unit.decimals()) + " " + unitLabel(row.unit)

/** Imperial equivalent for metric results, or null. */
fun imperialEquivalent(row: ResultRow, locale: Locale): String? {
    val v = row.value
    return when (row.unit) {
        ResultUnit.M3 -> formatNumber(Converter.convert(v, VolumeUnit.M3, VolumeUnit.YD3), locale, 2) + " yd³"
        ResultUnit.M2 -> formatNumber(Converter.convert(v, AreaUnit.M2, AreaUnit.FT2), locale, 1) + " ft²"
        ResultUnit.M -> formatNumber(Converter.convert(v, LengthUnit.M, LengthUnit.FT), locale, 1) + " ft"
        ResultUnit.KG -> formatNumber(Converter.convert(v, WeightUnit.KG, WeightUnit.LB), locale, 0) + " lb"
        ResultUnit.TONNE -> formatNumber(Converter.convert(v, WeightUnit.T, WeightUnit.SHORT_TON), locale, 2) + " ton (US)"
        ResultUnit.LITRE -> formatNumber(Converter.convert(v, VolumeUnit.L, VolumeUnit.GAL_US), locale, 1) + " gal"
        else -> null
    }
}

/** Short BOQ summary from the highlighted rows, e.g. "2,4 m³ · 15 sacs". */
@Composable
fun summaryOf(output: CalcOutput): String {
    val locale = currentLocale()
    val rows = output.rows.filter { it.highlight }.ifEmpty { output.rows }.take(3)
    return rows.map { formatResult(it, locale) }.joinToString(" · ")
}

@Composable
fun ResultsCard(output: CalcOutput, units: UnitSystem) {
    val locale = currentLocale()
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.results_title), style = MaterialTheme.typography.titleMedium)
            output.rows.forEachIndexed { i, row ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(row.label, row.labelArg.orEmpty()),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            formatResult(row, locale),
                            style = if (row.highlight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                            fontWeight = if (row.highlight) FontWeight.Bold else FontWeight.Normal,
                            color = if (row.highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        if (units == UnitSystem.IMPERIAL) imperialEquivalent(row, locale)?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NoticeCard(text: String, error: Boolean) {
    val bg = if (error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer
    val fg = if (error) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
    Surface(color = bg, contentColor = fg, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (error) Icons.Outlined.Info else Icons.Outlined.WarningAmber, null)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun warningText(w: CalcWarning): String = stringResource(
    when (w) {
        CalcWarning.OPENINGS_EXCEED_AREA -> R.string.warn_openings
        CalcWarning.BARS_SPLICED -> R.string.warn_spliced
        CalcWarning.BACKFILL_EXCEEDS_EXCAVATION -> R.string.warn_backfill
        CalcWarning.ZERO_QUANTITY -> R.string.warn_zero
    },
)

@Composable
fun SmallTextAction(text: String, onClick: () -> Unit) = TextButton(onClick = onClick) { Text(text) }
