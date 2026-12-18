package com.jarvis.app.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    val authState: StateFlow<AuthState> = authRepository.authState

    fun register(name: String, email: String, password: String) {
        val nameT = name.trim()
        val emailT = email.trim()
        if (nameT.isBlank() || emailT.isBlank() || password.isBlank()) {
            _uiState.value = AuthUiState(errorMessage = "All fields are required")
            return
        }
        if (password.length < 8) {
            _uiState.value = AuthUiState(errorMessage = "Password must be at least 8 characters")
            return
        }
        _uiState.value = AuthUiState(isLoading = true)
        viewModelScope.launch {
            val result = authRepository.register(nameT, emailT, password)
            _uiState.value = if (result.isSuccess) {
                AuthUiState(successMessage = "Account created — please log in")
            } else {
                AuthUiState(errorMessage = friendlyError(result.exceptionOrNull(), isRegister = true))
            }
        }
    }

    fun login(email: String, password: String) {
        val emailT = email.trim()
        if (emailT.isBlank() || password.isBlank()) {
            _uiState.value = AuthUiState(errorMessage = "Email and password are required")
            return
        }
        _uiState.value = AuthUiState(isLoading = true)
        viewModelScope.launch {
            val result = authRepository.login(emailT, password)
            _uiState.value = if (result.isSuccess) {
                AuthUiState()
            } else {
                AuthUiState(errorMessage = friendlyError(result.exceptionOrNull()))
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    fun clearSuccess() {
        _uiState.value = _uiState.value.copy(successMessage = null)
    }

    private fun friendlyError(e: Throwable?, isRegister: Boolean = false): String {
        val msg = e?.message ?: return "An unexpected error occurred"
        return when {
            msg.contains("401") || msg.contains("invalid email or password", ignoreCase = true) ->
                "Invalid email or password"
            msg.contains("409") || msg.contains("already registered", ignoreCase = true) ->
                "An account with this email already exists"
            msg.contains("400") -> "Please check your input and try again"
            msg.contains("Unable to resolve host") || msg.contains("failed to connect", ignoreCase = true) ->
                "Cannot reach the server. Check your internet connection."
            msg.contains("timeout", ignoreCase = true) || msg.contains("connect timed out", ignoreCase = true) ->
                "Server is waking up — please try again in a moment."
            isRegister -> "Registration failed. Please try again."
            else -> "Sign in failed. Please try again."
        }
    }
}
