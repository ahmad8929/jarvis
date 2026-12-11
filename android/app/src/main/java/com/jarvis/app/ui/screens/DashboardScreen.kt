package com.jarvis.app.ui.screens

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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jarvis.app.briefing.BriefingData
import com.jarvis.app.briefing.BriefingType
import com.jarvis.app.data.local.entity.ReminderEntity
import com.jarvis.app.data.local.entity.RoutineEntity
import com.jarvis.app.data.local.entity.TaskEntity
import com.jarvis.app.viewmodel.DashboardViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onBack: () -> Unit = {},
    onNavigateToBriefingSettings: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dashboard") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToBriefingSettings) {
                        Icon(Icons.Default.Settings, "Briefing settings")
                    }
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Default.Refresh, "Refresh")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                uiState.error != null -> Text(
                    "Could not load dashboard",
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.error
                )
                uiState.briefingData != null -> DashboardContent(uiState.briefingData!!)
            }
        }
    }
}

@Composable
private fun DashboardContent(data: BriefingData) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Greeting header
        item {
            Column {
                Text(data.greeting, style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary)
                Text(data.dateLabel, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Stats row
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("Pending", data.pendingTasks.size, Modifier.weight(1f))
                StatCard("Overdue", data.overdueTasks.size, Modifier.weight(1f),
                    highlight = data.overdueTasks.isNotEmpty())
                StatCard("Done today", data.completedToday.size, Modifier.weight(1f))
            }
        }

        // Overdue tasks
        if (data.overdueTasks.isNotEmpty()) {
            item { SectionHeader("Overdue", Icons.Default.Warning) }
            items(data.overdueTasks) { TaskRow(it, overdue = true) }
        }

        // Pending tasks (top 5)
        if (data.pendingTasks.isNotEmpty()) {
            item { SectionHeader("Tasks", Icons.Default.CheckCircle) }
            items(data.pendingTasks.take(5)) { TaskRow(it) }
        }

        // Upcoming reminders
        if (data.upcomingReminders.isNotEmpty()) {
            item { SectionHeader("Reminders", Icons.Default.Notifications) }
            items(data.upcomingReminders.take(5)) { ReminderRow(it) }
        }

        // Today's routines
        if (data.todayRoutines.isNotEmpty()) {
            item { SectionHeader("Routines", Icons.Default.Repeat) }
            items(data.todayRoutines) { RoutineRow(it) }
        }

        if (data.pendingTasks.isEmpty() && data.overdueTasks.isEmpty() &&
            data.upcomingReminders.isEmpty() && data.todayRoutines.isEmpty()) {
            item {
                Text("Nothing scheduled — enjoy your day!",
                    modifier = Modifier.padding(top = 16.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StatCard(label: String, count: Int, modifier: Modifier, highlight: Boolean = false) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = if (highlight && count > 0)
                MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$count", style = MaterialTheme.typography.headlineSmall)
            Text(label, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionHeader(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun TaskRow(task: TaskEntity, overdue: Boolean = false) {
    ListItem(
        headlineContent = { Text(task.title) },
        leadingContent = {
            Icon(
                Icons.Default.Circle,
                null,
                tint = if (overdue) MaterialTheme.colorScheme.error
                       else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(10.dp)
            )
        }
    )
}

@Composable
private fun ReminderRow(reminder: ReminderEntity) {
    ListItem(
        headlineContent = { Text(reminder.title) },
        leadingContent = { Icon(Icons.Default.Notifications, null, modifier = Modifier.size(18.dp)) }
    )
}

@Composable
private fun RoutineRow(routine: RoutineEntity) {
    ListItem(
        headlineContent = { Text(routine.title) },
        leadingContent = { Icon(Icons.Default.Repeat, null, modifier = Modifier.size(18.dp)) }
    )
}
