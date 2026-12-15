package com.example.data

import android.graphics.Bitmap
import android.net.Uri
import com.example.filter.ImageFilterEngine
import com.example.model.AspectRatioOption
import com.example.model.AudioTranscriptResult
import com.example.model.ChatMessageItem
import com.example.model.DeepResearchResult
import com.example.model.FilterConfig
import com.example.model.FilterPreset
import com.example.model.GeneratedImageResponse
import com.example.model.ImageModelOption
import com.example.model.VideoAnalysisMode
import com.example.model.VideoAnalysisResult
import com.example.model.VideoAspectRatio
import com.example.network.GeminiApiClient
import com.example.network.GeminiStudioServices
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

class StudioRepository(
    private val apiPreferences: ApiPreferences,
    private val dao: StudioDao,
    private val apiClient: GeminiApiClient,
    private val mediaHelper: MediaStorageHelper,
    private val studioServices: GeminiStudioServices = GeminiStudioServices()
) {
    val apiKey: Flow<String> = apiPreferences.apiKey
    val isKeyVerified: Flow<Boolean> = apiPreferences.isKeyVerified
    val selectedImageModel: Flow<ImageModelOption> = apiPreferences.selectedImageModel
    val gameHighScore: Flow<Int> = apiPreferences.gameHighScore

    val savedCreations: Flow<List<SavedCreationEntity>> = dao.observeCreations()
    val videoInsights: Flow<List<VideoInsightEntity>> = dao.observeVideoInsights()
    val generatedVideos: Flow<List<GeneratedVideoEntity>> = dao.observeGeneratedVideos()
    val researchReports: Flow<List<DeepResearchEntity>> = dao.observeResearchReports()
    val chatMessages: Flow<List<ChatMessageItem>> = dao.observeChatMessages().map { list ->
        list.map { it.toItem() }
    }
    val allFilterPresets: Flow<List<FilterPreset>> = dao.observeCustomFilters().map { customEntities ->
        ImageFilterEngine.builtInPresets + customEntities.map { it.toPreset() }
    }

    suspend fun verifyAndSaveApiKey(rawKey: String): Result<Int> {
        val trimmed = rawKey.trim()
        val result = apiClient.verifyApiKey(trimmed)
        if (result.isSuccess) {
            apiPreferences.saveApiKey(trimmed, verified = true)
        }
        return result
    }

    suspend fun saveApiKeyWithoutVerification(rawKey: String) {
        apiPreferences.saveApiKey(rawKey.trim(), verified = false)
    }

    suspend fun clearApiKey() {
        apiPreferences.clearApiKey()
    }

    suspend fun setImageModel(model: ImageModelOption) {
        apiPreferences.saveImageModel(model)
    }

    suspend fun updateHighScoreIfHigher(score: Int) {
        apiPreferences.updateHighScoreIfHigher(score)
    }

    suspend fun generateOrEditImage(
        apiKey: String,
        model: ImageModelOption,
        prompt: String,
        aspectRatio: AspectRatioOption,
        referenceBitmap: Bitmap?
    ): Result<GeneratedImageResponse> {
        return apiClient.generateOrEditImage(
            apiKey = apiKey,
            modelId = model.modelId,
            prompt = prompt,
            aspectRatio = aspectRatio,
            referenceBitmap = referenceBitmap
        )
    }

    suspend fun saveCreation(
        bitmap: Bitmap,
        prompt: String,
        modelName: String,
        filterName: String
    ): SavedCreationEntity {
        val file = mediaHelper.saveBitmapToAppStorage(bitmap)
        val entity = SavedCreationEntity(
            filePath = file.absolutePath,
            prompt = prompt,
            modelName = modelName,
            filterName = filterName
        )
        val id = dao.insertCreation(entity)
        return entity.copy(id = id)
    }

    suspend fun deleteCreation(item: SavedCreationEntity) {
        mediaHelper.deleteFileIfExists(item.filePath)
        dao.deleteCreation(item.id)
    }

    suspend fun saveCustomFilter(name: String, config: FilterConfig) {
        dao.insertCustomFilter(
            CustomFilterEntity(
                name = name.trim(),
                brightness = config.brightness,
                contrast = config.contrast,
                saturation = config.saturation,
                warmth = config.warmth,
                hueShift = config.hueShift,
                fade = config.fade,
                vignette = config.vignette,
                sepia = config.sepia
            )
        )
    }

    suspend fun deleteCustomFilter(presetId: String) {
        val numericId = presetId.removePrefix("custom_").toLongOrNull() ?: return
        dao.deleteCustomFilter(numericId)
    }

    suspend fun exportToPhotos(bitmap: Bitmap, title: String): Boolean {
        return mediaHelper.exportBitmapToPhotos(bitmap, title)
    }

    suspend fun createShareUri(bitmap: Bitmap): Uri {
        return mediaHelper.createShareUri(bitmap)
    }

    fun createShareFileUri(file: File): Uri {
        return mediaHelper.createShareFileUri(file)
    }

    suspend fun loadBitmapFromUri(uri: Uri): Bitmap? {
        return mediaHelper.loadBitmapFromUri(uri)
    }

    suspend fun loadBitmapFromFile(path: String): Bitmap? {
        return mediaHelper.loadBitmapFromFile(path)
    }

    suspend fun prepareVideoFromUri(uri: Uri): SelectedVideoInfo? {
        return mediaHelper.prepareVideoFromUri(uri)
    }

    suspend fun analyzeVideoWithNeon(
        apiKey: String,
        videoInfo: SelectedVideoInfo,
        mode: VideoAnalysisMode,
        customQuestion: String?,
        onProgress: (String) -> Unit
    ): Result<VideoAnalysisResult> {
        val result = apiClient.analyzeVideoWithNeon(
            apiKey = apiKey,
            videoFile = videoInfo.tempFile,
            mimeType = videoInfo.mimeType,
            mode = mode,
            customQuestion = customQuestion,
            onProgress = onProgress
        )
        result.getOrNull()?.let { analysis ->
            dao.insertVideoInsight(
                VideoInsightEntity.fromResult(
                    videoName = videoInfo.displayName,
                    durationMs = videoInfo.durationMs,
                    modeLabel = mode.label,
                    result = analysis
                )
            )
        }
        return result
    }

    suspend fun askVideoFollowUp(
        apiKey: String,
        videoInfo: SelectedVideoInfo,
        question: String,
        onProgress: (String) -> Unit
    ): Result<String> {
        return apiClient.askVideoFollowUp(
            apiKey = apiKey,
            videoFile = videoInfo.tempFile,
            mimeType = videoInfo.mimeType,
            question = question,
            onProgress = onProgress
        )
    }

    suspend fun deleteVideoInsight(id: Long) {
        dao.deleteVideoInsight(id)
    }

    // Chatbot
    suspend fun sendChatMessage(
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        history: List<ChatMessageItem>,
        userMessage: String
    ): Result<String> {
        dao.insertChatMessage(
            ChatMessageEntity(
                role = "user",
                text = userMessage,
                modelId = modelId
            )
        )
        val result = studioServices.sendChatTurn(
            apiKey = apiKey,
            modelId = modelId,
            systemInstruction = systemInstruction,
            history = history,
            userMessage = userMessage
        )
        result.onSuccess { reply ->
            dao.insertChatMessage(
                ChatMessageEntity(
                    role = "model",
                    text = reply,
                    modelId = modelId
                )
            )
        }
        return result
    }

    suspend fun clearChatHistory() {
        dao.clearChatHistory()
    }

    // Video Generation (gemini-omni-1.2-flash)
    suspend fun generateVideo(
        apiKey: String,
        prompt: String,
        aspectRatio: VideoAspectRatio,
        sourceImage: Bitmap?,
        onProgress: (String) -> Unit
    ): Result<GeneratedVideoEntity> {
        val outFile = mediaHelper.createGeneratedVideoFile()
        val result = studioServices.generateVideoViaInteractions(
            apiKey = apiKey,
            prompt = prompt,
            aspectRatio = aspectRatio,
            sourceImage = sourceImage,
            outputFile = outFile,
            onProgress = onProgress
        )
        return result.map { file ->
            val entity = GeneratedVideoEntity(
                filePath = file.absolutePath,
                prompt = prompt,
                aspectRatio = aspectRatio.apiValue,
                isAnimatedFromPhoto = sourceImage != null
            )
            val id = dao.insertGeneratedVideo(entity)
            entity.copy(id = id)
        }
    }

    suspend fun deleteGeneratedVideo(video: GeneratedVideoEntity) {
        mediaHelper.deleteFileIfExists(video.filePath)
        dao.deleteGeneratedVideo(video.id)
    }

    // Audio Transcription
    suspend fun prepareAudioFromUri(uri: Uri): Pair<File, String>? =
        mediaHelper.prepareAudioFromUri(uri)

    fun createRecordingTempFile(): File = mediaHelper.createRecordingTempFile()

    suspend fun transcribeAudio(
        apiKey: String,
        audioFile: File,
        mimeType: String
    ): Result<AudioTranscriptResult> {
        return studioServices.transcribeAudio(apiKey, audioFile, mimeType)
    }

    // Deep Research (deep-research-preview-04-2026)
    suspend fun runDeepResearch(
        apiKey: String,
        query: String,
        onProgress: (String) -> Unit
    ): Result<DeepResearchResult> {
        val result = studioServices.runDeepResearch(apiKey, query, onProgress)
        result.getOrNull()?.let { report ->
            dao.insertResearchReport(DeepResearchEntity.fromResult(report))
        }
        return result
    }

    suspend fun deleteResearchReport(id: Long) {
        dao.deleteResearchReport(id)
    }
}
