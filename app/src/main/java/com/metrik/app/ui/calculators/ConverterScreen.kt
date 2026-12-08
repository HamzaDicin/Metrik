package com.metrik.app.ui.calculators

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.metrik.app.R
import com.metrik.app.ui.common.currentLocale
import com.metrik.app.ui.common.formatNumber
import com.metrik.app.ui.common.parseDecimal
import com.metrik.domain.calculator.convert.AreaUnit
import com.metrik.domain.calculator.convert.Converter
import com.metrik.domain.calculator.convert.LengthUnit
import com.metrik.domain.calculator.convert.LinearUnit
import com.metrik.domain.calculator.convert.StrengthUnit
import com.metrik.domain.calculator.convert.VolumeUnit
import com.metrik.domain.calculator.convert.WeightUnit

private enum class ConvTab(val label: Int, val units: List<LinearUnit>, val default: Int) {
    LENGTH(R.string.conv_length, LengthUnit.entries, LengthUnit.M.ordinal),
    AREA(R.string.conv_area, AreaUnit.entries, AreaUnit.M2.ordinal),
    VOLUME(R.string.conv_volume, VolumeUnit.entries, VolumeUnit.M3.ordinal),
    WEIGHT(R.string.conv_weight, WeightUnit.entries, WeightUnit.KG.ordinal),
    STRENGTH(R.string.conv_strength, StrengthUnit.entries, StrengthUnit.MPA.ordinal),
    STEEL(R.string.conv_steel, emptyList(), 0),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConverterScreen(onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.calc_converter)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
                ConvTab.entries.forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(stringResource(t.label)) })
                }
            }
            val t = ConvTab.entries[tab]
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (t == ConvTab.STEEL) SteelTable() else UnitConverter(t)
            }
        }
    }
}

@Composable
private fun UnitConverter(tab: ConvTab) {
    val locale = currentLocale()
    var text by rememberSaveable(tab) { mutableStateOf("1") }
    var from by rememberSaveable(tab) { mutableIntStateOf(tab.default) }
    val value = parseDecimal(text)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { s -> text = s.filter { it.isDigit() || it == '.' || it == ',' || it == '-' } },
            label = { Text(stringResource(R.string.conv_value)) },
            singleLine = true,
            isError = value.isNaN(),
            supportingText = if (value.isNaN()) ({ Text(stringResource(R.string.err_number)) }) else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f),
        )
        DropdownField(
            label = stringResource(R.string.conv_from),
            selected = from,
            options = tab.units.indices.toList(),
            text = { tab.units[it].symbol },
            onSelect = { from = it },
            modifier = Modifier.weight(1f),
        )
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp)) {
            tab.units.forEachIndexed { i, u ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                val v = if (value.isNaN()) Double.NaN else value * tab.units[from].toBase / u.toBase
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(u.symbol, Modifier.weight(1f), fontWeight = if (i == from) FontWeight.Bold else FontWeight.Normal)
                    Text(
                        formatSmart(v, locale),
                        fontWeight = if (i == from) FontWeight.Bold else FontWeight.Normal,
                        color = if (i == from) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/** Keeps 4 significant decimals for small numbers without showing long tails for big ones. */
private fun formatSmart(v: Double, locale: java.util.Locale): String {
    val a = kotlin.math.abs(v)
    val decimals = when {
        a == 0.0 || a >= 1000 -> 2
        a >= 1 -> 4
        a >= 0.001 -> 6
        else -> 9
    }
    return formatNumber(v, locale, decimals)
}

@Composable
private fun SteelTable() {
    val locale = currentLocale()
    Text(stringResource(R.string.conv_steel_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                listOf(R.string.steel_col_d, R.string.steel_col_kgm, R.string.steel_col_bar, R.string.steel_col_ton).forEachIndexed { i, r ->
                    Text(stringResource(r), Modifier.weight(if (i == 0) 0.7f else 1f), style = MaterialTheme.typography.labelLarge)
                }
            }
            Converter.steelTable().forEach { row ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("Ø${row.diameterMm}", Modifier.weight(0.7f), fontWeight = FontWeight.Bold)
                    Text(formatNumber(row.kgPerM, locale, 3), Modifier.weight(1f))
                    Text(formatNumber(row.kgPer12mBar, locale, 2), Modifier.weight(1f))
                    Text(formatNumber(row.barsPerTon, locale, 1), Modifier.weight(1f))
                }
            }
        }
    }
}
