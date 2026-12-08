package com.metrik.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import com.metrik.app.R
import com.metrik.domain.currency.CurrencyCatalog
import com.metrik.domain.currency.CurrencyFormatter

@Composable
fun CurrencyPickerDialog(
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    extra: List<com.metrik.domain.currency.Currency> = emptyList(),
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query, extra) { CurrencyCatalog.search(query, extra) }
    val lang = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language ?: "en"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.currency_picker_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    placeholder = { Text(stringResource(R.string.currency_search_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (results.isEmpty()) {
                    Text(
                        stringResource(R.string.currency_no_results, query),
                        modifier = Modifier.padding(top = 16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LazyColumn(Modifier.heightIn(max = 420.dp).padding(top = 8.dp)) {
                    items(results, key = { it.code }) { cur ->
                        ListItem(
                            headlineContent = { Text("${cur.code} — ${cur.displayName(lang)}") },
                            supportingContent = {
                                Text(
                                    CurrencyFormatter.format(1_250_000.5, cur) + " · " +
                                        pluralStringResource(R.plurals.currency_decimals, cur.decimals, cur.decimals),
                                )
                            },
                            trailingContent = {
                                if (cur.code == selectedCode) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
                            },
                            modifier = Modifier.clickable { onSelect(cur.code) },
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
