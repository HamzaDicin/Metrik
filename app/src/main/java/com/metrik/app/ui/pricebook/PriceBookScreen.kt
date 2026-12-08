package com.metrik.app.ui.pricebook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrik.app.R
import com.metrik.app.ui.calculators.DropdownField
import com.metrik.app.ui.common.currentLocale
import com.metrik.app.ui.common.formatNumber
import com.metrik.app.ui.common.labelRes
import com.metrik.app.ui.common.materialName
import com.metrik.app.ui.common.symbol
import com.metrik.app.ui.projects.money
import com.metrik.app.ui.settings.CurrencyPickerDialog
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.app.ui.projects.ProjectDetailViewModel
import com.metrik.domain.pricebook.PriceItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriceBookScreen(onBack: () -> Unit, viewModel: PriceBookViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val customs by viewModel.customs.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<PriceItem?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var pickCurrency by rememberSaveable { mutableStateOf(false) }
    val locale = currentLocale()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.price_book) + (state?.let { " · ${it.currency.code}" } ?: "")) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                actions = { IconButton(onClick = { pickCurrency = true }) { Icon(Icons.Outlined.Payments, stringResource(R.string.field_currency)) } },
            )
        },
        floatingActionButton = { FloatingActionButton(onClick = { adding = true }) { Icon(Icons.Filled.Add, stringResource(R.string.price_add)) } },
    ) { padding ->
        val s = state
        if (s == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text(stringResource(R.string.price_book_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(s.items, key = { it.id }) { item ->
                Card(onClick = { editing = item }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(materialName(item.materialType, item.spec, item.name), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(item.packUnit.labelRes) + " · " + formatNumber(item.packSize, locale, 2) + " " + item.materialType.unit.symbol,
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (item.isPriced) Text(money(item.price, s.currency), style = MaterialTheme.typography.titleSmall)
                        else Text(stringResource(R.string.price_not_set), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        editing?.let { item ->
            PriceEditDialog(item, s.currency, allowSpec = item.id == 0L || item.spec.isNotEmpty(),
                onDismiss = { editing = null },
                onSave = { viewModel.save(it); editing = null },
                onDelete = if (item.id != 0L) ({ viewModel.delete(item.id); editing = null }) else null)
        }
        if (adding) {
            var type by remember { mutableStateOf(MaterialType.BLOCK) }
            AlertDialog(
                onDismissRequest = { adding = false },
                title = { Text(stringResource(R.string.price_add)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.price_add_help), style = MaterialTheme.typography.bodySmall)
                        DropdownField(stringResource(R.string.field_material), type, MaterialType.entries, { stringResource(it.labelRes) }, { type = it })
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        adding = false
                        editing = ProjectDetailViewModel.newPriceFor(MaterialLine(type, 0.0), s.currency.code)
                    }) { Text(stringResource(R.string.action_next)) }
                },
                dismissButton = { TextButton(onClick = { adding = false }) { Text(stringResource(R.string.action_cancel)) } },
            )
        }
    }
    if (pickCurrency) {
        CurrencyPickerDialog(
            selectedCode = state?.currency?.code ?: "",
            onSelect = { viewModel.select(it); pickCurrency = false },
            onDismiss = { pickCurrency = false },
            extra = customs,
        )
    }
}
