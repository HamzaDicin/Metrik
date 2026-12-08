package com.metrik.app.navigation

import kotlinx.serialization.Serializable

/** Type-safe navigation routes. Arguments are carried as typed properties. */
@Serializable data object HomeRoute
@Serializable data object CalculatorHubRoute
@Serializable data object ProjectsRoute
@Serializable data object SettingsRoute

/**
 * @param type the [com.metrik.domain.model.CalculatorType] name.
 * @param projectId project to save into by default (-1: none chosen yet).
 * @param itemId BOQ item being edited (-1: new calculation).
 */
@Serializable data class CalculatorRoute(val type: String, val projectId: Long = -1, val itemId: Long = -1)

/** @param projectId -1 creates a new project. */
@Serializable data class ProjectEditRoute(val projectId: Long = -1)
@Serializable data class ProjectDetailRoute(val projectId: Long)
@Serializable data class CustomItemRoute(val projectId: Long, val itemId: Long = -1)

/** @param currencyCode price book to open (empty: default currency). */
@Serializable data class PriceBookRoute(val currencyCode: String = "")
@Serializable data object CustomCurrenciesRoute
