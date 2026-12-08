package com.metrik.app.ui.pricebook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrik.app.R
import com.metrik.app.ui.calculators.DropdownField
import com.metrik.app.ui.common.labelRes
import com.metrik.app.ui.common.materialName
import com.metrik.app.ui.common.parseDecimal
import com.metrik.app.ui.common.plainNumber
import com.metrik.app.ui.common.symbol
import com.metrik.app.ui.projects.NumberInput
import com.metrik.app.ui.projects.TextInput
import com.metrik.domain.currency.Currency
import com.metrik.domain.pricebook.PackUnit
import com.metrik.domain.pricebook.PriceItem

/**
 * Edits one price book entry: the price of one pack and what a pack holds.
 * @param allowSpec lets the user set the variant (e.g. a block size) for new entries.
 */
@Composable
fun PriceEditDialog(
    item: PriceItem,
    currency: Currency,
    allowSpec: Boolean,
    onDismiss: () -> Unit,
    onSave: (PriceItem) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var price by rememberSaveable { mutableStateOf(if (item.price > 0) plainNumber(item.price) else "") }
    var pack by rememberSaveable { mutableStateOf(item.packUnit) }
    var size by rememberSaveable { mutableStateOf(plainNumber(item.packSize)) }
    var whole by rememberSaveable { mutableStateOf(item.wholePacks) }
    var spec by rememberSaveable { mutableStateOf(item.spec) }
    val p = parseDecimal(price)
    val s = parseDecimal(size)
    val priceError = p.isNaN() || p < 0
    val sizeError = s.isNaN() || s <= 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(materialName(item.materialType, spec, item.name)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (allowSpec) TextInput(spec, { spec = it.trim() }, stringResource(R.string.field_spec))
                DropdownField(
                    label = stringResource(R.string.field_pack),
                    selected = pack,
                    options = PackUnit.entries,
                    text = { stringResource(it.labelRes) },
                    onSelect = { pack = it },
                )
                NumberInput(size, { size = it }, stringResource(R.string.field_pack_size), item.materialType.unit.symbol,
                    if (sizeError) stringResource(R.string.err_positive) else null)
                NumberInput(price, { price = it }, stringResource(R.string.field_price_per_pack), currency.symbol,
                    if (priceError && price.isNotEmpty()) stringResource(R.string.err_not_negative) else null)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.field_whole_packs), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = whole, onCheckedChange = { whole = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !sizeError && (price.isEmpty() || !priceError),
                onClick = {
                    onSave(item.copy(price = if (price.isEmpty()) 0.0 else p, packUnit = pack, packSize = s, wholePacks = whole, spec = spec))
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}
