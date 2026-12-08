package com.metrik.app.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.metrik.domain.export.CompanyProfile
import com.metrik.domain.export.CompanyProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Company details live next to the other settings, in the same DataStore file. */
@Singleton
class DataStoreCompanyProfileRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : CompanyProfileRepository {

    override val profile: Flow<CompanyProfile> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            CompanyProfile(
                name = p[NAME].orEmpty(),
                address = p[ADDRESS].orEmpty(),
                phone = p[PHONE].orEmpty(),
                email = p[EMAIL].orEmpty(),
                taxId = p[TAX_ID].orEmpty(),
                logoPath = p[LOGO]?.takeIf { it.isNotBlank() },
                footer = p[FOOTER].orEmpty(),
            )
        }

    override suspend fun save(profile: CompanyProfile) {
        dataStore.edit { p ->
            p[NAME] = profile.name.trim().take(MAX)
            p[ADDRESS] = profile.address.trim().take(MAX)
            p[PHONE] = profile.phone.trim().take(MAX)
            p[EMAIL] = profile.email.trim().take(MAX)
            p[TAX_ID] = profile.taxId.trim().take(MAX)
            p[FOOTER] = profile.footer.trim().take(MAX_FOOTER)
            if (profile.logoPath == null) p.remove(LOGO) else p[LOGO] = profile.logoPath!!
        }
    }

    private companion object {
        const val MAX = 200
        const val MAX_FOOTER = 600
        val NAME = stringPreferencesKey("company_name")
        val ADDRESS = stringPreferencesKey("company_address")
        val PHONE = stringPreferencesKey("company_phone")
        val EMAIL = stringPreferencesKey("company_email")
        val TAX_ID = stringPreferencesKey("company_tax_id")
        val LOGO = stringPreferencesKey("company_logo")
        val FOOTER = stringPreferencesKey("company_footer")
    }
}
