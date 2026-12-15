package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.LiveTranscriptEntry
import com.example.model.TranslationLanguage
import com.example.network.LIVE_TRANSLATE_MODEL
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldVerified
import com.example.viewmodel.LiveTranslateStatus

private val LIVE_VOICES = listOf("Puck", "Charon", "Kore", "Fenrir", "Aoede")

@Composable
fun LiveTranslateScreen(
    hasApiKey: Boolean,
    status: LiveTranslateStatus,
    targetLanguage: TranslationLanguage,
    selectedVoice: String,
    echoTargetLanguage: Boolean,
    micLevel: Float,
    transcripts: List<LiveTranscriptEntry>,
    onOpenApiKeySheet: () -> Unit,
    onSelectLanguage: (TranslationLanguage) -> Unit,
    onSelectVoice: (String) -> Unit,
    onEchoChange: (Boolean) -> Unit,
    onStartLive: () -> Unit,
    onStopLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var permissionDeniedMessage by remember { mutableStateOf<String?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedMessage = null
            onStartLive()
        } else {
            permissionDeniedMessage = "Microphone permission is required for live speech-to-speech translation."
        }
    }

    val isActive = status is LiveTranslateStatus.Active || status is LiveTranslateStatus.Connecting

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Controls Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Translate, null, tint = CyanSecondary)
                            Text("Live Speech Translation", style = MaterialTheme.typography.titleMedium)
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = LIVE_TRANSLATE_MODEL.removePrefix("models/"),
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text("Target Language", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TranslationLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = lang == targetLanguage,
                                onClick = { if (!isActive) onSelectLanguage(lang) },
                                enabled = !isActive,
                                label = { Text(lang.label) },
                                modifier = Modifier.testTag("translate_lang_${lang.code}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Voice", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LIVE_VOICES.forEach { voice ->
                            FilterChip(
                                selected = voice == selectedVoice,
                                onClick = { if (!isActive) onSelectVoice(voice) },
                                enabled = !isActive,
                                label = { Text(voice) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Echo speech already in ${targetLanguage.label}", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = echoTargetLanguage,
                            onCheckedChange = { if (!isActive) onEchoChange(it) },
                            enabled = !isActive
                        )
                    }

                    Button(
                        onClick = {
                            if (isActive) {
                                onStopLive()
                            } else if (!hasApiKey) {
                                onOpenApiKeySheet()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    onStartLive()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isActive) CrimsonError else CyanSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("live_translate_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isActive) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            when (status) {
                                LiveTranslateStatus.Connecting -> "Connecting Live Session..."
                                LiveTranslateStatus.Active -> "Stop Live Translation"
                                else -> "Start Live Speech Translation"
                            }
                        )
                    }

                    if (status is LiveTranslateStatus.Active) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size((10 + (micLevel * 14f)).dp)
                                    .clip(CircleShape)
                                    .background(EmeraldVerified)
                            )
                            Text(
                                text = "Listening (16kHz PCM) · Translating to ${targetLanguage.label} (24kHz audio)",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldVerified
                            )
                        }
                    }

                    val errText = (status as? LiveTranslateStatus.Error)?.message ?: permissionDeniedMessage
                    if (!errText.isNullOrBlank()) {
                        Text(errText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            // Live Transcript Stream
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (transcripts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Start a live session and speak naturally. Real-time audio & bilingual transcripts will stream here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(transcripts, key = { it.id }) { entry ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (entry.isUser) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = if (entry.isUser) "Spoken Input" else "Translated (${targetLanguage.label})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (entry.isUser) MaterialTheme.colorScheme.onSurfaceVariant else CyanSecondary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(text = entry.text, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
