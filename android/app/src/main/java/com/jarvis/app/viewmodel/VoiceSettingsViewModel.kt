package com.jarvis.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.app.voice.VoicePreferences
import com.jarvis.app.voice.VoicePreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class VoiceSettingsViewModel @Inject constructor(
    private val repo: VoicePreferencesRepository
) : ViewModel() {

    val prefs: StateFlow<VoicePreferences> = repo.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VoicePreferences()
    )

    fun setVoiceResponsesEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setVoiceResponsesEnabled(enabled) }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { repo.setSpeechRate(rate) }
    }

    fun setSpeechPitch(pitch: Float) {
        viewModelScope.launch { repo.setSpeechPitch(pitch) }
    }

    fun setRecognitionLanguage(language: String) {
        viewModelScope.launch { repo.setRecognitionLanguage(language) }
    }
}
