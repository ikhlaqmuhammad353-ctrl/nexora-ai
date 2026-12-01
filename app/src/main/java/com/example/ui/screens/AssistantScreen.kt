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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AnalyticsAndExportHelper
import com.example.domain.model.UiState
import com.example.ui.components.GlassCard
import com.example.ui.components.NexoraStatusPill
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraMidnight
import com.example.ui.theme.NexoraRose
import com.example.ui.theme.NexoraViolet
import com.example.ui.viewmodel.NexoraViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantScreen(viewModel: NexoraViewModel) {
    val allAgents by viewModel.allAgents.collectAsStateWithLifecycle()
    val selectedAgent by viewModel.selectedAgent.collectAsStateWithLifecycle()
    val activeModel by viewModel.activeModel.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val streamState by viewModel.assistantStreamState.collectAsStateWithLifecycle()
    val shieldMetrics by viewModel.quotaShieldMetrics.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var inputPrompt by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showAgentPickerSheet by remember { mutableStateOf(false) }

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

    val photoPicker = rememberLauncherForActivityResult(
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
                attachedBitmap = bmp
            }
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) inputPrompt = spoken
        }
    }

    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 800.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Top bar: Active Agent + All Agents Picker + New Chat
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showAgentPickerSheet = true }
                ) {
                    Text(selectedAgent.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${selectedAgent.roleTitle} • Tap to switch (${allAgents.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = NexoraCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row {
                    IconButton(
                        onClick = { showAgentPickerSheet = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("assistant_browse_agents_button")
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = "Switch specialist agent", tint = NexoraViolet)
                    }
                    IconButton(
                        onClick = { viewModel.selectConversation(null) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("assistant_new_chat_button")
                    ) {
                        Icon(Icons.Default.AddComment, contentDescription = "New conversation", tint = NexoraCyan)
                    }
                }
            }

            // Model Switcher
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val models = listOf(
                    "gemini-3.8-flash" to "Gemini 3.8 Flash",
                    "gemini-3.5-flash-lite" to "Gemini 3.5 Lite",
                    "gemini-4-argon" to "Gemini 4 Argon"
                )
                items(models) { (id, label) ->
                    FilterChip(
                        selected = activeModel == id,
                        onClick = { viewModel.setActiveModel(id) },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // Quick Agent Switcher + Browse All Pill
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                item {
                    NexoraStatusPill(
                        label = "All ${allAgents.size} Experts ▾",
                        color = NexoraCyan,
                        modifier = Modifier.clickable { showAgentPickerSheet = true }
                    )
                }
                if (shieldMetrics.tokensSaved > 0L || shieldMetrics.cacheHits > 0L) {
                    item {
                        NexoraStatusPill(
                            label = "Shield: ${shieldMetrics.tokensSaved} tok saved • ${shieldMetrics.cacheHits} hits",
                            color = NexoraEmerald
                        )
                    }
                }
                items(allAgents, key = { it.id }) { agent ->
                    NexoraStatusPill(
                        label = agent.name,
                        color = if (selectedAgent.id == agent.id) NexoraCyan else NexoraViolet,
                        modifier = Modifier.clickable { viewModel.selectAgent(agent) }
                    )
                }
            }

            // Recent Conversations Switcher
            if (conversations.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    items(conversations.take(8), key = { it.id }) { conv ->
                        NexoraStatusPill(
                            label = conv.title,
                            color = if (conv.id == activeConvId) NexoraCyan else NexoraBlue,
                            modifier = Modifier.clickable { viewModel.selectConversation(conv.id) }
                        )
                    }
                }
            }

            // Messages Stream
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty() && streamState is UiState.Idle) {
                    item {
                        GlassCard(accentColor = NexoraViolet) {
                            Text("Ready with ${selectedAgent.name}", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(selectedAgent.instructions, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Capabilities: ${selectedAgent.capabilities.joinToString(" • ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexoraCyan
                            )
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    val isUser = msg.role == "user"
                    GlassCard(accentColor = if (isUser) NexoraBlue else NexoraCyan) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isUser) "You" else "${msg.agentName} • ${msg.modelUsed}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isUser) NexoraBlue else NexoraCyan,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!isUser) {
                                Row {
                                    IconButton(
                                        onClick = {
                                            tts.speak(msg.content.take(3500), TextToSpeech.QUEUE_FLUSH, null, "msg_${msg.id}")
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Read aloud", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            AnalyticsAndExportHelper.copyToClipboard(context, msg.agentName, msg.content)
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.saveKnowledge(
                                                title = msg.content.lines().firstOrNull()?.take(60) ?: "AI Insight",
                                                category = selectedAgent.department.label,
                                                content = msg.content,
                                                tagsRaw = selectedAgent.name
                                            )
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.BookmarkAdd, contentDescription = "Save to knowledge", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(msg.content, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                when (val s = streamState) {
                    is UiState.Loading -> item {
                        GlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("${selectedAgent.name} is thinking...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    is UiState.Streaming -> item {
                        GlassCard(accentColor = NexoraCyan) {
                            Text("${selectedAgent.name} (Streaming)", style = MaterialTheme.typography.labelMedium, color = NexoraCyan)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(s.partialText, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is UiState.Error -> item {
                        GlassCard(accentColor = NexoraRose) {
                            Text(s.message, style = MaterialTheme.typography.bodySmall, color = NexoraRose)
                        }
                    }
                    else -> Unit
                }
            }

            // Attached image preview
            attachedBitmap?.let { bmp ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Attached image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Image attached for multimodal analysis", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(
                        onClick = { attachedBitmap = null },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Remove attachment")
                    }
                }
            }

            if (inputPrompt.length >= 4) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NexoraStatusPill(
                        label = "Boost Prompt ✨",
                        color = NexoraViolet,
                        modifier = Modifier
                            .clickable { viewModel.enhancePrompt(inputPrompt) { inputPrompt = it } }
                            .testTag("assistant_boost_prompt_pill")
                    )
                }
            }

            // Input Row
            OutlinedTextField(
                value = inputPrompt,
                onValueChange = { inputPrompt = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("assistant_message_input"),
                placeholder = { Text("Message ${selectedAgent.name}...") },
                maxLines = 4,
                shape = RoundedCornerShape(18.dp),
                leadingIcon = {
                    IconButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = "Attach photo via Photo Picker", tint = NexoraCyan)
                    }
                },
                trailingIcon = {
                    Row {
                        IconButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                }
                                runCatching { voiceLauncher.launch(intent) }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = "Voice dictation")
                        }
                        IconButton(
                            onClick = {
                                val text = inputPrompt
                                val img = attachedBitmap
                                inputPrompt = ""
                                attachedBitmap = null
                                viewModel.sendAssistantMessage(text, img)
                            },
                            enabled = inputPrompt.isNotBlank() && streamState !is UiState.Loading,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("assistant_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = NexoraCyan)
                        }
                    }
                }
            )
        }
    }

    if (showAgentPickerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var pickerQuery by remember { mutableStateOf("") }
        val filtered = remember(allAgents, pickerQuery) {
            val q = pickerQuery.trim()
            if (q.isBlank()) allAgents else allAgents.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.roleTitle.contains(q, ignoreCase = true) ||
                    it.supportsCapability(q)
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showAgentPickerSheet = false },
            sheetState = sheetState,
            containerColor = NexoraMidnight
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Specialist Agent (${allAgents.size})", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = pickerQuery,
                    onValueChange = { pickerQuery = it },
                    placeholder = { Text("Search agent by name, role, or skill...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { "pick_${it.id}" }) { agent ->
                        GlassCard(
                            accentColor = if (agent.id == selectedAgent.id) NexoraCyan else NexoraViolet,
                            onClick = {
                                viewModel.selectAgent(agent)
                                showAgentPickerSheet = false
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(agent.name, style = MaterialTheme.typography.titleSmall)
                                    Text(agent.roleTitle, style = MaterialTheme.typography.labelSmall, color = NexoraCyan)
                                }
                                NexoraStatusPill(agent.preferredModel, NexoraViolet)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}
