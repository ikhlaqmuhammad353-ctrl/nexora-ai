package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ChecklistSubItem
import com.example.data.local.LocalDataRepository
import com.example.data.local.ScheduledTaskEntity
import com.example.data.local.TaskRecurrence
import com.example.domain.model.AgentCatalogue
import com.example.domain.orchestrator.OrchestratedSubTask
import com.example.domain.orchestrator.SubTaskStatus
import com.example.domain.orchestrator.TaskPriority
import com.example.ui.components.AiOutputCard
import com.example.ui.components.GlassCard
import com.example.ui.components.NexoraOrbPulse
import com.example.ui.components.NexoraStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.statusColorFor
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraGlassBorder
import com.example.ui.theme.NexoraMidnight
import com.example.ui.theme.NexoraRose
import com.example.ui.theme.NexoraSurfaceElevated
import com.example.ui.theme.NexoraViolet
import com.example.ui.viewmodel.NexoraViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private enum class ScheduleFilterTab(val label: String) {
    ALL("All"),
    TODAY("Today"),
    UPCOMING("Upcoming"),
    OVERDUE("Overdue"),
    RECURRING("Recurring"),
    COMPLETED("Done")
}

private val scheduleCategories = listOf(
    "Productivity",
    "Engineering",
    "Creative",
    "Research",
    "Business",
    "Personal"
)

private val featuredSchedulerAgentIds = listOf(
    "ceo_orchestrator",
    "productivity_assistant",
    "project_manager",
    "research_expert",
    "coding_expert",
    "content_writer",
    "automation_engineer",
    "data_analyst"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskManagerScreen(
    viewModel: NexoraViewModel,
    onOpenDepartmentsDrawer: () -> Unit = {}
) {
    val scheduledTasks by viewModel.scheduledTasks.collectAsStateWithLifecycle()
    val ceoQueue by viewModel.ceoQueueSnapshot.collectAsStateWithLifecycle()

    var queueGoalInput by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(ScheduleFilterTab.ALL) }
    var selectedPriorityFilter by remember { mutableStateOf<TaskPriority?>(null) }

    var showEditorSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<ScheduledTaskEntity?>(null) }

    val nowMillis = System.currentTimeMillis()
    val endOfTodayMillis = remember(scheduledTasks.size) {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }
    val startOfTodayMillis = remember(scheduledTasks.size) {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val pendingTodayCount = remember(scheduledTasks, startOfTodayMillis, endOfTodayMillis) {
        scheduledTasks.count {
            it.status != "COMPLETED" && it.scheduledAtMillis in startOfTodayMillis..endOfTodayMillis
        }
    }
    val overdueCount = remember(scheduledTasks, nowMillis) {
        scheduledTasks.count { it.status != "COMPLETED" && it.scheduledAtMillis < nowMillis }
    }
    val completedCount = remember(scheduledTasks) {
        scheduledTasks.count { it.status == "COMPLETED" }
    }

    val filteredTasks = remember(scheduledTasks, searchQuery, activeTab, selectedPriorityFilter, nowMillis) {
        val q = searchQuery.trim().lowercase()
        scheduledTasks.filter { task ->
            val matchesQuery = q.isBlank() ||
                task.title.lowercase().contains(q) ||
                task.notes.lowercase().contains(q) ||
                task.category.lowercase().contains(q)
            val matchesPriority = selectedPriorityFilter == null ||
                TaskPriority.safeParse(task.priority) == selectedPriorityFilter
            val matchesTab = when (activeTab) {
                ScheduleFilterTab.ALL -> true
                ScheduleFilterTab.TODAY -> task.scheduledAtMillis in startOfTodayMillis..endOfTodayMillis && task.status != "COMPLETED"
                ScheduleFilterTab.UPCOMING -> task.scheduledAtMillis > endOfTodayMillis && task.status != "COMPLETED"
                ScheduleFilterTab.OVERDUE -> task.scheduledAtMillis < nowMillis && task.status != "COMPLETED"
                ScheduleFilterTab.RECURRING -> TaskRecurrence.safeParse(task.recurrence) != TaskRecurrence.NONE
                ScheduleFilterTab.COMPLETED -> task.status == "COMPLETED"
            }
            matchesQuery && matchesPriority && matchesTab
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 960.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        FilledTonalIconButton(
                            onClick = onOpenDepartmentsDrawer,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = NexoraSurfaceElevated,
                                contentColor = NexoraCyan
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("tasks_open_drawer_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Open departments drawer"
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        NexoraOrbPulse(isActive = ceoQueue?.isRunning == true)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Task Manager & Scheduler",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "CEO Task Queue, Schedules, Reminders & Checklists",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexoraCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 2. Metrics Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScheduleMetricPill(
                        label = "Today",
                        value = pendingTodayCount.toString(),
                        color = NexoraCyan,
                        modifier = Modifier.weight(1f)
                    )
                    ScheduleMetricPill(
                        label = "Overdue",
                        value = overdueCount.toString(),
                        color = if (overdueCount > 0) NexoraRose else NexoraEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    ScheduleMetricPill(
                        label = "AI Queue",
                        value = (ceoQueue?.pendingCount ?: 0).toString(),
                        color = NexoraViolet,
                        modifier = Modifier.weight(1f)
                    )
                    ScheduleMetricPill(
                        label = "Done",
                        value = completedCount.toString(),
                        color = NexoraEmerald,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 3. CEO Orchestrator Structured Task Queue Section
            item {
                GlassCard(accentColor = NexoraViolet) {
                    SectionHeader(
                        title = "CEO Orchestrator Task Queue",
                        icon = Icons.Default.AutoAwesome
                    ) {
                        if (ceoQueue?.isRunning == true) {
                            FilledTonalButton(
                                onClick = { viewModel.cancelCeoQueue() },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = NexoraRose.copy(alpha = 0.2f),
                                    contentColor = NexoraRose
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("cancel_ceo_queue_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Cancel queue", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cancel")
                            }
                        }
                    }
                    Text(
                        text = "Enter a multi-step goal. CEOOrchestratorAgent decomposes it into ordered sub-tasks and assigns specialist experts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = queueGoalInput,
                        onValueChange = { queueGoalInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ceo_queue_input"),
                        placeholder = { Text("e.g., Plan an Android app launch with marketing copy, QA checklist, and budget") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NexoraCyan,
                            unfocusedBorderColor = NexoraGlassBorder
                        )
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val goal = queueGoalInput.trim()
                            if (goal.isNotBlank()) {
                                queueGoalInput = ""
                                viewModel.executeUniversalCommand(goal)
                            }
                        },
                        enabled = queueGoalInput.isNotBlank() && ceoQueue?.isRunning != true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("run_ceo_queue_button")
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Queue & Assign Specialists")
                    }

                    ceoQueue?.let { snapshot ->
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = snapshot.planTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Lead: ${snapshot.leadAgent.name} • ${snapshot.completedCount}/${snapshot.totalCount} completed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexoraCyan
                                )
                            }
                            NexoraStatusPill(
                                label = if (snapshot.isRunning) "Executing" else snapshot.category,
                                color = if (snapshot.isRunning) NexoraCyan else NexoraEmerald
                            )
                        }
                        if (snapshot.reasoning.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = snapshot.reasoning,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val progress = if (snapshot.totalCount > 0) {
                            snapshot.completedCount.toFloat() / snapshot.totalCount.toFloat()
                        } else 0f
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = NexoraCyan,
                            trackColor = NexoraSurfaceElevated,
                            strokeCap = StrokeCap.Round
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            snapshot.subTasks.forEach { sub ->
                                CeoSubTaskQueueRow(
                                    subTask = sub,
                                    onApprove = { viewModel.approveCeoSubTask(sub.id) },
                                    onRetry = { viewModel.retryCeoSubTask(sub.id) }
                                )
                            }
                        }
                        if (snapshot.synthesizedResult.isNotBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            AiOutputCard(
                                title = "CEO Executive Synthesis",
                                subtitle = "${snapshot.leadAgent.name} • Final Deliverable",
                                content = snapshot.synthesizedResult
                            )
                        }
                    }
                }
            }

            // 4. Scheduled Tasks Section Header & Filters
            item {
                SectionHeader(
                    title = "Scheduled Agenda (${scheduledTasks.size})",
                    icon = Icons.Default.EventNote
                ) {
                    FilledTonalButton(
                        onClick = {
                            editingTask = null
                            showEditorSheet = true
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("add_schedule_inline_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Schedule")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_search_input"),
                    placeholder = { Text("Search scheduled tasks, categories, notes...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search tasks") },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ScheduleFilterTab.entries, key = { it.name }) { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text(tab.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NexoraCyan.copy(alpha = 0.2f),
                                selectedLabelColor = NexoraCyan
                            ),
                            modifier = Modifier.testTag("task_view_tab_${tab.name.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedPriorityFilter == null,
                            onClick = { selectedPriorityFilter = null },
                            label = { Text("All Priorities") },
                            modifier = Modifier.testTag("task_priority_chip_all")
                        )
                    }
                    items(TaskPriority.entries, key = { it.name }) { priority ->
                        val pColor = priorityColorFor(priority)
                        FilterChip(
                            selected = selectedPriorityFilter == priority,
                            onClick = {
                                selectedPriorityFilter = if (selectedPriorityFilter == priority) null else priority
                            },
                            label = { Text(priority.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = pColor.copy(alpha = 0.22f),
                                selectedLabelColor = pColor
                            ),
                            modifier = Modifier.testTag("task_priority_chip_${priority.name.lowercase()}")
                        )
                    }
                }
            }

            // 5. Scheduled Tasks List
            if (filteredTasks.isEmpty()) {
                item {
                    GlassCard(accentColor = NexoraCyan) {
                        Text(
                            text = if (scheduledTasks.isEmpty()) {
                                "No scheduled tasks yet"
                            } else {
                                "No tasks match the current filter"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap + Schedule to create a timed task with WorkManager reminders, recurring cadence, checklist steps, and optional AI agent execution.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                editingTask = null
                                showEditorSheet = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create Scheduled Task")
                        }
                    }
                }
            } else {
                items(filteredTasks, key = { it.id }) { task ->
                    ScheduledTaskCard(
                        task = task,
                        nowMillis = nowMillis,
                        onToggleComplete = { viewModel.toggleScheduledTaskComplete(task) },
                        onToggleSubItem = { idx -> viewModel.toggleScheduledSubItem(task, idx) },
                        onDelegateToAi = { viewModel.delegateScheduledTaskToAi(task) },
                        onSnooze1h = { viewModel.rescheduleTaskByHours(task, 1) },
                        onSnooze1d = { viewModel.rescheduleTaskByHours(task, 24) },
                        onEdit = {
                            editingTask = task
                            showEditorSheet = true
                        },
                        onDelete = { viewModel.deleteScheduledTask(task.id) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingTask = null
                showEditorSheet = true
            },
            containerColor = NexoraCyan,
            contentColor = NexoraMidnight,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("create_scheduled_task_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = "Create scheduled task")
        }
    }

    if (showEditorSheet) {
        ScheduleTaskEditorSheet(
            initialTask = editingTask,
            onDismiss = { showEditorSheet = false },
            onSave = { title, notes, category, agentId, priority, whenMillis, recurrence, autoRun, reminder, items ->
                viewModel.saveScheduledTask(
                    existingId = editingTask?.id ?: 0L,
                    title = title,
                    notes = notes,
                    category = category,
                    assignedAgentId = agentId,
                    priority = priority,
                    scheduledAtMillis = whenMillis,
                    recurrence = recurrence,
                    autoRunWithAi = autoRun,
                    reminderEnabled = reminder,
                    checklistItems = items
                )
                showEditorSheet = false
            }
        )
    }
}

@Composable
private fun ScheduleMetricPill(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, style = MaterialTheme.typography.titleMedium, color = color)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CeoSubTaskQueueRow(
    subTask: OrchestratedSubTask,
    onApprove: () -> Unit,
    onRetry: () -> Unit
) {
    var expanded by remember(subTask.id, subTask.output) { mutableStateOf(false) }
    val statusColor = statusColorFor(subTask.status.name)
    val priorityColor = priorityColorFor(subTask.priority)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = NexoraSurfaceElevated.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { if (subTask.output.isNotBlank()) expanded = !expanded }
            .testTag("ceo_subtask_card_${subTask.orderIndex}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${subTask.orderIndex}. ${subTask.title}",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                NexoraStatusPill(subTask.status.name.replace('_', ' '), statusColor)
            }
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                NexoraStatusPill(subTask.assignedAgent.name, NexoraCyan)
                NexoraStatusPill(subTask.priority.label, priorityColor)
                NexoraStatusPill(
                    label = if (subTask.canRunInParallel) "Parallel" else "Sequential",
                    color = if (subTask.canRunInParallel) NexoraViolet else NexoraBlue
                )
            }
            if (!subTask.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = subTask.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = NexoraRose
                )
            }
            if (subTask.status == SubTaskStatus.WAITING_APPROVAL) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onApprove,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NexoraEmerald,
                        contentColor = NexoraMidnight
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("approve_subtask_${subTask.orderIndex}")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Approve & Execute")
                }
            }
            if (subTask.status == SubTaskStatus.FAILED || subTask.status == SubTaskStatus.CANCELLED) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("retry_subtask_${subTask.orderIndex}")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry Sub-task")
                }
            }
            AnimatedVisibility(visible = subTask.output.isNotBlank()) {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    Text(
                        text = if (expanded) subTask.output else subTask.output.take(180) + if (subTask.output.length > 180) "…" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (subTask.output.length > 180) {
                        Text(
                            text = if (expanded) "Show less" else "Tap to expand output",
                            style = MaterialTheme.typography.labelSmall,
                            color = NexoraCyan,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduledTaskCard(
    task: ScheduledTaskEntity,
    nowMillis: Long,
    onToggleComplete: () -> Unit,
    onToggleSubItem: (Int) -> Unit,
    onDelegateToAi: () -> Unit,
    onSnooze1h: () -> Unit,
    onSnooze1d: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isCompleted = task.status == "COMPLETED"
    val isOverdue = !isCompleted && task.scheduledAtMillis < nowMillis
    val priority = TaskPriority.safeParse(task.priority)
    val priorityColor = priorityColorFor(priority)
    val recurrence = TaskRecurrence.safeParse(task.recurrence)
    val specialist = remember(task.assignedAgentId) { AgentCatalogue.findById(task.assignedAgentId) }
    val checklist = remember(task.subtasksSerialized) { LocalDataRepository.parseChecklist(task.subtasksSerialized) }
    val dateLabel = remember(task.scheduledAtMillis) { formatScheduleDateTime(task.scheduledAtMillis) }

    GlassCard(
        accentColor = if (isCompleted) NexoraEmerald else if (isOverdue) NexoraRose else priorityColor,
        modifier = Modifier.testTag("scheduled_task_card_${task.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isCompleted,
                onCheckedChange = { onToggleComplete() },
                colors = CheckboxDefaults.colors(
                    checkedColor = NexoraEmerald,
                    uncheckedColor = priorityColor
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("scheduled_task_checkbox_${task.id}")
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccessTime,
                        contentDescription = null,
                        tint = if (isOverdue) NexoraRose else NexoraCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isOverdue) "Overdue • $dateLabel" else dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOverdue) NexoraRose else NexoraCyan
                    )
                }
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.Edit, contentDescription = "Edit task", tint = NexoraCyan)
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Delete task", tint = NexoraRose)
            }
        }

        if (task.notes.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = task.notes,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NexoraStatusPill(priority.label, priorityColor)
            NexoraStatusPill(task.category, NexoraBlue)
            NexoraStatusPill(specialist.name, NexoraViolet)
            if (recurrence != TaskRecurrence.NONE) {
                NexoraStatusPill(recurrence.label, NexoraCyan)
            }
            if (task.reminderEnabled) {
                NexoraStatusPill("Reminder On", NexoraEmerald)
            }
            if (task.autoRunWithAi) {
                NexoraStatusPill("AI Ready", NexoraAmber)
            }
        }

        if (checklist.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            val doneSteps = checklist.count { it.done }
            Text(
                text = "Checklist ($doneSteps/${checklist.size})",
                style = MaterialTheme.typography.labelMedium,
                color = NexoraCyan
            )
            Spacer(modifier = Modifier.height(4.dp))
            checklist.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onToggleSubItem(idx) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.done,
                        onCheckedChange = { onToggleSubItem(idx) },
                        colors = CheckboxDefaults.colors(checkedColor = NexoraEmerald)
                    )
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodySmall,
                        textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (!isCompleted) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onDelegateToAi,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Run with AI", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onSnooze1h,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("+1h")
                }
                OutlinedButton(
                    onClick = onSnooze1d,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("+1d")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ScheduleTaskEditorSheet(
    initialTask: ScheduledTaskEntity?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        notes: String,
        category: String,
        assignedAgentId: String,
        priority: String,
        scheduledAtMillis: Long,
        recurrence: String,
        autoRunWithAi: Boolean,
        reminderEnabled: Boolean,
        checklist: List<ChecklistSubItem>
    ) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(initialTask?.id) { mutableStateOf(initialTask?.title ?: "") }
    var notes by remember(initialTask?.id) { mutableStateOf(initialTask?.notes ?: "") }
    var category by remember(initialTask?.id) { mutableStateOf(initialTask?.category ?: "Productivity") }
    var priority by remember(initialTask?.id) {
        mutableStateOf(TaskPriority.safeParse(initialTask?.priority ?: "MEDIUM"))
    }
    var recurrence by remember(initialTask?.id) {
        mutableStateOf(TaskRecurrence.safeParse(initialTask?.recurrence ?: "NONE"))
    }
    var assignedAgentId by remember(initialTask?.id) {
        mutableStateOf(initialTask?.assignedAgentId ?: "ceo_orchestrator")
    }
    var scheduledMillis by remember(initialTask?.id) {
        mutableLongStateOf(initialTask?.scheduledAtMillis ?: (System.currentTimeMillis() + 3_600_000L))
    }
    var autoRunWithAi by remember(initialTask?.id) { mutableStateOf(initialTask?.autoRunWithAi ?: false) }
    var reminderEnabled by remember(initialTask?.id) { mutableStateOf(initialTask?.reminderEnabled ?: true) }
    val draftChecklist = remember(initialTask?.id) {
        mutableStateListOf<ChecklistSubItem>().apply {
            addAll(LocalDataRepository.parseChecklist(initialTask?.subtasksSerialized ?: ""))
        }
    }
    var newChecklistStep by remember { mutableStateOf("") }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        reminderEnabled = granted
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NexoraMidnight
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initialTask == null) "Schedule New Task" else "Edit Scheduled Task",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Task Title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("schedule_title_input")
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes or AI Execution Brief") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Priority", style = MaterialTheme.typography.labelLarge, color = NexoraCyan)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TaskPriority.entries.forEach { p ->
                    val pColor = priorityColorFor(p)
                    FilterChip(
                        selected = priority == p,
                        onClick = { priority = p },
                        label = { Text(p.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = pColor.copy(alpha = 0.25f),
                            selectedLabelColor = pColor
                        )
                    )
                }
            }

            Text("Date & Time", style = MaterialTheme.typography.labelLarge, color = NexoraCyan)
            Text(
                text = formatScheduleDateTime(scheduledMillis),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedButton(
                        onClick = { scheduledMillis = System.currentTimeMillis() + 3_600_000L },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("In 1h") }
                }
                item {
                    OutlinedButton(
                        onClick = {
                            scheduledMillis = Calendar.getInstance().apply {
                                set(Calendar.HOUR_OF_DAY, 18)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
                            }.timeInMillis
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("6:00 PM") }
                }
                item {
                    OutlinedButton(
                        onClick = {
                            scheduledMillis = Calendar.getInstance().apply {
                                add(Calendar.DAY_OF_YEAR, 1)
                                set(Calendar.HOUR_OF_DAY, 9)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                            }.timeInMillis
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Tomorrow 9 AM") }
                }
                item {
                    OutlinedButton(
                        onClick = { scheduledMillis = System.currentTimeMillis() + 7 * 86_400_000L },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Next Week") }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pick Date")
                }
                FilledTonalButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pick Time")
                }
            }

            Text("Repeat Schedule", style = MaterialTheme.typography.labelLarge, color = NexoraCyan)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TaskRecurrence.entries, key = { it.name }) { rec ->
                    FilterChip(
                        selected = recurrence == rec,
                        onClick = { recurrence = rec },
                        leadingIcon = if (rec != TaskRecurrence.NONE) {
                            { Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = { Text(rec.label) }
                    )
                }
            }

            Text("Department Category", style = MaterialTheme.typography.labelLarge, color = NexoraCyan)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(scheduleCategories) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            Text("Assigned Specialist Agent", style = MaterialTheme.typography.labelLarge, color = NexoraCyan)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(featuredSchedulerAgentIds) { id ->
                    val agent = AgentCatalogue.findById(id)
                    FilterChip(
                        selected = assignedAgentId == agent.id,
                        onClick = { assignedAgentId = agent.id },
                        label = { Text(agent.name) }
                    )
                }
            }

            Text("Sub-task Checklist", style = MaterialTheme.typography.labelLarge, color = NexoraCyan)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newChecklistStep,
                    onValueChange = { newChecklistStep = it },
                    label = { Text("Add checklist step") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalIconButton(
                    onClick = {
                        val step = newChecklistStep.trim()
                        if (step.isNotBlank()) {
                            draftChecklist.add(ChecklistSubItem(done = false, label = step))
                            newChecklistStep = ""
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add checklist item")
                }
            }
            draftChecklist.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "• ${item.label}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { draftChecklist.removeAt(idx) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Remove step", tint = NexoraRose)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("WorkManager Reminder Notification", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Alert at scheduled date & time",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { wantEnable ->
                        if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                reminderEnabled = true
                            } else {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        } else {
                            reminderEnabled = wantEnable
                        }
                    },
                    modifier = Modifier.testTag("schedule_reminder_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Delegate Ready for AI Execution", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Mark for one-tap CEO Orchestrator launch",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoRunWithAi,
                    onCheckedChange = { autoRunWithAi = it }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onSave(
                            title,
                            notes,
                            category,
                            assignedAgentId,
                            priority.name,
                            scheduledMillis,
                            recurrence.name,
                            autoRunWithAi,
                            reminderEnabled,
                            draftChecklist.toList()
                        )
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("save_scheduled_task_button")
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Schedule")
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }

    if (showDatePicker) {
        val localCal = remember(scheduledMillis) {
            Calendar.getInstance().apply { timeInMillis = scheduledMillis }
        }
        val utcPickerCal = remember(scheduledMillis) {
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(
                    localCal.get(Calendar.YEAR),
                    localCal.get(Calendar.MONTH),
                    localCal.get(Calendar.DAY_OF_MONTH)
                )
            }
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = utcPickerCal.timeInMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedUtc = datePickerState.selectedDateMillis
                        if (selectedUtc != null) {
                            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = selectedUtc
                            }
                            val updated = Calendar.getInstance().apply {
                                timeInMillis = scheduledMillis
                                set(Calendar.YEAR, utc.get(Calendar.YEAR))
                                set(Calendar.MONTH, utc.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, utc.get(Calendar.DAY_OF_MONTH))
                            }
                            scheduledMillis = updated.timeInMillis
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val cal = remember(scheduledMillis) {
            Calendar.getInstance().apply { timeInMillis = scheduledMillis }
        }
        val timePickerState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Reminder Time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updated = Calendar.getInstance().apply {
                            timeInMillis = scheduledMillis
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                            set(Calendar.SECOND, 0)
                        }
                        scheduledMillis = updated.timeInMillis
                        showTimePicker = false
                    }
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }
}

private fun priorityColorFor(priority: TaskPriority): Color = when (priority) {
    TaskPriority.URGENT -> NexoraRose
    TaskPriority.HIGH -> NexoraAmber
    TaskPriority.MEDIUM -> NexoraCyan
    TaskPriority.LOW -> NexoraBlue
}

private fun formatScheduleDateTime(millis: Long): String {
    val fmt = SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault())
    return fmt.format(Date(millis))
}
