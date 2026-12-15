package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.model.AspectRatioOption
import com.example.model.ImageModelOption
import com.example.ui.theme.CoralPrimary
import com.example.viewmodel.ImageGenEvent
import com.example.viewmodel.ImageGenUiState
import com.example.viewmodel.ImageGenerationViewModel

private val IMAGE_STYLE_MODIFIERS = listOf(
    "Cinematic lighting",
    "35mm film grain",
    "Editorial portrait",
    "Isometric 3D",
    "Neon cyberpunk",
    "Minimalist studio",
    "Watercolor & ink",
    "Golden hour"
)

@Composable
fun ImageGenerationScreen(
    onOpenApiKeySheet: () -> Unit,
    onOpenInFilterLab: (Bitmap, String) -> Unit,
    onShowMessage: (String) -> Unit,
    onShareUri: (Uri) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ImageGenerationViewModel = viewModel()
) {
    val apiKey by viewModel.apiKey.collectAsStateWithLifecycle()
    val prompt by viewModel.prompt.collectAsStateWithLifecycle()
    val aspectRatio by viewModel.aspectRatio.collectAsStateWithLifecycle()
    val selectedModel by viewModel.selectedModel.collectAsStateWithLifecycle()
    val referenceBitmap by viewModel.referenceBitmap.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let(viewModel::setReferenceImageFromUri)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ImageGenEvent.ShowMessage -> onShowMessage(event.message)
                is ImageGenEvent.ShareImageUri -> onShareUri(event.uri)
                ImageGenEvent.RequestApiKeySetup -> onOpenApiKeySheet()
            }
        }
    }

    val hasApiKey = apiKey.isNotBlank()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!hasApiKey) {
                QuickApiKeyCard(
                    onSaveKey = viewModel::saveQuickApiKey,
                    onOpenFullSettings = onOpenApiKeySheet
                )
            }

            ImageGenerationCanvasCard(
                uiState = uiState,
                aspectRatio = aspectRatio,
                onCancel = viewModel::cancelGeneration,
                onRetry = viewModel::generateImage,
                onOpenApiKeySheet = onOpenApiKeySheet,
                onEditInFilters = { bmp, p -> onOpenInFilterLab(bmp, p) },
                onUseAsReference = viewModel::useGeneratedAsReference,
                onSaveCreation = viewModel::saveGeneratedToLibrary,
                onExportToPhotos = viewModel::exportGeneratedToPhotos,
                onShareBitmap = viewModel::shareGeneratedImage
            )

            // Prompt Composer Card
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
                            text = if (referenceBitmap != null) "AI Remix Prompt" else "Text Prompt",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(
                            onClick = viewModel::applyInspirePrompt,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("inspire_prompt_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lightbulb,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Inspire Me")
                        }
                    }

                    // Model selection chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Model",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ImageModelOption.entries.forEach { option ->
                            FilterChip(
                                selected = option == selectedModel,
                                onClick = { viewModel.selectModel(option) },
                                label = { Text(option.displayName) },
                                modifier = Modifier.testTag("create_model_chip_${option.name.lowercase()}")
                            )
                        }
                    }

                    // Reference photo preview strip if attached
                    AnimatedVisibility(visible = referenceBitmap != null) {
                        val ref = referenceBitmap
                        if (ref != null) {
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
                                        bitmap = ref.asImageBitmap(),
                                        contentDescription = "Reference photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Reference photo attached",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            text = "Gemini will remix this photo with your prompt.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = viewModel::clearReferenceImage,
                                        modifier = Modifier.testTag("clear_reference_image_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Remove reference image"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = prompt,
                        onValueChange = viewModel::updatePrompt,
                        placeholder = { Text(stringResource(R.string.create_prompt_hint)) },
                        minLines = 3,
                        maxLines = 5,
                        trailingIcon = {
                            if (prompt.isNotEmpty()) {
                                IconButton(
                                    onClick = { viewModel.updatePrompt("") },
                                    modifier = Modifier.testTag("clear_prompt_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Clear prompt"
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_prompt_input")
                    )

                    // Style modifier chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IMAGE_STYLE_MODIFIERS.forEach { modifierText ->
                            AssistChip(
                                onClick = { viewModel.appendStyleModifier(modifierText) },
                                label = { Text("+ $modifierText") },
                                modifier = Modifier.testTag(
                                    "style_chip_${modifierText.lowercase().replace(' ', '_')}"
                                )
                            )
                        }
                    }

                    // Aspect Ratio chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ratio",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AspectRatioOption.entries.forEach { option ->
                            FilterChip(
                                selected = option == aspectRatio,
                                onClick = { viewModel.updateAspectRatio(option) },
                                label = { Text(option.label) },
                                modifier = Modifier.testTag("aspect_ratio_${option.name.lowercase()}")
                            )
                        }
                    }

                    // Action Buttons Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("attach_reference_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                contentDescription = "Attach reference photo",
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ref")
                        }

                        Button(
                            onClick = viewModel::generateImage,
                            enabled = uiState !is ImageGenUiState.Loading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("generate_image_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (referenceBitmap != null) {
                                    stringResource(R.string.create_remix)
                                } else {
                                    stringResource(R.string.create_generate)
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun QuickApiKeyCard(
    onSaveKey: (String) -> Unit,
    onOpenFullSettings: () -> Unit
) {
    var quickKey by remember { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("missing_api_key_banner")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Enter your Gemini API Key",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Required to generate images from text prompts. Stored only on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = quickKey,
                    onValueChange = { quickKey = it },
                    placeholder = { Text("AIza...") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_api_key_input")
                )
                Button(
                    onClick = { onSaveKey(quickKey) },
                    enabled = quickKey.isNotBlank(),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("quick_save_api_key_button")
                ) {
                    Text("Save")
                }
            }

            TextButton(
                onClick = onOpenFullSettings,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.testTag("open_full_api_settings_button")
            ) {
                Text("Open full API & Model settings")
            }
        }
    }
}

@Composable
private fun ImageGenerationCanvasCard(
    uiState: ImageGenUiState,
    aspectRatio: AspectRatioOption,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onOpenApiKeySheet: () -> Unit,
    onEditInFilters: (Bitmap, String) -> Unit,
    onUseAsReference: () -> Unit,
    onSaveCreation: () -> Unit,
    onExportToPhotos: () -> Unit,
    onShareBitmap: () -> Unit
) {
    val ratioFloat = when (aspectRatio) {
        AspectRatioOption.SQUARE_1_1 -> 1f
        AspectRatioOption.PORTRAIT_3_4 -> 0.78f
        AspectRatioOption.LANDSCAPE_4_3 -> 1.33f
        AspectRatioOption.PORTRAIT_9_16 -> 0.68f
        AspectRatioOption.LANDSCAPE_16_9 -> 1.75f
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        when (uiState) {
            is ImageGenUiState.Idle -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_studio_hero_1797341819443),
                        contentDescription = "Lumen Studio light prism banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xD90D0F14)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp)
                    ) {
                        Text(
                            text = "AI Image Prompt Studio",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Generate artwork from text prompts using your Gemini API key, then grade with custom filters.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFD0D7E3)
                        )
                    }
                }
            }

            is ImageGenUiState.Loading -> {
                val infiniteTransition = rememberInfiniteTransition(label = "shimmer")
                val offset by infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1000f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1600, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "shimmerOffset"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF161A23),
                                    Color(0xFF23293A),
                                    Color(0xFF161A23)
                                ),
                                start = Offset(offset - 300f, 0f),
                                end = Offset(offset, 300f)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        CircularProgressIndicator(
                            color = CoralPrimary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Generating image... ${uiState.elapsedSeconds}s",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Gemini image synthesis typically takes 15–45 seconds.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = onCancel,
                            modifier = Modifier.testTag("cancel_generation_button")
                        ) {
                            Text("Cancel")
                        }
                    }
                }
            }

            is ImageGenUiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Generation Error",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = uiState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onRetry,
                            modifier = Modifier.testTag("retry_generation_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry")
                        }
                        TextButton(
                            onClick = onOpenApiKeySheet,
                            modifier = Modifier.testTag("error_check_api_key_button")
                        ) {
                            Text("Check API Key")
                        }
                    }
                }
            }

            is ImageGenUiState.Success -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(ratioFloat.coerceIn(0.65f, 1.85f))
                            .background(Color(0xFF090B0F)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = uiState.bitmap.asImageBitmap(),
                            contentDescription = "AI generated artwork: ${uiState.prompt}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("generated_image_preview")
                        )
                    }

                    if (!uiState.caption.isNullOrBlank()) {
                        Text(
                            text = uiState.caption,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onEditInFilters(uiState.bitmap, uiState.prompt) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("open_generated_in_filters_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.create_open_in_filters))
                        }

                        OutlinedButton(
                            onClick = onUseAsReference,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("remix_generated_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Remix")
                        }

                        OutlinedButton(
                            onClick = onSaveCreation,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("save_generated_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkAdd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.create_save_gallery))
                        }

                        OutlinedButton(
                            onClick = onExportToPhotos,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("export_generated_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Photos")
                        }

                        OutlinedButton(
                            onClick = onShareBitmap,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("share_generated_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.create_share))
                        }
                    }
                }
            }
        }
    }
}
