package com.jarvis.app.voice

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class VoicePreferences(
    val voiceResponsesEnabled: Boolean = true,
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val recognitionLanguage: String = "en-US"
)

@Singleton
class VoicePreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    val preferences: Flow<VoicePreferences> = dataStore.data.map { prefs ->
        VoicePreferences(
            voiceResponsesEnabled = prefs[Keys.VOICE_RESPONSES_ENABLED] ?: true,
            speechRate            = prefs[Keys.SPEECH_RATE]             ?: 1.0f,
            speechPitch           = prefs[Keys.SPEECH_PITCH]            ?: 1.0f,
            recognitionLanguage   = prefs[Keys.RECOGNITION_LANGUAGE]    ?: "en-US"
        )
    }

    suspend fun setVoiceResponsesEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.VOICE_RESPONSES_ENABLED] = enabled }
    }

    suspend fun setSpeechRate(rate: Float) {
        dataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setSpeechPitch(pitch: Float) {
        dataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setRecognitionLanguage(language: String) {
        dataStore.edit { it[Keys.RECOGNITION_LANGUAGE] = language }
    }

    private object Keys {
        val VOICE_RESPONSES_ENABLED = booleanPreferencesKey("voice_responses_enabled")
        val SPEECH_RATE             = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH            = floatPreferencesKey("speech_pitch")
        val RECOGNITION_LANGUAGE    = stringPreferencesKey("recognition_language")
    }
}
