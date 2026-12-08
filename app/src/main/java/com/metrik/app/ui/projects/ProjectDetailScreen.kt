package com.metrik.app.ui.projects

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.metrik.app.export.AndroidReportText
import com.metrik.app.export.ExportFormat
import com.metrik.app.export.ShareIntents
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrik.app.R
import com.metrik.app.ui.calculators.DropdownField
import com.metrik.app.ui.calculators.descriptionRes
import com.metrik.app.ui.calculators.icon
import com.metrik.app.ui.calculators.titleRes
import com.metrik.app.ui.common.currentLocale
import com.metrik.app.ui.common.decimals
import com.metrik.app.ui.common.formatNumber
import com.metrik.app.ui.common.labelRes
import com.metrik.app.ui.common.materialName
import com.metrik.app.ui.common.parseDecimal
import com.metrik.app.ui.common.plainNumber
import com.metrik.app.ui.common.symbol
import com.metrik.app.ui.pricebook.PriceEditDialog
import com.metrik.app.ui.theme.LocalMetrikExtras
import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.cost.PricedMaterial
import com.metrik.domain.currency.Currency
import com.metrik.domain.currency.CurrencyFormatter
import com.metrik.domain.model.CalculatorType
import com.metrik.domain.model.WorkPhase
import com.metrik.domain.pricebook.PriceItem
import com.metrik.domain.project.BoqItem
import com.metrik.domain.project.BoqItemKind
import com.metrik.domain.project.CustomLine
import java.math.BigDecimal

private enum class DetailTab(val label: Int) { BOQ(R.string.tab_boq), MATERIALS(R.string.tab_materials), COSTS(R.string.tab_costs) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(
    onBack: () -> Unit,
    onEditProject: (Long) -> Unit,
    onOpenCalculator: (type: CalculatorType, projectId: Long, itemId: Long) -> Unit,
    onOpenPriceBook: (String) -> Unit,
    onOpenCompanyProfile: () -> Unit = {},
    viewModel: ProjectDetailViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val company by viewModel.company.collectAsStateWithLifecycle()
    val exporting by viewModel.exporting.collectAsStateWithLifecycle()
    var showExport by rememberSaveable { mutableStateOf(false) }
    var includePrices by rememberSaveable { mutableStateOf(true) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val reportText = remember(context, LocalConfiguration.current) { AndroidReportText(context) }

    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.PDF.mime)) { uri ->
        if (uri != null) viewModel.export(ExportTarget.PDF_SAVE, reportText, includePrices, uri, context.contentResolver)
    }
    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.CSV.mime)) { uri ->
        if (uri != null) viewModel.export(ExportTarget.CSV_SAVE, reportText, includePrices, uri, context.contentResolver)
    }

    LaunchedEffect(viewModel) {
        viewModel.exportEvents.collect { e ->
            val chooser = context.getString(R.string.export_chooser)
            val ok = when (e) {
                is ExportEvent.File -> when (e.target) {
                    ExportTarget.PDF_OPEN -> ShareIntents.viewFile(context, e.uri, e.format.mime)
                    else -> ShareIntents.shareFile(context, e.uri, e.format.mime, chooser, e.subject)
                }
                is ExportEvent.Text ->
                    if (e.target == ExportTarget.WHATSAPP) ShareIntents.whatsApp(context, e.text, chooser)
                    else ShareIntents.shareText(context, e.text, chooser)
                ExportEvent.Saved -> { snackbar.showSnackbar(context.getString(R.string.export_saved)); true }
                ExportEvent.Failed -> { snackbar.showSnackbar(context.getString(R.string.export_failed)); true }
            }
            if (!ok) snackbar.showSnackbar(context.getString(R.string.export_no_app))
        }
    }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var addMenu by rememberSaveable { mutableStateOf(false) }
    var pickCalculator by rememberSaveable { mutableStateOf(false) }
    var customEdit by remember { mutableStateOf<CustomEdit?>(null) }
    var priceEdit by remember { mutableStateOf<PriceItem?>(null) }
    var deleteItem by remember { mutableStateOf<BoqItem?>(null) }
    var moveItem by remember { mutableStateOf<BoqItem?>(null) }

    val ready = (ui as? DetailUi.Ready)?.state

    val fabLabel = stringResource(R.string.action_add_item)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ready?.project?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                actions = {
                    if (ready != null) {
                        IconButton(onClick = { showExport = true }, enabled = !exporting) { Icon(Icons.Outlined.IosShare, stringResource(R.string.action_export)) }
                        IconButton(onClick = { onOpenPriceBook(ready.project.currencyCode) }) { Icon(Icons.AutoMirrored.Outlined.ReceiptLong, stringResource(R.string.price_book)) }
                        IconButton(onClick = { onEditProject(ready.project.id) }) { Icon(Icons.Outlined.Edit, stringResource(R.string.project_edit)) }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (ready != null && tab == DetailTab.BOQ.ordinal) Box {
                ExtendedFloatingActionButton(onClick = { addMenu = true }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text(stringResource(R.string.action_add_item)) },
                // The label is announced by screen readers even while the text is collapsed or clipped.
                modifier = Modifier.semantics { contentDescription = fabLabel })
                DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.add_calculation)) }, onClick = { addMenu = false; pickCalculator = true })
                    DropdownMenuItem(text = { Text(stringResource(R.string.add_custom_line)) }, onClick = { addMenu = false; customEdit = CustomEdit(null) })
                }
            }
        },
    ) { padding ->
        when (val u = ui) {
            DetailUi.Loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            DetailUi.Missing -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { Text(stringResource(R.string.project_missing)) }
            is DetailUi.Ready -> Column(Modifier.fillMaxSize().padding(padding)) {
                val s = u.state
                if (exporting) LinearProgressIndicator(Modifier.fillMaxWidth())
                PrimaryTabRow(selectedTabIndex = tab) {
                    DetailTab.entries.forEachIndexed { i, t ->
                        Tab(selected = tab == i, onClick = { tab = i }, text = {
                            val badge = if (t == DetailTab.MATERIALS && s.report.unpricedCount > 0) " (${s.report.unpricedCount})" else ""
                            Text(stringResource(t.label) + badge)
                        })
                    }
                }
                when (DetailTab.entries[tab]) {
                    DetailTab.BOQ -> BoqTab(
                        s,
                        onOpen = { item ->
                            if (item.kind == BoqItemKind.CUSTOM) customEdit = CustomEdit(item)
                            else item.calculatorType?.let { onOpenCalculator(it, s.project.id, item.id) }
                        },
                        onMove = { moveItem = it },
                        onDelete = { deleteItem = it },
                    )
                    DetailTab.MATERIALS -> MaterialsTab(s) { pm ->
                        priceEdit = pm.priceItem ?: ProjectDetailViewModel.newPriceFor(pm.material, s.project.currencyCode)
                    }
                    DetailTab.COSTS -> CostsTab(s, onEditSettings = { onEditProject(s.project.id) }, onShowMaterials = { tab = DetailTab.MATERIALS.ordinal })
                }
            }
        }
    }

    if (showExport && ready != null) {
        ExportSheet(
            company = company,
            unpricedCount = ready.report.unpricedCount,
            includePrices = includePrices,
            onIncludePrices = { includePrices = it },
            onAction = { target ->
                showExport = false
                when (target) {
                    ExportTarget.PDF_SAVE -> savePdf.launch(viewModel.fileName(reportText, includePrices, ExportFormat.PDF))
                    ExportTarget.CSV_SAVE -> saveCsv.launch(viewModel.fileName(reportText, includePrices, ExportFormat.CSV))
                    else -> viewModel.export(target, reportText, includePrices)
                }
            },
            onSetUpCompany = { showExport = false; onOpenCompanyProfile() },
            onDismiss = { showExport = false },
        )
    }

    if (pickCalculator && ready != null) {
        ModalBottomSheet(onDismissRequest = { pickCalculator = false }) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                CalculatorType.entries.filter { it != CalculatorType.CONVERTER }.forEach { t ->
                    ListItem(
                        headlineContent = { Text(stringResource(t.titleRes)) },
                        supportingContent = { Text(stringResource(t.descriptionRes), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingContent = { Icon(t.icon, null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier.clickable { pickCalculator = false; onOpenCalculator(t, ready.project.id, -1) },
                    )
                }
            }
        }
    }

    customEdit?.let { edit ->
        if (ready != null) CustomLineDialog(edit.item, ready.currency,
            onDismiss = { customEdit = null },
            onSave = { title, phase, line -> viewModel.saveCustom(edit.item, title, phase, line); customEdit = null })
    }
    priceEdit?.let { item ->
        if (ready != null) PriceEditDialog(item, ready.currency, allowSpec = false,
            onDismiss = { priceEdit = null },
            onSave = { viewModel.savePrice(it); priceEdit = null })
    }
    deleteItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteItem = null },
            title = { Text(stringResource(R.string.item_delete_title)) },
            text = { Text(item.title) },
            confirmButton = { TextButton(onClick = { viewModel.deleteItem(item.id); deleteItem = null }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleteItem = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    moveItem?.let { item ->
        AlertDialog(
            onDismissRequest = { moveItem = null },
            title = { Text(stringResource(R.string.item_move_title)) },
            text = {
                Column {
                    WorkPhase.entries.forEach { ph ->
                        ListItem(
                            headlineContent = { Text(stringResource(ph.titleRes), fontWeight = if (ph == item.phase) FontWeight.Bold else FontWeight.Normal) },
                            modifier = Modifier.clickable { viewModel.moveItem(item, ph); moveItem = null },
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { moveItem = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

private data class CustomEdit(val item: BoqItem?)

fun money(amount: BigDecimal, currency: Currency) = CurrencyFormatter.format(amount, currency)
fun money(amount: Double, currency: Currency) = CurrencyFormatter.format(amount, currency)

/** Amount of a custom line, as the cost engine computes it. */
fun CustomLine.amount(): Double = quantity * unitPrice * (1 + wastePercent / 100.0)

@Composable
private fun BoqTab(s: ProjectDetailState, onOpen: (BoqItem) -> Unit, onMove: (BoqItem) -> Unit, onDelete: (BoqItem) -> Unit) {
    if (s.items.isEmpty()) {
        EmptyHint(stringResource(R.string.boq_empty))
        return
    }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        s.byPhase.forEach { (phase, items) ->
            item(key = "h-$phase") {
                Text(
                    stringResource(phase.titleRes).uppercase(),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
                )
            }
            items(items, key = { it.id }) { item -> BoqItemCard(item, s.currency, onOpen, onMove, onDelete) }
        }
    }
}

@Composable
private fun BoqItemCard(item: BoqItem, currency: Currency, onOpen: (BoqItem) -> Unit, onMove: (BoqItem) -> Unit, onDelete: (BoqItem) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val locale = currentLocale()
    Card(
        onClick = { onOpen(item) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(LocalMetrikExtras.current.borderWidth.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(item.calculatorType?.icon ?: Icons.Outlined.EditNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val sub = item.custom?.let { c ->
                    "${formatNumber(c.quantity, locale, 3)} ${c.unit} × ${money(c.unitPrice, currency)} = ${money(c.amount(), currency)}"
                } ?: item.summary
                if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, stringResource(R.string.action_more)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.action_edit)) }, onClick = { menu = false; onOpen(item) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.item_move_title)) }, onClick = { menu = false; onMove(item) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onDelete(item) })
                }
            }
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MaterialsTab(s: ProjectDetailState, onPrice: (PricedMaterial) -> Unit) {
    val locale = currentLocale()
    val mats = s.report.materials
    if (mats.isEmpty()) {
        EmptyHint(stringResource(R.string.materials_empty))
        return
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text(stringResource(R.string.materials_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(mats, key = { "${it.material.type}-${it.material.spec}" }) { pm ->
            val m = pm.material
            val price = pm.priceItem
            Card(
                onClick = { onPrice(pm) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(materialName(m.type, m.spec, price?.name), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text(formatNumber(m.quantity, locale, m.unit.decimals()) + " " + m.unit.symbol, style = MaterialTheme.typography.titleSmall)
                    }
                    if (price != null && pm.packs != null) {
                        val packs = formatNumber(pm.packs!!, locale, if (price.wholePacks) 0 else 2)
                        Text(
                            stringResource(R.string.material_packs, packs, stringResource(price.packUnit.labelRes), formatNumber(price.packSize, locale, 2) + " " + m.unit.symbol),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (pm.infoOnly) {
                        Text(stringResource(R.string.material_info_only), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else if (pm.needsPrice) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.WarningAmber, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Text(stringResource(R.string.material_no_price), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    } else if (price != null && pm.packs != null) {
                        Text(
                            "${money(price.price, s.currency)} × ${formatNumber(pm.packs!!, locale, 2)} = ${money(price.price * pm.packs!!, s.currency)}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CostsTab(s: ProjectDetailState, onEditSettings: () -> Unit, onShowMaterials: () -> Unit) {
    val cs = s.project.costSettings
    val locale = currentLocale()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (s.report.unpricedCount > 0) {
            Surface(color = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer, shape = MaterialTheme.shapes.medium, onClick = onShowMaterials) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.WarningAmber, null)
                    Text(pluralStringResource(R.plurals.unpriced_note, s.report.unpricedCount, s.report.unpricedCount), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        when (val b = s.report.breakdown) {
            is CalcResult.Invalid -> Text(stringResource(R.string.costs_invalid), color = MaterialTheme.colorScheme.error)
            is CalcResult.Success -> Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val v = b.value
                    val laborLabel = if (cs.laborMode == com.metrik.domain.project.LaborMode.PERCENT)
                        stringResource(R.string.cost_labor_pct, formatNumber(cs.laborValue, locale, 2)) else stringResource(R.string.cost_labor)
                    CostRow(stringResource(R.string.cost_materials), money(v.materials, s.currency))
                    CostRow(laborLabel, money(v.labor, s.currency))
                    HorizontalDivider()
                    CostRow(stringResource(R.string.cost_subtotal), money(v.subtotal, s.currency), bold = true)
                    CostRow(stringResource(R.string.cost_contingency, formatNumber(cs.contingencyPercent, locale, 2)), money(v.contingency, s.currency))
                    CostRow(stringResource(R.string.cost_before_tax), money(v.totalBeforeTax, s.currency))
                    CostRow(stringResource(R.string.cost_tax, formatNumber(cs.taxPercent, locale, 2)), money(v.tax, s.currency))
                    HorizontalDivider()
                    CostRow(stringResource(R.string.cost_total), money(v.grandTotal, s.currency), bold = true, large = true)
                }
            }
        }
        TextButton(onClick = onEditSettings) { Text(stringResource(R.string.costs_edit_settings)) }
        Text(stringResource(R.string.costs_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CostRow(label: String, value: String, bold: Boolean = false, large: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = if (large) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (large) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun CustomLineDialog(item: BoqItem?, currency: Currency, onDismiss: () -> Unit, onSave: (String, WorkPhase, CustomLine) -> Unit) {
    val c = item?.custom
    var title by rememberSaveable { mutableStateOf(item?.title.orEmpty()) }
    var phase by rememberSaveable { mutableStateOf(item?.phase ?: WorkPhase.CUSTOM) }
    var qty by rememberSaveable { mutableStateOf(c?.quantity?.let { plainNumber(it) } ?: "1") }
    var unit by rememberSaveable { mutableStateOf(c?.unit.orEmpty()) }
    var price by rememberSaveable { mutableStateOf(c?.unitPrice?.let { plainNumber(it) } ?: "") }
    var waste by rememberSaveable { mutableStateOf(c?.wastePercent?.let { plainNumber(it) } ?: "0") }
    val q = parseDecimal(qty)
    val p = parseDecimal(price)
    val w = parseDecimal(waste)
    val qErr = q.isNaN() || q < 0
    val pErr = p.isNaN() || p < 0
    val wErr = w.isNaN() || w !in 0.0..100.0
    val tErr = title.isBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (item == null) R.string.add_custom_line else R.string.edit_custom_line)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TextInput(title, { title = it }, stringResource(R.string.field_item_title))
                DropdownField(stringResource(R.string.field_phase), phase, WorkPhase.entries, { stringResource(it.titleRes) }, { phase = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberInput(qty, { qty = it }, stringResource(R.string.field_quantity), null, if (qErr) stringResource(R.string.err_not_negative) else null, Modifier.weight(1f))
                    TextInput(unit, { unit = it }, stringResource(R.string.field_unit), modifier = Modifier.weight(1f))
                }
                NumberInput(price, { price = it }, stringResource(R.string.field_unit_price), currency.symbol, if (pErr && price.isNotEmpty()) stringResource(R.string.err_not_negative) else null)
                NumberInput(waste, { waste = it }, stringResource(R.string.field_waste), "%", if (wErr) stringResource(R.string.err_range, "0", "100") else null)
            }
        },
        confirmButton = {
            TextButton(enabled = !qErr && !wErr && !tErr && (price.isEmpty() || !pErr), onClick = {
                onSave(title.trim(), phase, CustomLine(q, unit.trim(), if (price.isEmpty()) 0.0 else p, w))
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
