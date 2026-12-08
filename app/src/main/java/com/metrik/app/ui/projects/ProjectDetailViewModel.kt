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
import android.net.Uri
import com.metrik.app.export.ExportFiles
import com.metrik.app.export.ExportFormat
import com.metrik.domain.export.CompanyProfile
import com.metrik.domain.export.CompanyProfileRepository
import com.metrik.domain.export.ReportBuilder
import com.metrik.domain.export.ReportDocument
import com.metrik.domain.export.ReportLabel
import com.metrik.domain.export.ReportText
import com.metrik.domain.export.WhatsAppText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.withContext
import java.time.LocalDate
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
    private val companyProfile: CompanyProfileRepository,
    private val files: ExportFiles,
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

    // ------------------------------------------------------------------ export

    val company: StateFlow<CompanyProfile> =
        companyProfile.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CompanyProfile())

    private val _exporting = MutableStateFlow(false)
    val exporting: StateFlow<Boolean> = _exporting.asStateFlow()

    private val _exportEvents = Channel<ExportEvent>(Channel.BUFFERED)
    val exportEvents: Flow<ExportEvent> = _exportEvents.receiveAsFlow()

    private suspend fun document(text: ReportText, includePrices: Boolean): ReportDocument? {
        val s = (ui.value as? DetailUi.Ready)?.state ?: return null
        return ReportBuilder.build(s.project, s.items, s.report, s.currency, companyProfile.profile.first(), text, includePrices)
    }

    /** "Estimate - Villa - 2026-12-08.pdf", offered by the system "save as" picker. */
    fun fileName(text: ReportText, includePrices: Boolean, format: ExportFormat): String {
        val name = (ui.value as? DetailUi.Ready)?.state?.project?.name.orEmpty()
        val title = text.label(if (includePrices) ReportLabel.TITLE_ESTIMATE else ReportLabel.TITLE_TAKEOFF)
        return ReportBuilder.fileName(title, name, LocalDate.now().toString()) + "." + format.extension
    }

    /**
     * Builds the report and hands the result to the screen, which starts the
     * other app. [saveTo] writes into a document the user picked instead.
     */
    fun export(target: ExportTarget, text: ReportText, includePrices: Boolean, saveTo: Uri? = null, resolver: android.content.ContentResolver? = null) {
        if (_exporting.value) return
        _exporting.value = true
        viewModelScope.launch {
            val event = try {
                val doc = document(text, includePrices) ?: throw IllegalStateException("Project not loaded")
                withContext(Dispatchers.IO) {
                    when (target) {
                        ExportTarget.WHATSAPP, ExportTarget.TEXT -> ExportEvent.Text(WhatsAppText.write(doc), target)
                        else -> {
                            val format = if (target.isPdf) ExportFormat.PDF else ExportFormat.CSV
                            val bytes = files.bytes(doc, format)
                            if (saveTo != null && resolver != null) {
                                files.saveTo(resolver, saveTo, bytes)
                                ExportEvent.Saved
                            } else {
                                val name = ReportBuilder.fileName(doc, LocalDate.now().toString())
                                ExportEvent.File(files.share(bytes, name, format), format, target, "${doc.title} - ${doc.projectName}")
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                ExportEvent.Failed
            } finally {
                _exporting.value = false
            }
            _exportEvents.send(event)
        }
    }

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

enum class ExportTarget(val isPdf: Boolean = false) {
    PDF_OPEN(true), PDF_SHARE(true), PDF_SAVE(true), CSV_SHARE, CSV_SAVE, WHATSAPP, TEXT,
}

sealed interface ExportEvent {
    data class File(val uri: Uri, val format: ExportFormat, val target: ExportTarget, val subject: String) : ExportEvent
    data class Text(val text: String, val target: ExportTarget) : ExportEvent
    data object Saved : ExportEvent
    data object Failed : ExportEvent
}
