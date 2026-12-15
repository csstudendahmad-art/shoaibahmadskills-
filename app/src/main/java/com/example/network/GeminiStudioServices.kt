package com.example.network

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.model.AudioTranscriptResult
import com.example.model.ChatMessageItem
import com.example.model.DeepResearchResult
import com.example.model.ResearchCitation
import com.example.model.VideoAspectRatio
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

private const val TAG = "GeminiStudioServices"
private const val V1BETA_BASE = "https://generativelanguage.googleapis.com/v1beta"
private const val INTERACTIONS_URL = "$V1BETA_BASE/interactions"
const val VIDEO_GEN_MODEL = "gemini-omni-1.2-flash"
const val DEEP_RESEARCH_AGENT = "deep-research-preview-04-2026"
const val TRANSCRIBE_PRIMARY_MODEL = "gemini-3.5-transcribe"
const val TRANSCRIBE_FALLBACK_MODEL = "gemini-4-hydrogen"

class GeminiStudioServices {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun sendChatTurn(
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        history: List<ChatMessageItem>,
        userMessage: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val trimmedKey = apiKey.trim()
            if (trimmedKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Add your Gemini API key first."))
            }

            val contents = JSONArray()
            history.forEach { msg ->
                contents.put(
                    JSONObject()
                        .put("role", msg.role)
                        .put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                )
            }
            contents.put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", userMessage)))
            )

            val payload = JSONObject()
                .put("contents", contents)
            if (systemInstruction.isNotBlank()) {
                payload.put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemInstruction.trim()))
                    )
                )
            }

            val request = Request.Builder()
                .url("$V1BETA_BASE/models/$modelId:generateContent")
                .addHeader("x-goog-api-key", trimmedKey)
                .post(payload.toString().toRequestBody(jsonType))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception(parseApiError(body, response.code)))
                }
                val text = extractTextFromCandidates(body)
                    ?: return@withContext Result.failure(Exception("Model returned an empty message."))
                Result.success(text.trim())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat turn failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Chat request failed."))
        }
    }

    suspend fun transcribeAudio(
        apiKey: String,
        audioFile: File,
        mimeType: String
    ): Result<AudioTranscriptResult> = withContext(Dispatchers.IO) {
        try {
            val trimmedKey = apiKey.trim()
            if (trimmedKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Add your Gemini API key first."))
            }
            val bytes = audioFile.readBytes()
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)

            val parts = JSONArray()
                .put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject()
                            .put("mimeType", mimeType)
                            .put("data", b64)
                    )
                )
                .put(
                    JSONObject().put(
                        "text",
                        "Transcribe this audio word-for-word accurately, detect the spoken language, and provide a concise 1-2 sentence summary."
                    )
                )

            val schema = JSONObject()
                .put("type", "OBJECT")
                .put(
                    "properties",
                    JSONObject()
                        .put("transcript", JSONObject().put("type", "STRING"))
                        .put("summary", JSONObject().put("type", "STRING"))
                        .put("language", JSONObject().put("type", "STRING"))
                )
                .put("required", JSONArray().put("transcript").put("summary").put("language"))

            val payload = JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("responseMimeType", "application/json")
                        .put("responseSchema", schema)
                )

            val modelsToTry = listOf(TRANSCRIBE_PRIMARY_MODEL, TRANSCRIBE_FALLBACK_MODEL)
            var lastError = "Transcription failed."
            for (modelId in modelsToTry) {
                val request = Request.Builder()
                    .url("$V1BETA_BASE/models/$modelId:generateContent")
                    .addHeader("x-goog-api-key", trimmedKey)
                    .post(payload.toString().toRequestBody(jsonType))
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val raw = extractTextFromCandidates(body)
                        if (!raw.isNullOrBlank()) {
                            val clean = raw.trim()
                                .removePrefix("```json")
                                .removePrefix("```")
                                .removeSuffix("```")
                                .trim()
                            val json = JSONObject(clean)
                            return@withContext Result.success(
                                AudioTranscriptResult(
                                    transcript = json.optString("transcript", ""),
                                    summary = json.optString("summary", ""),
                                    language = json.optString("language", "Detected"),
                                    modelUsed = modelId
                                )
                            )
                        }
                    } else {
                        lastError = parseApiError(body, response.code)
                        if (response.code != 404 && response.code != 400) {
                            return@withContext Result.failure(Exception(lastError))
                        }
                    }
                }
            }
            Result.failure(Exception(lastError))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Audio transcription failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Audio transcription failed."))
        }
    }

    suspend fun generateVideoViaInteractions(
        apiKey: String,
        prompt: String,
        aspectRatio: VideoAspectRatio,
        sourceImage: Bitmap?,
        outputFile: File,
        onProgress: (String) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val trimmedKey = apiKey.trim()
            if (trimmedKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Add your Gemini API key first."))
            }

            onProgress("Submitting to $VIDEO_GEN_MODEL...")

            val payload = JSONObject()
                .put("model", VIDEO_GEN_MODEL)
                .put("background", true)
                .put("store", true)
                .put(
                    "response_format",
                    JSONObject()
                        .put("type", "video")
                        .put("aspect_ratio", aspectRatio.apiValue)
                        .put("duration", "6s")
                        .put("resolution", "720p")
                )

            if (sourceImage != null) {
                val scaled = scaleBitmap(sourceImage, 1280)
                val jpegBytes = ByteArrayOutputStream().use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
                    out.toByteArray()
                }
                val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                val inputArray = JSONArray()
                    .put(
                        JSONObject()
                            .put("type", "image")
                            .put("data", b64)
                            .put("mime_type", "image/jpeg")
                    )
                    .put(
                        JSONObject()
                            .put("type", "text")
                            .put("text", prompt.ifBlank { "Animate this photo smoothly with cinematic motion." })
                    )
                payload.put("input", inputArray)
            } else {
                payload.put("input", prompt)
            }

            val startReq = Request.Builder()
                .url(INTERACTIONS_URL)
                .addHeader("x-goog-api-key", trimmedKey)
                .post(payload.toString().toRequestBody(jsonType))
                .build()

            var interactionJson = client.newCall(startReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception(parseApiError(body, resp.code)))
                }
                JSONObject(body)
            }

            val interactionId = interactionJson.optString("id")
            var status = interactionJson.optString("status", "in_progress")
            var polls = 0

            while (status !in setOf("completed", "failed", "cancelled") && polls < 80) {
                currentCoroutineContext().ensureActive()
                delay(3000L)
                polls++
                onProgress("Rendering video (${polls * 3}s)...")
                val pollReq = Request.Builder()
                    .url("$INTERACTIONS_URL/$interactionId")
                    .addHeader("x-goog-api-key", trimmedKey)
                    .get()
                    .build()
                client.newCall(pollReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        interactionJson = JSONObject(body)
                        status = interactionJson.optString("status", status)
                    }
                }
            }

            if (status == "failed" || status == "cancelled") {
                val errMsg = interactionJson.optJSONObject("error")?.optString("message")
                    ?: "Video generation ended with status: $status"
                return@withContext Result.failure(Exception(errMsg))
            }
            if (status != "completed") {
                return@withContext Result.failure(Exception("Video generation timed out. Try again."))
            }

            onProgress("Saving video...")
            val saved = extractAndSaveVideoOutput(interactionJson, trimmedKey, outputFile)
            if (!saved) {
                return@withContext Result.failure(Exception("Completed interaction did not return downloadable video bytes."))
            }
            Result.success(outputFile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Video generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Video generation failed."))
        }
    }

    suspend fun runDeepResearch(
        apiKey: String,
        query: String,
        onProgress: (String) -> Unit
    ): Result<DeepResearchResult> = withContext(Dispatchers.IO) {
        try {
            val trimmedKey = apiKey.trim()
            if (trimmedKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Add your Gemini API key first."))
            }

            onProgress("Launching Deep Research agent...")

            val payload = JSONObject()
                .put("agent", DEEP_RESEARCH_AGENT)
                .put("input", query)
                .put("background", true)
                .put("store", true)

            val startReq = Request.Builder()
                .url(INTERACTIONS_URL)
                .addHeader("x-goog-api-key", trimmedKey)
                .post(payload.toString().toRequestBody(jsonType))
                .build()

            var interactionJson = client.newCall(startReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception(parseApiError(body, resp.code)))
                }
                JSONObject(body)
            }

            val interactionId = interactionJson.optString("id")
            var status = interactionJson.optString("status", "in_progress")
            var polls = 0

            while (status !in setOf("completed", "failed", "cancelled") && polls < 120) {
                currentCoroutineContext().ensureActive()
                delay(4000L)
                polls++
                val pollReq = Request.Builder()
                    .url("$INTERACTIONS_URL/$interactionId")
                    .addHeader("x-goog-api-key", trimmedKey)
                    .get()
                    .build()
                client.newCall(pollReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        interactionJson = JSONObject(body)
                        status = interactionJson.optString("status", status)
                        val stepCount = interactionJson.optJSONArray("steps")?.length() ?: 0
                        val statusHint = if (stepCount > 0) {
                            "Researching ($stepCount steps completed, ${polls * 4}s)..."
                        } else {
                            "Planning & searching web sources (${polls * 4}s)..."
                        }
                        onProgress(statusHint)
                    }
                }
            }

            if (status == "failed" || status == "cancelled") {
                val errMsg = interactionJson.optJSONObject("error")?.optString("message")
                    ?: "Deep Research ended with status: $status"
                return@withContext Result.failure(Exception(errMsg))
            }
            if (status != "completed") {
                return@withContext Result.failure(Exception("Deep Research timed out."))
            }

            val reportText = extractResearchReportText(interactionJson)
                ?: return@withContext Result.failure(Exception("Deep Research returned an empty report."))
            val citations = extractCitationsFromReport(interactionJson, reportText)

            Result.success(
                DeepResearchResult(
                    query = query,
                    report = reportText,
                    citations = citations,
                    interactionId = interactionId
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Deep research failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Deep Research failed."))
        }
    }

    private fun extractAndSaveVideoOutput(
        json: JSONObject,
        apiKey: String,
        outputFile: File
    ): Boolean {
        val candidatesToScan = mutableListOf<JSONObject>()
        json.optJSONArray("outputs")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let(candidatesToScan::add)
        }
        json.optJSONArray("steps")?.let { steps ->
            for (i in 0 until steps.length()) {
                val step = steps.optJSONObject(i) ?: continue
                step.optJSONArray("content")?.let { content ->
                    for (j in 0 until content.length()) content.optJSONObject(j)?.let(candidatesToScan::add)
                }
            }
        }

        for (item in candidatesToScan) {
            val inlineData = item.optString("data")
            val mime = item.optString("mime_type").ifBlank { item.optString("mimeType") }
            val type = item.optString("type")
            if (inlineData.isNotBlank() && (mime.startsWith("video") || type == "video")) {
                val bytes = Base64.decode(inlineData, Base64.DEFAULT)
                outputFile.parentFile?.mkdirs()
                FileOutputStream(outputFile).use { it.write(bytes) }
                return true
            }
            val uri = item.optString("uri").ifBlank { item.optString("url") }
            if (uri.isNotBlank() && (mime.startsWith("video") || type == "video" || uri.contains("files"))) {
                val dlReq = Request.Builder()
                    .url(uri)
                    .addHeader("x-goog-api-key", apiKey)
                    .get()
                    .build()
                client.newCall(dlReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val bytes = resp.body?.bytes()
                        if (bytes != null && bytes.isNotEmpty()) {
                            outputFile.parentFile?.mkdirs()
                            FileOutputStream(outputFile).use { it.write(bytes) }
                            return true
                        }
                    }
                }
            }
        }
        return false
    }

    private fun extractResearchReportText(json: JSONObject): String? {
        val outputs = json.optJSONArray("outputs")
        if (outputs != null && outputs.length() > 0) {
            val sb = StringBuilder()
            for (i in 0 until outputs.length()) {
                val item = outputs.optJSONObject(i) ?: continue
                val t = item.optString("text")
                if (t.isNotBlank()) {
                    if (sb.isNotEmpty()) sb.append("\n\n")
                    sb.append(t)
                }
            }
            if (sb.isNotBlank()) return sb.toString()
        }

        val steps = json.optJSONArray("steps")
        if (steps != null && steps.length() > 0) {
            val lastStep = steps.optJSONObject(steps.length() - 1)
            val content = lastStep?.optJSONArray("content")
            if (content != null) {
                val sb = StringBuilder()
                for (i in 0 until content.length()) {
                    val item = content.optJSONObject(i) ?: continue
                    val t = item.optString("text")
                    if (t.isNotBlank()) {
                        if (sb.isNotEmpty()) sb.append("\n\n")
                        sb.append(t)
                    }
                }
                if (sb.isNotBlank()) return sb.toString()
            }
        }
        return null
    }

    private fun extractCitationsFromReport(json: JSONObject, reportText: String): List<ResearchCitation> {
        val seen = linkedSetOf<String>()
        val results = mutableListOf<ResearchCitation>()

        val urlRegex = Regex("https?://[^\\s)\\]>\"']+")
        urlRegex.findAll(reportText).forEach { match ->
            val url = match.value.trimEnd('.', ',', ';')
            if (seen.add(url)) {
                val host = runCatching { android.net.Uri.parse(url).host.orEmpty() }.getOrDefault(url)
                results.add(ResearchCitation(title = host.ifBlank { url }, url = url))
            }
        }

        json.optJSONArray("outputs")?.let { outputs ->
            for (i in 0 until outputs.length()) {
                val obj = outputs.optJSONObject(i) ?: continue
                obj.optJSONArray("citations")?.let { cits ->
                    for (j in 0 until cits.length()) {
                        val c = cits.optJSONObject(j) ?: continue
                        val url = c.optString("uri").ifBlank { c.optString("url") }
                        val title = c.optString("title").ifBlank { url }
                        if (url.isNotBlank() && seen.add(url)) {
                            results.add(ResearchCitation(title = title, url = url))
                        }
                    }
                }
            }
        }
        return results.take(20)
    }

    private fun extractTextFromCandidates(body: String): String? {
        val json = JSONObject(body)
        val candidates = json.optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        val parts = candidates.getJSONObject(0)
            .optJSONObject("content")
            ?.optJSONArray("parts") ?: return null
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val t = parts.getJSONObject(i).optString("text")
            if (t.isNotBlank()) sb.append(t)
        }
        return sb.toString().takeIf { it.isNotBlank() }
    }

    private fun parseApiError(body: String, statusCode: Int): String {
        return try {
            val message = JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
            when {
                statusCode == 401 || statusCode == 403 ->
                    "API key unauthorized or missing billing/tier ($statusCode): $message"
                statusCode == 429 ->
                    "Rate limit or quota reached (429). Check your Gemini API quota."
                message.isNotBlank() -> "Gemini API ($statusCode): $message"
                else -> "Gemini API error (HTTP $statusCode)"
            }
        } catch (_: Exception) {
            "Gemini API error (HTTP $statusCode)"
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
