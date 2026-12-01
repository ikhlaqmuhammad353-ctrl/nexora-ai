package com.example.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.GoogleSignInButton
import com.example.core.attemptAutoSignIn
import com.example.ui.components.GlassCard
import com.example.ui.components.NexoraStatusPill
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraMidnight
import com.example.ui.theme.NexoraObsidian
import com.example.ui.theme.NexoraRose
import com.example.ui.theme.NexoraSurfaceElevated
import com.example.ui.theme.NexoraViolet

private enum class AuthMode(val label: String, val ctaLabel: String) {
    SIGN_IN("Sign In", "Sign in with Google"),
    SIGN_UP("Create Account", "Sign up with Google")
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var selectedMode by remember { mutableStateOf(AuthMode.SIGN_IN) }
    var isCheckingSession by remember { mutableStateOf(true) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingSession = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isCheckingSession = false
            },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(NexoraObsidian, NexoraMidnight, NexoraObsidian)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_nexora_hero),
                    contentDescription = "NEXORA AI Command Core",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    NexoraObsidian.copy(alpha = 0.2f),
                                    NexoraObsidian.copy(alpha = 0.9f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.nexora_icon_fg),
                            contentDescription = "NEXORA AI Emblem",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        NexoraStatusPill("Zero-Trust Protected", NexoraEmerald)
                    }
                    Column {
                        Text(
                            text = "NEXORA AI",
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White
                        )
                        Text(
                            text = "ONE AI. MULTIPLE EXPERTS. UNLIMITED POSSIBILITIES.",
                            style = MaterialTheme.typography.labelMedium,
                            color = NexoraCyan
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            GlassCard(accentColor = NexoraViolet) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_mode_selector")
                ) {
                    AuthMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = selectedMode == mode,
                            onClick = {
                                selectedMode = mode
                                statusMessage = null
                            },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = AuthMode.entries.size
                            ),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = NexoraSurfaceElevated,
                                activeContentColor = NexoraCyan,
                                inactiveContainerColor = Color.Transparent,
                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("auth_tab_${mode.name.lowercase()}")
                        ) {
                            Text(mode.label)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = if (selectedMode == AuthMode.SIGN_IN) {
                        "Welcome Back, Commander"
                    } else {
                        "Create Your Private AI Workspace"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (selectedMode == AuthMode.SIGN_IN) {
                        "Authenticate with Google Credential Manager to sync your 41 agents, projects, and memory."
                    } else {
                        "One-tap Google sign-up provisions your isolated Firestore workspace, 20 studios, and offline cache."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                AuthCapabilityRow(
                    icon = Icons.Default.AutoAwesome,
                    title = "NEXORA Brain & 40+ Specialist Agents",
                    subtitle = "Gemini-powered CEO orchestrator plans & delegates tasks"
                )
                Spacer(modifier = Modifier.height(10.dp))
                AuthCapabilityRow(
                    icon = Icons.Default.Videocam,
                    title = "Creative & Engineering Studios",
                    subtitle = "Nano Banana 2.1 images, storyboards, coding, analytics & workflows"
                )
                Spacer(modifier = Modifier.height(10.dp))
                AuthCapabilityRow(
                    icon = Icons.Default.Hub,
                    title = "Private Cloud Sync & Offline Cache",
                    subtitle = "Owner-only Firestore security, Room cache & budget controls"
                )
                Spacer(modifier = Modifier.height(10.dp))
                AuthCapabilityRow(
                    icon = Icons.Default.Security,
                    title = "Credential Manager & App Check",
                    subtitle = "Hardware-backed token verification keeps every request secure from start"
                )

                AnimatedVisibility(visible = isCheckingSession) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = NexoraCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Checking saved Google session...",
                            style = MaterialTheme.typography.labelMedium,
                            color = NexoraCyan
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                GoogleSignInButton(
                    onAuthSuccess = {
                        statusMessage = null
                        onAuthSuccess()
                    },
                    onAuthError = { msg ->
                        statusMessage = msg
                    },
                    onAuthCancelled = {
                        statusMessage = "Google sign-in prompt dismissed. Tap below when ready to continue."
                    },
                    label = selectedMode.ctaLabel
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = NexoraEmerald,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Secured by Firebase Authentication & Jetpack Credential Manager",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = !statusMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                GlassCard(accentColor = NexoraRose) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraRose,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { statusMessage = null },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss auth message",
                                tint = NexoraRose
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthCapabilityRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = NexoraCyan,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
