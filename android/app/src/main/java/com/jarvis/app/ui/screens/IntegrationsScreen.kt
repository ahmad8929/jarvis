package com.jarvis.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jarvis.app.integrations.IntegrationViewModel
import com.jarvis.app.network.model.IntegrationStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntegrationsScreen(
    onBack: () -> Unit = {},
    viewModel: IntegrationViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHost = remember { SnackbarHostState() }

    // Open auth URL in browser when set
    LaunchedEffect(uiState.pendingAuthUrl) {
        uiState.pendingAuthUrl?.let { url ->
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            viewModel.clearPendingAuth()
        }
    }

    // Show snackbar for success/error
    val message = uiState.successMessage ?: uiState.error
    LaunchedEffect(message) {
        if (message != null) {
            snackbarHost.showSnackbar(message)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Integrations") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Default.Refresh, "Refresh")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (uiState.isLoading && uiState.integrations.isEmpty()) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        // Security notice
                        Card(colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                            Row(modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Info, null,
                                    modifier = Modifier.size(18.dp).padding(top = 2.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                Text(
                                    "Connect external services to let JARVIS answer questions about your emails, calendar and weather.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    // Render each integration card
                    items(uiState.integrations) { status ->
                        IntegrationCard(
                            status = status,
                            onConnect = {
                                when (status.provider) {
                                    "gmail", "google_calendar" -> viewModel.connectGoogle(status.provider)
                                    else -> {} // weather handled via city input
                                }
                            },
                            onDisconnect = { viewModel.disconnect(status.provider) },
                            onSetWeatherCity = { city -> viewModel.setWeatherCity(city) }
                        )
                    }

                    if (uiState.integrations.isEmpty() && !uiState.isLoading) {
                        item {
                            Text("No integrations available. Is the backend running?",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IntegrationCard(
    status: IntegrationStatus,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onSetWeatherCity: (String) -> Unit
) {
    var showWeatherDialog by remember { mutableStateOf(false) }

    if (showWeatherDialog) {
        WeatherCityDialog(
            onConfirm = { city -> onSetWeatherCity(city); showWeatherDialog = false },
            onDismiss = { showWeatherDialog = false }
        )
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()) {

                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(
                        providerIcon(status.provider), null,
                        tint = if (status.isConnected) MaterialTheme.colorScheme.primary
                               else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text(providerName(status.provider),
                            style = MaterialTheme.typography.titleMedium)
                        Text(providerDescription(status.provider),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                StatusChip(status.status)
            }

            if (status.lastError != null) {
                Spacer(Modifier.height(8.dp))
                Text(status.lastError, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error)
            }

            // Scopes summary
            if (!status.scopes.isNullOrEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text("Access: ${status.scopes.joinToString { scopeLabel(it) }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (status.isConnected) {
                    OutlinedButton(
                        onClick = onDisconnect,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) { Text("Disconnect") }
                } else {
                    when (status.provider) {
                        "weather" -> Button(onClick = { showWeatherDialog = true }) {
                            Text("Set City")
                        }
                        else -> Button(onClick = onConnect) {
                            Icon(Icons.Default.Link, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Connect")
                        }
                    }
                }
                if (status.provider == "weather" && status.isConnected) {
                    OutlinedButton(onClick = { showWeatherDialog = true }) { Text("Change City") }
                }
            }
        }
    }
}

@Composable
private fun StatusChip(status: String) {
    val (color, label) = when (status) {
        "connected"    -> MaterialTheme.colorScheme.primaryContainer to "Connected"
        "error"        -> MaterialTheme.colorScheme.errorContainer to "Error"
        else           -> MaterialTheme.colorScheme.surfaceVariant to "Not connected"
    }
    Surface(color = color, shape = MaterialTheme.shapes.small) {
        Text(label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun WeatherCityDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var city by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set Weather City") },
        text = {
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text("City name (e.g. London)") },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { if (city.isNotBlank()) onConfirm(city.trim()) }) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun providerName(provider: String) = when (provider) {
    "gmail"            -> "Gmail"
    "google_calendar"  -> "Google Calendar"
    "weather"          -> "Weather"
    else               -> provider
}

private fun providerDescription(provider: String) = when (provider) {
    "gmail"           -> "Read emails, check unread count, search messages"
    "google_calendar" -> "View your schedule and upcoming events"
    "weather"         -> "Current weather and forecasts for your city"
    else              -> ""
}

@Composable
private fun providerIcon(provider: String) = when (provider) {
    "gmail"           -> Icons.Default.Email
    "google_calendar" -> Icons.Default.CalendarMonth
    "weather"         -> Icons.Default.WbSunny
    else              -> Icons.Default.Extension
}

private fun scopeLabel(scope: String) = when {
    scope.contains("gmail")    -> "read-only Gmail"
    scope.contains("calendar") -> "read-only Calendar"
    else                       -> scope
}
