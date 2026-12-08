package com.metrik.domain.model

import kotlinx.coroutines.flow.Flow

/**
 * Persisted user preferences. The data layer implements this with DataStore;
 * the language itself is owned by the platform per-app locale API.
 */
interface PreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDynamicColor(enabled: Boolean)
    suspend fun setUnitSystem(system: UnitSystem)
    suspend fun setDefaultCurrency(code: String)
}
