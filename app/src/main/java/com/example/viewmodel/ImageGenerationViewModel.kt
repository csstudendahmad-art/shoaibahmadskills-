package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApiPreferences
import com.example.data.MediaStorageHelper
import com.example.data.StudioDatabase
import com.example.data.StudioRepository
import com.example.model.AspectRatioOption
import com.example.model.ImageModelOption
import com.example.network.GeminiApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ImageGenUiState {
    data object Idle : ImageGenUiState
    data class Loading(val elapsedSeconds: Int) : ImageGenUiState
    data class Success(
        val bitmap: Bitmap,
        val prompt: String,
        val modelName: String,
        val caption: String?
    ) : ImageGenUiState
    data class Error(val message: String) : ImageGenUiState
}

sealed interface ImageGenEvent {
    data class ShowMessage(val message: String) : ImageGenEvent
    data class ShareImageUri(val uri: Uri) : ImageGenEvent
    data object RequestApiKeySetup : ImageGenEvent
}

private val SAMPLE_PROMPTS = listOf(
    "Bioluminescent glass jellyfish drifting through a dark Victorian library, volumetric amber and cyan light",
    "Brutalist concrete desert villa at twilight, warm terracotta reflections in an infinity pool, architectural photography",
    "Macro photograph of a mechanical crystal hummingbird perched on a copper orchid, shallow depth of field",
    "Retro-futuristic rooftop conservatory overlooking a neon-lit rain-slicked Tokyo skyline, 35mm film grain"
)

class ImageGenerationViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: StudioRepository

    init {
        val db = StudioDatabase.getInstance(application)
        repository = StudioRepository(
            apiPreferences = ApiPreferences(application),
            dao = db.studioDao(),
            apiClient = GeminiApiClient(),
            mediaHelper = MediaStorageHelper(application)
        )
    }

    val apiKey: StateFlow<String> = repository.apiKey
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val selectedModel: StateFlow<ImageModelOption> = repository.selectedImageModel
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ImageModelOption.NANO_BANANA)

    private val _prompt = MutableStateFlow("")
    val prompt: StateFlow<String> = _prompt.asStateFlow()

    private val _aspectRatio = MutableStateFlow(AspectRatioOption.SQUARE_1_1)
    val aspectRatio: StateFlow<AspectRatioOption> = _aspectRatio.asStateFlow()

    private val _referenceBitmap = MutableStateFlow<Bitmap?>(null)
    val referenceBitmap: StateFlow<Bitmap?> = _referenceBitmap.asStateFlow()

    private val _uiState = MutableStateFlow<ImageGenUiState>(ImageGenUiState.Idle)
    val uiState: StateFlow<ImageGenUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ImageGenEvent>()
    val events: SharedFlow<ImageGenEvent> = _events.asSharedFlow()

    private var sampleIndex = 0
    private var generationJob: Job? = null
    private var timerJob: Job? = null

    fun updatePrompt(newPrompt: String) {
        _prompt.value = newPrompt
    }

    fun appendStyleModifier(style: String) {
        val current = _prompt.value.trim()
        _prompt.value = if (current.isBlank()) style else "$current, $style"
    }

    fun applyInspirePrompt() {
        _prompt.value = SAMPLE_PROMPTS[sampleIndex % SAMPLE_PROMPTS.size]
        sampleIndex++
    }

    fun updateAspectRatio(option: AspectRatioOption) {
        _aspectRatio.value = option
    }

    fun selectModel(model: ImageModelOption) {
        viewModelScope.launch {
            repository.setImageModel(model)
        }
    }

    fun setReferenceImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val bitmap = repository.loadBitmapFromUri(uri)
            if (bitmap != null) {
                _referenceBitmap.value = bitmap
            } else {
                _events.emit(ImageGenEvent.ShowMessage("Could not load selected reference image."))
            }
        }
    }

    fun clearReferenceImage() {
        _referenceBitmap.value = null
    }

    fun saveQuickApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isBlank()) {
            viewModelScope.launch {
                _events.emit(ImageGenEvent.ShowMessage("Please enter a valid Gemini API key."))
            }
            return
        }
        viewModelScope.launch {
            val verifyResult = repository.verifyAndSaveApiKey(trimmed)
            if (verifyResult.isSuccess) {
                _events.emit(ImageGenEvent.ShowMessage("Gemini API key verified & saved"))
            } else {
                repository.saveApiKeyWithoutVerification(trimmed)
                _events.emit(
                    ImageGenEvent.ShowMessage(
                        verifyResult.exceptionOrNull()?.localizedMessage
                            ?: "Saved key locally (verification failed)"
                    )
                )
            }
        }
    }

    fun generateImage() {
        val currentKey = apiKey.value.trim()
        if (currentKey.isBlank()) {
            viewModelScope.launch {
                _events.emit(ImageGenEvent.RequestApiKeySetup)
                _events.emit(ImageGenEvent.ShowMessage("Add your Gemini API key to generate images."))
            }
            return
        }

        val currentPrompt = _prompt.value.trim()
        if (currentPrompt.isBlank()) {
            viewModelScope.launch {
                _events.emit(ImageGenEvent.ShowMessage("Enter a text prompt to generate an image."))
            }
            return
        }

        val model = selectedModel.value
        val ratio = _aspectRatio.value
        val ref = _referenceBitmap.value

        generationJob?.cancel()
        timerJob?.cancel()

        generationJob = viewModelScope.launch {
            _uiState.value = ImageGenUiState.Loading(0)
            timerJob = launch {
                var sec = 0
                while (true) {
                    delay(1000L)
                    sec++
                    _uiState.value = ImageGenUiState.Loading(sec)
                }
            }

            try {
                val result = repository.generateOrEditImage(
                    apiKey = currentKey,
                    model = model,
                    prompt = currentPrompt,
                    aspectRatio = ratio,
                    referenceBitmap = ref
                )
                timerJob?.cancel()
                result.onSuccess { generated ->
                    _uiState.value = ImageGenUiState.Success(
                        bitmap = generated.bitmap,
                        prompt = currentPrompt,
                        modelName = model.displayName,
                        caption = generated.caption
                    )
                }.onFailure { err ->
                    _uiState.value = ImageGenUiState.Error(
                        err.localizedMessage ?: "Image generation failed."
                    )
                }
            } catch (e: CancellationException) {
                timerJob?.cancel()
                if (_uiState.value is ImageGenUiState.Loading) {
                    _uiState.value = ImageGenUiState.Idle
                }
                throw e
            }
        }
    }

    fun cancelGeneration() {
        generationJob?.cancel()
        timerJob?.cancel()
        _uiState.value = ImageGenUiState.Idle
    }

    fun useGeneratedAsReference() {
        val state = _uiState.value as? ImageGenUiState.Success ?: return
        _referenceBitmap.value = state.bitmap
        viewModelScope.launch {
            _events.emit(ImageGenEvent.ShowMessage("Loaded generated image as reference for remix"))
        }
    }

    fun saveGeneratedToLibrary() {
        val state = _uiState.value as? ImageGenUiState.Success ?: return
        viewModelScope.launch {
            repository.saveCreation(
                bitmap = state.bitmap,
                prompt = state.prompt,
                modelName = state.modelName,
                filterName = "Original"
            )
            _events.emit(ImageGenEvent.ShowMessage("Saved to Studio Library"))
        }
    }

    fun exportGeneratedToPhotos() {
        val state = _uiState.value as? ImageGenUiState.Success ?: return
        viewModelScope.launch {
            val ok = repository.exportToPhotos(state.bitmap, state.prompt)
            _events.emit(
                ImageGenEvent.ShowMessage(
                    if (ok) "Exported to device Photos" else "Failed to export image"
                )
            )
        }
    }

    fun shareGeneratedImage() {
        val state = _uiState.value as? ImageGenUiState.Success ?: return
        viewModelScope.launch {
            val uri = repository.createShareUri(state.bitmap)
            _events.emit(ImageGenEvent.ShareImageUri(uri))
        }
    }
}
