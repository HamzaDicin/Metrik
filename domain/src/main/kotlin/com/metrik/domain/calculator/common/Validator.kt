package com.metrik.domain.calculator.common

/** Collects every input problem at once, so all fields can be flagged together. */
class Validator {
    private val _errors = mutableListOf<FieldError>()
    val errors: List<FieldError> get() = _errors
    val isValid: Boolean get() = _errors.isEmpty()

    private fun finite(field: String, v: Double): Boolean {
        if (v.isNaN() || v.isInfinite()) {
            _errors += FieldError(field, Problem.NOT_A_NUMBER)
            return false
        }
        return true
    }

    /** Strictly greater than zero. */
    fun positive(field: String, v: Double) {
        if (finite(field, v) && v <= 0.0) _errors += FieldError(field, Problem.MUST_BE_POSITIVE)
    }

    fun nonNegative(field: String, v: Double) {
        if (finite(field, v) && v < 0.0) _errors += FieldError(field, Problem.MUST_NOT_BE_NEGATIVE)
    }

    fun positiveInt(field: String, v: Int) {
        if (v <= 0) _errors += FieldError(field, Problem.MUST_BE_POSITIVE)
    }

    fun nonNegativeInt(field: String, v: Int) {
        if (v < 0) _errors += FieldError(field, Problem.MUST_NOT_BE_NEGATIVE)
    }

    fun range(field: String, v: Double, min: Double, max: Double) {
        if (finite(field, v) && (v < min || v > max)) _errors += FieldError(field, Problem.OUT_OF_RANGE, min, max)
    }

    /** Percentages are 0–100 (waste can't exceed 100 %). */
    fun percent(field: String, v: Double, max: Double = 100.0) = range(field, v, 0.0, max)

    /** Flags [field] when [condition] is false (geometry that doesn't fit). */
    fun fits(field: String, condition: Boolean) {
        if (!condition && _errors.none { it.field == field }) _errors += FieldError(field, Problem.TOO_LARGE_FOR_MEMBER)
    }

    fun hasError(field: String): Boolean = _errors.any { it.field == field }
}

/** Runs [checks]; computes only if every input is valid. */
inline fun <T> calculate(checks: Validator.() -> Unit, compute: () -> CalcResult.Success<T>): CalcResult<T> {
    val v = Validator().apply(checks)
    return if (v.isValid) compute() else CalcResult.Invalid(v.errors)
}
