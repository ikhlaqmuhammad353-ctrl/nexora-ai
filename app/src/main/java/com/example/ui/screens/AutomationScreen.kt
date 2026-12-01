package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.UiState
import com.example.domain.model.Workflow
import com.example.domain.model.WorkflowStatus
import com.example.ui.components.GlassCard
import com.example.ui.components.NexoraStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.statusColorFor
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraViolet
import com.example.ui.viewmodel.NexoraViewModel

@Composable
fun AutomationScreen(
    viewModel: NexoraViewModel,
    onBack: (() -> Unit)? = null
) {
    val workflowsState by viewModel.workflowsState.collectAsStateWithLifecycle()
    var nlInstruction by remember { mutableStateOf("") }

    val workflows = (workflowsState as? UiState.Success)?.data.orEmpty()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 800.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (onBack != null) {
                item { StudioTopBar("Automation & Workflow Studio", "Triggers, Conditions, Agent Pipelines & Logs", onBack) }
            } else {
                item { SectionHeader("Automation & Workflow Studio", Icons.Default.Build) }
            }

            item {
                GlassCard(accentColor = NexoraCyan) {
                    Text("Natural Language to Executable Workflow", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = nlInstruction,
                        onValueChange = { nlInstruction = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workflow_nl_input"),
                        placeholder = { Text("e.g. Every morning summarize my Knowledge notes into an action plan") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (nlInstruction.isNotBlank()) {
                                viewModel.createWorkflowFromNaturalLanguage(nlInstruction)
                                nlInstruction = ""
                            }
                        },
                        enabled = nlInstruction.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("compile_workflow_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Compile AI Workflow")
                    }
                }
            }

            item {
                SectionHeader("Starter Templates")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val templates = listOf(
                        Triple(
                            "Morning Executive Brief",
                            "SCHEDULE",
                            listOf("[Trigger] Daily 08:00", "[Agent] Knowledge Management Summarize", "[Action] Deliver Priority Checklist")
                        ),
                        Triple(
                            "Content Repurpose Pipeline",
                            "MANUAL",
                            listOf("[Trigger] New Blog Draft", "[Agent] Generate YouTube Shorts Script", "[Agent] Generate Social Hooks", "[Gate] Wait for Publish Approval")
                        ),
                        Triple(
                            "Research-to-Memory Sync",
                            "EVENT",
                            listOf("[Trigger] Research Task Completed", "[Condition] Confidence > 80%", "[Action] Summarize & Index in Knowledge Base")
                        )
                    )
                    items(templates) { (name, trigger, steps) ->
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.createTemplateWorkflow(name, trigger, "Template: $name", steps) },
                            label = { Text("+ $name") }
                        )
                    }
                }
            }

            item {
                SectionHeader("Your Workflows (${workflows.size})")
            }

            if (workflows.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "No workflows yet. Describe an automation above or pick a starter template.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(workflows, key = { it.id }) { wf ->
                    WorkflowCard(
                        workflow = wf,
                        onRun = { viewModel.runWorkflow(wf) },
                        onPause = { viewModel.pauseWorkflow(wf) },
                        onSchedule = {
                            viewModel.scheduleQuickFollowUp(
                                title = wf.name,
                                notes = "${wf.description}\n\nSteps:\n${wf.steps.joinToString("\n")}",
                                category = "Operations",
                                agentId = "automation_engineer"
                            )
                        },
                        onDelete = { viewModel.deleteWorkflow(wf.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkflowCard(
    workflow: Workflow,
    onRun: () -> Unit,
    onPause: () -> Unit,
    onSchedule: () -> Unit,
    onDelete: () -> Unit
) {
    val color = statusColorFor(workflow.status)
    GlassCard(accentColor = color) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(workflow.name, style = MaterialTheme.typography.titleMedium)
                Text("${workflow.triggerType} • Runs: ${workflow.runCount}", style = MaterialTheme.typography.labelSmall, color = NexoraCyan)
            }
            NexoraStatusPill(workflow.status, color)
        }
        if (workflow.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(workflow.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.height(8.dp))
        workflow.steps.forEachIndexed { idx, step ->
            GlassCard(
                modifier = Modifier.padding(vertical = 3.dp),
                accentColor = NexoraBlue
            ) {
                Text("${idx + 1}. $step", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (workflow.lastRunLog.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Execution Log:\n${workflow.lastRunLog}", style = MaterialTheme.typography.labelSmall, color = NexoraViolet)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (workflow.status == WorkflowStatus.RUNNING.name) {
                    OutlinedButton(
                        onClick = onPause,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Pause, contentDescription = "Pause", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pause")
                    }
                } else {
                    Button(
                        onClick = onRun,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("run_workflow_${workflow.id}")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Run", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (workflow.status == WorkflowStatus.FAILED.name) "Retry" else "Run Now")
                    }
                }
                OutlinedButton(
                    onClick = onSchedule,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.EventAvailable, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Schedule")
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Delete workflow")
            }
        }
    }
}
