@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.jarvis.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jarvis.app.data.local.entity.ReminderEntity
import com.jarvis.app.data.local.entity.RoutineEntity
import com.jarvis.app.data.local.entity.TaskEntity
import com.jarvis.app.viewmodel.TaskViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskScreen(
    onBack: () -> Unit,
    viewModel: TaskViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Tasks", "Reminders", "Routines", "Done")

    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(uiState.successMessage, uiState.errorMessage) {
        val msg = uiState.successMessage ?: uiState.errorMessage ?: return@LaunchedEffect
        snackbarHost.showSnackbar(msg)
        viewModel.clearMessages()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Tasks & Reminders", style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary)
                        Text("Manage your schedule", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        floatingActionButton = {
            when (selectedTab) {
                0 -> FloatingActionButton(onClick = viewModel::showAddTask,
                    containerColor = MaterialTheme.colorScheme.primary) {
                    Icon(Icons.Default.Add, "Add task")
                }
                1 -> FloatingActionButton(onClick = viewModel::showAddReminder,
                    containerColor = MaterialTheme.colorScheme.primary) {
                    Icon(Icons.Default.Add, "Add reminder")
                }
                2 -> FloatingActionButton(onClick = viewModel::showAddRoutine,
                    containerColor = MaterialTheme.colorScheme.primary) {
                    Icon(Icons.Default.Add, "Add routine")
                }
                else -> {}
            }
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { i, t ->
                    Tab(selected = selectedTab == i, onClick = { selectedTab = i },
                        text = { Text(t, style = MaterialTheme.typography.labelMedium) })
                }
            }
            when (selectedTab) {
                0 -> TaskList(uiState.pendingTasks, viewModel::completeTask, viewModel::cancelTask)
                1 -> ReminderList(uiState.upcomingReminders, viewModel::postponeReminder, viewModel::cancelReminder)
                2 -> RoutineList(uiState.routines, viewModel::toggleRoutine, viewModel::deleteRoutine)
                3 -> TaskList(uiState.completedTasks, {}, {})
            }
        }
    }

    if (uiState.showAddTaskDialog)     AddTaskDialog(viewModel::dismissAddTask, viewModel::createTask)
    if (uiState.showAddReminderDialog) AddReminderDialog(viewModel::dismissAddReminder, viewModel::createReminder)
    if (uiState.showAddRoutineDialog)  AddRoutineDialog(viewModel::dismissAddRoutine, viewModel::createRoutine)
}

// ── Task list ─────────────────────────────────────────────────────────────────

@Composable
private fun TaskList(tasks: List<TaskEntity>, onComplete: (String) -> Unit, onCancel: (String) -> Unit) {
    if (tasks.isEmpty()) {
        EmptyTabState("No tasks here")
        return
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(tasks, key = { it.id }) { task ->
            TaskCard(task, onComplete, onCancel)
        }
    }
}

@Composable
private fun TaskCard(task: TaskEntity, onComplete: (String) -> Unit, onCancel: (String) -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(task.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                task.description?.let { Text(it, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant) }
                task.dueAt?.let {
                    Text("Due: ${formatDate(it)}", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary)
                }
                PriorityChip(task.priority)
            }
            if (task.status == "pending") {
                IconButton(onClick = { onComplete(task.id) }) {
                    Icon(Icons.Default.CheckCircle, "Complete", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { onCancel(task.id) }) {
                    Icon(Icons.Default.Cancel, "Cancel", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

// ── Reminder list ─────────────────────────────────────────────────────────────

@Composable
private fun ReminderList(reminders: List<ReminderEntity>, onPostpone: (String, Long) -> Unit, onCancel: (String) -> Unit) {
    if (reminders.isEmpty()) {
        EmptyTabState("No upcoming reminders")
        return
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(reminders, key = { it.id }) { reminder ->
            ReminderCard(reminder, onPostpone, onCancel)
        }
    }
}

@Composable
private fun ReminderCard(reminder: ReminderEntity, onPostpone: (String, Long) -> Unit, onCancel: (String) -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(reminder.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(formatDateTime(reminder.scheduledAt), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = { onPostpone(reminder.id, 15L) }) {
                Icon(Icons.Default.MoreTime, "Postpone 15m", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { onCancel(reminder.id) }) {
                Icon(Icons.Default.Cancel, "Cancel", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

// ── Routine list ──────────────────────────────────────────────────────────────

@Composable
private fun RoutineList(routines: List<RoutineEntity>, onToggle: (String, Boolean) -> Unit, onDelete: (String) -> Unit) {
    if (routines.isEmpty()) {
        EmptyTabState("No routines yet")
        return
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(routines, key = { it.id }) { routine ->
            RoutineCard(routine, onToggle, onDelete)
        }
    }
}

@Composable
private fun RoutineCard(routine: RoutineEntity, onToggle: (String, Boolean) -> Unit, onDelete: (String) -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(routine.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text("${routine.recurrenceRule} at ${routine.scheduledTime}",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = routine.isEnabled, onCheckedChange = { onToggle(routine.id, it) })
            IconButton(onClick = { onDelete(routine.id) }) {
                Icon(Icons.Default.Delete, "Delete", tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp))
            }
        }
    }
}

// ── Shared helpers ────────────────────────────────────────────────────────────

@Composable
private fun PriorityChip(priority: String) {
    val color = when (priority) {
        "high" -> MaterialTheme.colorScheme.error
        "low"  -> MaterialTheme.colorScheme.onSurfaceVariant
        else   -> MaterialTheme.colorScheme.primary
    }
    Text(priority, style = MaterialTheme.typography.labelSmall, color = color)
}

@Composable
private fun EmptyTabState(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatDate(epochMs: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(epochMs))

private fun formatDateTime(epochMs: Long): String =
    SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(epochMs))

// ── Add dialogs ───────────────────────────────────────────────────────────────

@Composable
private fun AddTaskDialog(onDismiss: () -> Unit, onCreate: (String, String?, String, Long?) -> Unit) {
    var title by remember { mutableStateOf("") }
    var desc  by remember { mutableStateOf("") }
    var prio  by remember { mutableStateOf("normal") }
    val prios = listOf("low", "normal", "high")
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it },
                    label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it },
                    label = { Text("Description (optional)") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(value = prio, onValueChange = {}, readOnly = true,
                        label = { Text("Priority") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth())
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        prios.forEach { p -> DropdownMenuItem(text = { Text(p) }, onClick = { prio = p; expanded = false }) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onCreate(title, desc.ifBlank { null }, prio, null) }) { Text("Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddReminderDialog(onDismiss: () -> Unit, onCreate: (String, String?, Long) -> Unit) {
    var title by remember { mutableStateOf("") }
    var desc  by remember { mutableStateOf("") }
    var timeStr by remember { mutableStateOf("") } // HH:MM

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it },
                    label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it },
                    label = { Text("Description (optional)") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = timeStr, onValueChange = { timeStr = it },
                    label = { Text("Time (minutes from now, e.g. 25)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minutes = timeStr.toLongOrNull() ?: 25L
                val scheduledAt = System.currentTimeMillis() + minutes * 60_000L
                onCreate(title, desc.ifBlank { null }, scheduledAt)
            }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddRoutineDialog(onDismiss: () -> Unit, onCreate: (String, String?, String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var desc  by remember { mutableStateOf("") }
    var recurrence by remember { mutableStateOf("DAILY") }
    var time  by remember { mutableStateOf("09:00") }
    val recurrences = listOf("DAILY", "WEEKDAYS", "WEEKENDS", "WEEKLY")
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Routine") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it },
                    label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(value = recurrence, onValueChange = {}, readOnly = true,
                        label = { Text("Recurrence") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth())
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        recurrences.forEach { r -> DropdownMenuItem(text = { Text(r) }, onClick = { recurrence = r; expanded = false }) }
                    }
                }
                OutlinedTextField(value = time, onValueChange = { time = it },
                    label = { Text("Time (HH:MM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onCreate(title, desc.ifBlank { null }, recurrence, time) }) { Text("Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
