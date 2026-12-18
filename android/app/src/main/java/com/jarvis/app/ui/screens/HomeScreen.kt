package com.jarvis.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.jarvis.app.R
import com.jarvis.app.ui.theme.Purple400
import com.jarvis.app.ui.theme.Purple600
import com.jarvis.app.ui.theme.Purple800
import com.jarvis.app.ui.theme.Purple900
import com.jarvis.app.ui.theme.SurfaceCard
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
    var selectedTab by remember { mutableIntStateOf(0) }
    var showUserMenu by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startListening()
        else scope.launch { snackbarHost.showSnackbar("Microphone permission required") }
    }

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    val voiceError = (uiState.voiceState as? VoiceState.Error)?.message
    LaunchedEffect(voiceError) {
        if (voiceError != null) {
            snackbarHost.showSnackbar(voiceError)
            viewModel.clearVoiceError()
        }
    }

    Scaffold(
        topBar = {
            MySupportTopBar(
                userName = uiState.userName,
                userEmail = uiState.userEmail,
                showMenu = showUserMenu,
                onMenuToggle = { showUserMenu = !showUserMenu },
                onMenuDismiss = { showUserMenu = false },
                onNavigateToIntegrations = onNavigateToIntegrations,
                onNavigateToVoiceSettings = onNavigateToVoiceSettings,
                onClearChat = { viewModel.clearChat() },
                onLogout = { viewModel.logout() }
            )
        },
        bottomBar = {
            MySupportBottomBar(
                selectedTab = selectedTab,
                onTabSelected = { tab ->
                    selectedTab = tab
                    when (tab) {
                        0 -> { /* stay on chat */ }
                        1 -> onNavigateToTasks()
                        2 -> onNavigateToMemories()
                        3 -> onNavigateToDashboard()
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                if (uiState.messages.isEmpty()) {
                    item { EmptyState() }
                }
                items(uiState.messages, key = { it.text + it.isFromUser }) { message ->
                    AnimatedMessageBubble(message)
                }
                if (uiState.isLoading) {
                    item { TypingIndicator() }
                }
            }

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
                        if (uiState.messages.isNotEmpty())
                            listState.animateScrollToItem(uiState.messages.size)
                    }
                },
                onMicClick = {
                    when (uiState.voiceState) {
                        is VoiceState.Listening -> viewModel.stopListening()
                        else -> {
                            if (ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                            ) viewModel.startListening()
                            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                }
            )
        }
    }
}

// ── Top Bar ───────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MySupportTopBar(
    userName: String,
    userEmail: String,
    showMenu: Boolean,
    onMenuToggle: () -> Unit,
    onMenuDismiss: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToVoiceSettings: () -> Unit,
    onClearChat: () -> Unit,
    onLogout: () -> Unit
) {
    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Purple600, Purple900))),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.Image(
                        painter = painterResource(R.drawable.ic_logo),
                        contentDescription = null,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        "My Support",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            brush = Brush.horizontalGradient(listOf(Purple400, Color.White))
                        )
                    )
                    Text(
                        "AI Companion",
                        style = MaterialTheme.typography.labelSmall,
                        color = Purple400.copy(alpha = 0.8f)
                    )
                }
            }
        },
        actions = {
            IconButton(onClick = onNavigateToIntegrations) {
                Icon(Icons.Default.Extension, "Integrations", tint = Purple400)
            }
            Box {
                IconButton(onClick = onMenuToggle) {
                    // User avatar initials
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Purple800),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = userName.firstOrNull()?.uppercase() ?: "U",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = onMenuDismiss,
                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    // User info header
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text(
                            text = userName.ifEmpty { "User" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                        if (userEmail.isNotEmpty()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DropdownMenuItem(
                        text = { Text("Voice Settings") },
                        leadingIcon = { Icon(Icons.Default.Tune, null, tint = Purple400) },
                        onClick = { onMenuDismiss(); onNavigateToVoiceSettings() }
                    )
                    DropdownMenuItem(
                        text = { Text("Clear Chat") },
                        leadingIcon = { Icon(Icons.Default.DeleteSweep, null, tint = Purple400) },
                        onClick = { onMenuDismiss(); onClearChat() }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DropdownMenuItem(
                        text = { Text("Log Out", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Default.Logout, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { onMenuDismiss(); onLogout() }
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = Color.White
        )
    )
}

// ── Bottom Navigation ─────────────────────────────────────────────────────────

@Composable
private fun MySupportBottomBar(selectedTab: Int, onTabSelected: (Int) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp
    ) {
        NavigationBarItem(
            selected = selectedTab == 0,
            onClick = { onTabSelected(0) },
            icon = { Icon(Icons.Default.Chat, null) },
            label = { Text("Chat") },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Purple400,
                selectedTextColor = Purple400,
                indicatorColor = Purple900,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
        NavigationBarItem(
            selected = selectedTab == 1,
            onClick = { onTabSelected(1) },
            icon = { Icon(Icons.Default.CheckCircle, null) },
            label = { Text("Tasks") },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Purple400,
                selectedTextColor = Purple400,
                indicatorColor = Purple900,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
        NavigationBarItem(
            selected = selectedTab == 2,
            onClick = { onTabSelected(2) },
            icon = { Icon(Icons.Default.Psychology, null) },
            label = { Text("Memory") },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Purple400,
                selectedTextColor = Purple400,
                indicatorColor = Purple900,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
        NavigationBarItem(
            selected = selectedTab == 3,
            onClick = { onTabSelected(3) },
            icon = { Icon(Icons.Default.Dashboard, null) },
            label = { Text("Dashboard") },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Purple400,
                selectedTextColor = Purple400,
                indicatorColor = Purple900,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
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
    AnimatedVisibility(
        visible = voiceState is VoiceState.Listening || voiceState is VoiceState.Speaking || voiceState is VoiceState.Processing,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        when (voiceState) {
            is VoiceState.Listening -> {
                Surface(
                    color = Purple900.copy(alpha = 0.95f),
                    tonalElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PulsingDot()
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (partialTranscript.isNotEmpty()) partialTranscript else "Listening…",
                            style = MaterialTheme.typography.bodySmall,
                            color = Purple400,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onCancelListening) {
                            Text("Cancel", color = Purple400, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            is VoiceState.Speaking -> {
                Surface(color = Purple900.copy(alpha = 0.95f), tonalElevation = 4.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.VolumeUp, null, tint = Purple400, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("My Support is speaking", style = MaterialTheme.typography.bodySmall,
                            color = Purple400, modifier = Modifier.weight(1f))
                        TextButton(onClick = onStopSpeaking) {
                            Text("Stop", color = Purple400, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            is VoiceState.Processing -> {
                Surface(color = Purple900.copy(alpha = 0.95f), tonalElevation = 4.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Purple400)
                        Spacer(Modifier.width(10.dp))
                        Text("Processing voice input…", style = MaterialTheme.typography.bodySmall, color = Purple400)
                    }
                }
            }
            else -> {}
        }
    }
}

@Composable
private fun PulsingDot() {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(
        initialValue = 0.8f, targetValue = 1.3f, label = "scale",
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        )
    )
    Box(
        modifier = Modifier
            .size(10.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(Purple400)
    )
}

// ── Empty state ───────────────────────────────────────────────────────────────

@Composable
private fun EmptyState() {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.7f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "emptyScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(600),
        label = "emptyAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp)
            .scale(scale),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Purple600, Purple900))),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.Image(
                painter = painterResource(R.drawable.ic_logo),
                contentDescription = null,
                modifier = Modifier.size(88.dp)
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "Hi, I'm My Support",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                brush = Brush.horizontalGradient(listOf(Purple400, Color.White))
            )
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Your personal AI companion.\nAsk me anything — I'm here for you.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SuggestionChip(onClick = {}, label = { Text("How are you?", fontSize = 12.sp) },
                colors = SuggestionChipDefaults.suggestionChipColors(containerColor = SurfaceCard, labelColor = Purple400))
            SuggestionChip(onClick = {}, label = { Text("Set a reminder", fontSize = 12.sp) },
                colors = SuggestionChipDefaults.suggestionChipColors(containerColor = SurfaceCard, labelColor = Purple400))
        }
    }
}

// ── Message bubble ────────────────────────────────────────────────────────────

@Composable
private fun AnimatedMessageBubble(message: Message) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(
            initialOffsetX = { if (message.isFromUser) it / 2 else -it / 2 },
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
        ) + fadeIn(animationSpec = tween(300))
    ) {
        MessageBubble(message)
    }
}

@Composable
private fun MessageBubble(message: Message) {
    Box(modifier = Modifier.fillMaxWidth()) {
        if (message.isFromUser) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .widthIn(max = 290.dp)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                    .background(Brush.horizontalGradient(listOf(Purple600, Purple400)))
                    .padding(horizontal = 16.dp, vertical = 11.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
            }
        } else {
            Row(
                modifier = Modifier.align(Alignment.CenterStart),
                verticalAlignment = Alignment.Bottom
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Purple600, Purple900))),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.Image(
                        painter = painterResource(R.drawable.ic_logo),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .widthIn(max = 270.dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                        .background(SurfaceCard)
                        .padding(horizontal = 16.dp, vertical = 11.dp)
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

// ── Typing indicator ──────────────────────────────────────────────────────────

@Composable
private fun TypingIndicator() {
    val infiniteTransition = rememberInfiniteTransition(label = "typing")
    val dot1 by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = -8f, label = "d1",
        animationSpec = infiniteRepeatable(
            animation = tween(400, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset(0)
        )
    )
    val dot2 by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = -8f, label = "d2",
        animationSpec = infiniteRepeatable(
            animation = tween(400, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset(133)
        )
    )
    val dot3 by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = -8f, label = "d3",
        animationSpec = infiniteRepeatable(
            animation = tween(400, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset(266)
        )
    )

    Row(
        modifier = Modifier.padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Purple600, Purple900))),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.Image(
                painter = painterResource(R.drawable.ic_logo),
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                .background(SurfaceCard)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(dot1, dot2, dot3).forEach { offset ->
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .offset(y = offset.dp)
                            .clip(CircleShape)
                            .background(Purple400)
                    )
                }
            }
        }
    }
}

// ── Message input ─────────────────────────────────────────────────────────────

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

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            if (recognitionAvailable) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (isListening) Color(0xFF7F1D1D)
                            else Purple900
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = onMicClick,
                        enabled = voiceState !is VoiceState.Processing
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = null,
                            tint = if (isListening) Color(0xFFEF4444) else Purple400,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
            }

            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text("Ask anything…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                singleLine = false,
                maxLines = 4,
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Purple600,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    cursorColor = Purple400
                ),
                enabled = !isLoading && voiceState !is VoiceState.Listening
            )

            Spacer(Modifier.width(8.dp))

            val canSend = text.isNotBlank() && !isLoading && voiceState !is VoiceState.Listening
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (canSend)
                            Brush.linearGradient(listOf(Purple600, Purple400))
                        else
                            Brush.linearGradient(listOf(Purple900, Purple900))
                    ),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = onSend, enabled = canSend) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        "Send",
                        tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
