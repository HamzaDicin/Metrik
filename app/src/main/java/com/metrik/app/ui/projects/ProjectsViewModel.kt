package com.metrik.app.ui.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrik.domain.project.ProjectRepository
import com.metrik.domain.project.ProjectSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProjectsViewModel @Inject constructor(private val repository: ProjectRepository) : ViewModel() {

    val showArchived = MutableStateFlow(false)

    /** null while loading. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val projects: StateFlow<List<ProjectSummary>?> = showArchived
        .flatMapLatest { archived -> repository.observeProjects(archived).map<List<ProjectSummary>, List<ProjectSummary>?> { it } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setShowArchived(archived: Boolean) { showArchived.value = archived }
    fun duplicate(id: Long, newName: String) = viewModelScope.launch { repository.duplicate(id, newName) }
    fun setArchived(id: Long, archived: Boolean) = viewModelScope.launch { repository.setArchived(id, archived) }
    fun delete(id: Long) = viewModelScope.launch { repository.delete(id) }
}
