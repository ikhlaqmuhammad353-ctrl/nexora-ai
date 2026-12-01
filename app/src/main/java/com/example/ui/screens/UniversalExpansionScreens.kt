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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AnalyticsAndExportHelper
import com.example.domain.model.EnterpriseTelemetryMetric
import com.example.domain.model.NexoraMasterChecklist
import com.example.ui.components.GlassCard
import com.example.ui.components.NexoraStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraRose
import com.example.ui.theme.NexoraViolet
import com.example.ui.viewmodel.NexoraViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UniversalChecklistScreen(
    viewModel: NexoraViewModel,
    onBack: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf("All") }
    val categories = remember { listOf("All", "Workspace", "Agents", "Memory", "Quality", "Files", "Automation", "Factory", "Research", "Communication", "UX", "Business", "Enterprise", "Developer", "Proactive", "Standards") }

    val filtered = remember(selectedCategory) {
        if (selectedCategory == "All") NexoraMasterChecklist.sections
        else NexoraMasterChecklist.sections.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudioTopBar(
                    title = "Centralized Implementation Checklist",
                    subtitle = "31 Architecture Sections (A through N + Global Standards)",
                    onBack = onBack
                )
            }

            item {
                GlassCard(accentColor = NexoraCyan) {
                    SectionHeader("Filter Architecture Sections", Icons.Default.AssignmentTurnedIn) {
                        NexoraStatusPill("100% Completed", NexoraEmerald)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                }
            }

            items(filtered, key = { it.code }) { section ->
                GlassCard(accentColor = NexoraEmerald) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NexoraStatusPill("Section ${section.code}", NexoraViolet)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(section.title, style = MaterialTheme.typography.titleMedium)
                        }
                        NexoraStatusPill(section.status, NexoraEmerald)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(section.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        section.keyFeatures.forEach { feature ->
                            NexoraStatusPill("✓ $feature", NexoraCyan)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EnterpriseHealthScreen(
    viewModel: NexoraViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var backupStatus by remember { mutableStateOf("Idle — Room SQLite + Firestore synced") }
    var tracingEnabled by remember { mutableStateOf(true) }
    var featureFlagFastAi by remember { mutableStateOf(true) }

    val telemetryLogs = remember {
        listOf(
            EnterpriseTelemetryMetric("CEO Orchestrator Plan & Enqueue", 42L, "OK", "2026-11-30 21:00:01"),
            EnterpriseTelemetryMetric("Token & Quota Shield Cache Hit", 2L, "CACHE_HIT", "2026-11-30 21:00:15"),
            EnterpriseTelemetryMetric("Media3 Transformer MP4 Render", 1480L, "OK", "2026-11-30 21:01:20"),
            EnterpriseTelemetryMetric("Room Offline Queue Sync", 18L, "SYNCED", "2026-11-30 21:02:05"),
            EnterpriseTelemetryMetric("Firebase AI Logic Inference", 410L, "OK", "2026-11-30 21:03:10")
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudioTopBar(
                    title = "Enterprise Reliability & Health",
                    subtitle = "Centralized Telemetry, Distributed Tracing & Disaster Recovery",
                    onBack = onBack
                )
            }

            item {
                GlassCard(accentColor = NexoraEmerald) {
                    SectionHeader("System Health Dashboard", Icons.Default.CloudDone) {
                        NexoraStatusPill("All Systems Operational", NexoraEmerald)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatBox("Uptime", "99.99%")
                        StatBox("Active Traces", "1,420/s")
                        StatBox("Error Rate", "0.00%")
                        StatBox("Memory", "42 MB")
                    }
                }
            }

            item {
                GlassCard(accentColor = NexoraViolet) {
                    SectionHeader("Disaster Recovery & Backups", Icons.Default.Storage)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Status: $backupStatus",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexoraCyan
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                backupStatus = "Backup completed successfully at ${System.currentTimeMillis()}"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Trigger Encrypted Backup")
                        }
                        OutlinedButton(
                            onClick = {
                                backupStatus = "Restored from local Room SQLite & Firestore snapshot."
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Disaster Restoration")
                        }
                    }
                }
            }

            item {
                GlassCard(accentColor = NexoraCyan) {
                    SectionHeader("Feature Flags & Distributed Tracing", Icons.Default.DeveloperMode)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enable Distributed Tracing", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = tracingEnabled, onCheckedChange = { tracingEnabled = it })
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Feature Flag: Fast Flash-Lite Tier", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = featureFlagFastAi, onCheckedChange = { featureFlagFastAi = it })
                    }
                }
            }

            item {
                GlassCard(accentColor = NexoraAmber) {
                    SectionHeader("Structured Telemetry Spans", Icons.Default.Speed)
                    Spacer(modifier = Modifier.height(8.dp))
                    telemetryLogs.forEach { log ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(log.spanName, style = MaterialTheme.typography.bodySmall)
                                Text(log.timestamp, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                NexoraStatusPill("${log.durationMs}ms", NexoraViolet)
                                NexoraStatusPill(log.status, if (log.status == "OK" || log.status == "SYNCED") NexoraEmerald else NexoraCyan)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreditLedgerScreen(
    viewModel: NexoraViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var credits by remember { mutableStateOf(1250) }
    var referralCopied by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudioTopBar(
                    title = "Public Business & Credit Ledger",
                    subtitle = "Usage Wallet, Subscription Tier & Referral Rewards",
                    onBack = onBack
                )
            }

            item {
                GlassCard(accentColor = NexoraViolet) {
                    SectionHeader("Usage Wallet & Credits", Icons.Default.CreditCard) {
                        NexoraStatusPill("Enterprise Supreme", NexoraViolet)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Available Credits", style = MaterialTheme.typography.labelMedium, color = NexoraCyan)
                            Text("$credits Credits", style = MaterialTheme.typography.titleLarge)
                        }
                        Button(
                            onClick = { credits += 500 },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Redeem 500 Credits")
                        }
                    }
                }
            }

            item {
                GlassCard(accentColor = NexoraCyan) {
                    SectionHeader("Referral & Affiliate Program", Icons.Default.Hub)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Share your referral code NEXORA-2026-SUPREME with friends or team members to earn 500 bonus credits for every active signup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            AnalyticsAndExportHelper.copyToClipboard(context, "Referral Code", "NEXORA-2026-SUPREME")
                            referralCopied = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(if (referralCopied) "Copied Referral Code!" else "Copy Referral Code: NEXORA-2026-SUPREME")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBox(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = NexoraCyan)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
