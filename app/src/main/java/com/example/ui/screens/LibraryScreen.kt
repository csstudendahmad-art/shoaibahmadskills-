package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DeepResearchEntity
import com.example.data.GeneratedVideoEntity
import com.example.data.SavedCreationEntity
import com.example.data.VideoInsightEntity
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.VioletTertiary
import java.io.File

@Composable
fun LibraryScreen(
    creations: List<SavedCreationEntity>,
    generatedVideos: List<GeneratedVideoEntity>,
    videoInsights: List<VideoInsightEntity>,
    researchReports: List<DeepResearchEntity>,
    onOpenCreationInFilters: (SavedCreationEntity) -> Unit,
    onExportCreation: (SavedCreationEntity) -> Unit,
    onShareCreation: (SavedCreationEntity) -> Unit,
    onDeleteCreation: (SavedCreationEntity) -> Unit,
    onShareGeneratedVideo: (GeneratedVideoEntity) -> Unit,
    onDeleteGeneratedVideo: (GeneratedVideoEntity) -> Unit,
    onDeleteVideoInsight: (Long) -> Unit,
    onDeleteResearchReport: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSegment by remember { mutableIntStateOf(0) }
    var activeCreationDetail by remember { mutableStateOf<SavedCreationEntity?>(null) }
    var activeClipDetail by remember { mutableStateOf<GeneratedVideoEntity?>(null) }
    var activeVideoDetail by remember { mutableStateOf<VideoInsightEntity?>(null) }
    var activeResearchDetail by remember { mutableStateOf<DeepResearchEntity?>(null) }
    val context = LocalContext.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf("Art", "Clips", "Insights", "Research")
                tabs.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = selectedSegment == idx,
                        onClick = { selectedSegment = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                        modifier = Modifier.testTag("library_segment_$idx")
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            when (selectedSegment) {
                0 -> {
                    if (creations.isEmpty()) {
                        EmptyLibraryCard(
                            icon = Icons.Outlined.PhotoLibrary,
                            title = "No saved artworks",
                            subtitle = stringResource(R.string.library_empty_images)
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 156.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(creations, key = { it.id }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { activeCreationDetail = item }
                                        .testTag("library_creation_${item.id}")
                                ) {
                                    Column {
                                        AsyncImage(
                                            model = File(item.filePath),
                                            contentDescription = item.prompt,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                                        )
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = item.prompt,
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${item.modelName} · ${item.filterName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (generatedVideos.isEmpty()) {
                        EmptyLibraryCard(
                            icon = Icons.Filled.Movie,
                            title = "No generated clips",
                            subtitle = "Generate a video from text or animate a photo in Video AI to save clips here."
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(generatedVideos, key = { it.id }) { clip ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { activeClipDetail = clip }
                                        .testTag("library_clip_${clip.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Movie,
                                                contentDescription = null,
                                                tint = CyanSecondary,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = clip.prompt,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${clip.aspectRatio} · ${if (clip.isAnimatedFromPhoto) "Photo Animation" else "Text to Video"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CyanSecondary
                                            )
                                        }
                                        IconButton(onClick = { onShareGeneratedVideo(clip) }) {
                                            Icon(Icons.Outlined.Share, contentDescription = "Share clip")
                                        }
                                        IconButton(onClick = { onDeleteGeneratedVideo(clip) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete clip")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (videoInsights.isEmpty()) {
                        EmptyLibraryCard(
                            icon = Icons.Outlined.VideoLibrary,
                            title = "No video analyses",
                            subtitle = stringResource(R.string.library_empty_videos)
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(videoInsights, key = { it.id }) { insight ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { activeVideoDetail = insight }
                                        .testTag("library_video_insight_${insight.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.VideoLibrary,
                                                contentDescription = null,
                                                tint = CyanSecondary,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = insight.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${insight.videoName} · ${formatDuration(insight.durationMs)} · ${insight.modeLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CyanSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = insight.summary,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteVideoInsight(insight.id) },
                                            modifier = Modifier.testTag("delete_video_insight_${insight.id}")
                                        ) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete video analysis")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (researchReports.isEmpty()) {
                        EmptyLibraryCard(
                            icon = Icons.Outlined.TravelExplore,
                            title = "No research reports",
                            subtitle = "Run autonomous web research in AI Lab to store cited reports here."
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(researchReports, key = { it.id }) { report ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { activeResearchDetail = report }
                                        .testTag("library_research_${report.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.tertiaryContainer
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.TravelExplore,
                                                contentDescription = null,
                                                tint = VioletTertiary,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = report.query,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = report.report,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { onDeleteResearchReport(report.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete research report")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeCreationDetail?.let { item ->
        AlertDialog(
            onDismissRequest = { activeCreationDetail = null },
            title = { Text(item.prompt, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AsyncImage(
                        model = File(item.filePath),
                        contentDescription = item.prompt,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Text(
                        text = "${item.modelName} · Filter: ${item.filterName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = { onExportCreation(item) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Photos")
                        }
                        OutlinedButton(onClick = { onShareCreation(item) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Share, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share")
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    activeCreationDetail = null
                    onOpenCreationInFilters(item)
                }) {
                    Icon(Icons.Outlined.Tune, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open in Filter Lab")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    onDeleteCreation(item)
                    activeCreationDetail = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    activeClipDetail?.let { clip ->
        val ratio = if (clip.aspectRatio == "9:16") 9f / 16f else 16f / 9f
        AlertDialog(
            onDismissRequest = { activeClipDetail = null },
            title = { Text(clip.prompt, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(ratio)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoPath(clip.filePath)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    start()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            },
            confirmButton = {
                Button(onClick = { onShareGeneratedVideo(clip) }) {
                    Text("Share MP4")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeClipDetail = null }) {
                    Text("Close")
                }
            }
        )
    }

    activeVideoDetail?.let { insight ->
        val result = remember(insight) { insight.toResult() }
        AlertDialog(
            onDismissRequest = { activeVideoDetail = null },
            title = { Text(insight.videoName) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    VideoAnalysisResultCards(result = result)
                }
            },
            confirmButton = {
                Button(onClick = { activeVideoDetail = null }) {
                    Text("Close")
                }
            }
        )
    }

    activeResearchDetail?.let { entity ->
        val result = remember(entity) { entity.toResult() }
        AlertDialog(
            onDismissRequest = { activeResearchDetail = null },
            title = { Text(result.query, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(result.report, style = MaterialTheme.typography.bodyMedium)
                    result.citations.forEach { c ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(c.url)))
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = c.title.ifBlank { c.url },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VioletTertiary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, tint = VioletTertiary, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { activeResearchDetail = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun EmptyLibraryCard(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp)
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
