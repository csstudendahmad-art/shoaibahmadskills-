package com.example.ui.screens

import android.content.Intent
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.SelectedVideoInfo
import com.example.model.VideoAnalysisMode
import com.example.model.VideoAspectRatio
import com.example.network.VIDEO_GEN_MODEL
import com.example.ui.theme.CyanSecondary
import com.example.viewmodel.VideoAnalysisState
import com.example.viewmodel.VideoGenUiState
import com.example.viewmodel.VideoStudioViewModel

@Composable
fun VideoHubScreen(
    hasApiKey: Boolean,
    selectedVideo: SelectedVideoInfo?,
    videoMode: VideoAnalysisMode,
    videoQuestion: String,
    videoAnalysisState: VideoAnalysisState,
    followUpAnswer: String?,
    isFollowUpLoading: Boolean,
    onOpenApiKeySheet: () -> Unit,
    onPickVideoUri: (android.net.Uri) -> Unit,
    onSelectVideoMode: (VideoAnalysisMode) -> Unit,
    onVideoQuestionChange: (String) -> Unit,
    onAnalyzeVideo: () -> Unit,
    onAskFollowUp: (String) -> Unit,
    modifier: Modifier = Modifier,
    videoStudioViewModel: VideoStudioViewModel = viewModel()
) {
    var segmentIndex by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current

    val prompt by videoStudioViewModel.prompt.collectAsStateWithLifecycle()
    val aspectRatio by videoStudioViewModel.aspectRatio.collectAsStateWithLifecycle()
    val sourcePhoto by videoStudioViewModel.sourcePhoto.collectAsStateWithLifecycle()
    val genUiState by videoStudioViewModel.uiState.collectAsStateWithLifecycle()
    val generatedVideos by videoStudioViewModel.generatedVideos.collectAsStateWithLifecycle()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let(videoStudioViewModel::setSourcePhotoFromUri)
    }

    LaunchedEffect(Unit) {
        videoStudioViewModel.shareVideoUri.collect { uri ->
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching {
                context.startActivity(Intent.createChooser(intent, "Share generated video"))
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            SegmentedButton(
                selected = segmentIndex == 0,
                onClick = { segmentIndex = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                modifier = Modifier.testTag("video_tab_generate")
            ) {
                Text("Text Video")
            }
            SegmentedButton(
                selected = segmentIndex == 1,
                onClick = { segmentIndex = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                modifier = Modifier.testTag("video_tab_animate")
            ) {
                Text("Animate")
            }
            SegmentedButton(
                selected = segmentIndex == 2,
                onClick = { segmentIndex = 2 },
                shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                modifier = Modifier.testTag("video_tab_analyze")
            ) {
                Text("Analyze")
            }
        }

        if (segmentIndex == 2) {
            VideoInsightScreen(
                hasApiKey = hasApiKey,
                selectedVideo = selectedVideo,
                selectedMode = videoMode,
                customQuestion = videoQuestion,
                analysisState = videoAnalysisState,
                followUpAnswer = followUpAnswer,
                isFollowUpLoading = isFollowUpLoading,
                onOpenApiKeySheet = onOpenApiKeySheet,
                onPickVideoUri = onPickVideoUri,
                onSelectMode = onSelectVideoMode,
                onQuestionChange = onVideoQuestionChange,
                onAnalyzeVideo = onAnalyzeVideo,
                onAskFollowUp = onAskFollowUp,
                modifier = Modifier.weight(1f)
            )
        } else {
            val isAnimateMode = segmentIndex == 1
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!hasApiKey) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, CyanSecondary.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenApiKeySheet() }
                                .testTag("video_gen_missing_key_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Outlined.Key, null, tint = CyanSecondary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("API key required for Omni 1.2 Flash", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Tap to enter your Gemini API key to generate or animate videos.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Video Output / Player Card
                    when (val state = genUiState) {
                        is VideoGenUiState.Idle -> Unit
                        is VideoGenUiState.Generating -> {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, CyanSecondary.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(color = CyanSecondary)
                                    Text(state.status, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Interactions API · $VIDEO_GEN_MODEL · ${aspectRatio.apiValue}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    TextButton(onClick = videoStudioViewModel::cancelGeneration) {
                                        Text("Cancel")
                                    }
                                }
                            }
                        }
                        is VideoGenUiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("Video Generation Error", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                                    Text(state.message, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                        is VideoGenUiState.Success -> {
                            val video = state.video
                            val ratioFloat = if (video.aspectRatio == "9:16") 9f / 16f else 16f / 9f
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0xFF080A0E),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(ratioFloat)
                                            .background(Color.Black),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AndroidView(
                                            factory = { ctx ->
                                                VideoView(ctx).apply {
                                                    val controller = MediaController(ctx)
                                                    controller.setAnchorView(this)
                                                    setMediaController(controller)
                                                    setVideoPath(video.filePath)
                                                    setOnPreparedListener { mp ->
                                                        mp.isLooping = true
                                                        start()
                                                    }
                                                }
                                            },
                                            update = { view ->
                                                view.setVideoPath(video.filePath)
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = video.prompt,
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "$VIDEO_GEN_MODEL · ${video.aspectRatio}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CyanSecondary
                                            )
                                        }
                                        IconButton(onClick = { videoStudioViewModel.shareVideo(video) }) {
                                            Icon(Icons.Outlined.Share, contentDescription = "Share video")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Composer Card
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
                                Text(
                                    text = if (isAnimateMode) "Animate Photo into Video" else "Generate Video from Text",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = VIDEO_GEN_MODEL,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (isAnimateMode) {
                                val photo = sourcePhoto
                                if (photo == null) {
                                    OutlinedButton(
                                        onClick = {
                                            photoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(92.dp)
                                            .testTag("animate_pick_photo_button")
                                    ) {
                                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Upload Photo to Animate")
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Image(
                                                bitmap = photo.asImageBitmap(),
                                                contentDescription = "Photo to animate",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(64.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Source Photo Ready", style = MaterialTheme.typography.labelLarge)
                                                Text(
                                                    "Describe the camera motion or action below.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(onClick = videoStudioViewModel::clearSourcePhoto) {
                                                Icon(Icons.Outlined.Close, contentDescription = "Remove photo")
                                            }
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = prompt,
                                onValueChange = videoStudioViewModel::updatePrompt,
                                placeholder = {
                                    Text(
                                        if (isAnimateMode) {
                                            "Describe how the photo should move (e.g. slow dolly in, wind blowing)..."
                                        } else {
                                            "Describe the video scene, camera motion, lighting, and sound..."
                                        }
                                    )
                                },
                                minLines = 3,
                                maxLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("video_gen_prompt_input")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Aspect Ratio",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                VideoAspectRatio.entries.forEach { ratio ->
                                    FilterChip(
                                        selected = ratio == aspectRatio,
                                        onClick = { videoStudioViewModel.updateAspectRatio(ratio) },
                                        label = { Text(ratio.label) },
                                        modifier = Modifier.testTag("video_ratio_${ratio.name.lowercase()}")
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    if (!hasApiKey) {
                                        onOpenApiKeySheet()
                                    } else {
                                        videoStudioViewModel.generateVideo(isPhotoAnimationMode = isAnimateMode)
                                    }
                                },
                                enabled = genUiState !is VideoGenUiState.Generating,
                                colors = ButtonDefaults.buttonColors(containerColor = CyanSecondary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("generate_video_button")
                            ) {
                                Icon(
                                    imageVector = if (isAnimateMode) Icons.Filled.Movie else Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isAnimateMode) "Animate into Video" else "Generate Video")
                            }
                        }
                    }

                    if (generatedVideos.isNotEmpty()) {
                        Text("Recent Generated Clips", style = MaterialTheme.typography.titleMedium)
                        generatedVideos.forEach { clip ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { videoStudioViewModel.selectSavedVideo(clip) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Filled.Movie, null, tint = CyanSecondary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(clip.prompt, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${clip.aspectRatio} · ${if (clip.isAnimatedFromPhoto) "Photo Animation" else "Text to Video"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { videoStudioViewModel.deleteGeneratedVideo(clip) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete clip")
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}
