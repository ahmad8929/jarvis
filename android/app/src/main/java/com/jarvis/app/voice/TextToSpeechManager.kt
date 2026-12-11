package com.jarvis.app.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

sealed class TtsState {
    object Uninitialized : TtsState()
    object Ready : TtsState()
    object Speaking : TtsState()
    data class Error(val message: String) : TtsState()
}

class TextToSpeechManager(private val context: Context) {

    private var tts: TextToSpeech? = null

    private val _state = MutableStateFlow<TtsState>(TtsState.Uninitialized)
    val state: StateFlow<TtsState> = _state.asStateFlow()

    fun initialize() {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale.US)
                _state.value = if (result == TextToSpeech.LANG_MISSING_DATA ||
                    result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    TtsState.Error("English language data missing. Install via Android TTS settings.")
                } else {
                    TtsState.Ready
                }
                tts?.setOnUtteranceProgressListener(utteranceListener)
            } else {
                _state.value = TtsState.Error("Text-to-speech engine failed to initialize")
            }
        }
    }

    fun speak(text: String, rate: Float = 1.0f, pitch: Float = 1.0f) {
        if (_state.value !is TtsState.Ready && _state.value !is TtsState.Speaking) return
        val cleaned = cleanForSpeech(text)
        if (cleaned.isBlank()) return
        tts?.setSpeechRate(rate.coerceIn(0.5f, 2.0f))
        tts?.setPitch(pitch.coerceIn(0.5f, 2.0f))
        tts?.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
        _state.value = TtsState.Speaking
    }

    fun stop() {
        tts?.stop()
        if (_state.value is TtsState.Speaking) _state.value = TtsState.Ready
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        _state.value = TtsState.Uninitialized
    }

    private val utteranceListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            _state.value = TtsState.Speaking
        }
        override fun onDone(utteranceId: String?) {
            _state.value = TtsState.Ready
        }
        @Suppress("OVERRIDE_DEPRECATION")
        override fun onError(utteranceId: String?) {
            _state.value = TtsState.Ready
        }
    }

    // Strip markup and technical content that would sound wrong when spoken
    private fun cleanForSpeech(text: String): String = text
        .replace(Regex("```[\\s\\S]*?```"), "")
        .replace(Regex("`[^`]+`"), "")
        .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
        .replace(Regex("__([^_]+)__"), "$1")
        .replace(Regex("\\*([^*]+)\\*"), "$1")
        .replace(Regex("#{1,6}\\s+"), "")
        .replace(Regex("https?://\\S+"), "link")
        .replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1")
        .replace(Regex("[{}\\[\\]]"), "")
        .replace(Regex("\\n{2,}"), ". ")
        .replace("\n", " ")
        .trim()

    companion object {
        private const val UTTERANCE_ID = "jarvis_response"
    }
}
