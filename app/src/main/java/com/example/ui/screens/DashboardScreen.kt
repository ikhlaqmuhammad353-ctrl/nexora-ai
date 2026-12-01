package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.AnalyticsAndExportHelper
import com.example.domain.model.AgentTask
import com.example.domain.model.NexoraProject
import com.example.domain.model.StudioDepartment
import com.example.domain.model.TaskStatus
import com.example.domain.model.UiState
import com.example.ui.components.AiOutputCard
import com.example.ui.components.BudgetMeterBar
import com.example.ui.components.GlassCard
import com.example.ui.components.NexoraOrbPulse
import com.example.ui.components.NexoraStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.departmentIconFor
import com.example.ui.components.resolveDepartmentId
import com.example.ui.components.statusColorFor
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraGlassBorder
import com.example.ui.theme.NexoraMidnight
import com.example.ui.theme.NexoraObsidian
import com.example.ui.theme.NexoraRose
import com.example.ui.theme.NexoraSurfaceElevated
import com.example.ui.theme.NexoraViolet
import com.example.ui.viewmodel.NexoraViewModel

private enum class TaskFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    APPROVAL("Approvals"),
    DONE("Completed")
}

private val availableCommandModels = listOf(
    "gemini-3.8-flash" to "3.8 Flash",
    "gemini-3.5-flash-lite" to "3.5 Lite",
    "gemini-4-argon" to "4 Argon"
)

@Composable
fun DashboardScreen(
    viewModel: NexoraViewModel,
    onOpenStudio: (String) -> Unit,
    onOpenTab: (String) -> Unit,
    onOpenDepartmentsDrawer: () -> Unit = { onOpenTab("studios") },
    onOpenKnowledge: () -> Unit = { onOpenTab("studios") }
) {
    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val cachedTasks by viewModel.cachedTasks.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val cachedProjects by viewModel.cachedProjects.collectAsStateWithLifecycle()
    val offlineCommands by viewModel.offlineCommands.collectAsStateWithLifecycle()
    val providersState by viewModel.providersState.collectAsStateWithLifecycle()
    val brainState by viewModel.brainExecutionState.collectAsStateWithLifecycle()
    val activePlan by viewModel.activePlan.collectAsStateWithLifecycle()
    val ceoQueue by viewModel.ceoQueueSnapshot.collectAsStateWithLifecycle()
    val scheduledTasks by viewModel.scheduledTasks.collectAsStateWithLifecycle()
    val activeModel by viewModel.activeModel.collectAsStateWithLifecycle()
    val quotaShieldMetrics by viewModel.quotaShieldMetrics.collectAsStateWithLifecycle()

    var commandText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showCommandOptions by remember { mutableStateOf(false) }
    var selectedTaskFilter by remember { mutableStateOf(TaskFilter.ALL) }
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                commandText = spoken
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            attachedBitmap = decodeScaledBitmap(context, uri)
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val providers = (providersState as? UiState.Success)?.data.orEmpty()
    val connectedCount = providers.count { it.status == "CONNECTED" }

    val filteredTasks = remember(tasks, selectedTaskFilter) {
        when (selectedTaskFilter) {
            TaskFilter.ALL -> tasks
            TaskFilter.ACTIVE -> tasks.filter {
                it.status == TaskStatus.RUNNING.name || it.status == TaskStatus.QUEUED.name
            }
            TaskFilter.APPROVAL -> tasks.filter { it.status == TaskStatus.WAITING_APPROVAL.name }
            TaskFilter.DONE -> tasks.filter {
                it.status == TaskStatus.COMPLETED.name || it.status == TaskStatus.FAILED.name || it.status == TaskStatus.CANCELLED.name
            }
        }
    }

    val sendCommandAction: () -> Unit = {
        if (commandText.isNotBlank() && brainState !is UiState.Loading) {
            val toSend = commandText
            val img = attachedBitmap
            commandText = ""
            attachedBitmap = null
            showCommandOptions = false
            keyboardController?.hide()
            viewModel.executeUniversalCommand(toSend, img)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            val isWideGrid = maxWidth >= 640.dp

            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 980.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            // 1. Top Command Header with Departments Drawer Trigger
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
                                .testTag("open_departments_drawer")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Open departments navigation drawer"
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        NexoraOrbPulse(isActive = brainState is UiState.Loading || brainState is UiState.Streaming)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "NEXORA AI",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Commander: ${profile?.displayName ?: "Creator"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexoraCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = onOpenKnowledge,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = NexoraSurfaceElevated,
                                contentColor = NexoraViolet
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("dashboard_knowledge_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bookmark,
                                contentDescription = "Open Personal Knowledge Base"
                            )
                        }

                        FilledTonalButton(
                            onClick = { viewModel.toggleEmergencyStop() },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (profile?.emergencyStop == true) NexoraEmerald.copy(alpha = 0.25f) else NexoraRose.copy(alpha = 0.22f),
                                contentColor = if (profile?.emergencyStop == true) NexoraEmerald else NexoraRose
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("emergency_stop_button")
                        ) {
                            Icon(
                                imageVector = if (profile?.emergencyStop == true) Icons.Default.PlayCircle else Icons.Default.PauseCircle,
                                contentDescription = "Emergency stop toggle",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (profile?.emergencyStop == true) "Resume" else "Pause All",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // 2. Futuristic Command Hero Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp)
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_nexora_hero),
                        contentDescription = "Nexora Brain Command Hero",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        NexoraObsidian.copy(alpha = 0.94f),
                                        NexoraObsidian.copy(alpha = 0.58f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "NEXORA BRAIN ORCHESTRATOR",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "One AI • 41 Specialist Experts • 20 Studios",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexoraCyan
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { NexoraStatusPill("41 Agents Ready", NexoraCyan) }
                            item { NexoraStatusPill("Shield: ${quotaShieldMetrics.tokensSaved} tok saved", NexoraEmerald) }
                            item { NexoraStatusPill("$connectedCount/${providers.size.coerceAtLeast(2)} Providers", NexoraEmerald) }
                            item { NexoraStatusPill(activeModel, NexoraViolet) }
                            item {
                                NexoraStatusPill(
                                    label = "20 Departments ▾",
                                    color = NexoraBlue,
                                    modifier = Modifier.clickable { onOpenDepartmentsDrawer() }
                                )
                            }
                        }
                    }
                }
            }

            // 3. Offline Room Command Queue (shown when commands are queued offline)
            if (offlineCommands.isNotEmpty()) {
                item {
                    GlassCard(
                        accentColor = NexoraAmber,
                        modifier = Modifier.testTag("offline_room_queue_card")
                    ) {
                        SectionHeader(
                            title = "Offline Room Queue (${offlineCommands.size})",
                            icon = Icons.Default.CloudOff
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        offlineCommands.take(4).forEach { queued ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = queued.commandText,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${queued.modelName} • Saved locally",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexoraAmber
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = { viewModel.runOfflineCommand(queued) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Run queued command",
                                            tint = NexoraCyan
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteOfflineCommand(queued.localId) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Delete queued command",
                                            tint = NexoraRose
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Live CEO Orchestrator Plan & Output
            item {
                androidx.compose.animation.AnimatedVisibility(visible = brainState !is UiState.Idle || activePlan != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        activePlan?.let { plan ->
                            GlassCard(accentColor = NexoraViolet) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("CEO Execution Plan", style = MaterialTheme.typography.titleMedium)
                                    NexoraStatusPill(plan.selectedAgentName, NexoraViolet)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(plan.reasoning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.height(8.dp))
                                plan.steps.forEachIndexed { idx, step ->
                                    Text(
                                        text = "${idx + 1}. $step",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                ceoQueue?.let { q ->
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenTab("tasks") },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Queue: ${q.completedCount}/${q.totalCount} sub-tasks done",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = NexoraCyan
                                        )
                                        Text(
                                            text = "Open Task Queue ▸",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = NexoraViolet
                                        )
                                    }
                                }
                            }
                        }

                        when (val state = brainState) {
                            is UiState.Loading -> {
                                GlassCard(accentColor = NexoraCyan) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text("CEO Orchestrator is analyzing and routing...", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                            is UiState.Streaming -> {
                                AiOutputCard(
                                    title = activePlan?.title ?: "Streaming Output",
                                    subtitle = "${activePlan?.selectedAgentName ?: "Nexora Brain"} • Live",
                                    content = state.partialText
                                )
                            }
                            is UiState.Success -> {
                                AiOutputCard(
                                    title = activePlan?.title ?: "Completed Result",
                                    subtitle = "${activePlan?.selectedAgentName ?: "Nexora Brain"} • Done",
                                    content = state.data
                                )
                            }
                            is UiState.Error -> {
                                GlassCard(accentColor = NexoraRose) {
                                    Text("Orchestration Notice", style = MaterialTheme.typography.titleSmall, color = NexoraRose)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(state.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                            UiState.Idle -> Unit
                        }
                    }
                }
            }

            // 5. Departments & Quick Studios Strip
            item {
                SectionHeader(title = "Departments & Studios", icon = Icons.Default.Bolt) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Drawer",
                            style = MaterialTheme.typography.labelLarge,
                            color = NexoraViolet,
                            modifier = Modifier
                                .clickable { onOpenDepartmentsDrawer() }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        )
                        Text(
                            text = "All 20",
                            style = MaterialTheme.typography.labelLarge,
                            color = NexoraCyan,
                            modifier = Modifier
                                .clickable { onOpenTab("studios") }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val quickItems = listOf(
                        Triple(StudioDepartment.VIDEO_EDITOR.id, "Video Clipper", Icons.Default.ContentCut),
                        Triple("tasks", "Task Scheduler", Icons.Default.Bolt),
                        Triple(StudioDepartment.VIDEO.id, "Video Studio", Icons.Default.Videocam),
                        Triple(StudioDepartment.IMAGE.id, "Image Studio", Icons.Default.Image),
                        Triple(StudioDepartment.CODING.id, "Coding Lab", Icons.Default.Code),
                        Triple(StudioDepartment.RESEARCH.id, "Deep Research", Icons.Default.Search),
                        Triple(StudioDepartment.ANALYTICS.id, "Data Analytics", Icons.Default.Analytics),
                        Triple("agents", "40+ Agents", Icons.Default.Groups)
                    )
                    items(quickItems) { (id, title, icon) ->
                        QuickStudioTile(
                            title = title,
                            icon = icon,
                            onClick = {
                                when (id) {
                                    "agents" -> onOpenTab("agents")
                                    "tasks" -> onOpenTab("tasks")
                                    else -> onOpenStudio(id)
                                }
                            }
                        )
                    }
                }
            }

            // 6. Card-Based Active Projects Section
            item {
                SectionHeader(
                    title = "Active Projects (${projects.size})",
                    icon = Icons.Default.FolderOpen
                ) {
                    Text(
                        text = "Explore Studios",
                        style = MaterialTheme.typography.labelLarge,
                        color = NexoraCyan,
                        modifier = Modifier
                            .clickable { onOpenTab("studios") }
                            .padding(8.dp)
                    )
                }
            }

            if (projects.isEmpty() && cachedProjects.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(cachedProjects.take(8), key = { "cached_proj_${it.id}" }) { cached ->
                            GlassCard(
                                modifier = Modifier.width(276.dp),
                                accentColor = NexoraAmber,
                                onClick = { onOpenStudio(resolveDepartmentId(cached.department)) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NexoraStatusPill(cached.department, NexoraViolet)
                                    NexoraStatusPill("Cached", NexoraAmber)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(cached.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("Specialist: ${cached.agentName}", style = MaterialTheme.typography.labelSmall, color = NexoraCyan)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(cached.summary, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            } else if (projects.isEmpty()) {
                item {
                    GlassCard(accentColor = NexoraViolet) {
                        Text(
                            text = "No active projects yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Type a goal in the Universal Command Bar below or launch any of the 20 specialist departments to create your first saved project.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = onOpenDepartmentsDrawer,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Menu, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Browse 20 Departments")
                        }
                    }
                }
            } else if (!isWideGrid) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(projects.take(10), key = { "proj_row_${it.id}" }) { proj ->
                            ActiveProjectCard(
                                project = proj,
                                modifier = Modifier.width(276.dp),
                                onOpenStudio = { onOpenStudio(resolveDepartmentId(proj.department)) }
                            )
                        }
                    }
                }
            } else {
                val projectRows = projects.take(6).chunked(2)
                items(projectRows, key = { row -> row.joinToString("_") { it.id } }) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { proj ->
                            ActiveProjectCard(
                                project = proj,
                                modifier = Modifier.weight(1f),
                                onOpenStudio = { onOpenStudio(resolveDepartmentId(proj.department)) }
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // 7. Card-Based Recent Tasks & Approval Queue
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Recent Tasks (${tasks.size})",
                        icon = Icons.Default.AutoAwesome
                    ) {
                        val pendingSched = scheduledTasks.count { it.status != "COMPLETED" }
                        Text(
                            text = if (pendingSched > 0) "Scheduler ($pendingSched) ▸" else "Scheduler ▸",
                            style = MaterialTheme.typography.labelLarge,
                            color = NexoraCyan,
                            modifier = Modifier
                                .clickable { onOpenTab("tasks") }
                                .padding(8.dp)
                                .testTag("dashboard_open_scheduler_link")
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TaskFilter.entries, key = { it.name }) { filter ->
                            val count = when (filter) {
                                TaskFilter.ALL -> tasks.size
                                TaskFilter.ACTIVE -> tasks.count {
                                    it.status == TaskStatus.RUNNING.name || it.status == TaskStatus.QUEUED.name
                                }
                                TaskFilter.APPROVAL -> tasks.count { it.status == TaskStatus.WAITING_APPROVAL.name }
                                TaskFilter.DONE -> tasks.count {
                                    it.status == TaskStatus.COMPLETED.name || it.status == TaskStatus.FAILED.name || it.status == TaskStatus.CANCELLED.name
                                }
                            }
                            FilterChip(
                                selected = selectedTaskFilter == filter,
                                onClick = { selectedTaskFilter = filter },
                                label = { Text("${filter.label} ($count)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NexoraCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = NexoraCyan
                                ),
                                modifier = Modifier.testTag("task_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (tasks.isEmpty() && cachedTasks.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "No recent tasks yet. Send a command above or open a Department Studio to start.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (tasks.isNotEmpty() && filteredTasks.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "No tasks match the '${selectedTaskFilter.label}' filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (tasks.isNotEmpty()) {
                val visibleTasks = filteredTasks.take(8)
                if (isWideGrid) {
                    val taskRows = visibleTasks.chunked(2)
                    items(taskRows, key = { row -> row.joinToString("_") { it.id } }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { task ->
                                TaskExecutionCard(
                                    task = task,
                                    modifier = Modifier.weight(1f),
                                    onApprove = { viewModel.approveTask(task) },
                                    onCancel = { viewModel.cancelTask(task) },
                                    onRetry = { viewModel.retryTask(task) }
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(visibleTasks, key = { it.id }) { task ->
                        TaskExecutionCard(
                            task = task,
                            onApprove = { viewModel.approveTask(task) },
                            onCancel = { viewModel.cancelTask(task) },
                            onRetry = { viewModel.retryTask(task) }
                        )
                    }
                }
            } else {
                // Offline Room Cache fallback
                items(cachedTasks.take(5), key = { it.id }) { cached ->
                    GlassCard(accentColor = NexoraAmber) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = cached.title,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            NexoraStatusPill("${cached.status} (Cached)", NexoraAmber)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(cached.assignedAgentName, style = MaterialTheme.typography.labelMedium, color = NexoraCyan)
                        if (cached.resultContent.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = cached.resultContent,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 8. Usage & Governance Summary Card
            item {
                GlassCard(onClick = { onOpenTab("settings") }) {
                    SectionHeader(title = "Usage & Governance", icon = Icons.Default.Settings)
                    Spacer(modifier = Modifier.height(10.dp))
                    BudgetMeterBar(
                        tokensUsed = profile?.tokensUsedToday ?: 0L,
                        tokenLimit = profile?.dailyTokenLimit ?: 100_000L
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MetricMini("Requests", "${profile?.totalRequests ?: 0}")
                        MetricMini("Images", "${profile?.imagesGenerated ?: 0}")
                        MetricMini("Projects", "${projects.size}")
                        MetricMini("Budget Cap", "$${String.format("%.0f", profile?.monthlyBudgetUsd ?: 25.0)}")
                    }
                }
            }
        }
    }

    // Pinned Bottom Universal AI Command Input Bar (Always visible above keyboard)
    UniversalBottomCommandBar(
        commandText = commandText,
        onCommandTextChange = { commandText = it },
        attachedBitmap = attachedBitmap,
        onClearBitmap = { attachedBitmap = null },
        onPickPhoto = {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        onVoiceClick = {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak command to NEXORA AI")
            }
            runCatching { voiceLauncher.launch(intent) }
        },
        onSend = sendCommandAction,
        isLoading = brainState is UiState.Loading,
        activeModel = activeModel,
        onSelectModel = { viewModel.setActiveModel(it) },
        showOptions = showCommandOptions,
        onToggleOptions = { showCommandOptions = !showCommandOptions },
        onEnhancePrompt = { viewModel.enhancePrompt(commandText) { commandText = it } },
        onOpenVideoClipper = { onOpenStudio(StudioDepartment.VIDEO_EDITOR.id) },
        modifier = Modifier
            .widthIn(max = 980.dp)
            .fillMaxWidth()
    )
}
}

@Composable
private fun UniversalBottomCommandBar(
    commandText: String,
    onCommandTextChange: (String) -> Unit,
    attachedBitmap: Bitmap?,
    onClearBitmap: () -> Unit,
    onPickPhoto: () -> Unit,
    onVoiceClick: () -> Unit,
    onSend: () -> Unit,
    isLoading: Boolean,
    activeModel: String,
    onSelectModel: (String) -> Unit,
    showOptions: Boolean,
    onToggleOptions: () -> Unit,
    onEnhancePrompt: () -> Unit,
    onOpenVideoClipper: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("universal_command_bottom_bar"),
        shape = RoundedCornerShape(24.dp),
        color = NexoraMidnight.copy(alpha = 0.96f),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(NexoraCyan.copy(alpha = 0.55f), NexoraViolet.copy(alpha = 0.45f))
            )
        ),
        shadowElevation = 10.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(visible = attachedBitmap != null) {
                attachedBitmap?.let { bmp ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = NexoraSurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Attached visual context",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Visual context attached", style = MaterialTheme.typography.labelMedium, color = NexoraCyan)
                            }
                            IconButton(
                                onClick = onClearBitmap,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("clear_attached_image")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove attached image",
                                    tint = NexoraRose
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = commandText.length >= 4) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexoraStatusPill(
                        label = "Boost Prompt ✨",
                        color = NexoraViolet,
                        modifier = Modifier
                            .clickable(onClick = onEnhancePrompt)
                            .testTag("boost_prompt_pill")
                    )
                    NexoraStatusPill(
                        label = "AI Video Clipper",
                        color = NexoraCyan,
                        modifier = Modifier
                            .clickable(onClick = onOpenVideoClipper)
                            .testTag("quick_open_clipper_pill")
                    )
                }
            }

            AnimatedVisibility(visible = showOptions) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableCommandModels, key = { it.first }) { (modelId, label) ->
                            FilterChip(
                                selected = activeModel == modelId,
                                onClick = { onSelectModel(modelId) },
                                label = { Text(label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NexoraViolet.copy(alpha = 0.25f),
                                    selectedLabelColor = NexoraCyan
                                ),
                                modifier = Modifier.testTag("model_chip_$modelId")
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            NexoraStatusPill(
                                label = "Open Video Clipper & Editor",
                                color = NexoraEmerald,
                                modifier = Modifier.clickable(onClick = onOpenVideoClipper)
                            )
                        }
                        val suggestions = listOf(
                            "Research 2026 mobile AI trends",
                            "Build a Kotlin Coroutines retry helper",
                            "Create a 9:16 Shorts script on productivity",
                            "Draft an Instagram launch post (Approval)"
                        )
                        items(suggestions) { sample ->
                            NexoraStatusPill(
                                label = sample,
                                color = NexoraBlue,
                                modifier = Modifier.clickable { onCommandTextChange(sample) }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onToggleOptions,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("toggle_command_options")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Model and prompt options",
                        tint = if (showOptions) NexoraCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onPickPhoto,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("attach_image_command_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = "Attach image",
                        tint = NexoraCyan
                    )
                }

                OutlinedTextField(
                    value = commandText,
                    onValueChange = onCommandTextChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("universal_command_input"),
                    placeholder = {
                        Text(
                            text = "Ask NEXORA AI anything...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(20.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NexoraCyan,
                        unfocusedBorderColor = NexoraGlassBorder,
                        focusedContainerColor = NexoraObsidian.copy(alpha = 0.7f),
                        unfocusedContainerColor = NexoraObsidian.copy(alpha = 0.5f)
                    )
                )

                FilledTonalIconButton(
                    onClick = onVoiceClick,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = NexoraSurfaceElevated,
                        contentColor = NexoraCyan
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voice_command_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Voice input trigger"
                    )
                }

                FilledTonalIconButton(
                    onClick = onSend,
                    enabled = commandText.isNotBlank() && !isLoading,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = NexoraCyan,
                        contentColor = NexoraObsidian,
                        disabledContainerColor = NexoraSurfaceElevated,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("send_universal_command")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = NexoraObsidian
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send command"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveProjectCard(
    project: NexoraProject,
    modifier: Modifier = Modifier,
    onOpenStudio: () -> Unit
) {
    val deptId = remember(project.department) { resolveDepartmentId(project.department) }
    val deptEnum = remember(deptId) {
        StudioDepartment.entries.firstOrNull { it.id == deptId } ?: StudioDepartment.RESEARCH
    }
    val statusColor = statusColorFor(project.status)

    GlassCard(
        modifier = modifier.testTag("project_card_${project.id}"),
        accentColor = NexoraViolet,
        onClick = onOpenStudio
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = departmentIconFor(deptEnum),
                    contentDescription = project.department,
                    tint = NexoraCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                NexoraStatusPill(project.department, NexoraViolet)
            }
            Spacer(modifier = Modifier.width(6.dp))
            NexoraStatusPill(project.status, statusColor)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = project.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Specialist: ${project.agentName}",
            style = MaterialTheme.typography.labelSmall,
            color = NexoraCyan,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = project.summary.ifBlank { "Saved workspace output ready for review." },
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Open Studio",
                style = MaterialTheme.typography.labelMedium,
                color = NexoraCyan
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open ${project.department}",
                tint = NexoraCyan,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun QuickStudioTile(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier.width(136.dp),
        accentColor = NexoraBlue,
        onClick = onClick
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = NexoraCyan,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MetricMini(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = NexoraCyan)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TaskExecutionCard(
    task: AgentTask,
    modifier: Modifier = Modifier,
    onApprove: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit
) {
    val color = statusColorFor(task.status)
    val context = LocalContext.current
    GlassCard(
        modifier = modifier.testTag("task_card_${task.id}"),
        accentColor = color
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NexoraStatusPill(task.category.ifBlank { "General" }, NexoraBlue)
            NexoraStatusPill(task.status, color)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = task.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "${task.assignedAgentName} • ${task.modelUsed}",
            style = MaterialTheme.typography.labelSmall,
            color = NexoraCyan,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (task.planSteps.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            task.planSteps.take(2).forEachIndexed { idx, step ->
                Text(
                    text = "${idx + 1}. $step",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (task.resultContent.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = task.resultContent,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (task.status == TaskStatus.WAITING_APPROVAL.name) {
                Button(
                    onClick = onApprove,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("approve_task_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Approve", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Approve")
                }
            }
            if (task.status == TaskStatus.FAILED.name || task.status == TaskStatus.CANCELLED.name) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Retry", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Retry")
                }
            }
            if (task.status != TaskStatus.CANCELLED.name && task.status != TaskStatus.COMPLETED.name) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Cancel")
                }
            }
            if (task.status == TaskStatus.COMPLETED.name && task.resultContent.isNotBlank()) {
                OutlinedButton(
                    onClick = { AnalyticsAndExportHelper.copyToClipboard(context, task.title, task.resultContent) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy task result", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy Output")
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap? =
    runCatching {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val w = info.size.width
                val h = info.size.height
                if (w > maxDim || h > maxDim) {
                    val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
                    decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                }
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } ?: return null

        if (raw.width <= maxDim && raw.height <= maxDim) {
            raw
        } else {
            val scale = maxDim.toFloat() / maxOf(raw.width, raw.height).toFloat()
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * scale).toInt().coerceAtLeast(1),
                (raw.height * scale).toInt().coerceAtLeast(1),
                true
            )
        }
    }.getOrNull()

