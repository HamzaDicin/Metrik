package com.metrik.app.ui.company

import android.net.Uri
import android.util.Patterns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrik.app.export.CompanyLogoStore
import com.metrik.domain.export.CompanyProfile
import com.metrik.domain.export.CompanyProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class CompanyEvent { SAVED, LOGO_FAILED }

@HiltViewModel
class CompanyProfileViewModel @Inject constructor(
    private val repository: CompanyProfileRepository,
    private val logos: CompanyLogoStore,
) : ViewModel() {

    var loading by mutableStateOf(true); private set
    var form by mutableStateOf(CompanyProfile()); private set
    var importingLogo by mutableStateOf(false); private set

    private val _events = Channel<CompanyEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            form = repository.profile.first()
            loading = false
        }
    }

    fun update(change: (CompanyProfile) -> CompanyProfile) { form = change(form) }

    val emailError: Boolean get() = form.email.isNotBlank() && !Patterns.EMAIL_ADDRESS.matcher(form.email.trim()).matches()

    fun pickLogo(uri: Uri) {
        importingLogo = true
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) { logos.import(uri) }
            importingLogo = false
            if (path == null) _events.send(CompanyEvent.LOGO_FAILED) else form = form.copy(logoPath = path)
        }
    }

    fun removeLogo() { form = form.copy(logoPath = null) }

    fun save() {
        if (emailError) return
        viewModelScope.launch {
            repository.save(form)
            withContext(Dispatchers.IO) { logos.clean(keep = form.logoPath) }
            _events.send(CompanyEvent.SAVED)
        }
    }
}
