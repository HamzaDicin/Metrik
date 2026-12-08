package com.metrik.app.data.preferences

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.metrik.app.data.preferences.DataStorePreferencesRepository.Companion.toUserPreferences
import com.metrik.domain.model.ThemeMode
import com.metrik.domain.model.UnitSystem
import com.metrik.domain.model.UserPreferences
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PreferencesMappingTest {

    @Test
    fun `empty store gives defaults with DJF and metric`() {
        val p = emptyPreferences().toUserPreferences()
        assertEquals(UserPreferences(), p)
        assertEquals("DJF", p.defaultCurrencyCode)
        assertEquals(UnitSystem.METRIC, p.unitSystem)
    }

    @Test
    fun `stored values are read back`() {
        val p = mutablePreferencesOf(
            stringPreferencesKey("theme_mode") to "SUNLIGHT",
            booleanPreferencesKey("dynamic_color") to true,
            stringPreferencesKey("unit_system") to "IMPERIAL",
            stringPreferencesKey("default_currency") to "XOF",
        ).toUserPreferences()
        assertEquals(ThemeMode.SUNLIGHT, p.themeMode)
        assertEquals(true, p.dynamicColor)
        assertEquals(UnitSystem.IMPERIAL, p.unitSystem)
        assertEquals("XOF", p.defaultCurrencyCode)
    }

    @Test
    fun `unknown enum values fall back to defaults instead of crashing`() {
        val p = mutablePreferencesOf(
            stringPreferencesKey("theme_mode") to "NEON",
            stringPreferencesKey("unit_system") to "",
        ).toUserPreferences()
        assertEquals(ThemeMode.SYSTEM, p.themeMode)
        assertEquals(UnitSystem.METRIC, p.unitSystem)
    }
}
