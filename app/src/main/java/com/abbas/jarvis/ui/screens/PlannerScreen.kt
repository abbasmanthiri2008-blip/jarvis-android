package com.abbas.jarvis.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.abbas.jarvis.data.SensitiveAction
import com.abbas.jarvis.data.TaskCategory
import com.abbas.jarvis.data.TaskItem
import com.abbas.jarvis.data.TaskPriority
import com.abbas.jarvis.domain.TaskPlannerLogic
import com.abbas.jarvis.ui.components.ConfirmationCard
import com.abbas.jarvis.ui.theme.JarvisColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun PlannerScreen(
    tasks: List<TaskItem>,
    pendingActions: List<SensitiveAction>,
    onAddTask: (title: String, notes: String, dueAtMillis: Long?, priority: TaskPriority, category: TaskCategory, reminderEnabled: Boolean) -> Unit,
    onToggleComplete: (TaskItem) -> Unit,
    onRequestDeleteTask: (TaskItem) -> Unit,
    onConfirmAction: (SensitiveAction) -> Unit,
    onCancelAction: (SensitiveAction) -> Unit,
    onQuickPlanWithJarvis: (String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    val top3 = remember(tasks) { TaskPlannerLogic.topPriorities(tasks, 3) }
    val todayTasks = remember(tasks) { TaskPlannerLogic.tasksForToday(tasks) }
    val upcomingTasks = remember(tasks) { TaskPlannerLogic.upcomingTasks(tasks) }
    val completedTasks = remember(tasks) { tasks.filter { it.completed } }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Daily Planner",
                            style = MaterialTheme.typography.headlineSmall,
                            color = JarvisColors.TextPrimary
                        )
                        val todayLabel = remember {
                            SimpleDateFormat("EEEE, d MMM yyyy", Locale.ENGLISH).format(Date())
                        }
                        Text(
                            text = "$todayLabel · ${todayTasks.size + upcomingTasks.size} pending",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisColors.TextSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = { onQuickPlanWithJarvis("Plan my day") },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, JarvisColors.Cyan.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = null,
                            tint = JarvisColors.Cyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Plan Day", color = JarvisColors.Cyan, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (pendingActions.isNotEmpty()) {
                items(pendingActions, key = { it.id }) { action ->
                    ConfirmationCard(
                        action = action,
                        onConfirm = onConfirmAction,
                        onCancel = onCancelAction
                    )
                }
            }

            // Top 3 Priorities Highlight Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = JarvisColors.Surface),
                    border = BorderStroke(1.dp, JarvisColors.Cyan.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "TOP 3 PRIORITIES",
                            style = MaterialTheme.typography.labelMedium,
                            color = JarvisColors.Cyan,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (top3.isEmpty()) {
                            Text(
                                text = "No pending tasks yet. Tap + or ask Jarvis in Tamil, English, or Tanglish to add tasks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = JarvisColors.TextSecondary
                            )
                        } else {
                            top3.forEachIndexed { idx, task ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(JarvisColors.Cyan.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = JarvisColors.Cyan,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = JarvisColors.TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    PriorityBadge(task.priority)
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader("TODAY & DUE (${todayTasks.size})")
            }

            if (todayTasks.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = JarvisColors.Surface
                    ) {
                        Text(
                            text = "Nothing due today. Enjoy the calm or add a task.",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisColors.TextMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(todayTasks, key = { it.id }) { task ->
                    TaskRow(
                        task = task,
                        onToggleComplete = { onToggleComplete(task) },
                        onRequestDelete = { onRequestDeleteTask(task) }
                    )
                }
            }

            if (upcomingTasks.isNotEmpty()) {
                item {
                    SectionHeader("UPCOMING (${upcomingTasks.size})")
                }
                items(upcomingTasks, key = { it.id }) { task ->
                    TaskRow(
                        task = task,
                        onToggleComplete = { onToggleComplete(task) },
                        onRequestDelete = { onRequestDeleteTask(task) }
                    )
                }
            }

            if (completedTasks.isNotEmpty()) {
                item {
                    SectionHeader("COMPLETED (${completedTasks.size})")
                }
                items(completedTasks, key = { it.id }) { task ->
                    TaskRow(
                        task = task,
                        onToggleComplete = { onToggleComplete(task) },
                        onRequestDelete = { onRequestDeleteTask(task) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = JarvisColors.Cyan,
            contentColor = Color(0xFF04131E),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add task")
        }
    }

    if (showAddDialog) {
        AddTaskDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, notes, due, priority, category, reminder ->
                onAddTask(title, notes, due, priority, category, reminder)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = JarvisColors.TextMuted,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 6.dp, start = 2.dp)
    )
}

@Composable
private fun TaskRow(
    task: TaskItem,
    onToggleComplete: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = JarvisColors.Surface),
        border = BorderStroke(1.dp, JarvisColors.SurfaceBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleComplete, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (task.completed) "Completed" else "Mark done",
                    tint = if (task.completed) JarvisColors.Emerald else JarvisColors.TextSecondary
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (task.completed) JarvisColors.TextMuted else JarvisColors.TextPrimary,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PriorityBadge(task.priority)
                    Text(
                        text = task.category.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisColors.TextMuted
                    )
                    if (task.dueAtMillis != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (task.reminderEnabled) Icons.Rounded.Alarm else Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = if (task.reminderEnabled) JarvisColors.Teal else JarvisColors.TextMuted,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = fmt.format(Date(task.dueAtMillis)),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (task.reminderEnabled) JarvisColors.Teal else JarvisColors.TextSecondary
                            )
                        }
                    }
                }
            }
            IconButton(onClick = onRequestDelete, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete task (requires confirmation)",
                    tint = JarvisColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun PriorityBadge(priority: TaskPriority) {
    val color = when (priority) {
        TaskPriority.HIGH -> JarvisColors.Rose
        TaskPriority.MEDIUM -> JarvisColors.Amber
        TaskPriority.LOW -> JarvisColors.Teal
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f)
    ) {
        Text(
            text = priority.label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun AddTaskDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, notes: String, dueAtMillis: Long?, priority: TaskPriority, category: TaskCategory, reminderEnabled: Boolean) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var category by remember { mutableStateOf(TaskCategory.PERSONAL) }
    var selectedCal by remember { mutableStateOf<Calendar?>(null) }
    var reminderEnabled by remember { mutableStateOf(false) }

    val fmt = remember { SimpleDateFormat("d MMM yyyy, h:mm a", Locale.ENGLISH) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = JarvisColors.SurfaceElevated,
        title = { Text("New Task", color = JarvisColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task (Tamil / English / Tanglish)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Priority", style = MaterialTheme.typography.labelMedium, color = JarvisColors.TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) }
                        )
                    }
                }
                Text("Category", style = MaterialTheme.typography.labelMedium, color = JarvisColors.TextSecondary)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TaskCategory.entries.take(3).forEach { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = c },
                            label = { Text(c.label) }
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = JarvisColors.Surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val now = Calendar.getInstance()
                            DatePickerDialog(
                                context,
                                { _, year, month, day ->
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            selectedCal = Calendar.getInstance().apply {
                                                set(year, month, day, hour, minute, 0)
                                                set(Calendar.MILLISECOND, 0)
                                            }
                                            reminderEnabled = true
                                        },
                                        now.get(Calendar.HOUR_OF_DAY),
                                        (now.get(Calendar.MINUTE) + 15).coerceAtMost(59),
                                        false
                                    ).show()
                                },
                                now.get(Calendar.YEAR),
                                now.get(Calendar.MONTH),
                                now.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = JarvisColors.Cyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = selectedCal?.let { fmt.format(it.time) } ?: "Set date & time (optional)",
                                style = MaterialTheme.typography.bodySmall,
                                color = JarvisColors.TextPrimary
                            )
                        }
                    }
                }
                if (selectedCal != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enable notification reminder", style = MaterialTheme.typography.bodySmall, color = JarvisColors.TextPrimary)
                        Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            title.trim(),
                            notes.trim(),
                            selectedCal?.timeInMillis,
                            priority,
                            category,
                            reminderEnabled && selectedCal != null
                        )
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.Cyan, contentColor = Color(0xFF04131E))
            ) {
                Text("Add Task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = JarvisColors.TextSecondary)
            }
        }
    )
}
