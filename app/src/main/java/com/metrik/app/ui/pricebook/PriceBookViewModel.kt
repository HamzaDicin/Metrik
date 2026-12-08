package com.metrik.app.ui.pricebook

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.metrik.app.data.repository.IdClock
import com.metrik.app.navigation.PriceBookRoute
import com.metrik.domain.currency.Currency
import com.metrik.domain.currency.CurrencyCatalog
import com.metrik.domain.model.PreferencesRepository
import com.metrik.domain.pricebook.PriceItem
import com.metrik.domain.project.CustomCurrencyRepository
import com.metrik.domain.project.PriceBookRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PriceBookState(val currency: Currency, val items: List<PriceItem>)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PriceBookViewModel @Inject constructor(
    savedState: SavedStateHandle,
    preferences: PreferencesRepository,
    customCurrencies: CustomCurrencyRepository,
    private val repository: PriceBookRepository,
    private val clock: IdClock,
) : ViewModel() {
    private val requested = savedState.toRoute<PriceBookRoute>().currencyCode
    val currencyCode = MutableStateFlow<String?>(null)

    val customs: StateFlow<List<Currency>> = customCurrencies.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val state: StateFlow<PriceBookState?> = currencyCode.filterNotNull().flatMapLatest { code ->
        combine(repository.observe(code), customCurrencies.observe()) { items, customs ->
            PriceBookState(CurrencyCatalog.resolve(code, customs), items)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            select(requested.ifBlank { preferences.preferences.first().defaultCurrencyCode })
        }
    }

    fun select(code: String) {
        viewModelScope.launch { repository.ensureSeeded(code) }
        currencyCode.value = code
    }

    fun save(item: PriceItem) = viewModelScope.launch { repository.upsert(item.copy(updatedAt = clock.now())) }
    fun delete(id: Long) = viewModelScope.launch { repository.delete(id) }
}
