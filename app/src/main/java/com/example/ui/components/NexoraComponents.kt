package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AnalyticsAndExportHelper
import com.example.domain.model.StudioDepartment
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraGlassBorder
import com.example.ui.theme.NexoraRose
import com.example.ui.theme.NexoraSurface
import com.example.ui.theme.NexoraSurfaceElevated
import com.example.ui.theme.NexoraViolet
import com.example.ui.theme.NexoraAmber

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accentColor: Color = NexoraGlassBorder,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f),
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                )
            )
        )
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.55f),
                    NexoraGlassBorder.copy(alpha = 0.35f)
                )
            ),
            shape = RoundedCornerShape(20.dp)
        )
        .let { base ->
            if (onClick != null) base.clickable(onClick = onClick) else base
        }

    Column(
        modifier = cardModifier.padding(16.dp),
        content = content
    )
}

@Composable
fun NexoraStatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

fun statusColorFor(status: String): Color = when (status.uppercase()) {
    "CONNECTED", "COMPLETED", "ACTIVE" -> NexoraEmerald
    "RUNNING", "QUEUED", "CONFIGURED" -> NexoraCyan
    "WAITING_APPROVAL", "PAUSED" -> NexoraAmber
    "FAILED", "ERROR", "CANCELLED", "DISCONNECTED" -> NexoraRose
    else -> NexoraBlue
}

@Composable
fun NexoraOrbPulse(isActive: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "orb")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 700 else 1800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbAlpha"
    )
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        NexoraCyan.copy(alpha = alpha),
                        NexoraViolet.copy(alpha = alpha * 0.65f),
                        Color.Transparent
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.AutoAwesome,
            contentDescription = "Nexora Brain Core",
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun AiOutputCard(
    title: String,
    subtitle: String,
    content: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    GlassCard(modifier = modifier, accentColor = NexoraCyan) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = NexoraCyan
                )
            }
            Row {
                IconButton(
                    onClick = { AnalyticsAndExportHelper.copyToClipboard(context, title, content) }
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy output",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { AnalyticsAndExportHelper.shareTextContent(context, title, content) }
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share output",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = content,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun BudgetMeterBar(
    tokensUsed: Long,
    tokenLimit: Long,
    modifier: Modifier = Modifier
) {
    val progress = if (tokenLimit > 0L) (tokensUsed.toFloat() / tokenLimit.toFloat()).coerceIn(0f, 1f) else 0f
    val barColor = when {
        progress >= 0.9f -> NexoraRose
        progress >= 0.7f -> NexoraAmber
        else -> NexoraCyan
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Daily Token Budget", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$tokensUsed / $tokenLimit", style = MaterialTheme.typography.labelMedium, color = barColor)
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = barColor,
            trackColor = NexoraSurfaceElevated,
            strokeCap = StrokeCap.Round
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = NexoraCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        trailing?.invoke()
    }
}

fun departmentIconFor(dept: StudioDepartment): ImageVector = when (dept) {
    StudioDepartment.VIDEO -> Icons.Default.Videocam
    StudioDepartment.VIDEO_EDITOR -> Icons.Default.ContentCut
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

fun resolveDepartmentId(label: String): String {
    val norm = label.trim().lowercase()
    return StudioDepartment.entries.firstOrNull { dept ->
        norm == dept.id || norm.contains(dept.id) || dept.title.lowercase().contains(norm) || norm.contains(dept.title.lowercase())
    }?.id ?: when {
        norm.contains("clip") || norm.contains("edit") || norm.contains("davinci") || norm.contains("capcut") -> StudioDepartment.VIDEO_EDITOR.id
        norm.contains("video") || norm.contains("script") || norm.contains("shorts") -> StudioDepartment.VIDEO.id
        norm.contains("image") || norm.contains("design") || norm.contains("graphic") -> StudioDepartment.IMAGE.id
        norm.contains("audio") || norm.contains("voice") -> StudioDepartment.AUDIO.id
        norm.contains("auto") || norm.contains("workflow") -> StudioDepartment.AUTOMATION.id
        norm.contains("code") || norm.contains("android") || norm.contains("dev") || norm.contains("app") -> StudioDepartment.CODING.id
        norm.contains("web") -> StudioDepartment.WEBSITE.id
        norm.contains("seo") || norm.contains("content") -> StudioDepartment.SEO.id
        norm.contains("social") || norm.contains("market") -> StudioDepartment.SOCIAL.id
        norm.contains("doc") || norm.contains("pdf") || norm.contains("excel") -> StudioDepartment.DOCUMENTS.id
        norm.contains("data") || norm.contains("analytic") -> StudioDepartment.ANALYTICS.id
        norm.contains("biz") || norm.contains("ecom") || norm.contains("startup") -> StudioDepartment.BUSINESS.id
        norm.contains("edu") || norm.contains("math") || norm.contains("physic") -> StudioDepartment.EDUCATION.id
        else -> StudioDepartment.RESEARCH.id
    }
}

