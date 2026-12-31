package com.lifeos.feature.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.domain.repository.PlannerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Shared by the Planner and Routine screens. */
@HiltViewModel
class PlanViewModel @Inject constructor(private val repository: PlannerRepository) : ViewModel() {
    val data = repository.plan().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun edit(action: suspend PlannerRepository.() -> Unit) {
        viewModelScope.launch { repository.action() }
    }
}
