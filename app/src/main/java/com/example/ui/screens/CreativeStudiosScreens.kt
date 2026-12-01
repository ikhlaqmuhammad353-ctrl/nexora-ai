package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AnalyticsAndExportHelper
import com.example.domain.model.StudioDepartment
import com.example.domain.model.UiState
import com.example.ui.components.AiOutputCard
import com.example.ui.components.GlassCard
import com.example.ui.components.NexoraStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraRose
import com.example.ui.theme.NexoraViolet
import com.example.ui.viewmodel.NexoraViewModel
import com.google.firebase.ai.type.AspectRatio
import java.util.Locale

@Composable
fun StudioTopBar(title: String, subtitle: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .testTag("studio_back_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = NexoraCyan)
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = NexoraCyan)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoStudioScreen(
    viewModel: NexoraViewModel,
    onBack: () -> Unit,
    onOpenVideoEditor: () -> Unit = {}
) {
    val storyboardState by viewModel.videoStoryboardState.collectAsStateWithLifecycle()
    val providersState by viewModel.providersState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var topic by remember { mutableStateOf(StudioDepartment.VIDEO.samplePrompt) }
    var aspectRatio by remember { mutableStateOf("9:16") }
    var formatLabel by remember { mutableStateOf("YouTube Shorts") }

    val videoProvider = (providersState as? UiState.Success)?.data
        ?.firstOrNull { it.category == "VIDEO" }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 800.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudioTopBar("Video Generation Studio", "Scripts, Storyboards, Prompts & Subtitles", onBack)
            }

            item {
                GlassCard(accentColor = NexoraViolet) {
                    SectionHeader("Autonomous Video Clipper & Editor", Icons.Default.ContentCut) {
                        NexoraStatusPill("CapCut • Resolve", NexoraCyan)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Analyze any video link or device MP4, auto-detect viral highlight clips, apply color grades, 9:16 crop, subtitles (.SRT), DaVinci (.EDL), and render real MP4 exports.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onOpenVideoEditor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("open_video_clipper_from_studio")
                    ) {
                        Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open AI Video Clipper & Timeline Editor")
                    }
                }
            }

            item {
                GlassCard(accentColor = if (videoProvider?.status == "CONNECTED") NexoraEmerald else NexoraAmber) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Video Rendering Provider", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (videoProvider?.status == "CONNECTED")
                                    "${videoProvider.name} connected (${videoProvider.selectedModel})"
                                else
                                    "Gemini Storyboard & SRT engine active. Connect a Veo backend endpoint in Integrations for cloud MP4 rendering.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        NexoraStatusPill(
                            label = videoProvider?.status ?: "STORYBOARD READY",
                            color = if (videoProvider?.status == "CONNECTED") NexoraEmerald else NexoraAmber
                        )
                    }
                }
            }

            item {
                GlassCard(accentColor = NexoraCyan) {
                    SectionHeader("Production Setup", Icons.Default.Videocam)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Format", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("YouTube Shorts", "Instagram Reels", "Facebook Reels", "Long-Form 16:9").forEach { fmt ->
                            FilterChip(
                                selected = formatLabel == fmt,
                                onClick = {
                                    formatLabel = fmt
                                    aspectRatio = if (fmt == "Long-Form 16:9") "16:9" else "9:16"
                                },
                                label = { Text(fmt) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Aspect Ratio", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("9:16", "16:9", "1:1").forEach { ratio ->
                            FilterChip(
                                selected = aspectRatio == ratio,
                                onClick = { aspectRatio = ratio },
                                label = { Text(ratio) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_topic_input"),
                        label = { Text("Video concept or script prompt") },
                        minLines = 3,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.generateVideoStoryboard(topic, formatLabel, aspectRatio) },
                        enabled = topic.isNotBlank() && storyboardState !is UiState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_storyboard_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate Storyboard, Prompts & SRT")
                    }
                }
            }

            when (val state = storyboardState) {
                is UiState.Loading -> item {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Video Director is crafting scenes, camera angles, and SRT subtitles...")
                        }
                    }
                }
                is UiState.Error -> item {
                    GlassCard(accentColor = NexoraRose) {
                        Text(state.message, color = NexoraRose, style = MaterialTheme.typography.bodySmall)
                    }
                }
                is UiState.Success -> {
                    val sb = state.data
                    item {
                        GlassCard(accentColor = NexoraViolet) {
                            Text(sb.title, style = MaterialTheme.typography.titleLarge)
                            Text("Aspect: ${sb.aspectRatio} • Hook: ${sb.hook}", style = MaterialTheme.typography.bodySmall, color = NexoraCyan)
                        }
                    }
                    items(sb.scenes) { scene ->
                        GlassCard(accentColor = NexoraCyan) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Scene ${scene.sceneNumber}", style = MaterialTheme.typography.titleSmall)
                                NexoraStatusPill("${scene.durationSeconds}s", NexoraViolet)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Camera: ${scene.cameraDirection}", style = MaterialTheme.typography.labelMedium, color = NexoraCyan)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Visual Prompt: ${scene.visualPrompt}", style = MaterialTheme.typography.bodySmall)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Voiceover: \"${scene.voiceoverLine}\"", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    item {
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("SRT Subtitles", style = MaterialTheme.typography.titleSmall)
                                Row {
                                    IconButton(
                                        onClick = {
                                            AnalyticsAndExportHelper.copyToClipboard(context, "SRT Subtitles", sb.srtSubtitles)
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy SRT")
                                    }
                                    IconButton(
                                        onClick = {
                                            AnalyticsAndExportHelper.exportTextAsFile(
                                                context = context,
                                                fileNamePrefix = sb.title,
                                                extension = "srt",
                                                mimeType = "application/x-subrip",
                                                content = sb.srtSubtitles
                                            )
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = "Export SRT")
                                    }
                                }
                            }
                            Text(sb.srtSubtitles, style = MaterialTheme.typography.labelSmall)
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    val formatted = buildString {
                                        appendLine("# ${sb.title}")
                                        appendLine("Aspect: ${sb.aspectRatio} | Hook: ${sb.hook}")
                                        sb.scenes.forEach { sc ->
                                            appendLine("\n## Scene ${sc.sceneNumber} (${sc.durationSeconds}s)")
                                            appendLine("Camera: ${sc.cameraDirection}")
                                            appendLine("Visual: ${sc.visualPrompt}")
                                            appendLine("Voiceover: ${sc.voiceoverLine}")
                                        }
                                        appendLine("\n## SRT\n${sb.srtSubtitles}")
                                    }
                                    viewModel.saveKnowledge(
                                        title = "Storyboard: ${sb.title.take(40)}",
                                        category = "Video Studio",
                                        content = formatted,
                                        tagsRaw = "video, storyboard, $formatLabel"
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Save Storyboard to Knowledge Base")
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImageStudioScreen(viewModel: NexoraViewModel, onBack: () -> Unit) {
    val imageState by viewModel.imageStudioState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var prompt by remember { mutableStateOf(StudioDepartment.IMAGE.samplePrompt) }
    var selectedAspect by remember { mutableStateOf(AspectRatio.SQUARE_1x1) }
    var referenceBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                referenceBitmap = bmp
            }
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
                StudioTopBar("Image & Graphic Design Studio", "Powered by Gemini Nano Banana 2.1", onBack)
            }

            item {
                GlassCard(accentColor = NexoraCyan) {
                    SectionHeader("Create or Edit Artwork", Icons.Default.Image)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Design Presets", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val presets = listOf(
                            "Logo" to "Minimalist geometric vector logo mark on dark obsidian background, glowing electric cyan and violet gradients, ultra-clean flat studio branding",
                            "YouTube Thumbnail" to "High-contrast dramatic YouTube thumbnail artwork, futuristic glowing AI hologram centerpiece, cinematic studio lighting, 16:9",
                            "Poster" to "Modern sci-fi exhibition poster composition with glassmorphic depth and neon cobalt typography space",
                            "Product Shot" to "Commercial macro product photography on dark slate surface, dramatic cyan rim light, 8k sharp detail"
                        )
                        presets.forEach { (label, presetPrompt) ->
                            FilterChip(
                                selected = false,
                                onClick = { prompt = presetPrompt },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Aspect Ratio", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            AspectRatio.SQUARE_1x1 to "1:1",
                            AspectRatio.LANDSCAPE_16x9 to "16:9",
                            AspectRatio.PORTRAIT_9x16 to "9:16",
                            AspectRatio.LANDSCAPE_4x3 to "4:3"
                        ).forEach { (ratio, label) ->
                            FilterChip(
                                selected = selectedAspect == ratio,
                                onClick = { selectedAspect = ratio },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("image_prompt_input"),
                        label = { Text("Image generation or edit instruction") },
                        minLines = 3,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (referenceBitmap == null) "Reference Image" else "Replace Image")
                        }
                        Button(
                            onClick = { viewModel.generateStudioImage(prompt, selectedAspect, referenceBitmap) },
                            enabled = prompt.isNotBlank() && imageState !is UiState.Loading,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("generate_image_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (referenceBitmap == null) "Generate" else "Edit Image")
                        }
                    }

                    referenceBitmap?.let { bmp ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Reference photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Image-to-Image reference attached", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = { referenceBitmap = null },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear reference image")
                            }
                        }
                    }
                }
            }

            item {
                when (val state = imageState) {
                    is UiState.Loading -> GlassCard(accentColor = NexoraViolet) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Synthesizing image via Nano Banana 2.1 (30-60s)...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is UiState.Success -> GlassCard(accentColor = NexoraEmerald) {
                        Image(
                            bitmap = state.data.asImageBitmap(),
                            contentDescription = "Generated artwork",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { AnalyticsAndExportHelper.saveAndShareBitmap(context, state.data, prompt) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save PNG to App Exports")
                        }
                    }
                    is UiState.Error -> GlassCard(accentColor = NexoraRose) {
                        Text("Image Generation Error", style = MaterialTheme.typography.titleSmall, color = NexoraRose)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(state.message, style = MaterialTheme.typography.bodySmall)
                    }
                    else -> Unit
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioStudioScreen(viewModel: NexoraViewModel, onBack: () -> Unit) {
    val outputState by viewModel.departmentOutputState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var scriptPrompt by remember { mutableStateOf(StudioDepartment.AUDIO.samplePrompt) }
    var spokenText by remember { mutableStateOf("Welcome to NEXORA AI. One intelligence, forty-plus specialist agents, unlimited possibilities.") }
    var mode by remember { mutableStateOf("Voiceover") }

    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.US
            }
        }
        engine
    }
    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val sttLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val transcript = res.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!transcript.isNullOrBlank()) {
                spokenText = transcript
                scriptPrompt = "Summarize and polish this voice transcript into a clean $mode script:\n$transcript"
            }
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
                StudioTopBar("Audio & Voice Studio", "TTS Synthesis, Speech-to-Text, Podcasts & Dubbing", onBack)
            }

            item {
                GlassCard(accentColor = NexoraCyan) {
                    SectionHeader("On-Device Voice Playback & Dictation", Icons.Default.GraphicEq)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = spokenText,
                        onValueChange = { spokenText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Text-to-Speech / Dictated Transcript") },
                        minLines = 3,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                tts.speak(spokenText.take(3800), TextToSpeech.QUEUE_FLUSH, null, "nexora_audio_studio")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Speak")
                        }
                        OutlinedButton(onClick = { tts.stop() }) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop speech", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to transcribe")
                                }
                                runCatching { sttLauncher.launch(intent) }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Dictate")
                        }
                    }
                }
            }

            item {
                GlassCard(accentColor = NexoraViolet) {
                    Text("AI Audio Script & Dubbing Generator", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Voiceover", "Podcast Episode", "Dubbing Translation", "Audio Summary").forEach { m ->
                            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = scriptPrompt,
                        onValueChange = { scriptPrompt = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Describe the audio script, podcast, or translation") },
                        minLines = 3,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            viewModel.runDepartmentPrompt(
                                agentId = "voiceover_specialist",
                                departmentTitle = "Audio Studio",
                                prompt = "Mode: $mode\n$scriptPrompt"
                            )
                        },
                        enabled = scriptPrompt.isNotBlank() && outputState !is UiState.Loading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Generate Audio Script")
                    }
                }
            }

            item {
                when (val s = outputState) {
                    is UiState.Loading -> GlassCard { CircularProgressIndicator() }
                    is UiState.Streaming -> AiOutputCard("Live Script", "Voiceover Specialist", s.partialText)
                    is UiState.Success -> {
                        LaunchedEffectOrActionRow(
                            text = s.data,
                            onUseInTts = { spokenText = s.data },
                            onSaveKnowledge = {
                                viewModel.saveKnowledge(
                                    title = "$mode Script: ${scriptPrompt.take(36)}",
                                    category = "Audio Studio",
                                    content = s.data,
                                    tagsRaw = "audio, $mode"
                                )
                            }
                        )
                    }
                    is UiState.Error -> GlassCard(accentColor = NexoraRose) {
                        Text(s.message, color = NexoraRose)
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun LaunchedEffectOrActionRow(
    text: String,
    onUseInTts: () -> Unit,
    onSaveKnowledge: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AiOutputCard("Generated Script", "Audio & Voice Studio", text)
        OutlinedButton(
            onClick = onUseInTts,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Load into Text-to-Speech Player")
        }
        OutlinedButton(
            onClick = onSaveKnowledge,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Save Script to Knowledge Base")
        }
    }
}
