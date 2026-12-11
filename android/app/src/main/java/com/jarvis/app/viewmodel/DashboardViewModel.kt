package com.jarvis.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.app.briefing.BriefingBuilder
import com.jarvis.app.briefing.BriefingData
import com.jarvis.app.briefing.BriefingType
import com.jarvis.app.data.local.dao.ReminderDao
import com.jarvis.app.data.local.dao.RoutineDao
import com.jarvis.app.data.local.dao.TaskDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

data class DashboardUiState(
    val briefingData: BriefingData? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val taskDao: TaskDao,
    private val reminderDao: ReminderDao,
    private val routineDao: RoutineDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init { load() }

    fun refresh() { load() }

    private fun load() {
        viewModelScope.launch {
            _uiState.value = DashboardUiState(isLoading = true)
            try {
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                val type = if (hour < 17) BriefingType.MORNING else BriefingType.EVENING
                val data = BriefingBuilder.build(taskDao, reminderDao, routineDao, type)
                _uiState.value = DashboardUiState(briefingData = data, isLoading = false)
            } catch (e: Exception) {
                _uiState.value = DashboardUiState(isLoading = false, error = e.localizedMessage)
            }
        }
    }
}
