package com.jarvis.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.app.data.local.entity.ReminderEntity
import com.jarvis.app.data.local.entity.RoutineEntity
import com.jarvis.app.data.local.entity.TaskEntity
import com.jarvis.app.data.repository.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class TaskUiState(
    val pendingTasks: List<TaskEntity>    = emptyList(),
    val completedTasks: List<TaskEntity>  = emptyList(),
    val upcomingReminders: List<ReminderEntity> = emptyList(),
    val routines: List<RoutineEntity>     = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    // Dialog state
    val showAddTaskDialog: Boolean = false,
    val showAddReminderDialog: Boolean = false,
    val showAddRoutineDialog: Boolean = false
)

@HiltViewModel
class TaskViewModel @Inject constructor(
    private val repo: TaskRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TaskUiState())
    val uiState: StateFlow<TaskUiState> = _uiState.asStateFlow()

    init {
        observeData()
    }

    private fun observeData() {
        viewModelScope.launch {
            repo.observePendingTasks().collect { tasks ->
                _uiState.update { it.copy(pendingTasks = tasks) }
            }
        }
        viewModelScope.launch {
            repo.observeCompletedTasks().collect { tasks ->
                _uiState.update { it.copy(completedTasks = tasks) }
            }
        }
        viewModelScope.launch {
            repo.observeUpcomingReminders().collect { reminders ->
                _uiState.update { it.copy(upcomingReminders = reminders) }
            }
        }
        viewModelScope.launch {
            repo.observeRoutines().collect { routines ->
                _uiState.update { it.copy(routines = routines) }
            }
        }
    }

    // ── Task actions ─────────────────────────────────────────────────────────

    fun createTask(title: String, description: String?, priority: String, dueAt: Long?) {
        if (title.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Task title is required") }
            return
        }
        viewModelScope.launch {
            runCatching { repo.createTask(title, description, priority, dueAt) }
                .onSuccess { _uiState.update { it.copy(showAddTaskDialog = false, successMessage = "Task created") } }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message) } }
        }
    }

    fun completeTask(id: String) {
        viewModelScope.launch {
            runCatching { repo.completeTask(id) }
                .onSuccess { _uiState.update { it.copy(successMessage = "Task completed") } }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message) } }
        }
    }

    fun cancelTask(id: String) {
        viewModelScope.launch { runCatching { repo.cancelTask(id) } }
    }

    // ── Reminder actions ─────────────────────────────────────────────────────

    fun createReminder(title: String, description: String?, scheduledAtMs: Long) {
        if (title.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Reminder title is required") }
            return
        }
        viewModelScope.launch {
            runCatching { repo.createReminder(title, description, scheduledAtMs) }
                .onSuccess { _uiState.update { it.copy(showAddReminderDialog = false, successMessage = "Reminder scheduled") } }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message) } }
        }
    }

    fun postponeReminder(id: String, minutes: Long = 15) {
        viewModelScope.launch {
            runCatching { repo.postponeReminder(id, minutes) }
                .onSuccess { _uiState.update { it.copy(successMessage = "Reminder postponed ${minutes}m") } }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message) } }
        }
    }

    fun cancelReminder(id: String) {
        viewModelScope.launch {
            runCatching { repo.cancelReminder(id) }
                .onSuccess { _uiState.update { it.copy(successMessage = "Reminder cancelled") } }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message) } }
        }
    }

    // ── Routine actions ──────────────────────────────────────────────────────

    fun createRoutine(title: String, description: String?, recurrence: String, time: String) {
        if (title.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Routine title is required") }
            return
        }
        viewModelScope.launch {
            runCatching { repo.createRoutine(title, description, recurrence, time) }
                .onSuccess { _uiState.update { it.copy(showAddRoutineDialog = false, successMessage = "Routine created") } }
                .onFailure { e -> _uiState.update { it.copy(errorMessage = e.message) } }
        }
    }

    fun toggleRoutine(id: String, enabled: Boolean) {
        viewModelScope.launch { runCatching { repo.toggleRoutine(id, enabled) } }
    }

    fun deleteRoutine(id: String) {
        viewModelScope.launch { runCatching { repo.deleteRoutine(id) } }
    }

    // ── Dialog helpers ───────────────────────────────────────────────────────

    fun showAddTask()     { _uiState.update { it.copy(showAddTaskDialog = true) } }
    fun dismissAddTask()  { _uiState.update { it.copy(showAddTaskDialog = false) } }
    fun showAddReminder() { _uiState.update { it.copy(showAddReminderDialog = true) } }
    fun dismissAddReminder() { _uiState.update { it.copy(showAddReminderDialog = false) } }
    fun showAddRoutine()  { _uiState.update { it.copy(showAddRoutineDialog = true) } }
    fun dismissAddRoutine() { _uiState.update { it.copy(showAddRoutineDialog = false) } }
    fun clearMessages()   { _uiState.update { it.copy(errorMessage = null, successMessage = null) } }
}
