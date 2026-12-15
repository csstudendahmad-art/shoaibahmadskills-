package com.example.network

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.model.AspectRatioOption
import com.example.model.GeneratedImageResponse
import com.example.model.VideoAnalysisMode
import com.example.model.VideoAnalysisResult
import com.example.model.VideoMoment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit

private const val TAG = "GeminiApiClient"
private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
private const val UPLOAD_URL = "https://generativelanguage.googleapis.com/upload/v1beta/files"
const val VIDEO_UNDERSTANDING_MODEL = "gemini-4-neon"
private const val INLINE_VIDEO_LIMIT_BYTES = 8L * 1024L * 1024L

class GeminiApiClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun verifyApiKey(apiKey: String): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val trimmed = apiKey.trim()
            if (trimmed.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Please enter a Gemini API key."))
            }
            val request = Request.Builder()
                .url("$BASE_URL/models?pageSize=20")
                .addHeader("x-goog-api-key", trimmed)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception(extractErrorMessage(bodyStr, response.code)))
                }
                val json = JSONObject(bodyStr)
                val count = json.optJSONArray("models")?.length() ?: 0
                Result.success(count)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "API key verification failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Network error while verifying key."))
        }
    }

    suspend fun generateOrEditImage(
        apiKey: String,
        modelId: String,
        prompt: String,
        aspectRatio: AspectRatioOption,
        referenceBitmap: Bitmap? = null
    ): Result<GeneratedImageResponse> = withContext(Dispatchers.IO) {
        try {
            val trimmedKey = apiKey.trim()
            if (trimmedKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Please add your Gemini API key first."))
            }

            val partsArray = JSONArray()
            if (referenceBitmap != null) {
                val scaled = scaleBitmapIfNeeded(referenceBitmap, maxDimension = 1536)
                val jpegBytes = ByteArrayOutputStream().use { stream ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 90, stream)
                    stream.toByteArray()
                }
                val base64Image = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                partsArray.put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject()
                            .put("mimeType", "image/jpeg")
                            .put("data", base64Image)
                    )
                )
            }
            partsArray.put(JSONObject().put("text", prompt))

            val contentsArray = JSONArray().put(
                JSONObject().put("parts", partsArray)
            )

            val imageConfig = JSONObject().put("aspectRatio", aspectRatio.apiValue)
            val generationConfig = JSONObject()
                .put("responseModalities", JSONArray().put("IMAGE").put("TEXT"))
                .put("imageConfig", imageConfig)

            val payload = JSONObject()
                .put("contents", contentsArray)
                .put("generationConfig", generationConfig)

            val request = Request.Builder()
                .url("$BASE_URL/models/$modelId:generateContent")
                .addHeader("x-goog-api-key", trimmedKey)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception(extractErrorMessage(bodyStr, response.code)))
                }

                val json = JSONObject(bodyStr)
                val candidates = json.optJSONArray("candidates")
                if (candidates == null || candidates.length() == 0) {
                    val blockReason = json.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                    val msg = if (blockReason.isNotBlank()) {
                        "Prompt blocked by safety filters ($blockReason)."
                    } else {
                        "No image candidate returned by Gemini."
                    }
                    return@withContext Result.failure(Exception(msg))
                }

                val parts = candidates.getJSONObject(0)
                    .optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?: JSONArray()

                var decodedBitmap: Bitmap? = null
                val captionBuilder = StringBuilder()

                for (i in 0 until parts.length()) {
                    val part = parts.getJSONObject(i)
                    val inlineObj = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data")
                    if (inlineObj != null && decodedBitmap == null) {
                        val b64 = inlineObj.optString("data")
                        if (b64.isNotBlank()) {
                            val bytes = Base64.decode(b64, Base64.DEFAULT)
                            decodedBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        }
                    }
                    val partText = part.optString("text")
                    if (partText.isNotBlank()) {
                        if (captionBuilder.isNotEmpty()) captionBuilder.append("\n")
                        captionBuilder.append(partText)
                    }
                }

                val finalBitmap = decodedBitmap
                    ?: return@withContext Result.failure(
                        Exception(
                            captionBuilder.toString().ifBlank {
                                "The model responded without an image. Try adjusting your prompt."
                            }
                        )
                    )

                Result.success(
                    GeneratedImageResponse(
                        bitmap = finalBitmap,
                        caption = captionBuilder.toString().takeIf { it.isNotBlank() }
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to generate image."))
        }
    }

    suspend fun analyzeVideoWithNeon(
        apiKey: String,
        videoFile: File,
        mimeType: String,
        mode: VideoAnalysisMode,
        customQuestion: String? = null,
        onProgress: (String) -> Unit = {}
    ): Result<VideoAnalysisResult> = withContext(Dispatchers.IO) {
        try {
            val trimmedKey = apiKey.trim()
            if (trimmedKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Please add your Gemini API key first."))
            }
            if (!videoFile.exists() || videoFile.length() == 0L) {
                return@withContext Result.failure(IllegalArgumentException("Video file could not be read."))
            }

            val videoPart = prepareVideoPart(
                apiKey = trimmedKey,
                videoFile = videoFile,
                mimeType = mimeType,
                onProgress = onProgress
            )

            onProgress("Analyzing video with Gemini 4 Neon...")

            val promptText = buildString {
                append("Analyze the attached video carefully. ")
                append(mode.instruction)
                if (!customQuestion.isNullOrBlank()) {
                    append("\nAlso directly answer this user question in the summary or actionItems: ")
                    append(customQuestion.trim())
                }
            }

            val parts = JSONArray()
                .put(videoPart)
                .put(JSONObject().put("text", promptText))

            val responseSchema = JSONObject()
                .put("type", "OBJECT")
                .put(
                    "properties",
                    JSONObject()
                        .put("title", JSONObject().put("type", "STRING"))
                        .put("summary", JSONObject().put("type", "STRING"))
                        .put(
                            "keyMoments",
                            JSONObject()
                                .put("type", "ARRAY")
                                .put(
                                    "items",
                                    JSONObject()
                                        .put("type", "OBJECT")
                                        .put(
                                            "properties",
                                            JSONObject()
                                                .put("timestamp", JSONObject().put("type", "STRING"))
                                                .put("description", JSONObject().put("type", "STRING"))
                                        )
                                        .put("required", JSONArray().put("timestamp").put("description"))
                                )
                        )
                        .put(
                            "keyTopics",
                            JSONObject()
                                .put("type", "ARRAY")
                                .put("items", JSONObject().put("type", "STRING"))
                        )
                        .put("visualDetails", JSONObject().put("type", "STRING"))
                        .put(
                            "actionItems",
                            JSONObject()
                                .put("type", "ARRAY")
                                .put("items", JSONObject().put("type", "STRING"))
                        )
                )
                .put(
                    "required",
                    JSONArray()
                        .put("title")
                        .put("summary")
                        .put("keyMoments")
                        .put("keyTopics")
                        .put("visualDetails")
                        .put("actionItems")
                )

            val payload = JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("responseMimeType", "application/json")
                        .put("responseSchema", responseSchema)
                        .put("maxOutputTokens", 4096)
                )

            val request = Request.Builder()
                .url("$BASE_URL/models/$VIDEO_UNDERSTANDING_MODEL:generateContent")
                .addHeader("x-goog-api-key", trimmedKey)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception(extractErrorMessage(bodyStr, response.code)))
                }

                val rawText = extractFirstTextPart(bodyStr)
                    ?: return@withContext Result.failure(Exception("Gemini 4 Neon returned an empty response."))

                val cleanJson = stripMarkdownFences(rawText)
                val parsed = JSONObject(cleanJson)

                val momentsArr = parsed.optJSONArray("keyMoments") ?: JSONArray()
                val moments = buildList {
                    for (i in 0 until momentsArr.length()) {
                        val obj = momentsArr.getJSONObject(i)
                        add(
                            VideoMoment(
                                timestamp = obj.optString("timestamp", "00:00"),
                                description = obj.optString("description", "")
                            )
                        )
                    }
                }

                val topicsArr = parsed.optJSONArray("keyTopics") ?: JSONArray()
                val topics = (0 until topicsArr.length()).mapNotNull {
                    topicsArr.optString(it).takeIf { t -> t.isNotBlank() }
                }

                val actionsArr = parsed.optJSONArray("actionItems") ?: JSONArray()
                val actions = (0 until actionsArr.length()).mapNotNull {
                    actionsArr.optString(it).takeIf { a -> a.isNotBlank() }
                }

                Result.success(
                    VideoAnalysisResult(
                        title = parsed.optString("title", "Video Analysis"),
                        summary = parsed.optString("summary", ""),
                        keyMoments = moments,
                        keyTopics = topics,
                        visualDetails = parsed.optString("visualDetails", ""),
                        actionItems = actions
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Video analysis failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Video analysis failed."))
        }
    }

    suspend fun askVideoFollowUp(
        apiKey: String,
        videoFile: File,
        mimeType: String,
        question: String,
        onProgress: (String) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val trimmedKey = apiKey.trim()
            if (trimmedKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Please add your Gemini API key first."))
            }

            val videoPart = prepareVideoPart(
                apiKey = trimmedKey,
                videoFile = videoFile,
                mimeType = mimeType,
                onProgress = onProgress
            )

            onProgress("Asking Gemini 4 Neon...")

            val parts = JSONArray()
                .put(videoPart)
                .put(JSONObject().put("text", question))

            val payload = JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("parts", parts)))

            val request = Request.Builder()
                .url("$BASE_URL/models/$VIDEO_UNDERSTANDING_MODEL:generateContent")
                .addHeader("x-goog-api-key", trimmedKey)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception(extractErrorMessage(bodyStr, response.code)))
                }
                val answer = extractFirstTextPart(bodyStr)
                    ?: return@withContext Result.failure(Exception("No answer returned from Gemini 4 Neon."))
                Result.success(answer.trim())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Video follow-up failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Video Q&A failed."))
        }
    }

    private suspend fun prepareVideoPart(
        apiKey: String,
        videoFile: File,
        mimeType: String,
        onProgress: (String) -> Unit
    ): JSONObject {
        if (videoFile.length() <= INLINE_VIDEO_LIMIT_BYTES) {
            onProgress("Encoding video clip...")
            val bytes = videoFile.readBytes()
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            return JSONObject().put(
                "inlineData",
                JSONObject()
                    .put("mimeType", mimeType)
                    .put("data", b64)
            )
        }

        // Resumable upload via Gemini Files API for larger videos
        onProgress("Starting upload to Gemini Files...")
        val fileLength = videoFile.length()
        val startBody = JSONObject()
            .put("file", JSONObject().put("display_name", videoFile.name))
            .toString()
            .toRequestBody(jsonMediaType)

        val startRequest = Request.Builder()
            .url(UPLOAD_URL)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("X-Goog-Upload-Protocol", "resumable")
            .addHeader("X-Goog-Upload-Command", "start")
            .addHeader("X-Goog-Upload-Header-Content-Length", fileLength.toString())
            .addHeader("X-Goog-Upload-Header-Content-Type", mimeType)
            .post(startBody)
            .build()

        val uploadUrl = client.newCall(startRequest).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw Exception(extractErrorMessage(bodyStr, response.code))
            }
            response.header("X-Goog-Upload-URL")
                ?: response.header("x-goog-upload-url")
                ?: throw Exception("Gemini Files API did not return an upload URL.")
        }

        onProgress("Uploading video (${fileLength / (1024 * 1024)} MB)...")
        val streamBody = object : RequestBody() {
            override fun contentType() = mimeType.toMediaType()
            override fun contentLength() = fileLength
            override fun writeTo(sink: BufferedSink) {
                videoFile.source().use { source ->
                    sink.writeAll(source)
                }
            }
        }

        val uploadRequest = Request.Builder()
            .url(uploadUrl)
            .addHeader("X-Goog-Upload-Offset", "0")
            .addHeader("X-Goog-Upload-Command", "upload, finalize")
            .post(streamBody)
            .build()

        val fileObj = client.newCall(uploadRequest).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw Exception(extractErrorMessage(bodyStr, response.code))
            }
            JSONObject(bodyStr).getJSONObject("file")
        }

        val fileName = fileObj.getString("name")
        var fileUri = fileObj.getString("uri")
        var state = fileObj.optString("state", "ACTIVE")

        onProgress("Processing video on Gemini servers...")
        var attempts = 0
        while (state == "PROCESSING" && attempts < 45) {
            delay(2000L)
            attempts++
            val pollRequest = Request.Builder()
                .url("$BASE_URL/$fileName")
                .addHeader("x-goog-api-key", apiKey)
                .get()
                .build()
            client.newCall(pollRequest).execute().use { pollResponse ->
                val pollBody = pollResponse.body?.string().orEmpty()
                if (pollResponse.isSuccessful) {
                    val info = JSONObject(pollBody)
                    state = info.optString("state", state)
                    fileUri = info.optString("uri", fileUri)
                }
            }
        }

        if (state == "FAILED") {
            throw Exception("Gemini failed to process this video format.")
        }
        if (state == "PROCESSING") {
            throw Exception("Video processing timed out. Try a shorter clip.")
        }

        return JSONObject().put(
            "fileData",
            JSONObject()
                .put("mimeType", mimeType)
                .put("fileUri", fileUri)
        )
    }

    private fun extractFirstTextPart(responseBody: String): String? {
        val json = JSONObject(responseBody)
        val candidates = json.optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        val parts = candidates.getJSONObject(0)
            .optJSONObject("content")
            ?.optJSONArray("parts")
            ?: return null
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val text = parts.getJSONObject(i).optString("text")
            if (text.isNotBlank()) sb.append(text)
        }
        return sb.toString().takeIf { it.isNotBlank() }
    }

    private fun stripMarkdownFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }

    private fun extractErrorMessage(body: String, statusCode: Int): String {
        return try {
            val errObj = JSONObject(body).optJSONObject("error")
            val message = errObj?.optString("message").orEmpty()
            when {
                statusCode == 400 && message.contains("API key", ignoreCase = true) ->
                    "Invalid Gemini API key. Check your key in Settings."
                statusCode == 401 || statusCode == 403 ->
                    "API key unauthorized or missing permissions ($statusCode): $message"
                statusCode == 429 ->
                    "Rate limit or quota reached for your API key (429). Please wait or check quota."
                message.isNotBlank() ->
                    "Gemini API ($statusCode): $message"
                else -> "Gemini API error (HTTP $statusCode)."
            }
        } catch (_: Exception) {
            "Gemini API error (HTTP $statusCode)."
        }
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val maxSide = maxOf(width, height)
        if (maxSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
