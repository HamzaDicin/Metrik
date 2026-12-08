package com.metrik.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrik.domain.project.ProjectRepository
import com.metrik.domain.project.ProjectSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(projects: ProjectRepository) : ViewModel() {
    /** Three most recently changed active projects. */
    val recent: StateFlow<List<ProjectSummary>> = projects.observeProjects(archived = false)
        .map { list -> list.sortedByDescending { it.project.updatedAt }.take(3) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
