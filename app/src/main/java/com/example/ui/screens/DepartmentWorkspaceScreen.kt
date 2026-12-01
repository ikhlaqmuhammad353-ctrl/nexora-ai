package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AnalyticsAndExportHelper
import com.example.domain.model.AgentCatalogue
import com.example.domain.model.AnalyticsSummary
import com.example.domain.model.StudioDepartment
import com.example.domain.model.UiState
import com.example.ui.components.AiOutputCard
import com.example.ui.components.GlassCard
import com.example.ui.components.NexoraStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraRose
import com.example.ui.theme.NexoraViolet
import com.example.ui.viewmodel.NexoraViewModel

@Composable
fun DepartmentWorkspaceScreen(
    departmentId: String,
    viewModel: NexoraViewModel,
    onBack: () -> Unit,
    onOpenStudio: (String) -> Unit = {}
) {
    when (departmentId) {
        StudioDepartment.VIDEO.id -> VideoStudioScreen(
            viewModel = viewModel,
            onBack = onBack,
            onOpenVideoEditor = { onOpenStudio(StudioDepartment.VIDEO_EDITOR.id) }
        )
        StudioDepartment.VIDEO_EDITOR.id -> VideoEditorAndClipperScreen(viewModel, onBack)
        StudioDepartment.IMAGE.id -> ImageStudioScreen(viewModel, onBack)
        StudioDepartment.AUDIO.id -> AudioStudioScreen(viewModel, onBack)
        StudioDepartment.AUTOMATION.id -> AutomationScreen(viewModel, onBack)
        StudioDepartment.ANALYTICS.id -> DataAnalyticsWorkspace(viewModel, onBack)
        StudioDepartment.EDUCATION.id -> EducationWorkspace(viewModel, onBack)
        else -> GenericDepartmentWorkspace(
            dept = StudioDepartment.entries.firstOrNull { it.id == departmentId } ?: StudioDepartment.RESEARCH,
            viewModel = viewModel,
            onBack = onBack
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GenericDepartmentWorkspace(
    dept: StudioDepartment,
    viewModel: NexoraViewModel,
    onBack: () -> Unit
) {
    val outputState by viewModel.departmentOutputState.collectAsStateWithLifecycle()
    val providersState by viewModel.providersState.collectAsStateWithLifecycle()
    val customAgents by viewModel.customAgents.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val agent = remember(dept, customAgents) { AgentCatalogue.findById(dept.agentId, customAgents) }
    var prompt by remember(dept) { mutableStateOf(dept.samplePrompt) }

    val searchProvider = (providersState as? UiState.Success)?.data?.firstOrNull { it.category == "SEARCH" }

    val subOptions = remember(dept) {
        when (dept) {
            StudioDepartment.RESEARCH -> listOf("Deep Dive", "Competitor Matrix", "Architecture Brief", "Executive Summary")
            StudioDepartment.CODING -> listOf("Kotlin / Compose", "Bug Fix", "Architecture", "SQL Schema", "Unit Tests")
            StudioDepartment.WEBSITE -> listOf("React + Tailwind", "HTML/CSS Landing", "SEO Markup", "UI/UX Spec")
            StudioDepartment.SOCIAL -> listOf("YouTube", "Instagram", "TikTok", "X", "LinkedIn")
            StudioDepartment.SEO -> listOf("Keyword Cluster", "Full SEO Article", "On-Page Audit", "YouTube SEO")
            StudioDepartment.DOCUMENTS -> listOf("Executive Report", "SOP", "Markdown Table", "Meeting Brief")
            StudioDepartment.BUSINESS -> listOf("Pricing Strategy", "Go-To-Market", "E-Com Listing", "SWOT Analysis")
            StudioDepartment.PRODUCTIVITY -> listOf("Action Items", "Daily Agenda", "Email Draft", "OKR Breakdown")
            StudioDepartment.TRANSLATION -> listOf("Natural Localization", "Formal Business", "UI Strings", "Side-by-Side")
            StudioDepartment.DESIGN_3D -> listOf("Blender PBR Scene", "Three.js Shader", "Lighting Rig", "Asset Specs")
            StudioDepartment.PRESENTATIONS -> listOf("Investor Pitch", "Product Keynote", "Workshop Deck", "Speaker Notes")
            StudioDepartment.TRAVEL -> listOf("Day-by-Day Plan", "Transit & Budget", "Packing List", "Food & Culture")
            StudioDepartment.FINANCE -> listOf("Budget Framework", "SaaS Unit Economics", "Ratio Breakdown", "Scenario Table")
            StudioDepartment.LEGAL -> listOf("Clause Breakdown", "Privacy Checklist", "Risk Redlines", "Plain Summary")
            else -> listOf("Standard", "Deep Dive", "Step-by-Step Plan", "Executive Summary")
        }
    }
    var selectedSubOption by remember(dept) { mutableStateOf(subOptions.first()) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 800.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudioTopBar(dept.title, "${agent.name} • ${dept.subtitle}", onBack)
            }

            if (dept == StudioDepartment.RESEARCH) {
                item {
                    GlassCard(accentColor = if (searchProvider?.status == "CONNECTED") NexoraEmerald else NexoraAmber) {
                        Text(
                            text = if (searchProvider?.status == "CONNECTED")
                                "Live Web Search provider connected (${searchProvider.endpointUrl})."
                            else
                                "Honest Search Mode: No external Web Search API is connected in Integrations, so Gemini synthesizes from model knowledge without fabricating live web citations.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (dept == StudioDepartment.SOCIAL) {
                item {
                    GlassCard(accentColor = NexoraAmber) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = NexoraAmber)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Approval Gate Active: Social posts and campaigns are drafted locally for review; external publishing requires explicit user authorization.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            item {
                GlassCard(accentColor = NexoraCyan) {
                    Text("Focus Mode", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        subOptions.forEach { option ->
                            FilterChip(
                                selected = selectedSubOption == option,
                                onClick = { selectedSubOption = option },
                                label = { Text(option) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("department_prompt_input"),
                        label = { Text("Request for ${agent.name}") },
                        minLines = 3,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            viewModel.runDepartmentPrompt(
                                agentId = agent.id,
                                departmentTitle = dept.title,
                                prompt = "[$selectedSubOption] $prompt"
                            )
                        },
                        enabled = prompt.isNotBlank() && outputState !is UiState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("run_department_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Run ${dept.title}")
                    }
                }
            }

            item {
                when (val s = outputState) {
                    is UiState.Loading -> GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("${agent.name} is working...")
                        }
                    }
                    is UiState.Streaming -> AiOutputCard(dept.title, "${agent.name} • Live", s.partialText)
                    is UiState.Success -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiOutputCard(dept.title, "${agent.name} • Complete", s.data)
                        OutlinedButton(
                            onClick = {
                                viewModel.saveKnowledge(
                                    title = "${dept.title}: ${prompt.take(40)}",
                                    category = dept.title,
                                    content = s.data,
                                    tagsRaw = "${dept.id}, $selectedSubOption"
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Output to Knowledge Base")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    AnalyticsAndExportHelper.exportTextAsFile(
                                        context = context,
                                        fileNamePrefix = dept.id,
                                        extension = "md",
                                        mimeType = "text/markdown",
                                        content = "# ${dept.title} — ${agent.name}\n\n${s.data}"
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export .md")
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.scheduleQuickFollowUp(
                                        title = "${dept.title}: ${prompt.take(40)}",
                                        notes = s.data,
                                        category = dept.title,
                                        agentId = agent.id
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.EventAvailable, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Schedule Task")
                            }
                        }
                    }
                    is UiState.Error -> GlassCard(accentColor = NexoraRose) {
                        Text(s.message, color = NexoraRose, style = MaterialTheme.typography.bodySmall)
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun DataAnalyticsWorkspace(viewModel: NexoraViewModel, onBack: () -> Unit) {
    val outputState by viewModel.departmentOutputState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var csvText by remember { mutableStateOf(StudioDepartment.ANALYTICS.samplePrompt) }
    val summary: AnalyticsSummary? = remember(csvText) { AnalyticsAndExportHelper.parseCsv(csvText) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 800.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudioTopBar("Data Analytics Studio", "CSV Statistics, Interactive Charts & AI Insights", onBack)
            }

            item {
                GlassCard(accentColor = NexoraCyan) {
                    SectionHeader("CSV Dataset Input", Icons.Default.Analytics)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = csvText,
                        onValueChange = { csvText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("analytics_csv_input"),
                        label = { Text("Paste CSV rows (header + numeric columns)") },
                        minLines = 5,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.runDepartmentPrompt(
                                    agentId = "data_analyst",
                                    departmentTitle = "Data Analytics",
                                    prompt = "Analyze this CSV dataset, compute key trends, anomalies, and actionable recommendations:\n$csvText"
                                )
                            },
                            enabled = csvText.isNotBlank() && outputState !is UiState.Loading,
                            modifier = Modifier
                                .weight(1.4f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Generate AI Report")
                        }
                        OutlinedButton(
                            onClick = {
                                AnalyticsAndExportHelper.exportTextAsFile(
                                    context = context,
                                    fileNamePrefix = "analytics_data",
                                    extension = "csv",
                                    mimeType = "text/csv",
                                    content = csvText
                                )
                            },
                            enabled = csvText.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export CSV")
                        }
                    }
                }
            }

            if (summary != null) {
                item {
                    GlassCard(accentColor = NexoraViolet) {
                        Text("Computed Metrics (${summary.metricColumn})", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatBox("Rows", "${summary.rowCount}")
                            StatBox("Min", String.format("%.1f", summary.min))
                            StatBox("Avg", String.format("%.1f", summary.average))
                            StatBox("Max", String.format("%.1f", summary.max))
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        ) {
                            val pts = summary.points
                            val maxVal = summary.max.coerceAtLeast(1.0)
                            val barWidth = (size.width / (pts.size * 1.6f)).coerceAtLeast(12f)
                            val gap = (size.width - barWidth * pts.size) / (pts.size + 1)
                            pts.forEachIndexed { idx, pt ->
                                val barHeight = ((pt.value / maxVal) * (size.height - 24f)).toFloat()
                                val left = gap + idx * (barWidth + gap)
                                val top = size.height - barHeight
                                drawRect(
                                    brush = Brush.verticalGradient(listOf(NexoraCyan, NexoraBlue)),
                                    topLeft = Offset(left, top),
                                    size = Size(barWidth, barHeight)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            summary.points.forEach { pt ->
                                Text(pt.label, style = MaterialTheme.typography.labelSmall, color = NexoraCyan)
                            }
                        }
                    }
                }
            }

            item {
                when (val s = outputState) {
                    is UiState.Loading -> GlassCard { CircularProgressIndicator() }
                    is UiState.Streaming -> AiOutputCard("Analytics Report", "Data Analyst • Live", s.partialText)
                    is UiState.Success -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiOutputCard("Analytics Report", "Data Analyst • Complete", s.data)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.saveKnowledge(
                                        title = "Analytics Report (${summary?.metricColumn ?: "CSV"})",
                                        category = "Data Analytics",
                                        content = s.data,
                                        tagsRaw = "analytics, csv"
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Report")
                            }
                            OutlinedButton(
                                onClick = {
                                    AnalyticsAndExportHelper.exportTextAsFile(
                                        context = context,
                                        fileNamePrefix = "analytics_report",
                                        extension = "md",
                                        mimeType = "text/markdown",
                                        content = s.data
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export .md")
                            }
                        }
                    }
                    is UiState.Error -> GlassCard(accentColor = NexoraRose) { Text(s.message, color = NexoraRose) }
                    else -> Unit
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EducationWorkspace(viewModel: NexoraViewModel, onBack: () -> Unit) {
    val quizState by viewModel.quizState.collectAsStateWithLifecycle()
    val tutorState by viewModel.departmentOutputState.collectAsStateWithLifecycle()

    var topic by remember { mutableStateOf(StudioDepartment.EDUCATION.samplePrompt) }
    var subject by remember { mutableStateOf("Physics") }
    var difficulty by remember { mutableStateOf("Intermediate") }
    val selectedAnswers = remember { mutableStateMapOf<Int, Int>() }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 800.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudioTopBar("Education & Learning Studio", "AI Tutor, Concept Explanations & Practice Quizzes", onBack)
            }

            item {
                GlassCard(accentColor = NexoraCyan) {
                    SectionHeader("Study Topic", Icons.Default.School)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Mathematics", "Physics", "Chemistry", "English", "Languages").forEach { sub ->
                            FilterChip(selected = subject == sub, onClick = { subject = sub }, label = { Text(sub) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Beginner", "Intermediate", "Advanced").forEach { diff ->
                            FilterChip(selected = difficulty == diff, onClick = { difficulty = diff }, label = { Text(diff) })
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Concept or homework topic") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val agentId = when (subject) {
                                    "Mathematics" -> "mathematics_expert"
                                    "Physics" -> "physics_expert"
                                    else -> "education_tutor"
                                }
                                viewModel.runDepartmentPrompt(agentId, "Education ($subject)", "Explain clearly ($difficulty): $topic")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Explain Concept")
                        }
                        OutlinedButton(
                            onClick = {
                                selectedAnswers.clear()
                                viewModel.generateEducationQuiz("$subject: $topic", difficulty)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Practice Quiz")
                        }
                    }
                }
            }

            when (val qState = quizState) {
                is UiState.Loading -> item { GlassCard { CircularProgressIndicator() } }
                is UiState.Error -> item { GlassCard(accentColor = NexoraRose) { Text(qState.message, color = NexoraRose) } }
                is UiState.Success -> {
                    itemsIndexed(qState.data) { qIdx, q ->
                        GlassCard(accentColor = NexoraViolet) {
                            Text("Q${qIdx + 1}. ${q.question}", style = MaterialTheme.typography.titleSmall)
                            Spacer(modifier = Modifier.height(8.dp))
                            q.options.forEachIndexed { optIdx, opt ->
                                val picked = selectedAnswers[qIdx]
                                val isPicked = picked == optIdx
                                val isCorrect = optIdx == q.correctIndex
                                val chipColor = when {
                                    picked == null -> NexoraBlue
                                    isCorrect -> NexoraEmerald
                                    isPicked -> NexoraRose
                                    else -> NexoraBlue
                                }
                                OutlinedButton(
                                    onClick = { selectedAnswers[qIdx] = optIdx },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "${('A' + optIdx)}. $opt",
                                        color = if (picked != null && (isCorrect || isPicked)) chipColor else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            if (selectedAnswers[qIdx] != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Explanation: ${q.explanation}", style = MaterialTheme.typography.bodySmall, color = NexoraCyan)
                            }
                        }
                    }
                }
                else -> Unit
            }

            item {
                when (val s = tutorState) {
                    is UiState.Loading -> GlassCard { CircularProgressIndicator() }
                    is UiState.Streaming -> AiOutputCard("AI Tutor", "$subject Tutor • Live", s.partialText)
                    is UiState.Success -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiOutputCard("AI Tutor", "$subject Tutor", s.data)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.saveKnowledge(
                                        title = "$subject: ${topic.take(36)}",
                                        category = "Education",
                                        content = s.data,
                                        tagsRaw = "$subject, $difficulty"
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Study Notes")
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.scheduleQuickFollowUp(
                                        title = "Review $subject: ${topic.take(36)}",
                                        notes = s.data,
                                        category = "Education",
                                        agentId = "education_tutor"
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.EventAvailable, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Schedule Review")
                            }
                        }
                    }
                    is UiState.Error -> GlassCard(accentColor = NexoraRose) { Text(s.message, color = NexoraRose) }
                    else -> Unit
                }
            }
        }
    }
}
