package com.metrik.app

import android.app.Application
import com.metrik.app.di.ApplicationScope
import com.metrik.domain.model.PreferencesRepository
import com.metrik.domain.project.PriceBookRepository
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class MetrikApplication : Application() {

    @Inject lateinit var preferences: PreferencesRepository
    @Inject lateinit var priceBook: PriceBookRepository
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        // Give every default currency the user picks a ready-to-fill price book.
        appScope.launch {
            preferences.preferences
                .map { it.defaultCurrencyCode }
                .distinctUntilChanged()
                .collect { priceBook.ensureSeeded(it) }
        }
    }
}
