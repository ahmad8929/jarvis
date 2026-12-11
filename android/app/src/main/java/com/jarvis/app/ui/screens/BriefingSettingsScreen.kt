package com.jarvis.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jarvis.app.viewmodel.BriefingSettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BriefingSettingsScreen(
    onBack: () -> Unit = {},
    viewModel: BriefingSettingsViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Briefing Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Morning briefing
            item {
                Text("Morning Briefing", style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary)
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()) {
                    Text("Enable morning briefing")
                    Switch(checked = prefs.morningEnabled, onCheckedChange = viewModel::setMorningEnabled)
                }
            }
            if (prefs.morningEnabled) {
                item {
                    TimeSelector(
                        label = "Morning time",
                        hour = prefs.morningHour,
                        minute = prefs.morningMinute,
                        onHourChange = viewModel::setMorningHour,
                        onMinuteChange = viewModel::setMorningMinute
                    )
                }
            }

            item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }

            // Evening briefing
            item {
                Text("Evening Briefing", style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary)
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()) {
                    Text("Enable evening briefing")
                    Switch(checked = prefs.eveningEnabled, onCheckedChange = viewModel::setEveningEnabled)
                }
            }
            if (prefs.eveningEnabled) {
                item {
                    TimeSelector(
                        label = "Evening time",
                        hour = prefs.eveningHour,
                        minute = prefs.eveningMinute,
                        onHourChange = viewModel::setEveningHour,
                        onMinuteChange = viewModel::setEveningMinute
                    )
                }
            }

            item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }

            // Days of week
            item {
                Text("Active Days", style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary)
            }
            item {
                DaysSelector(
                    enabledDays = prefs.enabledDays,
                    onToggleDay = { day ->
                        val updated = if (day in prefs.enabledDays)
                            prefs.enabledDays - day else prefs.enabledDays + day
                        viewModel.setEnabledDays(updated)
                    }
                )
            }
        }
    }
}

@Composable
private fun TimeSelector(
    label: String,
    hour: Int,
    minute: Int,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit
) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = hour.toString().padStart(2, '0'),
                onValueChange = { it.toIntOrNull()?.coerceIn(0, 23)?.let(onHourChange) },
                label = { Text("Hour") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Text(":", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = minute.toString().padStart(2, '0'),
                onValueChange = { it.toIntOrNull()?.coerceIn(0, 59)?.let(onMinuteChange) },
                label = { Text("Minute") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }
    }
}

@Composable
private fun DaysSelector(enabledDays: Set<Int>, onToggleDay: (Int) -> Unit) {
    val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        dayLabels.forEachIndexed { idx, label ->
            val day = idx + 1
            FilterChip(
                selected = day in enabledDays,
                onClick = { onToggleDay(day) },
                label = { Text(label) }
            )
        }
    }
}
