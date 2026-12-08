package com.metrik.app.ui.projects

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.metrik.app.data.repository.IdClock
import com.metrik.app.navigation.ProjectEditRoute
import com.metrik.app.ui.common.parseDecimal
import com.metrik.app.ui.common.plainNumber
import com.metrik.domain.currency.Currency
import com.metrik.domain.model.PreferencesRepository
import com.metrik.domain.project.CustomCurrencyRepository
import com.metrik.domain.project.LaborMode
import com.metrik.domain.project.Project
import com.metrik.domain.project.ProjectCostSettings
import com.metrik.domain.project.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class ProjectForm(
    val loading: Boolean = true,
    val name: String = "",
    val client: String = "",
    val location: String = "",
    val dateEpochDay: Long = LocalDate.now().toEpochDay(),
    val notes: String = "",
    val currencyCode: String = "DJF",
    val laborMode: LaborMode = LaborMode.PERCENT,
    val labor: String = "0",
    val contingency: String = "0",
    val tax: String = "0",
) {
    val nameError get() = name.isBlank()
    val laborError get() = parseDecimal(labor).let { it.isNaN() || it < 0 || (laborMode == LaborMode.PERCENT && it > 1000) }
    val contingencyError get() = parseDecimal(contingency).let { it.isNaN() || it !in 0.0..100.0 }
    val taxError get() = parseDecimal(tax).let { it.isNaN() || it !in 0.0..100.0 }
    val valid get() = !nameError && !laborError && !contingencyError && !taxError
}

@HiltViewModel
class ProjectEditViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val projects: ProjectRepository,
    private val preferences: PreferencesRepository,
    customCurrencies: CustomCurrencyRepository,
    private val clock: IdClock,
) : ViewModel() {
    private val projectId = savedState.toRoute<ProjectEditRoute>().projectId.takeIf { it > 0 }
    val isNew = projectId == null
    private var original: Project? = null

    private val _form = MutableStateFlow(ProjectForm())
    val form: StateFlow<ProjectForm> = _form.asStateFlow()

    val customs: StateFlow<List<Currency>> = customCurrencies.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val done = Channel<Long>(Channel.BUFFERED)
    /** Emits the saved project's id. */
    val saved = done.receiveAsFlow()

    init {
        viewModelScope.launch {
            val p = projectId?.let { projects.observeProject(it).first() }
            original = p
            _form.value = if (p != null) {
                ProjectForm(
                    loading = false, name = p.name, client = p.client, location = p.location, dateEpochDay = p.dateEpochDay,
                    notes = p.notes, currencyCode = p.currencyCode, laborMode = p.costSettings.laborMode,
                    labor = plainNumber(p.costSettings.laborValue), contingency = plainNumber(p.costSettings.contingencyPercent),
                    tax = plainNumber(p.costSettings.taxPercent),
                )
            } else {
                ProjectForm(loading = false, currencyCode = preferences.preferences.first().defaultCurrencyCode)
            }
        }
    }

    fun update(transform: (ProjectForm) -> ProjectForm) = _form.update(transform)

    fun save() {
        val f = _form.value
        if (!f.valid) return
        viewModelScope.launch {
            val now = clock.now()
            val settings = ProjectCostSettings(f.laborMode, parseDecimal(f.labor), parseDecimal(f.contingency), parseDecimal(f.tax))
            val base = original
            val id = if (base == null) {
                projects.create(
                    Project(uuid = clock.newUuid(), name = f.name.trim(), client = f.client.trim(), location = f.location.trim(),
                        dateEpochDay = f.dateEpochDay, notes = f.notes.trim(), currencyCode = f.currencyCode, costSettings = settings,
                        createdAt = now, updatedAt = now),
                )
            } else {
                projects.update(
                    base.copy(name = f.name.trim(), client = f.client.trim(), location = f.location.trim(), dateEpochDay = f.dateEpochDay,
                        notes = f.notes.trim(), currencyCode = f.currencyCode, costSettings = settings, updatedAt = now),
                )
                base.id
            }
            done.send(id)
        }
    }
}
