package com.jarvis.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.app.network.api.JarvisApi
import com.jarvis.app.network.model.CreateMemoryRequest
import com.jarvis.app.network.model.Memory
import com.jarvis.app.network.model.UpdateMemoryRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MemoryUiState(
    val memories: List<Memory> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val showAddDialog: Boolean = false,
    val editingMemory: Memory? = null,
    val deleteConfirmMemory: Memory? = null
)

@HiltViewModel
class MemoryViewModel @Inject constructor(
    private val api: JarvisApi
) : ViewModel() {

    private val _uiState = MutableStateFlow(MemoryUiState())
    val uiState: StateFlow<MemoryUiState> = _uiState.asStateFlow()

    fun loadMemories() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val response = api.listMemories()
                _uiState.update { it.copy(memories = response.memories, isLoading = false) }
            } catch (e: Exception) {
                _uiState.update { it.copy(
                    isLoading = false,
                    errorMessage = "Failed to load memories. Check your connection."
                )}
            }
        }
    }

    fun createMemory(category: String, key: String, value: String) {
        if (key.isBlank() || value.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Key and value are required") }
            return
        }
        viewModelScope.launch {
            try {
                api.createMemory(CreateMemoryRequest(
                    category = category.ifBlank { "other" },
                    memoryKey = key.trim(),
                    memoryValue = value.trim()
                ))
                _uiState.update { it.copy(showAddDialog = false, successMessage = "Memory saved") }
                loadMemories()
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to save memory") }
            }
        }
    }

    fun updateMemory(id: String, newValue: String) {
        viewModelScope.launch {
            try {
                api.updateMemory(
                    id = id,
                    request = UpdateMemoryRequest(memoryValue = newValue.trim(), category = null, isActive = null)
                )
                _uiState.update { it.copy(editingMemory = null, successMessage = "Memory updated") }
                loadMemories()
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to update memory") }
            }
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            try {
                api.deleteMemory(id = id)
                _uiState.update { it.copy(deleteConfirmMemory = null, successMessage = "Memory deleted") }
                loadMemories()
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Failed to delete memory") }
            }
        }
    }

    fun showAddDialog()           { _uiState.update { it.copy(showAddDialog = true, errorMessage = null) } }
    fun dismissAddDialog()        { _uiState.update { it.copy(showAddDialog = false) } }
    fun startEditing(m: Memory)   { _uiState.update { it.copy(editingMemory = m, errorMessage = null) } }
    fun dismissEdit()             { _uiState.update { it.copy(editingMemory = null) } }
    fun requestDelete(m: Memory)  { _uiState.update { it.copy(deleteConfirmMemory = m) } }
    fun dismissDeleteConfirm()    { _uiState.update { it.copy(deleteConfirmMemory = null) } }
    fun clearMessages()           { _uiState.update { it.copy(errorMessage = null, successMessage = null) } }
}
