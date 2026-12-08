package com.metrik.app.ui.calculators.form

import com.metrik.app.R
import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.Field
import com.metrik.domain.calculator.earthworks.EarthworksCalculator
import com.metrik.domain.calculator.earthworks.EarthworksInput
import com.metrik.domain.calculator.earthworks.ExcavationType
import com.metrik.domain.model.CalculatorType

object EarthworksSpec : CalculatorSpec {
    override val type = CalculatorType.EARTHWORKS
    const val KIND = "excavation"

    private val labels = mapOf(
        ExcavationType.TRENCH to R.string.excavation_trench,
        ExcavationType.PIT to R.string.excavation_pit,
        ExcavationType.SITE_STRIP to R.string.excavation_strip,
    )

    override val choices = listOf(
        ChoiceSpec(KIND, R.string.choice_excavation, labels.map { (k, v) -> ChoiceOption(k.name, v) }, ExcavationType.TRENCH.name),
    )

    private val length = lengthField(Field.LENGTH, R.string.field_length, "20", "L")
    private val width = lengthField(Field.WIDTH, R.string.field_width, "0.6", "W")
    private val depth = lengthField(Field.DEPTH, R.string.field_depth, "0.8", "D")
    private val count = intField(Field.COUNT, R.string.field_count, "1")
    private val swell = percentField(Field.SWELL, R.string.field_swell, "25")
    private val backfill = numberField(Field.BACKFILL, R.string.field_backfill, "0", "m³", helper = R.string.helper_backfill)
    private val compaction = numberField(Field.COMPACTION, R.string.field_compaction, "1.3", "×")
    private val truck = numberField(Field.TRUCK_CAPACITY, R.string.field_truck, "10", "m³")

    override val allFields = listOf(length, width, depth, count, swell, backfill, compaction, truck)
    override fun visibleFields(form: FormState) = allFields

    private fun kind(form: FormState) = ExcavationType.entries.firstOrNull { it.name == form[KIND] } ?: ExcavationType.TRENCH

    override fun compute(form: FormState): CalcResult<CalcOutput> {
        val p = ParsedForm(form)
        val input = EarthworksInput(
            kind(form), p.meters(length.id), p.meters(width.id), p.meters(depth.id), p.int(count.id),
            p.number(swell.id), p.number(backfill.id), p.number(compaction.id), p.number(truck.id),
        )
        return when (val r = EarthworksCalculator.calculate(input)) {
            is CalcResult.Invalid -> r
            is CalcResult.Success -> {
                val v = r.value
                val rows = buildList {
                    add(ResultRow(R.string.res_bank_volume, v.bankVolumeM3, ResultUnit.M3, highlight = true))
                    add(ResultRow(R.string.res_loose_volume, v.looseVolumeM3, ResultUnit.M3))
                    add(ResultRow(R.string.res_trucks_all, v.truckLoadsAll.toDouble(), ResultUnit.TRUCKS, highlight = true))
                    if (v.backfillLooseM3 > 0) {
                        add(ResultRow(R.string.res_backfill_loose, v.backfillLooseM3, ResultUnit.M3))
                        add(ResultRow(R.string.res_surplus, v.surplusLooseM3, ResultUnit.M3))
                        add(ResultRow(R.string.res_trucks_surplus, v.truckLoadsSurplus.toDouble(), ResultUnit.TRUCKS))
                        if (v.importLooseM3 > 0) add(ResultRow(R.string.res_import_fill, v.importLooseM3, ResultUnit.M3, highlight = true))
                    }
                }
                CalcResult.Success(CalcOutput(rows, v.materials(), r.warnings), r.warnings)
            }
        }
    }

    override fun diagram(form: FormState): DiagramModel {
        val p = ParsedForm(form)
        val k = when (kind(form)) {
            ExcavationType.TRENCH -> DiagramModel.BoxKind.TRENCH
            ExcavationType.PIT -> DiagramModel.BoxKind.PIT
            ExcavationType.SITE_STRIP -> DiagramModel.BoxKind.STRIP
        }
        return DiagramModel.Box(k, p.meters(length.id), p.meters(width.id), p.meters(depth.id),
            mapOf("L" to form.labelOf(length), "W" to form.labelOf(width), "D" to form.labelOf(depth)))
    }

    override fun titleRes(form: FormState) = labels.getValue(kind(form))
}
