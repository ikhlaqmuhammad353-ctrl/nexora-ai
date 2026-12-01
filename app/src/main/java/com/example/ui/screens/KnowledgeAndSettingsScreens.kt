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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AnalyticsAndExportHelper
import com.example.core.signOut
import com.example.domain.model.ProviderConfig
import com.example.domain.model.UiState
import com.example.ui.components.BudgetMeterBar
import com.example.ui.components.GlassCard
import com.example.ui.components.NexoraStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.statusColorFor
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraRose
import com.example.ui.theme.NexoraViolet
import com.example.ui.viewmodel.NexoraViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnowledgeBaseScreen(viewModel: NexoraViewModel, onBack: () -> Unit) {
    val knowledgeState by viewModel.knowledgeState.collectAsStateWithLifecycle()
    val cachedKnowledge by viewModel.cachedKnowledge.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var newTitle by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf("Project Memory") }
    var newContent by remember { mutableStateOf("") }
    var newTags by remember { mutableStateOf("") }

    val entries = (knowledgeState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(entries, searchQuery) {
        val q = searchQuery.trim().lowercase()
        entries.filter { e ->
            q.isBlank() ||
                e.title.lowercase().contains(q) ||
                e.content.lowercase().contains(q) ||
                e.tags.any { it.lowercase().contains(q) }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 800.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudioTopBar("Personal Memory & Knowledge Base", "Private Encrypted Cloud + Offline Cache", onBack)
            }

            item {
                GlassCard(accentColor = NexoraCyan) {
                    SectionHeader("Add Memory Entry", Icons.Default.Add) {
                        IconButton(
                            onClick = {
                                val exportText = entries.joinToString("\n\n---\n\n") {
                                    "# ${it.title} [${it.category}]\nTags: ${it.tags.joinToString()}\n\n${it.content}"
                                }.ifBlank { "No knowledge entries yet." }
                                AnalyticsAndExportHelper.shareTextContent(context, "Nexora Knowledge Export", exportText)
                            }
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Export knowledge")
                        }
                    }
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Memory Title") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = newCategory,
                        onValueChange = { newCategory = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Category") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = newContent,
                        onValueChange = { newContent = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Content (automatically indexed for AI context)") },
                        minLines = 3,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = newTags,
                        onValueChange = { newTags = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Tags (comma separated)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            viewModel.saveKnowledge(newTitle, newCategory, newContent, newTags)
                            newTitle = ""
                            newContent = ""
                            newTags = ""
                        },
                        enabled = newTitle.isNotBlank() && newContent.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save to Private Memory")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Semantic keyword search across memories...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }

            if (filtered.isNotEmpty()) {
                items(filtered, key = { it.id }) { entry ->
                    GlassCard(accentColor = NexoraViolet) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.titleMedium)
                                Text(entry.category, style = MaterialTheme.typography.labelSmall, color = NexoraCyan)
                            }
                            IconButton(onClick = { viewModel.deleteKnowledge(entry.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete memory")
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(entry.content, style = MaterialTheme.typography.bodySmall)
                        if (entry.tags.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                entry.tags.forEach { tag -> NexoraStatusPill("#$tag", NexoraCyan) }
                            }
                        }
                    }
                }
            } else if (cachedKnowledge.isNotEmpty()) {
                items(cachedKnowledge, key = { it.id }) { cached ->
                    GlassCard {
                        Text("${cached.title} (Offline Cache)", style = MaterialTheme.typography.titleSmall)
                        Text(cached.content, style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                item {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Bookmark, contentDescription = null, tint = NexoraCyan)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("No memory items stored yet. Add notes above or save AI outputs from any studio.")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntegrationsAndSettingsScreen(
    viewModel: NexoraViewModel,
    onSignedOut: () -> Unit,
    onOpenChecklist: () -> Unit = {},
    onOpenEnterprise: () -> Unit = {},
    onOpenLedger: () -> Unit = {}
) {
    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val providersState by viewModel.providersState.collectAsStateWithLifecycle()
    val isDark by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val preferNavigationRail by viewModel.preferNavigationRail.collectAsStateWithLifecycle()
    val smartTokenSaver by viewModel.smartTokenSaverEnabled.collectAsStateWithLifecycle()
    val responseCacheEnabled by viewModel.responseCacheEnabled.collectAsStateWithLifecycle()
    val activeLlmProviderId by viewModel.activeLlmProviderId.collectAsStateWithLifecycle()
    val shieldMetrics by viewModel.quotaShieldMetrics.collectAsStateWithLifecycle()
    val aiCacheCount by viewModel.aiCacheCount.collectAsStateWithLifecycle()
    val cachedTasks by viewModel.cachedTasks.collectAsStateWithLifecycle()
    val cachedProjects by viewModel.cachedProjects.collectAsStateWithLifecycle()
    val cachedKnowledge by viewModel.cachedKnowledge.collectAsStateWithLifecycle()
    val offlineCommands by viewModel.offlineCommands.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val providers = (providersState as? UiState.Success)?.data.orEmpty()

    var dailyLimitInput by remember(profile?.dailyTokenLimit) {
        mutableStateOf((profile?.dailyTokenLimit ?: 100_000L).toString())
    }
    var monthlyBudgetInput by remember(profile?.monthlyBudgetUsd) {
        mutableStateOf((profile?.monthlyBudgetUsd ?: 25.0).toString())
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 800.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader("Integrations Marketplace & Governance", Icons.Default.Settings)
            }

            // Budget & Cost Control
            item {
                GlassCard(accentColor = NexoraCyan) {
                    SectionHeader("Cost, Usage & Emergency Controls", Icons.Default.Security)
                    Spacer(modifier = Modifier.height(8.dp))
                    BudgetMeterBar(
                        tokensUsed = profile?.tokensUsedToday ?: 0L,
                        tokenLimit = profile?.dailyTokenLimit ?: 100_000L
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dailyLimitInput,
                            onValueChange = { dailyLimitInput = it },
                            label = { Text("Daily Token Limit") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = monthlyBudgetInput,
                            onValueChange = { monthlyBudgetInput = it },
                            label = { Text("Monthly USD Cap") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Dark Futuristic Glass Theme", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = isDark, onCheckedChange = { viewModel.toggleTheme(it) })
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Use Persistent Navigation Rail", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Show side rail with all studios & shortcuts even on phones",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferNavigationRail,
                            onCheckedChange = { viewModel.toggleNavigationRail(it) },
                            modifier = Modifier.testTag("navigation_rail_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val limit = dailyLimitInput.toLongOrNull() ?: 100_000L
                                val budget = monthlyBudgetInput.toDoubleOrNull() ?: 25.0
                                viewModel.updateBudget(limit, budget)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save Limits")
                        }
                        OutlinedButton(
                            onClick = { viewModel.toggleEmergencyStop() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (profile?.emergencyStop == true) "Resume Agents" else "Emergency Stop")
                        }
                    }
                }
            }

            // Token & Quota Shield (Anti-Waste & Anti-429 Rotation)
            item {
                GlassCard(
                    accentColor = NexoraEmerald,
                    modifier = Modifier.testTag("token_quota_shield_card")
                ) {
                    SectionHeader("Token & Quota Shield", Icons.Default.Bolt) {
                        NexoraStatusPill("${shieldMetrics.tokensSaved} tok saved", NexoraEmerald)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = shieldMetrics.lastOptimizationNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = NexoraCyan
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Cache Hits: ${shieldMetrics.cacheHits}", style = MaterialTheme.typography.labelMedium, color = NexoraEmerald)
                        Text("Key Rotations: ${shieldMetrics.keyRotations}", style = MaterialTheme.typography.labelMedium, color = NexoraAmber)
                        Text("Failovers: ${shieldMetrics.quotaFailovers}", style = MaterialTheme.typography.labelMedium, color = NexoraViolet)
                        Text("Cached: $aiCacheCount", style = MaterialTheme.typography.labelMedium, color = NexoraCyan)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Primary AI Brain Router", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "gemini_ai_logic" to "Firebase Gemini",
                            "openai_compatible" to "OpenAI / OpenRouter",
                            "anthropic_claude" to "Anthropic Claude"
                        ).forEach { (id, label) ->
                            FilterChip(
                                selected = activeLlmProviderId == id,
                                onClick = { viewModel.setActiveLlmProvider(id) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Smart Auto-Fast Model Routing", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Compresses whitespace/memory & routes quick prompts to Flash-Lite to save quota",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = smartTokenSaver,
                            onCheckedChange = { viewModel.setSmartTokenSaver(it) },
                            modifier = Modifier.testTag("smart_token_saver_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("0-Token Semantic Response Cache", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Serves matching repeat prompts instantly from Room with zero API tokens spent",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = responseCacheEnabled,
                            onCheckedChange = { viewModel.setResponseCacheEnabled(it) },
                            modifier = Modifier.testTag("semantic_cache_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { viewModel.clearAiResponseCache() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clear_ai_cache_button")
                    ) {
                        Text("Clear Semantic AI Cache ($aiCacheCount entries)")
                    }
                }
            }

            // Universal Intelligence Expansion Hub
            item {
                GlassCard(accentColor = NexoraViolet) {
                    SectionHeader("Universal Intelligence Expansion Hub", Icons.Default.Hub)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Access centralized implementation validation across all 31 architecture sections, enterprise telemetry health, and public business credit ledgers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onOpenChecklist,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("open_checklist_button")
                    ) {
                        Text("📋 Centralized Implementation Checklist (31 Sections)")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenEnterprise,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("open_enterprise_button")
                    ) {
                        Text("⚡ Enterprise Reliability & Health Dashboard")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenLedger,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("open_ledger_button")
                    ) {
                        Text("💳 Public Business & Credit Ledger")
                    }
                }
            }

            // Integrations Marketplace
            item {
                SectionHeader("AI & Tool Providers", Icons.Default.Hub)
                Text(
                    text = "Paste 1 or multiple API keys (newline or comma separated) per provider for automatic HTTP 429 cooldown rotation. Keys stay strictly on-device in private DataStore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(providers, key = { it.id }) { provider ->
                ProviderMarketplaceCard(
                    provider = provider,
                    onTestAndSave = { endpoint, model, token ->
                        viewModel.configureAndTestProvider(provider, endpoint, model, token)
                    }
                )
            }

            // Room Offline Database & Local Cache Management
            item {
                GlassCard(
                    accentColor = NexoraViolet,
                    modifier = Modifier.testTag("room_local_management_card")
                ) {
                    SectionHeader("Room Offline Database", Icons.Default.Storage) {
                        NexoraStatusPill(
                            label = if (viewModel.isNetworkOnline()) "Online Sync" else "Offline Mode",
                            color = if (viewModel.isNetworkOnline()) NexoraEmerald else NexoraRose
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tasks, projects, knowledge memories, and offline command queues are cached locally in SQLite via Room.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Tasks: ${cachedTasks.size}", style = MaterialTheme.typography.labelMedium, color = NexoraCyan)
                        Text("Projects: ${cachedProjects.size}", style = MaterialTheme.typography.labelMedium, color = NexoraCyan)
                        Text("Memory: ${cachedKnowledge.size}", style = MaterialTheme.typography.labelMedium, color = NexoraCyan)
                        Text("Queue: ${offlineCommands.size}", style = MaterialTheme.typography.labelMedium, color = NexoraViolet)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { viewModel.clearLocalRoomCache() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clear_room_cache_button")
                    ) {
                        Text("Clear Local Room Cache")
                    }
                }
            }

            // Account & Sign Out
            item {
                GlassCard(accentColor = NexoraRose) {
                    Text("Account: ${profile?.displayName ?: "Signed In"}", style = MaterialTheme.typography.titleMedium)
                    Text(profile?.email ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            signOut(credentialManager, scope, onSignedOut)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NexoraRose,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderMarketplaceCard(
    provider: ProviderConfig,
    onTestAndSave: (endpoint: String, model: String, token: String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var endpoint by remember(provider.endpointUrl) { mutableStateOf(provider.endpointUrl) }
    var model by remember(provider.selectedModel) { mutableStateOf(provider.selectedModel) }
    var token by remember { mutableStateOf("") }

    val color = statusColorFor(provider.status)
    val isBuiltInFirebase = provider.endpointUrl.startsWith("firebase://")

    GlassCard(accentColor = color, onClick = { expanded = !expanded }) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(provider.name, style = MaterialTheme.typography.titleSmall)
                Text("${provider.category} • ${provider.selectedModel}", style = MaterialTheme.typography.labelSmall, color = NexoraCyan)
            }
            NexoraStatusPill(provider.status, color)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(provider.lastCheckedNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (expanded) {
            Spacer(modifier = Modifier.height(10.dp))
            if (!isBuiltInFirebase) {
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text("HTTPS Endpoint URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = {
                    Text(
                        if (isBuiltInFirebase)
                            "Optional Backup Gemini Key Pool (anti-quota rotation, saved locally)"
                        else
                            "API Key Pool (1+ keys separated by newline/comma, saved locally)"
                    )
                },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                label = { Text("Selected Model ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { onTestAndSave(endpoint, model, token) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isBuiltInFirebase) "Verify Firebase AI Logic & Save Pool" else "Test Connection & Save Pool")
            }
        }
    }
}
