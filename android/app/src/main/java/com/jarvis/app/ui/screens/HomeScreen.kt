package com.jarvis.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.jarvis.app.viewmodel.HomeViewModel
import com.jarvis.app.viewmodel.Message
import com.jarvis.app.viewmodel.VoiceState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToMemories: () -> Unit = {},
    onNavigateToTasks: () -> Unit = {},
    onNavigateToVoiceSettings: () -> Unit = {},
    onNavigateToDashboard: () -> Unit = {},
    onNavigateToIntegrations: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbarHost = remember { SnackbarHostState() }

    // Permission launcher
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startListening()
        } else {
            scope.launch {
                snackbarHost.showSnackbar("Microphone permission required for voice input")
            }
        }
    }

    // Scroll to bottom when messages change
    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    // Surface voice errors as snackbar
    val voiceError = (uiState.voiceState as? VoiceState.Error)?.message
    LaunchedEffect(voiceError) {
        if (voiceError != null) {
            snackbarHost.showSnackbar(voiceError)
            viewModel.clearVoiceError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("JARVIS", style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary)
                        Text("Personal AI Assistant", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToIntegrations) {
                        Icon(Icons.Default.Extension, "Integrations",
                            tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onNavigateToDashboard) {
                        Icon(Icons.Default.Dashboard, "Dashboard",
                            tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onNavigateToTasks) {
                        Icon(Icons.Default.CheckCircle, "Tasks",
                            tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onNavigateToVoiceSettings) {
                        Icon(Icons.Default.Tune, "Voice settings",
                            tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onNavigateToMemories) {
                        Icon(Icons.Default.Psychology, "Memories",
                            tint = MaterialTheme.colorScheme.primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                if (uiState.messages.isEmpty()) item { EmptyState() }
                items(uiState.messages) { message -> MessageBubble(message) }
                if (uiState.isLoading) item { LoadingBubble() }
            }

            // Voice status banner
            VoiceStatusBanner(
                voiceState = uiState.voiceState,
                partialTranscript = uiState.partialTranscript,
                onStopSpeaking = viewModel::stopSpeaking,
                onCancelListening = viewModel::cancelListening
            )

            MessageInput(
                text = uiState.inputText,
                isLoading = uiState.isLoading,
                voiceState = uiState.voiceState,
                recognitionAvailable = uiState.recognitionAvailable,
                onTextChange = viewModel::onInputChange,
                onSend = {
                    viewModel.sendMessage()
                    scope.launch {
                        if (uiState.messages.isNotEmpty()) {
                            listState.animateScrollToItem(uiState.messages.size)
                        }
                    }
                },
                onMicClick = {
                    when (uiState.voiceState) {
                        is VoiceState.Listening -> viewModel.stopListening()
                        else -> {
                            val permission = Manifest.permission.RECORD_AUDIO
                            if (ContextCompat.checkSelfPermission(context, permission)
                                == PackageManager.PERMISSION_GRANTED) {
                                viewModel.startListening()
                            } else {
                                micPermissionLauncher.launch(permission)
                            }
                        }
                    }
                }
            )
        }
    }
}

// ── Voice status banner ───────────────────────────────────────────────────────

@Composable
private fun VoiceStatusBanner(
    voiceState: VoiceState,
    partialTranscript: String,
    onStopSpeaking: () -> Unit,
    onCancelListening: () -> Unit
) {
    when (voiceState) {
        is VoiceState.Listening -> {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, tonalElevation = 4.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PulsingDot()
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (partialTranscript.isNotEmpty()) partialTranscript else "Listening…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onCancelListening) {
                        Text("Cancel", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }
        is VoiceState.Speaking -> {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, tonalElevation = 4.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.VolumeUp, null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("JARVIS is speaking", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = onStopSpeaking) {
                        Text("Stop", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }
        }
        is VoiceState.Processing -> {
            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, tonalElevation = 4.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onTertiaryContainer)
                    Spacer(Modifier.width(8.dp))
                    Text("Processing voice input…", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer)
                }
            }
        }
        else -> {}
    }
}

@Composable
private fun PulsingDot() {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(
        initialValue = 0.8f, targetValue = 1.2f, label = "scale",
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        )
    )
    Box(
        modifier = Modifier
            .size(10.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
    )
}

// ── Message list ──────────────────────────────────────────────────────────────

@Composable
private fun EmptyState() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Hello. I'm JARVIS.", style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Text("How can I assist you today?", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MessageBubble(message: Message) {
    val bgColor = if (message.isFromUser) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.surfaceVariant
    val textColor = if (message.isFromUser) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface
    val shape = if (message.isFromUser)
        RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
    else
        RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp)

    Box(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = message.text,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            modifier = Modifier
                .align(if (message.isFromUser) Alignment.CenterEnd else Alignment.CenterStart)
                .widthIn(max = 280.dp)
                .clip(shape)
                .background(bgColor)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun LoadingBubble() {
    Row(modifier = Modifier.padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.primary)
        Text("JARVIS is thinking…", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ── Message input row ─────────────────────────────────────────────────────────

@Composable
private fun MessageInput(
    text: String,
    isLoading: Boolean,
    voiceState: VoiceState,
    recognitionAvailable: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onMicClick: () -> Unit
) {
    val isListening = voiceState is VoiceState.Listening

    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (recognitionAvailable) {
                IconButton(
                    onClick = onMicClick,
                    enabled = voiceState !is VoiceState.Processing
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = if (isListening) "Stop listening" else "Start voice input",
                        tint = if (isListening) MaterialTheme.colorScheme.error
                               else MaterialTheme.colorScheme.primary
                    )
                }
            }

            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text("Message JARVIS…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                singleLine = false,
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                enabled = !isLoading && voiceState !is VoiceState.Listening
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = onSend,
                enabled = text.isNotBlank() && !isLoading && voiceState !is VoiceState.Listening
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, "Send message")
            }
        }
    }
}
