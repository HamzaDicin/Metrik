package com.metrik.app.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.metrik.domain.currency.CurrencyCatalog
import com.metrik.domain.model.PreferencesRepository
import com.metrik.domain.model.ThemeMode
import com.metrik.domain.model.UnitSystem
import com.metrik.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataStorePreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : PreferencesRepository {

    override val preferences: Flow<UserPreferences> = dataStore.data
        // A corrupted or unreadable file must never crash the app: fall back to defaults.
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p -> p.toUserPreferences() }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME] = mode.name }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    override suspend fun setUnitSystem(system: UnitSystem) {
        dataStore.edit { it[Keys.UNITS] = system.name }
    }

    override suspend fun setDefaultCurrency(code: String) {
        dataStore.edit { it[Keys.CURRENCY] = code.trim().uppercase() }
    }

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val UNITS = stringPreferencesKey("unit_system")
        val CURRENCY = stringPreferencesKey("default_currency")
    }

    companion object {
        internal fun Preferences.toUserPreferences(): UserPreferences {
            val defaults = UserPreferences()
            return UserPreferences(
                themeMode = enumOrDefault(this[Keys.THEME], defaults.themeMode),
                dynamicColor = this[Keys.DYNAMIC_COLOR] ?: defaults.dynamicColor,
                unitSystem = enumOrDefault(this[Keys.UNITS], defaults.unitSystem),
                defaultCurrencyCode = this[Keys.CURRENCY] ?: CurrencyCatalog.DEFAULT_CODE,
            )
        }

        private inline fun <reified E : Enum<E>> enumOrDefault(name: String?, default: E): E =
            name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default
    }
}
