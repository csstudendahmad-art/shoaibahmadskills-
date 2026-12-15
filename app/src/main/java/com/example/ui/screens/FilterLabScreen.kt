package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.filter.ImageFilterEngine
import com.example.model.FilterConfig
import com.example.model.FilterPreset
import com.example.ui.theme.CyanSecondary
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun FilterLabScreen(
    sourceBitmap: Bitmap?,
    sourceLabel: String,
    activeConfig: FilterConfig,
    selectedPresetId: String,
    presets: List<FilterPreset>,
    isBusy: Boolean,
    onPickPhotoUri: (android.net.Uri) -> Unit,
    onApplyPreset: (FilterPreset) -> Unit,
    onUpdateConfig: ((FilterConfig) -> FilterConfig) -> Unit,
    onResetFilter: () -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onSaveFiltered: (exportToPhotos: Boolean) -> Unit,
    onShareFiltered: () -> Unit,
    onAiEditImage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let(onPickPhotoUri)
    }

    var isComparingOriginal by remember { mutableStateOf(false) }
    var sliderTabIndex by remember { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showAiEditDialog by remember { mutableStateOf(false) }

    val colorMatrixFilter = remember(activeConfig, isComparingOriginal) {
        if (isComparingOriginal || activeConfig.isIdentity) {
            null
        } else {
            ColorFilter.colorMatrix(ImageFilterEngine.toComposeColorMatrix(activeConfig))
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (sourceBitmap == null) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(16.dp).size(32.dp)
                            )
                        }
                        Text(
                            text = "Custom Filter Lab",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Pick any photo from your device or open an AI-generated image from Create to dial in custom color grades, film fades, and presets.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("filter_pick_photo_empty_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.filters_pick_photo))
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top action strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("filter_pick_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Change")
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showAiEditDialog = true },
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("filter_ai_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = CyanSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AI Edit")
                        }

                        IconButton(
                            onClick = onResetFilter,
                            modifier = Modifier.testTag("filter_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestartAlt,
                                contentDescription = "Reset filter"
                            )
                        }
                    }
                }

                // Live Preview Canvas with Hold-to-Compare
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF080A0E),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        isComparingOriginal = true
                                        tryAwaitRelease()
                                        isComparingOriginal = false
                                    }
                                )
                            }
                            .testTag("filter_preview_canvas"),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = sourceBitmap.asImageBitmap(),
                            contentDescription = sourceLabel,
                            colorFilter = colorMatrixFilter,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )

                        if (!isComparingOriginal && activeConfig.vignette > 0.01f) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val radius = max(size.width, size.height) * 0.78f
                                val alpha = (activeConfig.vignette.coerceIn(0f, 1f) * 0.82f)
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colorStops = arrayOf(
                                            0.38f to Color.Transparent,
                                            0.72f to Color.Transparent,
                                            1.0f to Color.Black.copy(alpha = alpha)
                                        ),
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        radius = radius
                                    )
                                )
                            }
                        }

                        // Badge overlay
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xAA0D0F14),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = if (isComparingOriginal) {
                                    "ORIGINAL"
                                } else {
                                    stringResource(R.string.filters_hold_compare)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }

                        if (isBusy) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0x990D0F14)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }

                // Presets Strip (Built-in + User Saved)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filter Presets",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(
                        onClick = { showSaveDialog = true },
                        modifier = Modifier.testTag("open_save_preset_dialog_button")
                    ) {
                        Text("+ ${stringResource(R.string.filters_save_preset)}")
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(presets, key = { it.id }) { preset ->
                        val isSelected = preset.id == selectedPresetId
                        val previewFilter = remember(preset.config) {
                            if (preset.config.isIdentity) null
                            else ColorFilter.colorMatrix(ImageFilterEngine.toComposeColorMatrix(preset.config))
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(78.dp)
                                .clickable { onApplyPreset(preset) }
                                .testTag("preset_item_${preset.name.lowercase().replace(' ', '_')}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                            ) {
                                Image(
                                    bitmap = sourceBitmap.asImageBitmap(),
                                    contentDescription = preset.name,
                                    colorFilter = previewFilter,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (!preset.isBuiltIn) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color(0xBB0D0F14),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(20.dp)
                                            .clickable { onDeleteCustomPreset(preset.id) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Delete preset ${preset.name}",
                                            tint = Color.White,
                                            modifier = Modifier.padding(3.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Adjustment Sliders Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TabRow(
                            selectedTabIndex = sliderTabIndex,
                            containerColor = Color.Transparent
                        ) {
                            Tab(
                                selected = sliderTabIndex == 0,
                                onClick = { sliderTabIndex = 0 },
                                text = { Text("Light & Tone") },
                                modifier = Modifier.testTag("filter_tab_tone")
                            )
                            Tab(
                                selected = sliderTabIndex == 1,
                                onClick = { sliderTabIndex = 1 },
                                text = { Text("Color & Film") },
                                modifier = Modifier.testTag("filter_tab_color")
                            )
                        }

                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (sliderTabIndex == 0) {
                                FilterSliderRow(
                                    label = "Brightness",
                                    value = activeConfig.brightness,
                                    valueRange = -100f..100f,
                                    displayValue = activeConfig.brightness.roundToInt().toString(),
                                    tag = "slider_brightness",
                                    onValueChange = { v -> onUpdateConfig { it.copy(brightness = v) } }
                                )
                                FilterSliderRow(
                                    label = "Contrast",
                                    value = activeConfig.contrast,
                                    valueRange = 0.5f..2.0f,
                                    displayValue = String.format("%.2fx", activeConfig.contrast),
                                    tag = "slider_contrast",
                                    onValueChange = { v -> onUpdateConfig { it.copy(contrast = v) } }
                                )
                                FilterSliderRow(
                                    label = "Saturation",
                                    value = activeConfig.saturation,
                                    valueRange = 0f..2.0f,
                                    displayValue = String.format("%.2fx", activeConfig.saturation),
                                    tag = "slider_saturation",
                                    onValueChange = { v -> onUpdateConfig { it.copy(saturation = v) } }
                                )
                                FilterSliderRow(
                                    label = "Matte Fade",
                                    value = activeConfig.fade,
                                    valueRange = 0f..0.6f,
                                    displayValue = "${(activeConfig.fade * 100 / 0.6f).roundToInt()}%",
                                    tag = "slider_fade",
                                    onValueChange = { v -> onUpdateConfig { it.copy(fade = v) } }
                                )
                            } else {
                                FilterSliderRow(
                                    label = "Warmth",
                                    value = activeConfig.warmth,
                                    valueRange = -100f..100f,
                                    displayValue = activeConfig.warmth.roundToInt().toString(),
                                    tag = "slider_warmth",
                                    onValueChange = { v -> onUpdateConfig { it.copy(warmth = v) } }
                                )
                                FilterSliderRow(
                                    label = "Hue Shift",
                                    value = activeConfig.hueShift,
                                    valueRange = -180f..180f,
                                    displayValue = "${activeConfig.hueShift.roundToInt()}°",
                                    tag = "slider_hue",
                                    onValueChange = { v -> onUpdateConfig { it.copy(hueShift = v) } }
                                )
                                FilterSliderRow(
                                    label = "Sepia Tone",
                                    value = activeConfig.sepia,
                                    valueRange = 0f..1f,
                                    displayValue = "${(activeConfig.sepia * 100).roundToInt()}%",
                                    tag = "slider_sepia",
                                    onValueChange = { v -> onUpdateConfig { it.copy(sepia = v) } }
                                )
                                FilterSliderRow(
                                    label = "Vignette",
                                    value = activeConfig.vignette,
                                    valueRange = 0f..1f,
                                    displayValue = "${(activeConfig.vignette * 100).roundToInt()}%",
                                    tag = "slider_vignette",
                                    onValueChange = { v -> onUpdateConfig { it.copy(vignette = v) } }
                                )
                            }
                        }
                    }
                }

                // Export / Save / Share Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSaveFiltered(false) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_filtered_library_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save")
                    }
                    Button(
                        onClick = { onSaveFiltered(true) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_filtered_photos_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.filters_export))
                    }
                    OutlinedButton(
                        onClick = onShareFiltered,
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("share_filtered_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Share filtered image",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showSaveDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Custom Filter") },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Filter Name") },
                    placeholder = { Text("e.g. Dusk Cinema") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_filter_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCustomPreset(presetName)
                        showSaveDialog = false
                    },
                    enabled = presetName.isNotBlank(),
                    modifier = Modifier.testTag("confirm_save_preset_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAiEditDialog) {
        var editPrompt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAiEditDialog = false },
            title = { Text("AI Prompt Edit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Describe how Gemini should transform this image (e.g. \"Turn the sky into twilight aurora\" or \"Add soft studio rim light\").",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editPrompt,
                        onValueChange = { editPrompt = it },
                        label = { Text("Edit instruction") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_edit_instruction_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAiEditImage(editPrompt)
                        showAiEditDialog = false
                    },
                    enabled = editPrompt.isNotBlank(),
                    modifier = Modifier.testTag("confirm_ai_edit_button")
                ) {
                    Text("Apply AI Edit")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAiEditDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun FilterSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    tag: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = displayValue,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(tag)
        )
    }
}
