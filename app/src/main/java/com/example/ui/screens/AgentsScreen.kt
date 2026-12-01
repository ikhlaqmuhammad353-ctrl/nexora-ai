package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.domain.model.AgentDepartment
import com.example.domain.model.SpecialistAgent
import com.example.ui.components.GlassCard
import com.example.ui.components.NexoraStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraMidnight
import com.example.ui.theme.NexoraRose
import com.example.ui.theme.NexoraViolet
import com.example.ui.viewmodel.NexoraViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AgentsScreen(
    viewModel: NexoraViewModel,
    onLaunchAgentInAssistant: () -> Unit
) {
    val allAgents by viewModel.allAgents.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var selectedDept by remember { mutableStateOf<AgentDepartment?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }

    val filteredAgents = remember(allAgents, searchQuery, selectedDept) {
        val q = searchQuery.trim()
        allAgents
            .filter { agent ->
                val matchesDept = selectedDept == null || agent.department == selectedDept
                val matchesQuery = q.isBlank() ||
                    agent.name.contains(q, ignoreCase = true) ||
                    agent.roleTitle.contains(q, ignoreCase = true) ||
                    agent.supportsCapability(q)
                matchesDept && matchesQuery
            }
            .let { list ->
                if (q.isNotBlank()) list.sortedByDescending { it.matchScore(q) } else list
            }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "Autonomous Multi-Agent System (${allAgents.size})",
                    icon = Icons.Default.Groups
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("agents_search_input"),
                    placeholder = { Text("Describe a task or search ${allAgents.size} specialist experts...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search agents") },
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
                    shape = RoundedCornerShape(16.dp)
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedDept == null,
                            onClick = { selectedDept = null },
                            label = { Text("All (${allAgents.size})") }
                        )
                    }
                    items(AgentDepartment.entries) { dept ->
                        FilterChip(
                            selected = selectedDept == dept,
                            onClick = { selectedDept = if (selectedDept == dept) null else dept },
                            label = { Text(dept.label) }
                        )
                    }
                }
            }

            items(filteredAgents, key = { it.id }) { agent ->
                val matchScore = remember(agent.id, searchQuery) {
                    if (searchQuery.isNotBlank()) agent.matchScore(searchQuery) else 0
                }
                AgentCard(
                    agent = agent,
                    matchScore = matchScore,
                    onActivate = {
                        viewModel.selectAgent(agent)
                        onLaunchAgentInAssistant()
                    },
                    onDeleteCustom = if (agent.isCustom) {
                        { viewModel.deleteCustomAgent(agent.id) }
                    } else null
                )
            }
        }

        FloatingActionButton(
            onClick = { showCreateSheet = true },
            containerColor = NexoraCyan,
            contentColor = NexoraMidnight,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("create_custom_agent_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = "Create custom specialist agent")
        }
    }

    if (showCreateSheet) {
        CreateCustomAgentSheet(
            onDismiss = { showCreateSheet = false },
            onSave = { name, role, dept, instructions, caps, tools, model, requiresApproval ->
                viewModel.saveCustomAgent(
                    name = name,
                    roleTitle = role,
                    department = dept,
                    instructions = instructions,
                    capabilitiesRaw = caps,
                    toolsRaw = tools,
                    preferredModel = model,
                    requiresApprovalForExternal = requiresApproval
                )
                showCreateSheet = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgentCard(
    agent: SpecialistAgent,
    matchScore: Int,
    onActivate: () -> Unit,
    onDeleteCustom: (() -> Unit)? = null
) {
    GlassCard(accentColor = if (agent.id == "ceo_orchestrator") NexoraCyan else if (agent.isCustom) NexoraEmerald else NexoraViolet) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(agent.name, style = MaterialTheme.typography.titleMedium)
                Text(agent.roleTitle, style = MaterialTheme.typography.bodySmall, color = NexoraCyan)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (matchScore > 0) {
                    NexoraStatusPill("Match $matchScore", NexoraEmerald)
                }
                if (agent.isCustom) {
                    NexoraStatusPill("Custom", NexoraEmerald)
                }
                NexoraStatusPill(agent.department.label, NexoraViolet)
                if (onDeleteCustom != null) {
                    IconButton(
                        onClick = onDeleteCustom,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete custom specialist", tint = NexoraRose)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(agent.instructions, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            agent.capabilities.forEach { cap ->
                NexoraStatusPill(cap, NexoraCyan)
            }
            if (agent.requiresApprovalForExternal) {
                NexoraStatusPill("Approval Gate", NexoraAmber)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Model: ${agent.preferredModel} • Tools: ${agent.tools.joinToString()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onActivate,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("launch_agent_${agent.id}")
            ) {
                Text("Collaborate")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateCustomAgentSheet(
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        roleTitle: String,
        department: AgentDepartment,
        instructions: String,
        capabilitiesRaw: String,
        toolsRaw: String,
        preferredModel: String,
        requiresApproval: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var roleTitle by remember { mutableStateOf("") }
    var selectedDept by remember { mutableStateOf(AgentDepartment.ADVISORY) }
    var instructions by remember { mutableStateOf("") }
    var capabilities by remember { mutableStateOf("Analysis, Action Plans") }
    var tools by remember { mutableStateOf("Nexora Brain, Knowledge Retriever") }
    var preferredModel by remember { mutableStateOf("gemini-3.8-flash") }
    var requiresApproval by remember { mutableStateOf(false) }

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Create Custom Specialist Agent", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Agent Name (e.g., Fitness Coach)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_agent_name_input")
            )
            OutlinedTextField(
                value = roleTitle,
                onValueChange = { roleTitle = it },
                label = { Text("Role Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Department", style = MaterialTheme.typography.labelLarge, color = NexoraCyan)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AgentDepartment.entries) { dept ->
                    FilterChip(
                        selected = selectedDept == dept,
                        onClick = { selectedDept = dept },
                        label = { Text(dept.label) }
                    )
                }
            }
            OutlinedTextField(
                value = instructions,
                onValueChange = { instructions = it },
                label = { Text("System Instructions") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_agent_instructions_input")
            )
            OutlinedTextField(
                value = capabilities,
                onValueChange = { capabilities = it },
                label = { Text("Capabilities (comma separated)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = tools,
                onValueChange = { tools = it },
                label = { Text("Tools (comma separated)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Preferred Gemini Model", style = MaterialTheme.typography.labelLarge, color = NexoraCyan)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-4-argon")) { model ->
                    FilterChip(
                        selected = preferredModel == model,
                        onClick = { preferredModel = model },
                        label = { Text(model) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Require Approval for External Actions", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = requiresApproval, onCheckedChange = { requiresApproval = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) { Text("Cancel") }
                Button(
                    onClick = {
                        onSave(
                            name,
                            roleTitle,
                            selectedDept,
                            instructions,
                            capabilities,
                            tools,
                            preferredModel,
                            requiresApproval
                        )
                    },
                    enabled = name.isNotBlank() && instructions.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("save_custom_agent_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Agent")
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
