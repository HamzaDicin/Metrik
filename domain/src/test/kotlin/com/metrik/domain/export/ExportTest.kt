package com.metrik.domain.export

import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.calculator.common.MaterialUnit
import com.metrik.domain.cost.CostEngine
import com.metrik.domain.cost.ProjectCosting
import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.currency.CurrencyCatalog
import com.metrik.domain.model.CalculatorType
import com.metrik.domain.model.WorkPhase
import com.metrik.domain.pricebook.DefaultPriceBook
import com.metrik.domain.pricebook.PackUnit
import com.metrik.domain.project.BoqItem
import com.metrik.domain.project.BoqItemKind
import com.metrik.domain.project.CustomLine
import com.metrik.domain.project.LaborMode
import com.metrik.domain.project.Project
import com.metrik.domain.project.ProjectCostSettings
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Locale

/** Minimal translations so the writers can be checked without Android. */
class FakeText(override val locale: Locale) : ReportText {
    private val fr = locale.language == "fr"
    override fun label(key: ReportLabel, vararg args: Any): String = when (key) {
        ReportLabel.TITLE_ESTIMATE -> if (fr) "Devis estimatif" else "Estimate"
        ReportLabel.TITLE_TAKEOFF -> if (fr) "Métré" else "Quantity take-off"
        ReportLabel.CURRENCY -> if (fr) "Devise" else "Currency"
        ReportLabel.NOT_PRICED -> if (fr) "Non chiffré" else "Not priced"
        ReportLabel.UNPRICED_NOTE -> "${args[0]} unpriced"
        ReportLabel.AMOUNT_IN_WORDS -> "Words: ${args[0]} ${args[1]}"
        ReportLabel.LABOR_PERCENT, ReportLabel.CONTINGENCY, ReportLabel.TAX -> "${key.name} (${args[0]} %)"
        else -> key.name
    }
    override fun phase(phase: WorkPhase) = phase.name.lowercase()
    override fun material(type: MaterialType, spec: String) = if (spec.isEmpty()) type.name.lowercase() else "${type.name.lowercase()} $spec"
    override fun unit(unit: MaterialUnit) = unit.name.lowercase()
    override fun pack(unit: PackUnit) = unit.name.lowercase()
    override fun date(epochDay: Long) = LocalDate.ofEpochDay(epochDay).toString()
}

class ExportTest {

    private val djf = CurrencyCatalog.resolve("DJF")
    private val project = Project(
        id = 1, uuid = "p", name = "Villa Haramous", client = "M. Ali", location = "Haramous",
        dateEpochDay = LocalDate.of(2026, 12, 8).toEpochDay(), currencyCode = "DJF",
        costSettings = ProjectCostSettings(LaborMode.PERCENT, 30.0, 5.0, 10.0), createdAt = 0, updatedAt = 0,
    )

    private fun calc(phase: WorkPhase, title: String, vararg m: MaterialLine, order: Int = 0) = BoqItem(
        uuid = title, projectId = 1, phase = phase, kind = BoqItemKind.CALCULATION, title = title, summary = "summary of $title",
        calculatorType = CalculatorType.CONCRETE, materials = m.toList(), sortOrder = order, createdAt = 0, updatedAt = 0,
    )

    private val items = listOf(
        calc(WorkPhase.SUPERSTRUCTURE, "Slab", MaterialLine(MaterialType.CEMENT, 930.0), MaterialLine(MaterialType.SAND, 1.25), MaterialLine(MaterialType.CONCRETE, 2.4)),
        calc(WorkPhase.EARTHWORKS, "Trench", MaterialLine(MaterialType.EXCAVATION, 12.0)),
        calc(WorkPhase.SUPERSTRUCTURE, "Beam", MaterialLine(MaterialType.CEMENT, 100.0), order = 1),
        BoqItem(uuid = "c", projectId = 1, phase = WorkPhase.CUSTOM, kind = BoqItemKind.CUSTOM, title = "Site installation, \"lump\"",
            custom = CustomLine(1.0, "forfait", 150_000.0), createdAt = 0, updatedAt = 0),
    )

    private val book = DefaultPriceBook.items("DJF").map {
        when (it.materialType) {
            MaterialType.CEMENT -> it.copy(price = 2500.0)
            MaterialType.SAND -> it.copy(price = 8000.0)
            else -> it
        }
    }

    private fun doc(locale: Locale = Locale.ENGLISH, prices: Boolean = true, company: CompanyProfile = CompanyProfile(name = "BTP Corne", phone = "77 00 00 00")): ReportDocument {
        val report = ProjectCosting.compute(items, book, project.costSettings, djf.decimals)
        return ReportBuilder.build(project, items, report, djf, company, FakeText(locale), prices)
    }

    // ------------------------------------------------------------ builder

    @Test
    fun `sections follow the phase order and number their lines`() {
        val d = doc()
        assertEquals(listOf("earthworks", "superstructure", "custom"), d.sections.map { it.title })
        assertEquals(listOf("1.1", "2.1", "2.2", "3.1"), d.sections.flatMap { s -> s.rows.map { it.ref } })
        assertEquals(listOf("Slab", "Beam"), d.sections[1].rows.map { it.description })
    }

    @Test
    fun `totals match the cost engine and end with the grand total`() {
        val d = doc()
        val report = ProjectCosting.compute(items, book, project.costSettings, 0)
        val b = (report.breakdown as CalcResult.Success).value
        assertEquals(b.grandTotal, d.grandTotal)
        assertTrue(d.totals.last().grand)
        // cement 21 bags = 52 500, sand 1.25 m³ = 10 000, site installation 150 000
        assertEquals(BigDecimal("212500"), d.totals.first().amount)
        val amounts = d.materials.mapNotNull { it.amount } + d.sections.flatMap { s -> s.rows.mapNotNull { it.amount } }
        assertEquals(d.totals.first().amount, amounts.fold(BigDecimal.ZERO, BigDecimal::add))
        assertEquals(listOf("MATERIALS_TOTAL", "LABOR_PERCENT (30 %)", "SUBTOTAL", "CONTINGENCY (5 %)", "TOTAL_BEFORE_TAX", "TAX (10 %)", "GRAND_TOTAL"),
            d.totals.map { it.label })
        assertNotNull(d.amountInWords)
    }

    @Test
    fun `unpriced materials are flagged and counted, ready-mix concrete is information only`() {
        val d = doc()
        val exc = d.materials.single { it.name == "excavation" }
        assertTrue(exc.unpriced)
        assertNull(exc.amount)
        val concrete = d.materials.single { it.name == "concrete" }
        assertTrue(concrete.infoOnly)
        assertFalse(concrete.unpriced)
        assertEquals("1 unpriced", d.unpricedNote)
    }

    @Test
    fun `a take-off carries quantities but no prices or totals`() {
        val d = doc(prices = false)
        assertEquals("Quantity take-off", d.title)
        assertTrue(d.totals.isEmpty())
        assertNull(d.amountInWords)
        assertTrue(d.materials.all { it.amount == null && it.unitPrice == null && !it.unpriced })
        assertEquals(21.0, d.materials.single { it.name == "cement" }.packs)
        assertTrue(d.sections.flatMap { it.rows }.all { it.amount == null })
        assertFalse(d.info.any { it.label == "Currency" })
    }

    @Test
    fun `an empty project still builds`() {
        val report = ProjectCosting.compute(emptyList(), book, ProjectCostSettings(), 0)
        val d = ReportBuilder.build(project, emptyList(), report, djf, CompanyProfile(), FakeText(Locale.FRENCH), true)
        assertTrue(d.sections.isEmpty())
        assertEquals(BigDecimal.ZERO, d.grandTotal)
        CsvWriter.write(d)
        WhatsAppText.write(d)
    }

    @Test
    fun `file names are safe on every file system`() {
        val d = doc().copy(projectName = "Villa: A/B \"test\"?  ")
        assertEquals("Estimate - Villa_ A_B _test__ - 2026-12-08", ReportBuilder.fileName(d, "2026-12-08"))
        assertEquals("Estimate - - 2026-12-08", ReportBuilder.fileName(d.copy(projectName = ""), "2026-12-08"))
    }

    // ---------------------------------------------------------------- CSV

    @Test
    fun `French CSV uses semicolons and decimal commas, with a BOM`() {
        val csv = CsvWriter.write(doc(Locale.FRENCH))
        assertTrue(csv.startsWith("﻿Devis estimatif;Villa Haramous\r\n"))
        assertTrue(csv.contains("\r\nsand;1,25;m3;1,25;m3;8000;10000;\r\n"), csv)
        assertTrue(csv.contains("\"Site installation, \"\"lump\"\"\""))
        assertTrue(csv.lines().none { it.contains(' ') }, "numbers must not carry grouping spaces")
    }

    @Test
    fun `English CSV uses commas and quotes cells that contain one`() {
        val csv = CsvWriter.write(doc(Locale.ENGLISH))
        assertTrue(csv.contains("\r\ncement,1030,kg,21,bag,2500,52500,\r\n"), csv)
        assertTrue(csv.contains("\r\n3.1,\"Site installation, \"\"lump\"\"\",1,forfait,150000,150000\r\n"), csv)
        assertTrue(csv.contains("GRAND_TOTAL,"))
    }

    @Test
    fun `CSV cells cannot smuggle spreadsheet formulas`() {
        assertEquals("'=HYPERLINK(1)", CsvWriter.escape("=HYPERLINK(1)", ','))
        assertEquals("'@cmd", CsvWriter.escape("@cmd", ';'))
        assertEquals("-12.5", CsvWriter.escape("-12.5", ','))
        assertEquals("-12,5", CsvWriter.escape("-12,5", ';'))
        assertEquals("\"a;b\"", CsvWriter.escape("a;b", ';'))
        assertEquals("\"line\nbreak\"", CsvWriter.escape("line\nbreak", ','))
    }

    // ----------------------------------------------------------- WhatsApp

    @Test
    fun `WhatsApp summary lists materials and ends with the bold grand total`() {
        val d = doc()
        val text = WhatsAppText.write(d)
        assertTrue(text.startsWith("*Estimate: Villa Haramous*\nM. Ali · Haramous · 2026-12-08\n"), text)
        assertTrue(text.contains("• cement: 1,030 kg → 21 bag = 52\u00A0500\u00A0Fdj"), text)
        assertTrue(text.contains("*GRAND_TOTAL: "), text)
        assertTrue(text.contains("_1 unpriced_"))
        assertTrue(text.contains("BTP Corne · 77 00 00 00"))
    }

    @Test
    fun `WhatsApp take-off has no prices`() {
        val text = WhatsAppText.write(doc(prices = false))
        assertFalse(text.contains("Fdj"), text)
        assertFalse(text.contains("GRAND_TOTAL"))
    }

    // ------------------------------------------------------ amount in words

    @ParameterizedTest
    @CsvSource(
        "0, zero", "7, seven", "15, fifteen", "21, twenty-one", "100, one hundred", "101, one hundred one",
        "1000, one thousand", "120000, one hundred twenty thousand",
        "1234567, one million two hundred thirty-four thousand five hundred sixty-seven",
        "2000000000, two billion",
    )
    fun `English words`(n: Long, words: String) = assertEquals(words, AmountInWords.english(n))

    @ParameterizedTest
    @CsvSource(
        "0, zéro", "1, un", "17, dix-sept", "21, vingt et un", "22, vingt-deux", "71, soixante et onze", "72, soixante-douze",
        "80, quatre-vingts", "81, quatre-vingt-un", "91, quatre-vingt-onze", "99, quatre-vingt-dix-neuf",
        "100, cent", "101, cent un", "200, deux cents", "201, deux cent un", "1000, mille", "1001, mille un",
        "2000, deux mille", "80000, quatre-vingt mille", "200000, deux cent mille", "1000000, un million",
        "2000000, deux millions", "280000000, deux cent quatre-vingts millions",
        "1500000000, un milliard cinq cents millions", "150000, cent cinquante mille",
        "1234567, un million deux cent trente-quatre mille cinq cent soixante-sept",
    )
    fun `French words`(n: Long, words: String) = assertEquals(words, AmountInWords.french(n))

    @Test
    fun `cents are written as a fraction`() {
        assertEquals("twelve and 50/100", AmountInWords.of(BigDecimal("12.5"), 2, "en"))
        assertEquals("douze et 005/1000", AmountInWords.of(BigDecimal("12.005"), 3, "fr"))
        assertEquals("twelve", AmountInWords.of(BigDecimal("12.00"), 2, "en"))
        assertNull(AmountInWords.of(BigDecimal("-1"), 0, "en"))
        assertNull(AmountInWords.of(BigDecimal("1e18"), 0, "en"))
    }

    @Test
    fun `every amount up to a million can be spelled in both languages`() {
        var n = 0L
        while (n < 1_000_000) {
            val en = AmountInWords.english(n)
            val fr = AmountInWords.french(n)
            assertFalse(en.contains("  ") || fr.contains("  ") || fr.startsWith("un mille"), "$n: $en / $fr")
            n += 997
        }
        assertEquals(CostEngine.FIELD_TAX, "tax")
    }
}
