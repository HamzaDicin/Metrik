package com.metrik.app.ui.company

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.metrik.app.R
import com.metrik.domain.export.CompanyProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanyProfileScreen(onBack: () -> Unit, viewModel: CompanyProfileViewModel = hiltViewModel()) {
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val form = viewModel.form
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) viewModel.pickLogo(uri) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            when (e) {
                CompanyEvent.SAVED -> onBack()
                CompanyEvent.LOGO_FAILED -> snackbar.showSnackbar(context.getString(R.string.company_logo_failed))
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.company_profile)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                actions = { TextButton(onClick = viewModel::save, enabled = !viewModel.loading && !viewModel.emailError) { Text(stringResource(R.string.action_save)) } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (viewModel.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HeaderPreview(form)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !viewModel.importingLogo,
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, null)
                    Text(stringResource(if (form.logoPath == null) R.string.company_logo_pick else R.string.company_logo_change), modifier = Modifier.padding(start = 8.dp))
                }
                if (form.logoPath != null) TextButton(onClick = viewModel::removeLogo) { Text(stringResource(R.string.company_logo_remove)) }
                if (viewModel.importingLogo) CircularProgressIndicator(Modifier.size(24.dp))
            }

            Field(form.name, { v -> viewModel.update { it.copy(name = v) } }, R.string.company_name, KeyboardCapitalization.Words)
            Field(form.address, { v -> viewModel.update { it.copy(address = v) } }, R.string.company_address, singleLine = false)
            Field(form.phone, { v -> viewModel.update { it.copy(phone = v) } }, R.string.company_phone, keyboard = KeyboardType.Phone)
            Field(form.email, { v -> viewModel.update { it.copy(email = v) } }, R.string.company_email, keyboard = KeyboardType.Email,
                error = if (viewModel.emailError) stringResource(R.string.company_email_invalid) else null)
            Field(form.taxId, { v -> viewModel.update { it.copy(taxId = v) } }, R.string.company_tax_id, KeyboardCapitalization.Characters)
            Field(form.footer, { v -> viewModel.update { it.copy(footer = v) } }, R.string.company_footer, singleLine = false,
                placeholder = stringResource(R.string.company_footer_hint))

            Button(onClick = viewModel::save, enabled = !viewModel.emailError, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_save)) }
        }
    }
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: Int,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    keyboard: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    error: String? = null,
    placeholder: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(
            capitalization = if (keyboard == KeyboardType.Text) capitalization else KeyboardCapitalization.None,
            keyboardType = keyboard,
            imeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Roughly how the PDF header will look. */
@Composable
private fun HeaderPreview(form: CompanyProfile) {
    val logo by produceState<ImageBitmap?>(null, form.logoPath) {
        value = form.logoPath?.let { path -> withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull() } }
    }
    Text(stringResource(R.string.company_preview), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            val img = logo
            if (img != null) Image(img, stringResource(R.string.company_logo), contentScale = ContentScale.Fit, modifier = Modifier.height(56.dp).widthIn(max = 120.dp))
            else Icon(Icons.Outlined.Business, null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(48.dp))
            Column(Modifier.weight(1f)) {
                Text(form.name.ifBlank { stringResource(R.string.company_name) }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    color = if (form.name.isBlank()) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface)
                form.contactLines.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                if (form.taxId.isNotBlank()) Text(stringResource(R.string.rpt_tax_id, form.taxId), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
