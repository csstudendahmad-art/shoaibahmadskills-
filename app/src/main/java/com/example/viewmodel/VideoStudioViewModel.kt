package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApiPreferences
import com.example.data.GeneratedVideoEntity
import com.example.data.MediaStorageHelper
import com.example.data.StudioDatabase
import com.example.data.StudioRepository
import com.example.model.VideoAspectRatio
import com.example.network.GeminiApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface VideoGenUiState {
    data object Idle : VideoGenUiState
    data class Generating(val status: String) : VideoGenUiState
    data class Success(val video: GeneratedVideoEntity) : VideoGenUiState
    data class Error(val message: String) : VideoGenUiState
}

class VideoStudioViewModel(application: Application) : AndroidViewModel(application) {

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

    val generatedVideos: StateFlow<List<GeneratedVideoEntity>> = repository.generatedVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _prompt = MutableStateFlow("")
    val prompt: StateFlow<String> = _prompt.asStateFlow()

    private val _aspectRatio = MutableStateFlow(VideoAspectRatio.LANDSCAPE_16_9)
    val aspectRatio: StateFlow<VideoAspectRatio> = _aspectRatio.asStateFlow()

    private val _sourcePhoto = MutableStateFlow<Bitmap?>(null)
    val sourcePhoto: StateFlow<Bitmap?> = _sourcePhoto.asStateFlow()

    private val _uiState = MutableStateFlow<VideoGenUiState>(VideoGenUiState.Idle)
    val uiState: StateFlow<VideoGenUiState> = _uiState.asStateFlow()

    private val _shareVideoUri = MutableSharedFlow<Uri>()
    val shareVideoUri: SharedFlow<Uri> = _shareVideoUri.asSharedFlow()

    private var generationJob: Job? = null

    fun updatePrompt(value: String) {
        _prompt.value = value
    }

    fun updateAspectRatio(ratio: VideoAspectRatio) {
        _aspectRatio.value = ratio
    }

    fun setSourcePhotoFromUri(uri: Uri) {
        viewModelScope.launch {
            val bmp = repository.loadBitmapFromUri(uri)
            if (bmp != null) {
                _sourcePhoto.value = bmp
            } else {
                _uiState.value = VideoGenUiState.Error("Unable to load selected photo.")
            }
        }
    }

    fun clearSourcePhoto() {
        _sourcePhoto.value = null
    }

    fun generateVideo(isPhotoAnimationMode: Boolean) {
        val key = apiKey.value.trim()
        if (key.isBlank()) {
            _uiState.value = VideoGenUiState.Error("Add your Gemini API key first.")
            return
        }
        val photo = if (isPhotoAnimationMode) _sourcePhoto.value else null
        if (isPhotoAnimationMode && photo == null) {
            _uiState.value = VideoGenUiState.Error("Please select a photo to animate.")
            return
        }
        val promptText = _prompt.value.trim()
        if (!isPhotoAnimationMode && promptText.isBlank()) {
            _uiState.value = VideoGenUiState.Error("Enter a text description for the video.")
            return
        }

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.value = VideoGenUiState.Generating("Initializing Omni 1.2 Flash...")
            try {
                val res = repository.generateVideo(
                    apiKey = key,
                    prompt = promptText.ifBlank { "Animate this photo smoothly with cinematic camera motion." },
                    aspectRatio = _aspectRatio.value,
                    sourceImage = photo,
                    onProgress = { msg -> _uiState.value = VideoGenUiState.Generating(msg) }
                )
                res.onSuccess { entity ->
                    _uiState.value = VideoGenUiState.Success(entity)
                }.onFailure { err ->
                    _uiState.value = VideoGenUiState.Error(
                        err.localizedMessage ?: "Video generation failed."
                    )
                }
            } catch (e: CancellationException) {
                _uiState.value = VideoGenUiState.Idle
                throw e
            }
        }
    }

    fun cancelGeneration() {
        generationJob?.cancel()
        _uiState.value = VideoGenUiState.Idle
    }

    fun selectSavedVideo(video: GeneratedVideoEntity) {
        _uiState.value = VideoGenUiState.Success(video)
    }

    fun deleteGeneratedVideo(video: GeneratedVideoEntity) {
        viewModelScope.launch {
            repository.deleteGeneratedVideo(video)
            val current = (_uiState.value as? VideoGenUiState.Success)?.video
            if (current?.id == video.id) {
                _uiState.value = VideoGenUiState.Idle
            }
        }
    }

    fun shareVideo(video: GeneratedVideoEntity) {
        viewModelScope.launch {
            val uri = repository.createShareFileUri(File(video.filePath))
            _shareVideoUri.emit(uri)
        }
    }
}
