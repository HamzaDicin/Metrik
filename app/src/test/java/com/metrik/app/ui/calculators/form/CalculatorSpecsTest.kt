package com.metrik.app.ui.calculators.form

import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.convert.LengthUnit
import com.metrik.domain.model.CalculatorType
import com.metrik.domain.model.UnitSystem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import kotlin.random.Random

/**
 * Checks every calculator screen definition against its domain calculator:
 * defaults compute in both unit systems and every mode, each blank input is
 * flagged under its own field, and random text never throws.
 */
class CalculatorSpecsTest {

    private val specs = CalculatorType.entries.mapNotNull { Specs.of(it) }

    /** Every combination of choice values (mode, shape, element…) reachable from the defaults. */
    private fun modes(spec: CalculatorSpec, units: UnitSystem): List<FormState> {
        var forms = listOf(initialForm(spec.allFields, spec.choices, units))
        spec.choices.forEach { c ->
            forms = forms.flatMap { f -> c.options.map { o -> f.with(c.id, o.value) } }
        }
        return forms
    }

    private fun describe(spec: CalculatorSpec, f: FormState) =
        "${spec.type} " + spec.choices.joinToString { "${it.id}=${f[it.id]}" }

    @ParameterizedTest
    @EnumSource(UnitSystem::class)
    fun `defaults compute in every mode`(units: UnitSystem) {
        specs.forEach { spec ->
            modes(spec, units).forEach { f ->
                when (val r = spec.compute(f)) {
                    is CalcResult.Invalid -> fail<Unit>("${describe(spec, f)} ($units) invalid: ${r.errors}")
                    is CalcResult.Success -> {
                        assertTrue(r.value.rows.isNotEmpty(), describe(spec, f))
                        r.value.rows.forEach { row -> assertTrue(row.value.isFinite() && row.value >= 0, "${describe(spec, f)} ${row}") }
                        assertTrue(r.value.materials.isNotEmpty(), "no materials: ${describe(spec, f)}")
                    }
                }
                spec.diagram(f) // must not throw
            }
        }
    }

    @Test
    fun `imperial defaults give the same quantities as metric`() {
        specs.forEach { spec ->
            val m = spec.compute(initialForm(spec.allFields, spec.choices, UnitSystem.METRIC)) as CalcResult.Success
            val i = spec.compute(initialForm(spec.allFields, spec.choices, UnitSystem.IMPERIAL)) as CalcResult.Success
            m.value.rows.zip(i.value.rows).forEach { (a, b) ->
                // Imperial defaults are rounded to 2 decimals of ft/in, so allow a small drift.
                val tol = maxOf(0.03 * a.value, 1.0)
                assertEquals(a.value, b.value, tol, "${spec.type} row ${a.label}")
            }
        }
    }

    @Test
    fun `a blank input is reported under that input`() {
        specs.forEach { spec ->
            modes(spec, UnitSystem.METRIC).forEach { base ->
                spec.visibleFields(base).filterNot { it.optional }.forEach { field ->
                    val f = base.with(field.id, "")
                    val r = spec.compute(f)
                    if (r !is CalcResult.Invalid) fail<Unit>("${describe(spec, f)}: blank ${field.id} accepted")
                    r as CalcResult.Invalid
                    assertTrue(r.errors.any { it.field == field.errorId }, "${describe(spec, f)}: blank ${field.id} reported as ${r.errors}")
                }
            }
        }
    }

    @Test
    fun `random text never throws`() {
        val rnd = Random(42)
        val samples = listOf("", "-", "0", "-5", "1e309", "abc", "3,5", "1.2.3", "999999999", "0.0001", " 12 ", "NaN", "Infinity")
        specs.forEach { spec ->
            modes(spec, UnitSystem.METRIC).forEach { base ->
                repeat(40) {
                    var f = base
                    spec.allFields.forEach { field -> if (rnd.nextInt(3) == 0) f = f.with(field.id, samples.random(rnd)) }
                    if (spec.usesOpenings) f = f.copy(openings = List(rnd.nextInt(3)) { OpeningText(samples.random(rnd), samples.random(rnd), samples.random(rnd)) })
                    try {
                        spec.compute(f)
                        spec.diagram(f)
                    } catch (e: Throwable) {
                        fail<Unit>("${describe(spec, f)} threw on ${f.values}", e)
                    }
                }
            }
        }
    }

    @Test
    fun `form survives a JSON round trip`() {
        val f = initialForm(MasonrySpec.allFields, MasonrySpec.choices, UnitSystem.IMPERIAL)
            .copy(openings = listOf(OpeningText("3", "7", "2")))
        assertEquals(f, FormState.fromJson(f.toJson()))
        assertEquals(null, FormState.fromJson("{not json"))
    }

    @Test
    fun `lengths are read in the unit chosen for the field`() {
        val f = FormState().with("x", "250").with("x" + FormState.UNIT_SUFFIX, LengthUnit.CM.name)
        assertEquals(2.5, ParsedForm(f).meters("x"), 1e-12)
        assertEquals(0.3048, ParsedForm(FormState().with("y", "1").with("y.unit", "FT")).meters("y"), 1e-12)
        assertTrue(ParsedForm(FormState()).meters("missing").isNaN())
    }

    @Test
    fun `every calculator except the converter has a spec`() {
        CalculatorType.entries.forEach { t ->
            assertEquals(t != CalculatorType.CONVERTER, Specs.of(t) != null, t.name)
        }
    }
}
