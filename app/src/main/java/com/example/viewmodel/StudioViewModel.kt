package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApiPreferences
import com.example.data.DeepResearchEntity
import com.example.data.GeneratedVideoEntity
import com.example.data.MediaStorageHelper
import com.example.data.SavedCreationEntity
import com.example.data.SelectedVideoInfo
import com.example.data.StudioDatabase
import com.example.data.StudioRepository
import com.example.data.VideoInsightEntity
import java.io.File
import com.example.filter.ImageFilterEngine
import com.example.model.AspectRatioOption
import com.example.model.FilterConfig
import com.example.model.FilterPreset
import com.example.model.ImageModelOption
import com.example.model.VideoAnalysisMode
import com.example.model.VideoAnalysisResult
import com.example.network.GeminiApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface KeyVerificationState {
    data object Idle : KeyVerificationState
    data object Verifying : KeyVerificationState
    data class Verified(val modelCount: Int) : KeyVerificationState
    data class Failed(val message: String) : KeyVerificationState
}

sealed interface VideoAnalysisState {
    data object Idle : VideoAnalysisState
    data class Analyzing(val statusMessage: String) : VideoAnalysisState
    data class Success(val result: VideoAnalysisResult) : VideoAnalysisState
    data class Error(val message: String) : VideoAnalysisState
}

sealed interface StudioEvent {
    data class ShowMessage(val message: String) : StudioEvent
    data class ShareImageUri(val uri: Uri) : StudioEvent
    data class ShareVideoUri(val uri: Uri) : StudioEvent
    data object NavigateToFilterLab : StudioEvent
    data object NavigateToCreate : StudioEvent
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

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

    val isKeyVerified: StateFlow<Boolean> = repository.isKeyVerified
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val selectedImageModel: StateFlow<ImageModelOption> = repository.selectedImageModel
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ImageModelOption.NANO_BANANA)

    val savedCreations: StateFlow<List<SavedCreationEntity>> = repository.savedCreations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val videoInsights: StateFlow<List<VideoInsightEntity>> = repository.videoInsights
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val generatedVideos: StateFlow<List<GeneratedVideoEntity>> = repository.generatedVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val researchReports: StateFlow<List<DeepResearchEntity>> = repository.researchReports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFilterPresets: StateFlow<List<FilterPreset>> = repository.allFilterPresets
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            ImageFilterEngine.builtInPresets
        )

    private val _events = MutableSharedFlow<StudioEvent>()
    val events: SharedFlow<StudioEvent> = _events.asSharedFlow()

    // API Key modal state
    private val _showApiKeySheet = MutableStateFlow(false)
    val showApiKeySheet: StateFlow<Boolean> = _showApiKeySheet.asStateFlow()

    private val _keyVerificationState = MutableStateFlow<KeyVerificationState>(KeyVerificationState.Idle)
    val keyVerificationState: StateFlow<KeyVerificationState> = _keyVerificationState.asStateFlow()

    // Filter Lab state
    private val _filterSourceBitmap = MutableStateFlow<Bitmap?>(null)
    val filterSourceBitmap: StateFlow<Bitmap?> = _filterSourceBitmap.asStateFlow()

    private val _filterSourceLabel = MutableStateFlow("Studio Canvas")
    val filterSourceLabel: StateFlow<String> = _filterSourceLabel.asStateFlow()

    private val _activeFilterConfig = MutableStateFlow(FilterConfig())
    val activeFilterConfig: StateFlow<FilterConfig> = _activeFilterConfig.asStateFlow()

    private val _selectedPresetId = MutableStateFlow("builtin_original")
    val selectedPresetId: StateFlow<String> = _selectedPresetId.asStateFlow()

    private val _isFilterBusy = MutableStateFlow(false)
    val isFilterBusy: StateFlow<Boolean> = _isFilterBusy.asStateFlow()

    // Video Insight (Gemini 4 Neon) state
    private val _selectedVideo = MutableStateFlow<SelectedVideoInfo?>(null)
    val selectedVideo: StateFlow<SelectedVideoInfo?> = _selectedVideo.asStateFlow()

    private val _videoMode = MutableStateFlow(VideoAnalysisMode.KEY_INFO)
    val videoMode: StateFlow<VideoAnalysisMode> = _videoMode.asStateFlow()

    private val _videoQuestion = MutableStateFlow("")
    val videoQuestion: StateFlow<String> = _videoQuestion.asStateFlow()

    private val _videoAnalysisState = MutableStateFlow<VideoAnalysisState>(VideoAnalysisState.Idle)
    val videoAnalysisState: StateFlow<VideoAnalysisState> = _videoAnalysisState.asStateFlow()

    private val _followUpAnswer = MutableStateFlow<String?>(null)
    val followUpAnswer: StateFlow<String?> = _followUpAnswer.asStateFlow()

    private val _isFollowUpLoading = MutableStateFlow(false)
    val isFollowUpLoading: StateFlow<Boolean> = _isFollowUpLoading.asStateFlow()

    fun openApiKeySheet() {
        _keyVerificationState.value = KeyVerificationState.Idle
        _showApiKeySheet.value = true
    }

    fun closeApiKeySheet() {
        _showApiKeySheet.value = false
    }

    fun verifyAndSaveApiKey(rawKey: String) {
        viewModelScope.launch {
            _keyVerificationState.value = KeyVerificationState.Verifying
            val result = repository.verifyAndSaveApiKey(rawKey)
            result.onSuccess { count ->
                _keyVerificationState.value = KeyVerificationState.Verified(count)
                _events.emit(StudioEvent.ShowMessage("Gemini API key verified & saved"))
            }.onFailure { err ->
                _keyVerificationState.value = KeyVerificationState.Failed(
                    err.localizedMessage ?: "Verification failed"
                )
            }
        }
    }

    fun saveApiKeyDirectly(rawKey: String) {
        viewModelScope.launch {
            if (rawKey.isBlank()) {
                _keyVerificationState.value = KeyVerificationState.Failed("API key cannot be empty")
                return@launch
            }
            repository.saveApiKeyWithoutVerification(rawKey)
            _showApiKeySheet.value = false
            _events.emit(StudioEvent.ShowMessage("API key saved locally"))
        }
    }

    fun clearApiKey() {
        viewModelScope.launch {
            repository.clearApiKey()
            _keyVerificationState.value = KeyVerificationState.Idle
            _events.emit(StudioEvent.ShowMessage("API key removed"))
        }
    }

    fun selectImageModel(model: ImageModelOption) {
        viewModelScope.launch {
            repository.setImageModel(model)
        }
    }

    fun showMessage(message: String) {
        viewModelScope.launch {
            _events.emit(StudioEvent.ShowMessage(message))
        }
    }

    fun openBitmapInFilterLab(bitmap: Bitmap, label: String) {
        _filterSourceBitmap.value = bitmap
        _filterSourceLabel.value = label
        _activeFilterConfig.value = FilterConfig()
        _selectedPresetId.value = "builtin_original"
        viewModelScope.launch {
            _events.emit(StudioEvent.NavigateToFilterLab)
        }
    }

    // Filter Lab actions
    fun loadFilterImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val bitmap = repository.loadBitmapFromUri(uri)
            if (bitmap != null) {
                _filterSourceBitmap.value = bitmap
                _filterSourceLabel.value = "Imported Photo"
                _activeFilterConfig.value = FilterConfig()
                _selectedPresetId.value = "builtin_original"
            } else {
                _events.emit(StudioEvent.ShowMessage("Could not load selected image."))
            }
        }
    }

    fun openCreationInFilterLab(creation: SavedCreationEntity) {
        viewModelScope.launch {
            val bitmap = repository.loadBitmapFromFile(creation.filePath)
            if (bitmap != null) {
                _filterSourceBitmap.value = bitmap
                _filterSourceLabel.value = creation.prompt
                _activeFilterConfig.value = FilterConfig()
                _selectedPresetId.value = "builtin_original"
                _events.emit(StudioEvent.NavigateToFilterLab)
            } else {
                _events.emit(StudioEvent.ShowMessage("Image file not found on device."))
            }
        }
    }

    fun applyFilterPreset(preset: FilterPreset) {
        _selectedPresetId.value = preset.id
        _activeFilterConfig.value = preset.config
    }

    fun updateFilterConfig(transform: (FilterConfig) -> FilterConfig) {
        _selectedPresetId.value = "custom_unsaved"
        _activeFilterConfig.value = transform(_activeFilterConfig.value)
    }

    fun resetFilter() {
        _selectedPresetId.value = "builtin_original"
        _activeFilterConfig.value = FilterConfig()
    }

    fun saveCustomFilterPreset(name: String) {
        if (name.isBlank()) return
        val cfg = _activeFilterConfig.value
        viewModelScope.launch {
            repository.saveCustomFilter(name, cfg)
            _events.emit(StudioEvent.ShowMessage("Saved custom filter \"$name\""))
        }
    }

    fun deleteCustomFilterPreset(presetId: String) {
        viewModelScope.launch {
            repository.deleteCustomFilter(presetId)
            if (_selectedPresetId.value == presetId) {
                _selectedPresetId.value = "builtin_original"
            }
            _events.emit(StudioEvent.ShowMessage("Custom filter deleted"))
        }
    }

    fun saveFilteredCreation(exportAlsoToPhotos: Boolean) {
        val source = _filterSourceBitmap.value ?: return
        val cfg = _activeFilterConfig.value
        val presetName = allFilterPresets.value.firstOrNull { it.id == _selectedPresetId.value }?.name
            ?: if (cfg.isIdentity) "Original" else "Custom Filter"

        viewModelScope.launch {
            _isFilterBusy.value = true
            try {
                val rendered = withContext(Dispatchers.Default) {
                    ImageFilterEngine.applyFilterToBitmap(source, cfg)
                }
                repository.saveCreation(
                    bitmap = rendered,
                    prompt = _filterSourceLabel.value,
                    modelName = "Filter Lab",
                    filterName = presetName
                )
                if (exportAlsoToPhotos) {
                    repository.exportToPhotos(rendered, _filterSourceLabel.value)
                    _events.emit(StudioEvent.ShowMessage("Saved to Library & device Photos"))
                } else {
                    _events.emit(StudioEvent.ShowMessage("Saved filtered image to Library"))
                }
            } finally {
                _isFilterBusy.value = false
            }
        }
    }

    fun shareFilteredImage() {
        val source = _filterSourceBitmap.value ?: return
        val cfg = _activeFilterConfig.value
        viewModelScope.launch {
            _isFilterBusy.value = true
            try {
                val rendered = withContext(Dispatchers.Default) {
                    ImageFilterEngine.applyFilterToBitmap(source, cfg)
                }
                val uri = repository.createShareUri(rendered)
                _events.emit(StudioEvent.ShareImageUri(uri))
            } finally {
                _isFilterBusy.value = false
            }
        }
    }

    fun aiEditFilteredImage(instruction: String) {
        val currentKey = apiKey.value.trim()
        if (currentKey.isBlank()) {
            openApiKeySheet()
            return
        }
        val source = _filterSourceBitmap.value ?: return
        val cfg = _activeFilterConfig.value
        val trimmedInstruction = instruction.trim()
        if (trimmedInstruction.isBlank()) return

        viewModelScope.launch {
            _isFilterBusy.value = true
            try {
                val prepared = withContext(Dispatchers.Default) {
                    if (cfg.isIdentity) source else ImageFilterEngine.applyFilterToBitmap(source, cfg)
                }
                val ratio = guessAspectRatio(prepared.width, prepared.height)
                val result = repository.generateOrEditImage(
                    apiKey = currentKey,
                    model = selectedImageModel.value,
                    prompt = trimmedInstruction,
                    aspectRatio = ratio,
                    referenceBitmap = prepared
                )
                result.onSuccess { edited ->
                    _filterSourceBitmap.value = edited.bitmap
                    _filterSourceLabel.value = trimmedInstruction
                    _activeFilterConfig.value = FilterConfig()
                    _selectedPresetId.value = "builtin_original"
                    _events.emit(StudioEvent.ShowMessage("AI edit applied"))
                }.onFailure { err ->
                    _events.emit(
                        StudioEvent.ShowMessage(err.localizedMessage ?: "AI edit failed.")
                    )
                }
            } finally {
                _isFilterBusy.value = false
            }
        }
    }

    // Video Understanding (Gemini 4 Neon) actions
    fun selectVideoFromUri(uri: Uri) {
        viewModelScope.launch {
            _videoAnalysisState.value = VideoAnalysisState.Idle
            _followUpAnswer.value = null
            val info = repository.prepareVideoFromUri(uri)
            if (info != null) {
                _selectedVideo.value = info
            } else {
                _events.emit(StudioEvent.ShowMessage("Unable to open selected video."))
            }
        }
    }

    fun updateVideoMode(mode: VideoAnalysisMode) {
        _videoMode.value = mode
    }

    fun updateVideoQuestion(q: String) {
        _videoQuestion.value = q
    }

    fun analyzeSelectedVideo() {
        val currentKey = apiKey.value.trim()
        if (currentKey.isBlank()) {
            openApiKeySheet()
            viewModelScope.launch {
                _events.emit(StudioEvent.ShowMessage("Add your Gemini API key to run Gemini 4 Neon video analysis."))
            }
            return
        }
        val videoInfo = _selectedVideo.value ?: return
        val mode = _videoMode.value
        val customQ = _videoQuestion.value.takeIf { it.isNotBlank() }

        viewModelScope.launch {
            _followUpAnswer.value = null
            _videoAnalysisState.value = VideoAnalysisState.Analyzing("Preparing video for Gemini 4 Neon...")
            val result = repository.analyzeVideoWithNeon(
                apiKey = currentKey,
                videoInfo = videoInfo,
                mode = mode,
                customQuestion = customQ,
                onProgress = { status ->
                    _videoAnalysisState.value = VideoAnalysisState.Analyzing(status)
                }
            )
            result.onSuccess { analysis ->
                _videoAnalysisState.value = VideoAnalysisState.Success(analysis)
            }.onFailure { err ->
                _videoAnalysisState.value = VideoAnalysisState.Error(
                    err.localizedMessage ?: "Video analysis failed."
                )
            }
        }
    }

    fun askFollowUpAboutVideo(question: String) {
        val currentKey = apiKey.value.trim()
        if (currentKey.isBlank()) {
            openApiKeySheet()
            return
        }
        val videoInfo = _selectedVideo.value ?: return
        if (question.isBlank()) return

        viewModelScope.launch {
            _isFollowUpLoading.value = true
            try {
                val res = repository.askVideoFollowUp(
                    apiKey = currentKey,
                    videoInfo = videoInfo,
                    question = question,
                    onProgress = {}
                )
                res.onSuccess { answer ->
                    _followUpAnswer.value = answer
                }.onFailure { err ->
                    _events.emit(
                        StudioEvent.ShowMessage(err.localizedMessage ?: "Follow-up failed.")
                    )
                }
            } finally {
                _isFollowUpLoading.value = false
            }
        }
    }

    // Library actions
    fun deleteCreation(item: SavedCreationEntity) {
        viewModelScope.launch {
            repository.deleteCreation(item)
            _events.emit(StudioEvent.ShowMessage("Deleted artwork"))
        }
    }

    fun exportSavedCreation(item: SavedCreationEntity) {
        viewModelScope.launch {
            val bitmap = repository.loadBitmapFromFile(item.filePath) ?: return@launch
            val ok = repository.exportToPhotos(bitmap, item.prompt)
            _events.emit(
                StudioEvent.ShowMessage(if (ok) "Exported to Photos" else "Export failed")
            )
        }
    }

    fun shareSavedCreation(item: SavedCreationEntity) {
        viewModelScope.launch {
            val bitmap = repository.loadBitmapFromFile(item.filePath) ?: return@launch
            val uri = repository.createShareUri(bitmap)
            _events.emit(StudioEvent.ShareImageUri(uri))
        }
    }

    fun deleteVideoInsight(id: Long) {
        viewModelScope.launch {
            repository.deleteVideoInsight(id)
            _events.emit(StudioEvent.ShowMessage("Deleted video analysis"))
        }
    }

    fun shareGeneratedVideo(video: GeneratedVideoEntity) {
        viewModelScope.launch {
            val uri = repository.createShareFileUri(File(video.filePath))
            _events.emit(StudioEvent.ShareVideoUri(uri))
        }
    }

    fun deleteGeneratedVideo(video: GeneratedVideoEntity) {
        viewModelScope.launch {
            repository.deleteGeneratedVideo(video)
            _events.emit(StudioEvent.ShowMessage("Deleted generated clip"))
        }
    }

    fun deleteResearchReport(id: Long) {
        viewModelScope.launch {
            repository.deleteResearchReport(id)
            _events.emit(StudioEvent.ShowMessage("Deleted research report"))
        }
    }

    private fun guessAspectRatio(w: Int, h: Int): AspectRatioOption {
        val ratio = w.toFloat() / h.coerceAtLeast(1).toFloat()
        return when {
            ratio > 1.55f -> AspectRatioOption.LANDSCAPE_16_9
            ratio > 1.15f -> AspectRatioOption.LANDSCAPE_4_3
            ratio < 0.65f -> AspectRatioOption.PORTRAIT_9_16
            ratio < 0.85f -> AspectRatioOption.PORTRAIT_3_4
            else -> AspectRatioOption.SQUARE_1_1
        }
    }
}
