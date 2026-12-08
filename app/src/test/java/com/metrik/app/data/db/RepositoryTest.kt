package com.metrik.app.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.metrik.app.data.repository.IdClock
import com.metrik.app.data.repository.LocalBoqRepository
import com.metrik.app.data.repository.LocalCustomCurrencyRepository
import com.metrik.app.data.repository.LocalPriceBookRepository
import com.metrik.app.data.repository.LocalProjectRepository
import com.metrik.domain.calculator.common.MaterialAggregator
import com.metrik.domain.calculator.common.MaterialLine
import com.metrik.domain.calculator.common.MaterialType
import com.metrik.domain.cost.ProjectCosting
import com.metrik.domain.currency.Currency
import com.metrik.domain.model.CalculatorType
import com.metrik.domain.model.WorkPhase
import com.metrik.domain.pricebook.DefaultPriceBook
import com.metrik.domain.project.BoqItem
import com.metrik.domain.project.BoqItemKind
import com.metrik.domain.project.CustomLine
import com.metrik.domain.project.LaborMode
import com.metrik.domain.project.Project
import com.metrik.domain.project.ProjectCostSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal

private class FakeClock : IdClock {
    private var t = 1_000L
    private var n = 0
    override fun now() = ++t
    override fun newUuid() = "uuid-${++n}"
}

@RunWith(AndroidJUnit4::class)
class RepositoryTest {

    private lateinit var db: MetrikDatabase
    private lateinit var projects: LocalProjectRepository
    private lateinit var boq: LocalBoqRepository
    private lateinit var prices: LocalPriceBookRepository
    private lateinit var currencies: LocalCustomCurrencyRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MetrikDatabase::class.java).allowMainThreadQueries().build()
        val clock = FakeClock()
        projects = LocalProjectRepository(db, clock)
        boq = LocalBoqRepository(db, clock)
        prices = LocalPriceBookRepository(db, clock)
        currencies = LocalCustomCurrencyRepository(db)
    }

    @After
    fun tearDown() = db.close()

    private fun project(name: String = "Villa Haramous") = Project(
        uuid = "", name = name, client = "M. Ali", location = "Djibouti", dateEpochDay = 20_430,
        currencyCode = "DJF", costSettings = ProjectCostSettings(LaborMode.PERCENT, 20.0, 5.0, 10.0),
        createdAt = 0, updatedAt = 0,
    )

    private fun calcItem(projectId: Long, phase: WorkPhase, vararg m: MaterialLine) = BoqItem(
        uuid = "", projectId = projectId, phase = phase, kind = BoqItemKind.CALCULATION, title = "Semelles S1",
        calculatorType = CalculatorType.CONCRETE, inputJson = """{"shape":"footing"}""", summary = "5.4 m³",
        materials = m.toList(), createdAt = 0, updatedAt = 0,
    )

    @Test
    fun `create and read a project with its settings`() = runBlocking {
        val id = projects.create(project())
        val p = projects.observeProject(id).first()!!
        assertEquals("Villa Haramous", p.name)
        assertEquals("DJF", p.currencyCode)
        assertEquals(20.0, p.costSettings.laborValue, 0.0)
        assertTrue(p.uuid.isNotBlank())
        assertEquals(p.createdAt, p.updatedAt)
    }

    @Test
    fun `items keep their materials and order within a phase`() = runBlocking {
        val pid = projects.create(project())
        boq.save(calcItem(pid, WorkPhase.SUBSTRUCTURE, MaterialLine(MaterialType.CEMENT, 400.0), MaterialLine(MaterialType.SAND, 0.5)))
        boq.save(calcItem(pid, WorkPhase.SUBSTRUCTURE, MaterialLine(MaterialType.CEMENT, 300.0)))
        boq.save(calcItem(pid, WorkPhase.EARTHWORKS, MaterialLine(MaterialType.EXCAVATION, 12.0)))

        val items = boq.observeItems(pid).first()
        assertEquals(3, items.size)
        assertEquals(WorkPhase.EARTHWORKS, items.first().phase) // phase order
        val sub = items.filter { it.phase == WorkPhase.SUBSTRUCTURE }
        assertEquals(listOf(0, 1), sub.map { it.sortOrder })
        assertEquals(2, sub.first().materials.size)
        assertEquals("""{"shape":"footing"}""", sub.first().inputJson)

        val cement = MaterialAggregator.aggregate(items.flatMap { it.materials }).first { it.type == MaterialType.CEMENT }
        assertEquals(700.0, cement.quantity, 1e-9)
        assertEquals(3, projects.observeProjects().first().single().itemCount)
    }

    @Test
    fun `editing an item replaces its materials`() = runBlocking {
        val pid = projects.create(project())
        val id = boq.save(calcItem(pid, WorkPhase.SUBSTRUCTURE, MaterialLine(MaterialType.CEMENT, 400.0), MaterialLine(MaterialType.SAND, 0.5)))
        val item = boq.getItem(id)!!
        boq.save(item.copy(title = "S1 (révisé)", materials = listOf(MaterialLine(MaterialType.CEMENT, 450.0))))
        val updated = boq.getItem(id)!!
        assertEquals("S1 (révisé)", updated.title)
        assertEquals(listOf(MaterialLine(MaterialType.CEMENT, 450.0)), updated.materials)
        assertEquals(item.uuid, updated.uuid)
    }

    @Test
    fun `custom lines round-trip`() = runBlocking {
        val pid = projects.create(project())
        val id = boq.save(
            BoqItem(uuid = "", projectId = pid, phase = WorkPhase.CUSTOM, kind = BoqItemKind.CUSTOM, title = "Installation de chantier",
                custom = CustomLine(1.0, "forfait", 150_000.0, 0.0), createdAt = 0, updatedAt = 0),
        )
        assertEquals(CustomLine(1.0, "forfait", 150_000.0, 0.0), boq.getItem(id)!!.custom)
    }

    @Test
    fun `duplicate copies items and materials with fresh ids`() = runBlocking {
        val pid = projects.create(project())
        val itemId = boq.save(calcItem(pid, WorkPhase.MASONRY, MaterialLine(MaterialType.BLOCK, 300.0, "40x20x15")))
        projects.setArchived(pid, true)

        val copyId = projects.duplicate(pid, "Villa Haramous — variante B")
        assertNotEquals(pid, copyId)
        val copy = projects.observeProject(copyId).first()!!
        assertEquals("Villa Haramous — variante B", copy.name)
        assertFalse(copy.archived)
        val copyItems = boq.observeItems(copyId).first()
        assertEquals(1, copyItems.size)
        assertNotEquals(itemId, copyItems.single().id)
        assertEquals(MaterialLine(MaterialType.BLOCK, 300.0, "40x20x15"), copyItems.single().materials.single())
        // Editing the copy leaves the original intact.
        boq.save(copyItems.single().copy(materials = emptyList()))
        assertEquals(1, boq.getItem(itemId)!!.materials.size)
    }

    @Test
    fun `archive filters lists and delete cascades`() = runBlocking {
        val keep = projects.create(project("Active"))
        val old = projects.create(project("Old"))
        val itemId = boq.save(calcItem(old, WorkPhase.FINISHING, MaterialLine(MaterialType.PAINT, 20.0)))
        projects.setArchived(old, true)

        assertEquals(listOf("Active"), projects.observeProjects(archived = false).first().map { it.project.name })
        assertEquals(listOf("Old"), projects.observeProjects(archived = true).first().map { it.project.name })

        projects.delete(old)
        assertNull(boq.getItem(itemId))
        assertEquals(0, db.query("SELECT * FROM boq_materials", null).use { it.count })
        assertEquals(keep, projects.observeProjects().first().single().project.id)
    }

    @Test
    fun `saving an item moves the project to the top of the list`() = runBlocking {
        val a = projects.create(project("A"))
        projects.create(project("B"))
        assertEquals("B", projects.observeProjects().first().first().project.name)
        boq.save(calcItem(a, WorkPhase.SUBSTRUCTURE, MaterialLine(MaterialType.CEMENT, 1.0)))
        assertEquals("A", projects.observeProjects().first().first().project.name)
    }

    @Test
    fun `price book is seeded once per currency and keeps user prices`() = runBlocking {
        prices.ensureSeeded("DJF")
        val seeded = prices.observe("DJF").first()
        assertEquals(DefaultPriceBook.items("DJF").size, seeded.size)

        val cement = seeded.first { it.materialType == MaterialType.CEMENT }
        prices.upsert(cement.copy(price = 2500.0))
        prices.ensureSeeded("DJF") // second launch: must not reset prices or duplicate rows
        val again = prices.observe("DJF").first()
        assertEquals(seeded.size, again.size)
        assertEquals(2500.0, again.first { it.materialType == MaterialType.CEMENT }.price, 0.0)

        prices.ensureSeeded("XOF")
        assertEquals(seeded.size, prices.observe("XOF").first().size)
        assertTrue(prices.observe("XOF").first().all { it.price == 0.0 })
    }

    @Test
    fun `project costing from stored data`() = runBlocking {
        prices.ensureSeeded("DJF")
        prices.observe("DJF").first().first { it.materialType == MaterialType.CEMENT }.let { prices.upsert(it.copy(price = 2500.0)) }
        val pid = projects.create(project())
        boq.save(calcItem(pid, WorkPhase.SUBSTRUCTURE, MaterialLine(MaterialType.CEMENT, 480.0)))
        boq.save(calcItem(pid, WorkPhase.SUPERSTRUCTURE, MaterialLine(MaterialType.CEMENT, 20.0)))

        val p = projects.observeProject(pid).first()!!
        val report = ProjectCosting.compute(boq.observeItems(pid).first(), prices.observe("DJF").first(), p.costSettings, 0)
        val b = (report.breakdown as com.metrik.domain.calculator.common.CalcResult.Success).value
        // 500 kg = 10 bags × 2 500 = 25 000; labour 20 % = 5 000; contingency 5 % = 1 500; TVA 10 % = 3 150
        assertEquals(BigDecimal("25000"), b.materials)
        assertEquals(BigDecimal("34650"), b.grandTotal)
    }

    @Test
    fun `custom currencies are stored but built-in codes are refused`() = runBlocking {
        currencies.save(Currency.custom("ZWG", "ZiG", "Zimbabwe Gold"))
        assertEquals(listOf("ZWG"), currencies.observe().first().map { it.code })
        val refused = runCatching { currencies.save(Currency.custom("USD", "$", "Fake dollar")) }
        assertTrue(refused.isFailure)
        currencies.delete("ZWG")
        assertTrue(currencies.observe().first().isEmpty())
    }

    @Test
    fun `blank project names are refused`() = runBlocking {
        assertTrue(runCatching { projects.create(project(" ")) }.isFailure)
    }
}
