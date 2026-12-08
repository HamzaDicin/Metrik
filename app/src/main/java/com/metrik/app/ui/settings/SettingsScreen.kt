package com.metrik.app.ui.settings

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.AddCard
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrik.app.BuildConfig
import com.metrik.app.R
import com.metrik.app.ui.components.SectionHeader
import com.metrik.domain.currency.CurrencyCatalog
import com.metrik.domain.model.AppLanguage
import com.metrik.domain.model.ThemeMode
import com.metrik.domain.model.UnitSystem
import com.metrik.domain.model.UserPreferences

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    onOpenPriceBook: () -> Unit = {},
    onOpenCustomCurrencies: () -> Unit = {},
    onOpenCompanyProfile: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val customs by viewModel.customCurrencies.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    var showCurrencyPicker by rememberSaveable { mutableStateOf(false) }
    val lang = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language ?: "en"
    val currency = CurrencyCatalog.resolve(preferences.defaultCurrencyCode, customs)

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_settings)) }) }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            SectionHeader(stringResource(R.string.settings_language))
            val languages = listOf(
                AppLanguage.SYSTEM to R.string.settings_language_system,
                AppLanguage.ENGLISH to R.string.settings_language_en,
                AppLanguage.FRENCH to R.string.settings_language_fr,
            )
            SingleChoiceSegmentedButtonRow {
                languages.forEachIndexed { i, (value, label) ->
                    SegmentedButton(
                        selected = language == value,
                        onClick = { viewModel.setLanguage(value) },
                        shape = SegmentedButtonDefaults.itemShape(i, languages.size),
                    ) { Text(stringResource(label), maxLines = 1) }
                }
            }

            SectionHeader(stringResource(R.string.settings_theme))
            listOf(
                ThemeMode.SYSTEM to R.string.settings_theme_system,
                ThemeMode.LIGHT to R.string.settings_theme_light,
                ThemeMode.DARK to R.string.settings_theme_dark,
                ThemeMode.SUNLIGHT to R.string.settings_theme_sunlight,
            ).forEach { (mode, label) ->
                ListItem(
                    headlineContent = { Text(stringResource(label)) },
                    leadingContent = { RadioButton(selected = preferences.themeMode == mode, onClick = null) },
                    modifier = Modifier.selectable(
                        selected = preferences.themeMode == mode,
                        role = Role.RadioButton,
                        onClick = { viewModel.setTheme(mode) },
                    ),
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_dynamic_color)) },
                    supportingContent = { Text(stringResource(R.string.settings_dynamic_color_desc)) },
                    trailingContent = {
                        Switch(checked = preferences.dynamicColor, onCheckedChange = viewModel::setDynamicColor)
                    },
                )
            }

            SectionHeader(stringResource(R.string.settings_regional))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_currency)) },
                supportingContent = { Text("${currency.code} — ${currency.displayName(lang)} (${currency.symbol})") },
                leadingContent = { Icon(Icons.Filled.Payments, null) },
                modifier = Modifier.clickable { showCurrencyPicker = true },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.price_book)) },
                supportingContent = { Text(stringResource(R.string.price_book_desc)) },
                leadingContent = { Icon(Icons.AutoMirrored.Outlined.ReceiptLong, null) },
                modifier = Modifier.clickable(onClick = onOpenPriceBook),
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.custom_currencies)) },
                supportingContent = { Text(stringResource(R.string.custom_currencies_desc)) },
                leadingContent = { Icon(Icons.Outlined.AddCard, null) },
                modifier = Modifier.clickable(onClick = onOpenCustomCurrencies),
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.company_profile)) },
                supportingContent = { Text(stringResource(R.string.company_profile_desc)) },
                leadingContent = { Icon(Icons.Outlined.Business, null) },
                modifier = Modifier.clickable(onClick = onOpenCompanyProfile),
            )
            Text(stringResource(R.string.settings_units), modifier = Modifier.padding(vertical = 8.dp))
            val units = listOf(UnitSystem.METRIC to R.string.units_metric, UnitSystem.IMPERIAL to R.string.units_imperial)
            SingleChoiceSegmentedButtonRow {
                units.forEachIndexed { i, (value, label) ->
                    SegmentedButton(
                        selected = preferences.unitSystem == value,
                        onClick = { viewModel.setUnits(value) },
                        shape = SegmentedButtonDefaults.itemShape(i, units.size),
                    ) { Text(stringResource(label), maxLines = 1) }
                }
            }

            SectionHeader(stringResource(R.string.settings_about))
            Text(
                stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                modifier = Modifier.padding(bottom = 24.dp),
            )
        }
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            selectedCode = currency.code,
            onSelect = {
                viewModel.setCurrency(it)
                showCurrencyPicker = false
            },
            onDismiss = { showCurrencyPicker = false },
            extra = customs,
        )
    }
}
