package com.jarvis.app.integrations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.app.network.model.IntegrationStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class IntegrationsUiState(
    val integrations: List<IntegrationStatus> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    // Non-null while we are waiting for the OAuth browser flow to complete.
    val pendingAuthUrl: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class IntegrationViewModel @Inject constructor(
    private val repository: IntegrationRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(IntegrationsUiState())
    val uiState: StateFlow<IntegrationsUiState> = _uiState.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            runCatching { repository.getStatuses() }
                .onSuccess { _uiState.value = IntegrationsUiState(integrations = it, isLoading = false) }
                .onFailure { _uiState.value = IntegrationsUiState(isLoading = false, error = it.message) }
        }
    }

    fun connectGoogle(provider: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            runCatching { repository.beginGoogleConnect(provider) }
                .onSuccess { url -> _uiState.value = _uiState.value.copy(isLoading = false, pendingAuthUrl = url) }
                .onFailure { _uiState.value = _uiState.value.copy(isLoading = false, error = it.message) }
        }
    }

    fun clearPendingAuth() {
        _uiState.value = _uiState.value.copy(pendingAuthUrl = null)
    }

    fun disconnect(provider: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            runCatching { repository.disconnect(provider) }
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = "$provider disconnected"
                    )
                    refresh()
                }
                .onFailure { _uiState.value = _uiState.value.copy(isLoading = false, error = it.message) }
        }
    }

    fun setWeatherCity(city: String) {
        viewModelScope.launch {
            runCatching { repository.setWeatherCity(city) }
                .onSuccess {
                    _uiState.value = _uiState.value.copy(successMessage = "City saved")
                    refresh()
                }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(error = null, successMessage = null)
    }
}
