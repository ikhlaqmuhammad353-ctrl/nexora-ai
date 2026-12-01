package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.core.AnalyticsAndExportHelper
import com.example.domain.model.UiState
import com.example.domain.model.VideoAspectPreset
import com.example.domain.model.VideoClipSegment
import com.example.domain.model.VideoColorGrade
import com.example.domain.model.VideoExportState
import com.example.domain.video.NexoraVideoEngine
import com.example.ui.components.GlassCard
import com.example.ui.components.NexoraStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraRose
import com.example.ui.theme.NexoraViolet
import com.example.ui.viewmodel.NexoraViewModel
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoEditorAndClipperScreen(
    viewModel: NexoraViewModel,
    onBack: () -> Unit
) {
    val sourceState by viewModel.videoSourceState.collectAsStateWithLifecycle()
    val planState by viewModel.autonomousEditPlanState.collectAsStateWithLifecycle()
    val clips by viewModel.editableClips.collectAsStateWithLifecycle()
    val selectedGrade by viewModel.selectedColorGrade.collectAsStateWithLifecycle()
    val selectedAspect by viewModel.selectedAspectPreset.collectAsStateWithLifecycle()
    val removeAudio by viewModel.removeVideoAudio.collectAsStateWithLifecycle()
    val exportState by viewModel.videoExportState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var linkInput by remember { mutableStateOf("") }
    var editingGoal by remember {
        mutableStateOf("Auto-cut top viral hooks for 9:16 Reels with DaVinci Teal & Orange grade and bold captions")
    }
    var previewOutputUri by remember { mutableStateOf<Uri?>(null) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            previewOutputUri = null
            viewModel.loadAndAnalyzeLocalVideo(uri, editingGoal)
        }
    }

    val sourceMeta = (sourceState as? UiState.Success)?.data
    val activePlayableUri: Uri? = remember(sourceMeta, previewOutputUri) {
        previewOutputUri ?: sourceMeta?.takeIf { it.isDirectPlayable && it.uriString.isNotBlank() }
            ?.let { Uri.parse(it.uriString) }
    }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build()
    }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }
    LaunchedEffect(activePlayableUri) {
        if (activePlayableUri != null) {
            exoPlayer.setMediaItem(MediaItem.fromUri(activePlayableUri))
            exoPlayer.prepare()
        } else {
            exoPlayer.stop()
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudioTopBar(
                    title = "AI Video Clipper & Pro Editor",
                    subtitle = "Link & Video Analysis • DaVinci Resolve / CapCut Auto-Cut",
                    onBack = onBack
                )
            }

            // 1. Source Picker & Link Analyzer
            item {
                GlassCard(accentColor = NexoraCyan) {
                    SectionHeader("1. Load Video or Analyze Link", Icons.Default.ContentCut)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "Viral 9:16 Reels" to "Auto-cut high-retention viral hooks for 9:16 Shorts/Reels with CapCut Pop grade and bold captions",
                            "DaVinci Cinema" to "Create a cinematic DaVinci Resolve Teal & Orange edit highlighting dramatic beats",
                            "Podcast Highlights" to "Extract top 3 insightful soundbites with tight pacing and clean captions",
                            "Higgsfield Neon" to "Apply futuristic Higgsfield Neon grade and fast hook cuts"
                        ).forEach { (chipLabel, presetGoal) ->
                            FilterChip(
                                selected = editingGoal == presetGoal,
                                onClick = { editingGoal = presetGoal },
                                label = { Text(chipLabel) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = editingGoal,
                        onValueChange = { editingGoal = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Autonomous Editing Instruction (like Claude / DaVinci / CapCut)") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("pick_video_clipper_button")
                    ) {
                        Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pick Device Video & AI Auto-Clip")
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = linkInput,
                        onValueChange = { linkInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_link_input"),
                        label = { Text("Or paste Video / YouTube / Reels / .mp4 Link") },
                        leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            previewOutputUri = null
                            viewModel.loadAndAnalyzeVideoLink(linkInput, editingGoal)
                        },
                        enabled = linkInput.isNotBlank() && sourceState !is UiState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("analyze_video_link_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Analyze Link & Generate Clip Plan")
                    }
                }
            }

            // 2. Source Metadata + Live ExoPlayer Preview + Keyframes
            when (val sState = sourceState) {
                is UiState.Loading -> item {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Inspecting video frames & metadata...")
                        }
                    }
                }
                is UiState.Error -> item {
                    GlassCard(accentColor = NexoraRose) {
                        Text(sState.message, color = NexoraRose, style = MaterialTheme.typography.bodySmall)
                    }
                }
                is UiState.Success -> {
                    val meta = sState.data
                    item {
                        GlassCard(accentColor = NexoraViolet) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(meta.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = buildString {
                                            append("Duration: ${NexoraVideoEngine.formatMmSs(meta.durationMs)}")
                                            if (meta.width > 0) append(" • ${meta.width}x${meta.height}")
                                            if (meta.authorOrChannel.isNotBlank()) append(" • ${meta.authorOrChannel}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexoraCyan
                                    )
                                }
                                if (previewOutputUri != null) {
                                    NexoraStatusPill("Rendered MP4", NexoraEmerald)
                                } else {
                                    NexoraStatusPill(
                                        if (meta.isDirectPlayable) "Direct Edit Ready" else "Link Script Mode",
                                        if (meta.isDirectPlayable) NexoraEmerald else NexoraAmber
                                    )
                                }
                            }

                            if (activePlayableUri != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                AndroidView(
                                    factory = { ctx ->
                                        PlayerView(ctx).apply {
                                            player = exoPlayer
                                            useController = true
                                        }
                                    },
                                    update = { pv -> pv.player = exoPlayer },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                if (previewOutputUri != null) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    OutlinedButton(
                                        onClick = { previewOutputUri = null },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Switch Back to Source Preview")
                                    }
                                }
                            }

                            if (meta.keyframes.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Extracted Timeline Keyframes", style = MaterialTheme.typography.labelMedium)
                                Spacer(modifier = Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(meta.keyframes) { bmp ->
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Extracted video keyframe",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(width = 112.dp, height = 66.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }

            // 3. Autonomous AI Edit Plan & Viral Clips Timeline
            when (val pState = planState) {
                is UiState.Loading -> item {
                    GlassCard(accentColor = NexoraCyan) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("AI Director is analyzing hooks, pacing, grade & viral cuts...")
                        }
                    }
                }
                is UiState.Error -> item {
                    GlassCard(accentColor = NexoraRose) {
                        Text(pState.message, color = NexoraRose, style = MaterialTheme.typography.bodySmall)
                    }
                }
                is UiState.Success -> {
                    val plan = pState.data
                    item {
                        GlassCard(accentColor = NexoraEmerald) {
                            SectionHeader("2. AI Director Edit Blueprint", Icons.Default.MovieFilter)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(plan.styleSummary, style = MaterialTheme.typography.bodyMedium)
                            if (plan.directorNotes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(plan.directorNotes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("DaVinci / CapCut Color Grade", style = MaterialTheme.typography.labelMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VideoColorGrade.entries.forEach { grade ->
                                    FilterChip(
                                        selected = selectedGrade == grade,
                                        onClick = { viewModel.setVideoColorGrade(grade) },
                                        label = { Text(grade.label) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Output Aspect Ratio", style = MaterialTheme.typography.labelMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VideoAspectPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = selectedAspect == preset,
                                        onClick = { viewModel.setVideoAspectPreset(preset) },
                                        label = { Text(preset.label) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Mute Original Audio Track", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = removeAudio, onCheckedChange = { viewModel.setRemoveVideoAudio(it) })
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { viewModel.regenerateEditPlan(editingGoal) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Regenerate AI Cut Plan")
                            }
                        }
                    }

                    // Viral Clip Cards with Live Seek & RangeSlider Trim
                    items(clips, key = { it.id }) { clip ->
                        ClipTimelineCard(
                            clip = clip,
                            maxDurationMs = (sourceMeta?.durationMs ?: 120_000L).coerceAtLeast(3000L),
                            canPreview = sourceMeta?.isDirectPlayable == true,
                            onToggleSelected = { viewModel.toggleClipSelected(clip.id) },
                            onUpdateBounds = { s, e -> viewModel.updateClipBounds(clip.id, s, e) },
                            onPreviewClip = {
                                previewOutputUri = null
                                exoPlayer.seekTo(clip.startMs)
                                exoPlayer.play()
                            }
                        )
                    }

                    // 4. Hardware Media3 Transformer Render + EDL/SRT Exports
                    item {
                        GlassCard(accentColor = NexoraCyan) {
                            SectionHeader("3. Render MP4 & Export Timeline")
                            Spacer(modifier = Modifier.height(8.dp))
                            when (val exp = exportState) {
                                is VideoExportState.Preparing -> {
                                    Text("Preparing Media3 hardware pipeline...", style = MaterialTheme.typography.bodySmall)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                                is VideoExportState.Rendering -> {
                                    Text("Rendering MP4 (${exp.progressPercent}%)...", style = MaterialTheme.typography.bodySmall, color = NexoraCyan)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { (exp.progressPercent / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                is VideoExportState.Completed -> {
                                    val renderedFile = remember(exp.outputFilePath) { File(exp.outputFilePath) }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NexoraEmerald)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Rendered ${exp.fileSizeBytes / 1024} KB MP4 (${NexoraVideoEngine.formatMmSs(exp.durationMs)})",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = NexoraEmerald
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { previewOutputUri = Uri.fromFile(renderedFile) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Play MP4")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                AnalyticsAndExportHelper.shareLocalFile(
                                                    context = context,
                                                    file = renderedFile,
                                                    mimeType = "video/mp4",
                                                    chooserTitle = "Save or Share Edited MP4"
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Share MP4")
                                        }
                                    }
                                }
                                is VideoExportState.Error -> {
                                    Text(exp.message, color = NexoraRose, style = MaterialTheme.typography.bodySmall)
                                }
                                VideoExportState.Idle -> Unit
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { viewModel.renderAndExportEditedVideo() },
                                enabled = clips.any { it.selected } &&
                                    exportState !is VideoExportState.Preparing &&
                                    exportState !is VideoExportState.Rendering,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("render_edited_mp4_button")
                            ) {
                                Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Render & Export Edited MP4")
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val edl = NexoraVideoEngine.buildEdlScript(plan.projectTitle, clips)
                                        AnalyticsAndExportHelper.exportTextAsFile(
                                            context = context,
                                            fileNamePrefix = plan.projectTitle,
                                            extension = "edl",
                                            mimeType = "text/plain",
                                            content = edl
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Export .EDL")
                                }
                                OutlinedButton(
                                    onClick = {
                                        AnalyticsAndExportHelper.exportTextAsFile(
                                            context = context,
                                            fileNamePrefix = plan.projectTitle,
                                            extension = "srt",
                                            mimeType = "application/x-subrip",
                                            content = plan.srtSubtitles.ifBlank { "1\n00:00:00,000 --> 00:00:04,000\n${plan.projectTitle}" }
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Export .SRT")
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    val summary = buildString {
                                        appendLine("# ${plan.projectTitle}")
                                        appendLine("Grade: ${selectedGrade.label} | Aspect: ${selectedAspect.label}")
                                        appendLine("Notes: ${plan.directorNotes}\n")
                                        clips.filter { it.selected }.forEach { c ->
                                            appendLine("- ${c.title} [${NexoraVideoEngine.formatMmSs(c.startMs)} - ${NexoraVideoEngine.formatMmSs(c.endMs)}] (${c.viralityScore}/100): ${c.captionText}")
                                        }
                                    }
                                    viewModel.saveKnowledge(
                                        title = "Video Edit: ${plan.projectTitle.take(36)}",
                                        category = "Video Editor",
                                        content = summary,
                                        tagsRaw = "video_editor, clips, ${selectedGrade.label}"
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Edit Plan to Knowledge Base")
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun ClipTimelineCard(
    clip: VideoClipSegment,
    maxDurationMs: Long,
    canPreview: Boolean,
    onToggleSelected: () -> Unit,
    onUpdateBounds: (Long, Long) -> Unit,
    onPreviewClip: () -> Unit
) {
    GlassCard(accentColor = if (clip.selected) NexoraCyan else NexoraRose) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Checkbox(checked = clip.selected, onCheckedChange = { onToggleSelected() })
                Column(modifier = Modifier.weight(1f)) {
                    Text("${clip.index}. ${clip.title}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${NexoraVideoEngine.formatMmSs(clip.startMs)} → ${NexoraVideoEngine.formatMmSs(clip.endMs)} • ${clip.effectPreset}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NexoraCyan
                    )
                }
            }
            NexoraStatusPill("${clip.viralityScore}/100", NexoraEmerald)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text("Caption: \"${clip.captionText}\"", style = MaterialTheme.typography.bodySmall, color = NexoraViolet)
        Text(clip.hookReason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(6.dp))
        val totalF = maxDurationMs.toFloat().coerceAtLeast(3000f)
        RangeSlider(
            value = clip.startMs.toFloat().coerceIn(0f, totalF - 500f)..clip.endMs.toFloat().coerceIn(500f, totalF),
            onValueChange = { range ->
                val s = range.start.toLong().coerceIn(0L, maxDurationMs - 1000L)
                val e = range.endInclusive.toLong().coerceIn(s + 1000L, maxDurationMs)
                onUpdateBounds(s, e)
            },
            valueRange = 0f..totalF
        )
        if (canPreview) {
            OutlinedButton(
                onClick = onPreviewClip,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Preview Clip")
            }
        }
    }
}
