package com.metrik.app.ui.projects

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.selection.toggleable
import com.metrik.app.R
import com.metrik.domain.export.CompanyProfile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(
    company: CompanyProfile,
    unpricedCount: Int,
    includePrices: Boolean,
    onIncludePrices: (Boolean) -> Unit,
    onAction: (ExportTarget) -> Unit,
    onSetUpCompany: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text(stringResource(R.string.export_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp))

            ListItem(
                headlineContent = { Text(stringResource(R.string.export_include_prices)) },
                supportingContent = { Text(stringResource(if (includePrices) R.string.export_include_prices_on else R.string.export_include_prices_off)) },
                trailingContent = { Switch(checked = includePrices, onCheckedChange = null) },
                modifier = Modifier.toggleable(value = includePrices, role = Role.Switch, onValueChange = onIncludePrices),
            )

            if (includePrices && unpricedCount > 0) Notice(Icons.Outlined.WarningAmber, pluralStringResource(R.plurals.export_unpriced_hint, unpricedCount, unpricedCount))
            if (company.isEmpty) Notice(Icons.Outlined.Business, stringResource(R.string.export_company_hint), stringResource(R.string.action_set_up), onSetUpCompany)

            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Action(Icons.Outlined.PictureAsPdf, R.string.export_pdf_open) { onAction(ExportTarget.PDF_OPEN) }
            Action(Icons.Outlined.Share, R.string.export_pdf_share) { onAction(ExportTarget.PDF_SHARE) }
            Action(Icons.AutoMirrored.Outlined.Chat, R.string.export_whatsapp) { onAction(ExportTarget.WHATSAPP) }
            Action(Icons.Outlined.Download, R.string.export_pdf_save) { onAction(ExportTarget.PDF_SAVE) }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Action(Icons.Outlined.TableChart, R.string.export_csv_share) { onAction(ExportTarget.CSV_SHARE) }
            Action(Icons.Outlined.Download, R.string.export_csv_save) { onAction(ExportTarget.CSV_SAVE) }
            Action(Icons.AutoMirrored.Outlined.ShortText, R.string.export_text) { onAction(ExportTarget.TEXT) }
        }
    }
}

@Composable
private fun Action(icon: ImageVector, label: Int, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(label)) },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun Notice(icon: ImageVector, text: String, action: String? = null, onAction: () -> Unit = {}) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.weight(1f))
            if (action != null) TextButton(onClick = onAction) { Text(action) }
        }
    }
}
