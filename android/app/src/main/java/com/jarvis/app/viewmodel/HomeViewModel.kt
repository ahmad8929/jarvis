package com.jarvis.app.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.app.auth.AuthRepository
import com.jarvis.app.auth.AuthState
import com.jarvis.app.briefing.ContextBuilder
import com.jarvis.app.data.repository.TaskRepository
import com.jarvis.app.device.DeviceActionExecutor
import com.jarvis.app.device.DeviceActionResult
import com.jarvis.app.network.api.JarvisApi
import com.jarvis.app.network.model.ActionResponse
import com.jarvis.app.network.model.AiChatRequest
import com.jarvis.app.network.model.CreateConversationRequest
import com.jarvis.app.voice.SpeechEvent
import com.jarvis.app.voice.SpeechRecognizerManager
import com.jarvis.app.voice.TextToSpeechManager
import com.jarvis.app.voice.TtsState
import com.jarvis.app.voice.VoicePreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class Message(
    val text: String,
    val isFromUser: Boolean
)

sealed class VoiceState {
    object Idle : VoiceState()
    object Listening : VoiceState()
    object Processing : VoiceState()
    object Speaking : VoiceState()
    data class Error(val message: String) : VoiceState()
}

data class HomeUiState(
    val messages: List<Message> = emptyList(),
    val inputText: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val voiceState: VoiceState = VoiceState.Idle,
    val partialTranscript: String = "",
    val voiceResponsesEnabled: Boolean = true,
    val recognitionAvailable: Boolean = true,
    val userName: String = "",
    val userEmail: String = ""
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val api: JarvisApi,
    private val authRepository: AuthRepository,
    private val taskRepository: TaskRepository,
    private val voicePrefs: VoicePreferencesRepository,
    private val deviceExecutor: DeviceActionExecutor,
    private val contextBuilder: ContextBuilder,
    @ApplicationContext context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    // User ID comes from the authenticated session — never hardcoded.
    private val userId: String
        get() = (authRepository.authState.value as? AuthState.LoggedIn)?.userId ?: ""

    private var conversationId: String? = null

    private val stt = SpeechRecognizerManager(context)
    private val tts = TextToSpeechManager(context)

    private var currentSpeechRate  = 1.0f
    private var currentSpeechPitch = 1.0f
    private var currentLanguage    = "en-US"

    init {
        tts.initialize()
        val loggedIn = authRepository.authState.value as? AuthState.LoggedIn
        _uiState.update {
            it.copy(
                recognitionAvailable = stt.isAvailable,
                userName = loggedIn?.name ?: "",
                userEmail = loggedIn?.email ?: ""
            )
        }

        viewModelScope.launch {
            stt.events.collect { event ->
                when (event) {
                    is SpeechEvent.ReadyForSpeech ->
                        _uiState.update { it.copy(voiceState = VoiceState.Listening) }

                    is SpeechEvent.PartialResult ->
                        _uiState.update { it.copy(partialTranscript = event.text) }

                    is SpeechEvent.FinalResult -> {
                        _uiState.update { it.copy(voiceState = VoiceState.Processing, partialTranscript = "") }
                        if (event.text.isNotBlank()) dispatchMessage(event.text)
                        else _uiState.update { it.copy(voiceState = VoiceState.Idle) }
                    }

                    is SpeechEvent.Error -> {
                        val userFacing = when (event.code) {
                            android.speech.SpeechRecognizer.ERROR_NO_MATCH,
                            android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> null
                            else -> event.message
                        }
                        _uiState.update { it.copy(
                            voiceState = if (userFacing != null) VoiceState.Error(userFacing) else VoiceState.Idle,
                            partialTranscript = ""
                        )}
                    }

                    is SpeechEvent.Stopped, is SpeechEvent.EndOfSpeech ->
                        _uiState.update { it.copy(partialTranscript = "") }

                    else -> {}
                }
            }
        }

        viewModelScope.launch {
            tts.state.collect { ttsState ->
                when (ttsState) {
                    is TtsState.Speaking ->
                        if (_uiState.value.voiceState !is VoiceState.Listening &&
                            _uiState.value.voiceState !is VoiceState.Processing) {
                            _uiState.update { it.copy(voiceState = VoiceState.Speaking) }
                        }
                    is TtsState.Ready ->
                        if (_uiState.value.voiceState is VoiceState.Speaking) {
                            _uiState.update { it.copy(voiceState = VoiceState.Idle) }
                        }
                    else -> {}
                }
            }
        }

        viewModelScope.launch {
            voicePrefs.preferences.collect { prefs ->
                currentSpeechRate  = prefs.speechRate
                currentSpeechPitch = prefs.speechPitch
                currentLanguage    = prefs.recognitionLanguage
                _uiState.update { it.copy(voiceResponsesEnabled = prefs.voiceResponsesEnabled) }
            }
        }
    }

    // ── Session ───────────────────────────────────────────────────────────────

    fun logout() {
        viewModelScope.launch { authRepository.logout() }
    }

    fun clearChat() {
        conversationId = null
        _uiState.update { it.copy(messages = emptyList()) }
    }

    // ── Text input ────────────────────────────────────────────────────────────

    fun onInputChange(text: String) {
        _uiState.update { it.copy(inputText = text, errorMessage = null) }
    }

    fun sendMessage() {
        val text = _uiState.value.inputText.trim()
        if (text.isEmpty() || _uiState.value.isLoading) return
        _uiState.update { it.copy(inputText = "") }
        tts.stop()
        dispatchMessage(text)
    }

    // ── Voice input ───────────────────────────────────────────────────────────

    fun startListening() {
        val current = _uiState.value.voiceState
        if (current is VoiceState.Listening || current is VoiceState.Processing) return
        tts.stop()
        _uiState.update { it.copy(voiceState = VoiceState.Listening, partialTranscript = "") }
        stt.startListening(currentLanguage)
    }

    fun stopListening()   { stt.stopListening() }

    fun cancelListening() {
        stt.cancelListening()
        _uiState.update { it.copy(voiceState = VoiceState.Idle, partialTranscript = "") }
    }

    fun stopSpeaking() {
        tts.stop()
        _uiState.update { it.copy(voiceState = VoiceState.Idle) }
    }

    fun clearVoiceError() {
        if (_uiState.value.voiceState is VoiceState.Error) {
            _uiState.update { it.copy(voiceState = VoiceState.Idle) }
        }
    }

    // ── Core message dispatch ─────────────────────────────────────────────────

    private fun dispatchMessage(text: String) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages + Message(text, isFromUser = true),
                isLoading = true,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            try {
                val convId = conversationId ?: createConversation()
                val localContext = contextBuilder.buildFor(text).takeIf { it.isNotBlank() }
                val response = api.chat(
                    AiChatRequest(
                        conversationId = convId,
                        message = text,
                        localContext = localContext
                    )
                )

                val deviceFeedback = response.action?.let { executeAction(it) }
                val assistantText  = response.assistantMessage.content

                val newMessages = buildList {
                    add(Message(assistantText, isFromUser = false))
                    if (deviceFeedback != null) add(Message(deviceFeedback, isFromUser = false))
                }

                _uiState.update { state ->
                    state.copy(
                        messages = state.messages + newMessages,
                        isLoading = false,
                        voiceState = if (state.voiceState is VoiceState.Processing) VoiceState.Idle
                                     else state.voiceState
                    )
                }

                if (_uiState.value.voiceResponsesEnabled) {
                    tts.speak(deviceFeedback ?: assistantText, currentSpeechRate, currentSpeechPitch)
                }

            } catch (e: Exception) {
                val msg = e.message ?: ""
                val errorText = when {
                    msg.contains("500") ->
                        "I had trouble thinking just now. Please try again in a moment."
                    msg.contains("503") ->
                        "AI service is not configured on the server."
                    msg.contains("404") ->
                        "Chat service not found. Please try updating the app."
                    msg.contains("401") || msg.contains("403") ->
                        "Your session expired. Please log out and sign in again."
                    msg.contains("timeout", ignoreCase = true) || msg.contains("connect", ignoreCase = true) ->
                        "Connection timed out. The server may be starting up — please try again."
                    msg.contains("Unable to resolve host") ->
                        "No internet connection. Please check your network."
                    else -> "Something went wrong. Please try again."
                }
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages + Message(errorText, isFromUser = false),
                        isLoading = false,
                        voiceState = VoiceState.Idle,
                        errorMessage = e.localizedMessage
                    )
                }
            }
        }
    }

    private suspend fun executeAction(action: ActionResponse): String? {
        if (action.clarificationNeeded) return null
        val data = action.data
        return try {
            when (action.type) {
                "CREATE_TASK" -> {
                    taskRepository.createTask(
                        data["title"] as? String ?: return null,
                        data["description"] as? String,
                        data["priority"] as? String ?: "normal",
                        (data["due_at"] as? Number)?.toLong()
                    )
                    null
                }
                "CREATE_REMINDER" -> {
                    taskRepository.createReminder(
                        data["title"] as? String ?: return null,
                        data["description"] as? String,
                        (data["scheduled_at"] as? Number)?.toLong()
                            ?: (System.currentTimeMillis() + 25 * 60_000L),
                        null
                    )
                    null
                }
                "CREATE_ROUTINE" -> {
                    taskRepository.createRoutine(
                        data["title"] as? String ?: return null,
                        null,
                        data["recurrence_rule"] as? String ?: "DAILY",
                        data["scheduled_time"] as? String ?: "09:00"
                    )
                    null
                }
                "COMPLETE_TASK" -> {
                    (data["task_id"] as? String)?.let { taskRepository.completeTask(it) }
                    null
                }
                "CANCEL_REMINDER" -> {
                    (data["reminder_id"] as? String)?.let { taskRepository.cancelReminder(it) }
                    null
                }
                "POSTPONE_REMINDER" -> {
                    (data["reminder_id"] as? String)?.let { id ->
                        taskRepository.postponeReminder(id, (data["minutes"] as? Number)?.toLong() ?: 15L)
                    }
                    null
                }
                else -> {
                    val result = deviceExecutor.execute(action.type, data)
                    when (result) {
                        is DeviceActionResult.Success            -> result.userMessage
                        is DeviceActionResult.Error              -> "⚠ ${result.message}"
                        is DeviceActionResult.Unavailable        -> result.reason
                        is DeviceActionResult.PermissionRequired -> "Permission required: ${result.rationale}"
                    }
                }
            }
        } catch (_: Exception) { null }
    }

    private suspend fun createConversation(): String {
        val conv = api.createConversation(CreateConversationRequest())
        conversationId = conv.id
        return conv.id
    }

    override fun onCleared() {
        stt.destroy()
        tts.shutdown()
        super.onCleared()
    }
}
