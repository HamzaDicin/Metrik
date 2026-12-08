package com.metrik.domain.export

import kotlinx.coroutines.flow.Flow

/**
 * The contractor's details printed at the top of every exported estimate.
 * Every field is optional; [logoPath] points to a PNG kept in app storage.
 */
data class CompanyProfile(
    val name: String = "",
    val address: String = "",
    val phone: String = "",
    val email: String = "",
    /** Tax / trade registration number (NIF, RCS, VAT no.). */
    val taxId: String = "",
    val logoPath: String? = null,
    /** Free text printed at the bottom of the estimate (validity, payment terms…). */
    val footer: String = "",
) {
    val isEmpty: Boolean get() = listOf(name, address, phone, email, taxId, footer).all { it.isBlank() } && logoPath == null

    /** Contact lines under the company name, blanks skipped. */
    val contactLines: List<String> get() = listOf(address, listOf(phone, email).filter { it.isNotBlank() }.joinToString(" · "))
        .flatMap { it.lines() }.map { it.trim() }.filter { it.isNotEmpty() }
}

interface CompanyProfileRepository {
    val profile: Flow<CompanyProfile>
    suspend fun save(profile: CompanyProfile)
}
