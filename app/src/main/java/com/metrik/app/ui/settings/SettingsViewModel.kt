package com.metrik.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrik.app.data.preferences.LanguageManager
import com.metrik.domain.model.AppLanguage
import com.metrik.domain.model.PreferencesRepository
import com.metrik.domain.model.ThemeMode
import com.metrik.domain.model.UnitSystem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: PreferencesRepository,
    private val languageManager: LanguageManager,
    customCurrencyRepository: com.metrik.domain.project.CustomCurrencyRepository,
) : ViewModel() {

    val customCurrencies: StateFlow<List<com.metrik.domain.currency.Currency>> = customCurrencyRepository.observe()
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _language = MutableStateFlow(languageManager.current())
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    fun setLanguage(language: AppLanguage) {
        _language.value = language
        languageManager.apply(language)
    }

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { repository.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { repository.setDynamicColor(enabled) }
    fun setUnits(system: UnitSystem) = viewModelScope.launch { repository.setUnitSystem(system) }
    fun setCurrency(code: String) = viewModelScope.launch { repository.setDefaultCurrency(code) }
}
