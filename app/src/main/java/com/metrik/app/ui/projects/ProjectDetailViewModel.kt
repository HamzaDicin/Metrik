package com.metrik.app.ui.projects

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.metrik.app.data.repository.IdClock
import com.metrik.app.navigation.ProjectDetailRoute
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.MaterialUnit
import com.metrik.domain.cost.ProjectCostReport
import com.metrik.domain.cost.ProjectCosting
import com.metrik.domain.currency.Currency
import com.metrik.domain.currency.CurrencyCatalog
import com.metrik.domain.model.WorkPhase
import com.metrik.domain.pricebook.PackUnit
import com.metrik.domain.project.PriceBookRepository
import com.metrik.domain.pricebook.PriceItem
import com.metrik.domain.project.BoqItem
import com.metrik.domain.project.BoqItemKind
import com.metrik.domain.project.BoqRepository
import com.metrik.domain.project.CustomCurrencyRepository
import com.metrik.domain.project.CustomLine
import com.metrik.domain.project.Project
import com.metrik.domain.project.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProjectDetailState(
    val project: Project,
    val currency: Currency,
    val items: List<BoqItem>,
    val book: List<PriceItem>,
    val report: ProjectCostReport,
) {
    val byPhase: Map<WorkPhase, List<BoqItem>> get() = items.groupBy { it.phase }.toSortedMap(compareBy { it.ordinal })
}

/** Loading, missing (deleted), or ready. */
sealed interface DetailUi {
    data object Loading : DetailUi
    data object Missing : DetailUi
    data class Ready(val state: ProjectDetailState) : DetailUi
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProjectDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    projects: ProjectRepository,
    private val boq: BoqRepository,
    private val priceBook: PriceBookRepository,
    customCurrencies: CustomCurrencyRepository,
    private val clock: IdClock,
) : ViewModel() {
    val projectId = savedState.toRoute<ProjectDetailRoute>().projectId

    private var seeded = mutableSetOf<String>()

    val ui: StateFlow<DetailUi> = projects.observeProject(projectId).flatMapLatest { p ->
        if (p == null) flowOf(DetailUi.Missing)
        else combine(
            boq.observeItems(projectId),
            priceBook.observe(p.currencyCode).onEach { if (seeded.add(p.currencyCode)) priceBook.ensureSeeded(p.currencyCode) },
            customCurrencies.observe(),
        ) { items, book, customs ->
            val cur = CurrencyCatalog.resolve(p.currencyCode, customs)
            DetailUi.Ready(ProjectDetailState(p, cur, items, book, ProjectCosting.compute(items, book, p.costSettings, cur.decimals)))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUi.Loading)

    fun deleteItem(id: Long) = viewModelScope.launch { boq.delete(id) }

    fun moveItem(item: BoqItem, phase: WorkPhase) = viewModelScope.launch {
        boq.save(item.copy(phase = phase, updatedAt = clock.now()))
    }

    fun saveCustom(existing: BoqItem?, title: String, phase: WorkPhase, line: CustomLine) = viewModelScope.launch {
        val now = clock.now()
        boq.save(
            existing?.copy(title = title, phase = phase, custom = line, updatedAt = now)
                ?: BoqItem(uuid = clock.newUuid(), projectId = projectId, phase = phase, kind = BoqItemKind.CUSTOM, title = title,
                    custom = line, createdAt = now, updatedAt = now),
        )
    }

    fun savePrice(item: PriceItem) = viewModelScope.launch { priceBook.upsert(item.copy(updatedAt = clock.now())) }

    companion object {
        /** Sensible pack for a material that has no price book entry yet. */
        fun newPriceFor(m: MaterialLine, currencyCode: String): PriceItem {
            val (unit, size, whole) = when {
                m.type == MaterialType.CEMENT -> Triple(PackUnit.BAG, 50.0, true)
                m.type == MaterialType.REBAR -> Triple(PackUnit.TON, 1000.0, false)
                m.unit == MaterialUnit.M3 -> Triple(PackUnit.M3, 1.0, false)
                m.unit == MaterialUnit.M2 -> Triple(PackUnit.M2, 1.0, false)
                m.unit == MaterialUnit.L -> Triple(PackUnit.LITRE, 1.0, false)
                m.unit == MaterialUnit.KG -> Triple(PackUnit.KG, 1.0, false)
                else -> Triple(PackUnit.PIECE, 1.0, true)
            }
            return PriceItem(materialType = m.type, spec = m.spec, packUnit = unit, packSize = size, wholePacks = whole, price = 0.0, currencyCode = currencyCode)
        }
    }
}
