package com.metrik.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.metrik.app.R
import com.metrik.app.ui.projects.TextInput
import com.metrik.domain.currency.Currency
import com.metrik.domain.currency.CurrencyCatalog
import com.metrik.domain.currency.CurrencyFormatter
import com.metrik.domain.currency.SymbolPosition
import com.metrik.domain.project.CustomCurrencyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CustomCurrenciesViewModel @Inject constructor(private val repository: CustomCurrencyRepository) : ViewModel() {
    val currencies: StateFlow<List<Currency>> = repository.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun save(c: Currency) = viewModelScope.launch { repository.save(c) }
    fun delete(code: String) = viewModelScope.launch { repository.delete(code) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomCurrenciesScreen(onBack: () -> Unit, viewModel: CustomCurrenciesViewModel = hiltViewModel()) {
    val list by viewModel.currencies.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.custom_currencies)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
        floatingActionButton = { FloatingActionButton(onClick = { adding = true }) { Icon(Icons.Filled.Add, stringResource(R.string.custom_currency_add)) } },
    ) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                Text(stringResource(R.string.custom_currencies_help), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            }
            items(list, key = { it.code }) { c ->
                ListItem(
                    headlineContent = { Text("${c.code} · ${c.nameEn}") },
                    supportingContent = { Text(CurrencyFormatter.format(1234.5, c)) },
                    trailingContent = { IconButton(onClick = { viewModel.delete(c.code) }) { Icon(Icons.Outlined.Delete, stringResource(R.string.action_delete)) } },
                )
            }
        }
    }
    if (adding) AddCurrencyDialog(onDismiss = { adding = false }, onSave = { viewModel.save(it); adding = false })
}

@Composable
private fun AddCurrencyDialog(onDismiss: () -> Unit, onSave: (Currency) -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    var symbol by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var decimals by rememberSaveable { mutableIntStateOf(2) }
    var prefix by rememberSaveable { mutableStateOf(false) }
    val normalized = code.trim().uppercase()
    val codeError = when {
        normalized.isEmpty() -> null
        normalized.length !in 2..6 || !normalized.all { it.isLetterOrDigit() } -> stringResource(R.string.err_currency_code)
        CurrencyCatalog.find(normalized) != null -> stringResource(R.string.err_currency_exists)
        else -> null
    }
    val preview = runCatching {
        Currency.custom(normalized, symbol, name, decimals, if (prefix) SymbolPosition.PREFIX else SymbolPosition.SUFFIX)
    }.getOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custom_currency_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TextInput(code, { code = it.take(6) }, stringResource(R.string.field_currency_code), error = codeError)
                TextInput(symbol, { symbol = it.take(6) }, stringResource(R.string.field_currency_symbol))
                TextInput(name, { name = it }, stringResource(R.string.field_currency_name))
                Text(stringResource(R.string.field_decimals), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0..3).forEach { d -> FilterChip(selected = decimals == d, onClick = { decimals = d }, label = { Text("$d") }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = !prefix, onClick = { prefix = false }, label = { Text(stringResource(R.string.symbol_after)) })
                    FilterChip(selected = prefix, onClick = { prefix = true }, label = { Text(stringResource(R.string.symbol_before)) })
                }
                if (preview != null && codeError == null) Text(CurrencyFormatter.format(1234.5, preview), style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = preview != null && codeError == null, onClick = { preview?.let(onSave) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
