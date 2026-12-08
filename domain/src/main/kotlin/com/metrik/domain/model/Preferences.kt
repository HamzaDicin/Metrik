package com.metrik.domain.model

import com.metrik.domain.currency.CurrencyCatalog

enum class ThemeMode { SYSTEM, LIGHT, DARK, SUNLIGHT }

enum class UnitSystem { METRIC, IMPERIAL }

/** Languages the app is translated into. [tag] is a BCP-47 language tag. */
enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    FRENCH("fr");

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            entries.firstOrNull { it.tag.isNotEmpty() && tag?.startsWith(it.tag) == true } ?: SYSTEM
    }
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val defaultCurrencyCode: String = CurrencyCatalog.DEFAULT_CODE,
)
