package com.example.viewmodel

import android.app.Application
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApiPreferences
import com.example.data.DeepResearchEntity
import com.example.data.MediaStorageHelper
import com.example.data.StudioDatabase
import com.example.data.StudioRepository
import com.example.model.AudioTranscriptResult
import com.example.model.ChatMessageItem
import com.example.model.ChatModelOption
import com.example.model.ChatRolePreset
import com.example.model.DeepResearchResult
import com.example.model.LiveTranscriptEntry
import com.example.model.TranslationLanguage
import com.example.network.GeminiApiClient
import com.example.network.LiveTranslateClient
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
import java.io.File

sealed interface LiveTranslateStatus {
    data object Disconnected : LiveTranslateStatus
    data object Connecting : LiveTranslateStatus
    data object Active : LiveTranslateStatus
    data class Error(val message: String) : LiveTranslateStatus
}

sealed interface AudioTranscribeUiState {
    data object Idle : AudioTranscribeUiState
    data object Recording : AudioTranscribeUiState
    data object Transcribing : AudioTranscribeUiState
    data class Success(val result: AudioTranscriptResult) : AudioTranscribeUiState
    data class Error(val message: String) : AudioTranscribeUiState
}

sealed interface DeepResearchUiState {
    data object Idle : DeepResearchUiState
    data class Running(val status: String) : DeepResearchUiState
    data class Success(val result: DeepResearchResult) : DeepResearchUiState
    data class Error(val message: String) : DeepResearchUiState
}

class AiLabViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: StudioRepository
    private val liveTranslateClient = LiveTranslateClient()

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

    val gameHighScore: StateFlow<Int> = repository.gameHighScore
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    // Chatbot state
    val chatMessages: StateFlow<List<ChatMessageItem>> = repository.chatMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedChatModel = MutableStateFlow(ChatModelOption.HYDROGEN)
    val selectedChatModel: StateFlow<ChatModelOption> = _selectedChatModel.asStateFlow()

    private val _selectedRole = MutableStateFlow(ChatRolePreset.CREATIVE_DIRECTOR)
    val selectedRole: StateFlow<ChatRolePreset> = _selectedRole.asStateFlow()

    private val _systemInstruction = MutableStateFlow(ChatRolePreset.CREATIVE_DIRECTOR.systemInstruction)
    val systemInstruction: StateFlow<String> = _systemInstruction.asStateFlow()

    private val _isChatSending = MutableStateFlow(false)
    val isChatSending: StateFlow<Boolean> = _isChatSending.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    // Live Translate state
    private val _liveStatus = MutableStateFlow<LiveTranslateStatus>(LiveTranslateStatus.Disconnected)
    val liveStatus: StateFlow<LiveTranslateStatus> = _liveStatus.asStateFlow()

    private val _targetLanguage = MutableStateFlow(TranslationLanguage.SPANISH)
    val targetLanguage: StateFlow<TranslationLanguage> = _targetLanguage.asStateFlow()

    private val _selectedVoice = MutableStateFlow("Puck")
    val selectedVoice: StateFlow<String> = _selectedVoice.asStateFlow()

    private val _echoTargetLanguage = MutableStateFlow(false)
    val echoTargetLanguage: StateFlow<Boolean> = _echoTargetLanguage.asStateFlow()

    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    private val _liveTranscripts = MutableStateFlow<List<LiveTranscriptEntry>>(emptyList())
    val liveTranscripts: StateFlow<List<LiveTranscriptEntry>> = _liveTranscripts.asStateFlow()

    // Audio Transcribe state
    private val _audioState = MutableStateFlow<AudioTranscribeUiState>(AudioTranscribeUiState.Idle)
    val audioState: StateFlow<AudioTranscribeUiState> = _audioState.asStateFlow()

    private val _recordingSeconds = MutableStateFlow(0)
    val recordingSeconds: StateFlow<Int> = _recordingSeconds.asStateFlow()

    private var mediaRecorder: MediaRecorder? = null
    private var activeRecordingFile: File? = null
    private var recordTimerJob: Job? = null

    // Deep Research state
    val savedResearchReports: StateFlow<List<DeepResearchEntity>> = repository.researchReports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _researchState = MutableStateFlow<DeepResearchUiState>(DeepResearchUiState.Idle)
    val researchState: StateFlow<DeepResearchUiState> = _researchState.asStateFlow()

    private var researchJob: Job? = null

    // Chatbot Actions
    fun selectChatModel(model: ChatModelOption) {
        _selectedChatModel.value = model
    }

    fun selectChatRole(role: ChatRolePreset) {
        _selectedRole.value = role
        _systemInstruction.value = role.systemInstruction
    }

    fun updateSystemInstruction(text: String) {
        _systemInstruction.value = text
    }

    fun sendChatMessage(text: String) {
        val trimmed = text.trim()
        val key = apiKey.value.trim()
        if (trimmed.isBlank() || _isChatSending.value) return
        if (key.isBlank()) {
            viewModelScope.launch { _toastMessage.emit("Add your Gemini API key first.") }
            return
        }

        val currentHistory = chatMessages.value.takeLast(20)
        val model = _selectedChatModel.value.modelId
        val sys = _systemInstruction.value

        _chatError.value = null
        _isChatSending.value = true
        viewModelScope.launch {
            try {
                val res = repository.sendChatMessage(
                    apiKey = key,
                    modelId = model,
                    systemInstruction = sys,
                    history = currentHistory,
                    userMessage = trimmed
                )
                res.onFailure { err ->
                    _chatError.value = err.localizedMessage ?: "Failed to send message."
                }
            } finally {
                _isChatSending.value = false
            }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearChatHistory()
            _chatError.value = null
        }
    }

    // Live Translate Actions
    fun selectTargetLanguage(lang: TranslationLanguage) {
        _targetLanguage.value = lang
    }

    fun selectVoice(voice: String) {
        _selectedVoice.value = voice
    }

    fun setEchoTargetLanguage(echo: Boolean) {
        _echoTargetLanguage.value = echo
    }

    fun startLiveTranslation() {
        val key = apiKey.value.trim()
        if (key.isBlank()) {
            _liveStatus.value = LiveTranslateStatus.Error("Add your Gemini API key first.")
            return
        }
        _liveStatus.value = LiveTranslateStatus.Connecting
        _liveTranscripts.value = emptyList()

        liveTranslateClient.start(
            apiKey = key,
            targetLanguage = _targetLanguage.value,
            voiceName = _selectedVoice.value,
            echoTargetLanguage = _echoTargetLanguage.value,
            listener = object : LiveTranslateClient.Listener {
                override fun onConnected() {
                    _liveStatus.value = LiveTranslateStatus.Active
                }

                override fun onInputTranscript(text: String) {
                    appendTranscript(isUser = true, chunk = text)
                }

                override fun onOutputTranscript(text: String) {
                    appendTranscript(isUser = false, chunk = text)
                }

                override fun onAudioLevel(rms: Float) {
                    _micLevel.value = rms
                }

                override fun onError(message: String) {
                    _micLevel.value = 0f
                    _liveStatus.value = LiveTranslateStatus.Error(message)
                }

                override fun onDisconnected() {
                    _micLevel.value = 0f
                    if (_liveStatus.value !is LiveTranslateStatus.Error) {
                        _liveStatus.value = LiveTranslateStatus.Disconnected
                    }
                }
            }
        )
    }

    private fun appendTranscript(isUser: Boolean, chunk: String) {
        val current = _liveTranscripts.value.toMutableList()
        val last = current.lastOrNull()
        if (last != null && last.isUser == isUser) {
            current[current.lastIndex] = last.copy(text = (last.text + " " + chunk).trim())
        } else {
            current.add(LiveTranscriptEntry(isUser = isUser, text = chunk.trim()))
        }
        _liveTranscripts.value = current
    }

    fun stopLiveTranslation() {
        liveTranslateClient.stop()
        _micLevel.value = 0f
        _liveStatus.value = LiveTranslateStatus.Disconnected
    }

    // Audio Transcription Actions
    fun startAudioRecording() {
        if (apiKey.value.isBlank()) {
            _audioState.value = AudioTranscribeUiState.Error("Add your Gemini API key first.")
            return
        }
        try {
            val outFile = repository.createRecordingTempFile()
            activeRecordingFile = outFile

            @Suppress("DEPRECATION")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(getApplication())
            } else {
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(128000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            _recordingSeconds.value = 0
            _audioState.value = AudioTranscribeUiState.Recording

            recordTimerJob?.cancel()
            recordTimerJob = viewModelScope.launch {
                while (true) {
                    delay(1000L)
                    _recordingSeconds.value += 1
                }
            }
        } catch (e: Exception) {
            _audioState.value = AudioTranscribeUiState.Error(
                e.localizedMessage ?: "Failed to start microphone recording."
            )
        }
    }

    fun stopRecordingAndTranscribe() {
        recordTimerJob?.cancel()
        runCatching {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        }
        mediaRecorder = null
        val file = activeRecordingFile
        if (file == null || !file.exists() || file.length() == 0L) {
            _audioState.value = AudioTranscribeUiState.Error("Recorded audio was empty.")
            return
        }
        transcribeFile(file, "audio/mp4")
    }

    fun transcribePickedAudioUri(uri: Uri) {
        if (apiKey.value.isBlank()) {
            _audioState.value = AudioTranscribeUiState.Error("Add your Gemini API key first.")
            return
        }
        viewModelScope.launch {
            _audioState.value = AudioTranscribeUiState.Transcribing
            val prepared = repository.prepareAudioFromUri(uri)
            if (prepared == null) {
                _audioState.value = AudioTranscribeUiState.Error("Unable to read audio file.")
                return@launch
            }
            transcribeFile(prepared.first, prepared.second)
        }
    }

    private fun transcribeFile(file: File, mimeType: String) {
        val key = apiKey.value.trim()
        viewModelScope.launch {
            _audioState.value = AudioTranscribeUiState.Transcribing
            val result = repository.transcribeAudio(key, file, mimeType)
            result.onSuccess { res ->
                _audioState.value = AudioTranscribeUiState.Success(res)
            }.onFailure { err ->
                _audioState.value = AudioTranscribeUiState.Error(
                    err.localizedMessage ?: "Audio transcription failed."
                )
            }
        }
    }

    // Deep Research Actions
    fun runDeepResearch(query: String) {
        val trimmed = query.trim()
        val key = apiKey.value.trim()
        if (key.isBlank()) {
            _researchState.value = DeepResearchUiState.Error("Add your Gemini API key first.")
            return
        }
        if (trimmed.isBlank()) return

        researchJob?.cancel()
        researchJob = viewModelScope.launch {
            _researchState.value = DeepResearchUiState.Running("Starting Deep Research...")
            try {
                val res = repository.runDeepResearch(key, trimmed) { status ->
                    _researchState.value = DeepResearchUiState.Running(status)
                }
                res.onSuccess { report ->
                    _researchState.value = DeepResearchUiState.Success(report)
                }.onFailure { err ->
                    _researchState.value = DeepResearchUiState.Error(
                        err.localizedMessage ?: "Deep Research failed."
                    )
                }
            } catch (e: CancellationException) {
                _researchState.value = DeepResearchUiState.Idle
                throw e
            }
        }
    }

    fun cancelDeepResearch() {
        researchJob?.cancel()
        _researchState.value = DeepResearchUiState.Idle
    }

    fun openSavedResearch(entity: DeepResearchEntity) {
        _researchState.value = DeepResearchUiState.Success(entity.toResult())
    }

    fun deleteResearchReport(id: Long) {
        viewModelScope.launch {
            repository.deleteResearchReport(id)
        }
    }

    // Game High Score
    fun recordGameScore(score: Int) {
        viewModelScope.launch {
            repository.updateHighScoreIfHigher(score)
        }
    }

    override fun onCleared() {
        super.onCleared()
        liveTranslateClient.stop()
        recordTimerJob?.cancel()
        runCatching {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        }
    }
}
