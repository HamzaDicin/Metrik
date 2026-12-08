package com.metrik.app.ui.calculators

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.metrik.app.data.repository.IdClock
import com.metrik.app.navigation.CalculatorRoute
import com.metrik.app.ui.calculators.form.CalcOutput
import com.metrik.app.ui.calculators.form.CalculatorSpec
import com.metrik.app.ui.calculators.form.FieldKind
import com.metrik.app.ui.calculators.form.FieldSpec
import com.metrik.app.ui.calculators.form.FormState
import com.metrik.app.ui.calculators.form.OpeningText
import com.metrik.app.ui.calculators.form.Specs
import com.metrik.app.ui.calculators.form.initialForm
import com.metrik.app.ui.common.parseDecimal
import com.metrik.app.ui.common.plainNumber
import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.FieldError
import com.metrik.domain.calculator.common.Problem
import com.metrik.domain.calculator.convert.Converter
import com.metrik.domain.calculator.convert.LengthUnit
import com.metrik.domain.model.CalculatorType
import com.metrik.domain.model.PreferencesRepository
import com.metrik.domain.model.UnitSystem
import com.metrik.domain.model.WorkPhase
import com.metrik.domain.project.BoqItem
import com.metrik.domain.project.BoqItemKind
import com.metrik.domain.project.BoqRepository
import com.metrik.domain.project.Project
import com.metrik.domain.project.ProjectRepository
import com.metrik.domain.project.ProjectSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** Result of validating and computing the current form. */
data class Evaluation(
    val output: CalcOutput?,
    /** Errors by form field id (local checks) or domain field id. */
    val errors: List<FieldError>,
)

data class CalculatorUiState(
    val loading: Boolean = true,
    val form: FormState = FormState(),
    val evaluation: Evaluation = Evaluation(null, emptyList()),
    val units: UnitSystem = UnitSystem.METRIC,
    /** Item being edited, when reopened from a BOQ. */
    val editing: BoqItem? = null,
    val presetProjectId: Long? = null,
)

sealed interface CalculatorEvent {
    data class Saved(val projectId: Long, val projectName: String, val updated: Boolean) : CalculatorEvent
}

@HiltViewModel
class CalculatorViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val preferences: PreferencesRepository,
    private val projects: ProjectRepository,
    private val boq: BoqRepository,
    private val clock: IdClock,
) : ViewModel() {

    private val route = savedState.toRoute<CalculatorRoute>()
    val type: CalculatorType = CalculatorType.entries.firstOrNull { it.name == route.type } ?: CalculatorType.CONCRETE
    val spec: CalculatorSpec = Specs.of(type) ?: com.metrik.app.ui.calculators.form.ConcreteSpec

    private val handle = savedState
    private val _state = MutableStateFlow(CalculatorUiState(presetProjectId = route.projectId.takeIf { it > 0 }))
    val state: StateFlow<CalculatorUiState> = _state.asStateFlow()

    val projectList: StateFlow<List<ProjectSummary>> = projects.observeProjects(archived = false)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val events = Channel<CalculatorEvent>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val prefs = preferences.preferences.first()
            val editing = route.itemId.takeIf { it > 0 }?.let { boq.getItem(it) }
            val restored = FormState.fromJson(handle.get<String>(KEY_FORM))
            val base = initialForm(spec.allFields, spec.choices, prefs.unitSystem)
            val form = restored ?: editing?.inputJson?.let { FormState.fromJson(it) }?.let { saved ->
                // keep defaults for fields added since the item was saved
                FormState(base.values + saved.values, saved.openings)
            } ?: base
            _state.update {
                it.copy(loading = false, form = form, evaluation = evaluate(form), units = prefs.unitSystem, editing = editing,
                    presetProjectId = editing?.projectId ?: it.presetProjectId)
            }
        }
        viewModelScope.launch {
            preferences.preferences.map { it.unitSystem }.collect { u -> _state.update { it.copy(units = u) } }
        }
    }

    // ---- editing -----------------------------------------------------------

    private fun setForm(transform: (FormState) -> FormState) {
        _state.update {
            val f = transform(it.form)
            handle[KEY_FORM] = f.toJson()
            it.copy(form = f, evaluation = evaluate(f))
        }
    }

    fun setValue(id: String, text: String) = setForm { it.with(id, text) }

    fun setChoice(id: String, value: String) = setForm { it.with(id, value) }

    /** Changes a length field's unit and converts the value already typed. */
    fun setUnit(field: FieldSpec, unit: LengthUnit) = setForm { f ->
        val old = f.unit(field.id) ?: field.metricUnit
        val v = parseDecimal(f[field.id])
        val converted = if (v.isNaN()) f[field.id] else plainNumber(Converter.convert(v, old, unit), 4)
        f.with(field.id, converted).with(field.id + FormState.UNIT_SUFFIX, unit.name)
    }

    fun setOpeningUnit(unit: LengthUnit) = setForm { f ->
        val old = f.unit(FormState.OPENING_UNIT) ?: LengthUnit.M
        fun conv(t: String) = parseDecimal(t).let { v -> if (v.isNaN()) t else plainNumber(Converter.convert(v, old, unit), 4) }
        f.copy(openings = f.openings.map { it.copy(width = conv(it.width), height = conv(it.height)) })
            .with(FormState.OPENING_UNIT + FormState.UNIT_SUFFIX, unit.name)
    }

    fun addOpening(isDoor: Boolean) = setForm { f ->
        val unit = f.unit(FormState.OPENING_UNIT) ?: LengthUnit.M
        val (wm, hm) = if (isDoor) 0.9 to 2.1 else 1.2 to 1.2
        fun t(m: Double) = plainNumber(Converter.convert(m, LengthUnit.M, unit), 2)
        f.copy(openings = f.openings + OpeningText(t(wm), t(hm), "1"))
    }

    fun updateOpening(index: Int, value: OpeningText) = setForm { f ->
        f.copy(openings = f.openings.mapIndexed { i, o -> if (i == index) value else o })
    }

    fun removeOpening(index: Int) = setForm { f -> f.copy(openings = f.openings.filterIndexed { i, _ -> i != index }) }

    fun reset() = viewModelScope.launch {
        val prefs = preferences.preferences.first()
        setForm { initialForm(spec.allFields, spec.choices, prefs.unitSystem) }
    }

    // ---- calculation -------------------------------------------------------

    fun evaluate(form: FormState): Evaluation {
        val local = localErrors(form)
        return when (val r = runCatching { spec.compute(form) }.getOrElse { CalcResult.Invalid(emptyList()) }) {
            is CalcResult.Success -> Evaluation(r.value, local)
            is CalcResult.Invalid -> Evaluation(null, local + r.errors)
        }.let { if (local.isNotEmpty()) it.copy(output = null) else it }
    }

    /** Checks the text itself: blank or malformed numbers, decimals in whole-number fields. */
    private fun localErrors(form: FormState): List<FieldError> = spec.visibleFields(form).mapNotNull { f ->
        val text = form[f.id]
        val v = parseDecimal(text)
        when {
            text.isBlank() && f.optional -> null
            v.isNaN() -> FieldError(f.id, Problem.NOT_A_NUMBER)
            f.kind == FieldKind.INTEGER && v % 1.0 != 0.0 -> FieldError(f.id, Problem.MUST_BE_WHOLE_NUMBER)
            else -> null
        }
    }

    // ---- saving --------------------------------------------------------------

    /**
     * Saves the current calculation as a BOQ line.
     * @param projectId existing project, or null to create [newProjectName].
     */
    fun save(projectId: Long?, newProjectName: String?, phase: WorkPhase, title: String, summary: String) {
        val st = _state.value
        val output = st.evaluation.output ?: return
        viewModelScope.launch {
            val now = clock.now()
            val project: Project = if (projectId != null) {
                projects.observeProject(projectId).first() ?: return@launch
            } else {
                val prefs = preferences.preferences.first()
                val p = Project(
                    uuid = clock.newUuid(), name = newProjectName?.trim().orEmpty().ifBlank { "—" },
                    dateEpochDay = LocalDate.now().toEpochDay(), currencyCode = prefs.defaultCurrencyCode,
                    createdAt = now, updatedAt = now,
                )
                p.copy(id = projects.create(p))
            }
            val editing = st.editing?.takeIf { it.projectId == project.id }
            val item = BoqItem(
                id = editing?.id ?: 0,
                uuid = editing?.uuid ?: clock.newUuid(),
                projectId = project.id,
                phase = phase,
                kind = BoqItemKind.CALCULATION,
                title = title.trim().ifBlank { "—" },
                calculatorType = type,
                inputJson = st.form.toJson(),
                summary = summary,
                materials = output.materials,
                sortOrder = editing?.sortOrder ?: 0,
                createdAt = editing?.createdAt ?: now,
                updatedAt = now,
            )
            val id = boq.save(item)
            _state.update { it.copy(editing = item.copy(id = id), presetProjectId = project.id) }
            events.send(CalculatorEvent.Saved(project.id, project.name, editing != null))
        }
    }

    private companion object {
        const val KEY_FORM = "form"
    }
}
