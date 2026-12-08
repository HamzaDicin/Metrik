package com.metrik.app.data.preferences

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.metrik.domain.model.AppLanguage
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-app language switch. The choice is stored by the platform (API 33+) or by
 * AppCompat's AppLocalesMetadataHolderService (older versions), so it survives
 * restarts without changing the phone's system language.
 */
@Singleton
class LanguageManager @Inject constructor() {

    fun current(): AppLanguage {
        val locales = AppCompatDelegate.getApplicationLocales()
        return if (locales.isEmpty) AppLanguage.SYSTEM else AppLanguage.fromTag(locales[0]?.language)
    }

    fun apply(language: AppLanguage) {
        val list = if (language == AppLanguage.SYSTEM) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(language.tag)
        }
        AppCompatDelegate.setApplicationLocales(list)
    }
}
