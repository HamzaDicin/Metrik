package com.metrik.app.export

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.cost.ProjectCosting
import com.metrik.domain.currency.CurrencyCatalog
import com.metrik.domain.export.CompanyProfile
import com.metrik.domain.export.CsvWriter
import com.metrik.domain.export.ReportBuilder
import com.metrik.domain.export.ReportDocument
import com.metrik.domain.export.WhatsAppText
import com.metrik.domain.model.CalculatorType
import com.metrik.domain.model.WorkPhase
import com.metrik.domain.pricebook.DefaultPriceBook
import com.metrik.domain.project.BoqItem
import com.metrik.domain.project.BoqItemKind
import com.metrik.domain.project.CustomLine
import com.metrik.domain.project.LaborMode
import com.metrik.domain.project.Project
import com.metrik.domain.project.ProjectCostSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.util.Locale

/** Renders pages into bitmaps, so layout can be checked (and looked at) on the JVM. */
class BitmapPageSink(private val scale: Float = 1f) : PageSink {
    val pages = mutableListOf<Bitmap>()
    override fun begin(pageNumber: Int, width: Int, height: Int): Canvas {
        val bmp = Bitmap.createBitmap((width * scale).toInt(), (height * scale).toInt(), Bitmap.Config.ARGB_8888)
        pages += bmp
        return Canvas(bmp).apply { scale(scale, scale) }
    }
    override fun end() {}
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PdfReportTest {

    private fun context(lang: String): Context {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) }
        return base.createConfigurationContext(config)
    }

    private val project = Project(
        id = 1, uuid = "p", name = "Villa Haramous — R+1", client = "M. Ahmed Ali", location = "Haramous, Djibouti",
        dateEpochDay = LocalDate.of(2026, 12, 8).toEpochDay(), currencyCode = "DJF", notes = "Prix rendus chantier.",
        costSettings = ProjectCostSettings(LaborMode.PERCENT, 30.0, 5.0, 10.0), createdAt = 0, updatedAt = 0,
    )

    private fun calc(phase: WorkPhase, title: String, summary: String, vararg m: MaterialLine) = BoqItem(
        uuid = title, projectId = 1, phase = phase, kind = BoqItemKind.CALCULATION, title = title, summary = summary,
        calculatorType = CalculatorType.CONCRETE, materials = m.toList(), createdAt = 0, updatedAt = 0,
    )

    private fun items(extra: Int = 0) = listOf(
        calc(WorkPhase.EARTHWORKS, "Fouilles en rigole", "18,4 m³ en place · 23,9 m³ foisonné", MaterialLine(MaterialType.EXCAVATION, 18.4)),
        calc(WorkPhase.SUBSTRUCTURE, "Semelles filantes", "6,2 m³ · 38 sacs", MaterialLine(MaterialType.CEMENT, 1890.0), MaterialLine(MaterialType.SAND, 2.9), MaterialLine(MaterialType.GRAVEL, 5.8), MaterialLine(MaterialType.CONCRETE, 6.2)),
        calc(WorkPhase.SUPERSTRUCTURE, "Dalle pleine 15 cm", "12,1 m³ · 73 sacs", MaterialLine(MaterialType.CEMENT, 3630.0), MaterialLine(MaterialType.SAND, 5.6), MaterialLine(MaterialType.GRAVEL, 11.2), MaterialLine(MaterialType.CONCRETE, 12.1)),
        calc(WorkPhase.SUPERSTRUCTURE, "Ferraillage dalle", "HA10 · 1 214 kg", MaterialLine(MaterialType.REBAR, 1214.0, "10"), MaterialLine(MaterialType.REBAR, 380.0, "8")),
        calc(WorkPhase.MASONRY, "Murs en agglos de 15", "142 m² · 1 775 agglos", MaterialLine(MaterialType.BLOCK, 1775.0, "40x20x15"), MaterialLine(MaterialType.CEMENT, 1400.0), MaterialLine(MaterialType.SAND, 3.1)),
        BoqItem(uuid = "c1", projectId = 1, phase = WorkPhase.CUSTOM, kind = BoqItemKind.CUSTOM, title = "Installation de chantier, amenée et repli du matériel",
            custom = CustomLine(1.0, "forfait", 250_000.0), createdAt = 0, updatedAt = 0),
        BoqItem(uuid = "c2", projectId = 1, phase = WorkPhase.CUSTOM, kind = BoqItemKind.CUSTOM, title = "Main-d'œuvre spécialisée (ferrailleur)",
            custom = CustomLine(12.0, "jour", 8_000.0), createdAt = 0, updatedAt = 0),
    ) + (1..extra).map { calc(WorkPhase.FINISHING, "Enduit pièce $it", "32 m² · 6 sacs", MaterialLine(MaterialType.CEMENT, 300.0)) }

    private val book = DefaultPriceBook.items("DJF").map {
        when (it.materialType) {
            MaterialType.CEMENT -> it.copy(price = 2_600.0)
            MaterialType.SAND -> it.copy(price = 9_000.0)
            MaterialType.GRAVEL -> it.copy(price = 12_000.0)
            MaterialType.REBAR -> it.copy(price = 260_000.0)
            MaterialType.BLOCK -> it.copy(price = 180.0)
            else -> it
        }
    }

    private val company = CompanyProfile(
        name = "BTP Corne de l'Afrique SARL", address = "Rue de Venise, Plateau du Serpent\nDjibouti",
        phone = "+253 77 12 34 56", email = "contact@btp-corne.dj", taxId = "NIF 0012345",
        footer = "Devis valable 30 jours. Acompte de 40 % à la commande, solde à la livraison.",
    )

    private fun doc(lang: String, prices: Boolean = true, extra: Int = 0, take: Int = Int.MAX_VALUE): ReportDocument {
        val list = items(extra).take(take)
        val djf = CurrencyCatalog.resolve("DJF")
        val report = ProjectCosting.compute(list, book, project.costSettings, djf.decimals)
        return ReportBuilder.build(project, list, report, djf, company, AndroidReportText(context(lang)), prices)
    }

    private fun save(sink: BitmapPageSink, name: String) {
        val dir = System.getProperty("metrik.shots")?.let(::File) ?: return
        dir.mkdirs()
        sink.pages.forEachIndexed { i, b -> File(dir, "$name-${i + 1}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    @Test
    fun `a French estimate prints every section and keeps the summary together`() {
        val d = doc("fr")
        assertEquals("Devis estimatif", d.title)
        assertTrue(d.amountInWords!!.startsWith("Arrêté le présent devis à la somme de "))
        val sink = BitmapPageSink(2f)
        val pages = PdfReportRenderer().render(d, sink)
        save(sink, "estimate-fr")
        assertEquals(2, pages)
    }

    @Test
    fun `a small estimate fits on one page`() {
        val sink = BitmapPageSink(2f)
        assertEquals(1, PdfReportRenderer().render(doc("fr", take = 3), sink))
        save(sink, "small-fr")
    }

    @Test
    fun `an English take-off has no prices`() {
        val d = doc("en", prices = false)
        assertEquals("Quantity take-off", d.title)
        val sink = BitmapPageSink(2f)
        PdfReportRenderer().render(d, sink)
        save(sink, "takeoff-en")
        assertTrue(d.totals.isEmpty())
    }

    @Test
    fun `long projects break across numbered pages`() {
        val d = doc("en", extra = 80)
        val sink = BitmapPageSink()
        val pages = PdfReportRenderer().render(d, sink)
        save(sink, "long-en")
        assertTrue("pages = $pages", pages >= 3)
        assertEquals(pages, sink.pages.size)
    }

    /**
     * Robolectric does not implement the native PdfDocument, so the PDF bytes
     * themselves are only produced on a device; here the renderer is checked to
     * open and close every page exactly once, as PdfDocument requires.
     */
    @Test
    fun `every page is started and finished exactly once`() {
        var open = 0
        var started = 0
        val sink = object : PageSink {
            override fun begin(pageNumber: Int, width: Int, height: Int): Canvas {
                assertEquals(0, open); open++; started++
                assertEquals(started, pageNumber)
                return Canvas(Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888))
            }
            override fun end() { assertEquals(1, open); open-- }
        }
        val pages = PdfReportRenderer().render(doc("fr", extra = 40), sink)
        assertEquals(0, open)
        assertEquals(pages, started)
    }

    @Test
    fun `French CSV and WhatsApp texts use the translations`() {
        val d = doc("fr")
        val csv = CsvWriter.write(d)
        assertTrue(csv.contains("Désignation"))
        assertTrue(csv.contains("Ciment;"))
        val wa = WhatsAppText.write(d)
        assertTrue(wa, wa.startsWith("*Devis estimatif : Villa Haramous — R+1*") || wa.startsWith("*Devis estimatif: Villa Haramous — R+1*"))
        assertTrue(wa.contains("*Total TTC"))
    }
}
