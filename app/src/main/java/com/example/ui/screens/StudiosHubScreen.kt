package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.StudioDepartment
import com.example.ui.components.GlassCard
import com.example.ui.components.NexoraStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraObsidian
import com.example.ui.theme.NexoraViolet

@Composable
fun StudiosHubScreen(
    onOpenStudio: (String) -> Unit,
    onOpenKnowledge: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        StudioDepartment.entries.filter { dept ->
            q.isBlank() || dept.title.lowercase().contains(q) || dept.subtitle.lowercase().contains(q)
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_studio_creative),
                        contentDescription = "Nexora Creative and Engineering Studios",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(NexoraObsidian.copy(alpha = 0.9f), Color.Transparent)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(18.dp)
                    ) {
                        Text("NEXORA STUDIOS", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        Text("20 Specialized AI Studios & Knowledge Memory", style = MaterialTheme.typography.bodySmall, color = NexoraCyan)
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studios_search_input"),
                    placeholder = { Text("Search departments (Video, Image, SEO, Coding, Analytics...)") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search studios") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )
            }

            item {
                GlassCard(
                    accentColor = NexoraCyan,
                    onClick = onOpenKnowledge,
                    modifier = Modifier.testTag("open_knowledge_base_card")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Bookmark, contentDescription = null, tint = NexoraCyan, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Personal Memory & Knowledge Base", style = MaterialTheme.typography.titleMedium)
                            Text("Private project memory, indexed notes, semantic lookup & JSON/Markdown export", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open Knowledge Base")
                    }
                }
            }

            item {
                SectionHeader(title = "All Departments (${filtered.size})", icon = Icons.Default.AutoAwesome)
            }

            items(filtered, key = { it.id }) { dept ->
                GlassCard(
                    accentColor = NexoraViolet,
                    onClick = { onOpenStudio(dept.id) },
                    modifier = Modifier.testTag("studio_card_${dept.id}")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = iconForDepartment(dept),
                            contentDescription = dept.title,
                            tint = NexoraCyan,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dept.title, style = MaterialTheme.typography.titleMedium)
                            Text(dept.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        NexoraStatusPill("Open", NexoraCyan)
                    }
                }
            }
        }
    }
}

private fun iconForDepartment(dept: StudioDepartment): ImageVector = when (dept) {
    StudioDepartment.VIDEO -> Icons.Default.Videocam
    StudioDepartment.VIDEO_EDITOR -> Icons.Default.Videocam
    StudioDepartment.IMAGE -> Icons.Default.Image
    StudioDepartment.AUDIO -> Icons.Default.GraphicEq
    StudioDepartment.AUTOMATION -> Icons.Default.Build
    StudioDepartment.RESEARCH -> Icons.Default.Search
    StudioDepartment.CODING -> Icons.Default.Code
    StudioDepartment.WEBSITE -> Icons.Default.Public
    StudioDepartment.SEO -> Icons.AutoMirrored.Filled.TrendingUp
    StudioDepartment.SOCIAL -> Icons.Default.Share
    StudioDepartment.DOCUMENTS -> Icons.Default.Description
    StudioDepartment.ANALYTICS -> Icons.Default.Analytics
    StudioDepartment.BUSINESS -> Icons.Default.Storefront
    StudioDepartment.EDUCATION -> Icons.Default.School
    StudioDepartment.PRODUCTIVITY -> Icons.Default.TaskAlt
    StudioDepartment.TRANSLATION -> Icons.Default.Language
    StudioDepartment.DESIGN_3D -> Icons.Default.ViewInAr
    StudioDepartment.PRESENTATIONS -> Icons.Default.Slideshow
    StudioDepartment.TRAVEL -> Icons.Default.Flight
    StudioDepartment.FINANCE -> Icons.Default.AccountBalance
    StudioDepartment.LEGAL -> Icons.Default.Gavel
}
