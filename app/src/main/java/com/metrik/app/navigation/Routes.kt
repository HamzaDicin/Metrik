package com.metrik.app.navigation

import kotlinx.serialization.Serializable

/** Type-safe navigation routes. Arguments are carried as typed properties. */
@Serializable data object HomeRoute
@Serializable data object CalculatorHubRoute
@Serializable data object ProjectsRoute
@Serializable data object SettingsRoute

/** @param type the [com.metrik.domain.model.CalculatorType] name. */
@Serializable data class CalculatorRoute(val type: String)
