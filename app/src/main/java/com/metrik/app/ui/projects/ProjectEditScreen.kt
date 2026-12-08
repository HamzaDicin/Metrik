package com.metrik.app.ui.projects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrik.app.R
import com.metrik.app.ui.components.SectionHeader
import com.metrik.app.ui.settings.CurrencyPickerDialog
import com.metrik.domain.currency.CurrencyCatalog
import com.metrik.domain.project.LaborMode

private const val DAY_MS = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectEditScreen(
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    viewModel: ProjectEditViewModel = hiltViewModel(),
) {
    val f by viewModel.form.collectAsStateWithLifecycle()
    val customs by viewModel.customs.collectAsStateWithLifecycle()
    var showDate by rememberSaveable { mutableStateOf(false) }
    var showCurrency by rememberSaveable { mutableStateOf(false) }
    var submitted by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) { viewModel.saved.collect(onSaved) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (viewModel.isNew) R.string.project_new else R.string.project_edit)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
    ) { padding ->
        if (f.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TextInput(f.name, { v -> viewModel.update { it.copy(name = v) } }, stringResource(R.string.field_project_name),
                error = if (submitted && f.nameError) stringResource(R.string.err_required) else null)
            TextInput(f.client, { v -> viewModel.update { it.copy(client = v) } }, stringResource(R.string.field_client))
            TextInput(f.location, { v -> viewModel.update { it.copy(location = v) } }, stringResource(R.string.field_location))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PickerField(formatDate(f.dateEpochDay), stringResource(R.string.field_date), { Icon(Icons.Outlined.CalendarMonth, null) }, Modifier.weight(1f)) { showDate = true }
                val cur = CurrencyCatalog.resolve(f.currencyCode, customs)
                PickerField("${cur.code} · ${cur.symbol}", stringResource(R.string.field_currency), { Icon(Icons.Outlined.Payments, null) }, Modifier.weight(1f)) { showCurrency = true }
            }
            TextInput(f.notes, { v -> viewModel.update { it.copy(notes = v) } }, stringResource(R.string.field_notes), singleLine = false)

            SectionHeader(stringResource(R.string.section_costing))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = f.laborMode == LaborMode.PERCENT, onClick = { viewModel.update { it.copy(laborMode = LaborMode.PERCENT) } }, label = { Text(stringResource(R.string.labor_percent)) })
                FilterChip(selected = f.laborMode == LaborMode.FLAT, onClick = { viewModel.update { it.copy(laborMode = LaborMode.FLAT) } }, label = { Text(stringResource(R.string.labor_flat)) })
            }
            val cur = CurrencyCatalog.resolve(f.currencyCode, customs)
            NumberInput(f.labor, { v -> viewModel.update { it.copy(labor = v) } }, stringResource(R.string.field_labor),
                if (f.laborMode == LaborMode.PERCENT) "%" else cur.symbol, if (f.laborError) stringResource(R.string.err_invalid_value) else null)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumberInput(f.contingency, { v -> viewModel.update { it.copy(contingency = v) } }, stringResource(R.string.field_contingency), "%",
                    if (f.contingencyError) stringResource(R.string.err_range, "0", "100") else null, Modifier.weight(1f))
                NumberInput(f.tax, { v -> viewModel.update { it.copy(tax = v) } }, stringResource(R.string.field_tax), "%",
                    if (f.taxError) stringResource(R.string.err_range, "0", "100") else null, Modifier.weight(1f))
            }
            Text(stringResource(R.string.costing_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { submitted = true; viewModel.save() }, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text(stringResource(R.string.action_save))
            }
        }
    }

    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = f.dateEpochDay * DAY_MS)
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms -> viewModel.update { it.copy(dateEpochDay = Math.floorDiv(ms, DAY_MS)) } }
                    showDate = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text(stringResource(R.string.action_cancel)) } },
        ) { DatePicker(state) }
    }
    if (showCurrency) {
        CurrencyPickerDialog(
            selectedCode = f.currencyCode,
            onSelect = { code -> viewModel.update { it.copy(currencyCode = code) }; showCurrency = false },
            onDismiss = { showCurrency = false },
            extra = customs,
        )
    }
}

@Composable
fun TextInput(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, error: String? = null, singleLine: Boolean = true) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = singleLine, minLines = if (singleLine) 1 else 3,
        isError = error != null, supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = if (singleLine) ImeAction.Next else ImeAction.Default),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun NumberInput(value: String, onChange: (String) -> Unit, label: String, suffix: String?, error: String?, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value, onValueChange = { t -> onChange(t.filter { it.isDigit() || it == '.' || it == ',' }) },
        label = { Text(label, maxLines = 1) }, singleLine = true, isError = error != null,
        suffix = suffix?.let { { Text(it) } }, supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun PickerField(value: String, label: String, icon: @Composable () -> Unit, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier) {
        OutlinedTextField(value = value, onValueChange = {}, readOnly = true, label = { Text(label) }, leadingIcon = icon, singleLine = true, modifier = Modifier.fillMaxWidth())
        // Transparent overlay so a tap anywhere opens the picker.
        androidx.compose.material3.Surface(onClick = onClick, color = androidx.compose.ui.graphics.Color.Transparent, modifier = Modifier.matchParentSize()) {}
    }
}
