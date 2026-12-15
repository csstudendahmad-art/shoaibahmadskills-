package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.VioletTertiary

@Composable
fun AiLabHubScreen(
    hasApiKey: Boolean,
    gameHighScore: Int,
    chatMessageCount: Int,
    savedResearchCount: Int,
    onOpenApiKeySheet: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenLiveTranslate: () -> Unit,
    onOpenTranscribe: () -> Unit,
    onOpenResearch: () -> Unit,
    onOpenGame: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Multimodal AI Lab",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Conversational reasoning, live speech translation, voice transcription, deep web research, and native arcade play.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!hasApiKey) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, CoralPrimary.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenApiKeySheet() }
                        .testTag("ai_lab_missing_key_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.Key, contentDescription = null, tint = CoralPrimary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Configure your Gemini API Key", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Required for Chatbot, Live Translate, Audio Transcribe, and Deep Research.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            LabToolCard(
                title = "Gemini Chatbot",
                subtitle = "Multi-turn assistant with Carbon, Neon, Hydrogen, and Flash-Lite + custom system roles.",
                badge = if (chatMessageCount > 0) "$chatMessageCount msgs" else "Multi-turn",
                accentColor = CyanSecondary,
                icon = Icons.Outlined.Forum,
                testTag = "lab_card_chat",
                onClick = onOpenChat
            )

            LabToolCard(
                title = "Live Translation",
                subtitle = "Real-time speech-to-speech translator via Gemini 4 Live Audio WebSocket.",
                badge = "gemini-4-live-translate",
                accentColor = EmeraldVerified,
                icon = Icons.Outlined.Translate,
                testTag = "lab_card_live_translate",
                onClick = onOpenLiveTranslate
            )

            LabToolCard(
                title = "Audio Transcription",
                subtitle = "Record microphone memos or upload audio tracks for clean transcripts & summaries.",
                badge = "gemini-3.5-transcribe",
                accentColor = CoralPrimary,
                icon = Icons.Outlined.GraphicEq,
                testTag = "lab_card_transcribe",
                onClick = onOpenTranscribe
            )

            LabToolCard(
                title = "Deep Research",
                subtitle = "Autonomous multi-step web synthesis with structured reports and clickable sources.",
                badge = if (savedResearchCount > 0) "$savedResearchCount saved" else "Autonomous",
                accentColor = VioletTertiary,
                icon = Icons.Outlined.TravelExplore,
                testTag = "lab_card_research",
                onClick = onOpenResearch
            )

            LabToolCard(
                title = "Lumen Prism Arcade",
                subtitle = "Offline 60fps Jetpack Compose Canvas game — weave through obsidian lasers & collect shards.",
                badge = if (gameHighScore > 0) "Best $gameHighScore" else "Playable",
                accentColor = AmberWarning,
                icon = Icons.Outlined.SportsEsports,
                testTag = "lab_card_game",
                onClick = onOpenGame
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun LabToolCard(
    title: String,
    subtitle: String,
    badge: String,
    accentColor: Color,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accentColor.copy(alpha = 0.16f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier
                        .padding(12.dp)
                        .size(26.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accentColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
