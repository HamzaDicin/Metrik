package com.metrik.domain.calculator

import com.metrik.domain.calculator.common.CalcResult
import com.metrik.domain.calculator.common.FieldError
import com.metrik.domain.calculator.common.Problem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail

fun assertNear(expected: Double, actual: Double, tol: Double = 1e-6, msg: String? = null) =
    assertEquals(expected, actual, tol, msg)

fun <T> CalcResult<T>.ok(): CalcResult.Success<T> = when (this) {
    is CalcResult.Success -> this
    is CalcResult.Invalid -> fail("Expected success but got $errors")
}

fun <T> CalcResult<T>.errors(): List<FieldError> = when (this) {
    is CalcResult.Invalid -> errors
    is CalcResult.Success -> fail("Expected validation errors but got $value")
}

fun <T> CalcResult<T>.assertError(field: String, problem: Problem) {
    val errs = errors()
    assertTrue(errs.any { it.field == field && it.problem == problem }, "Expected $field/$problem in $errs")
}
