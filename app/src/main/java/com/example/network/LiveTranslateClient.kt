package com.example.network

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Base64
import android.util.Log
import com.example.model.TranslationLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "LiveTranslateClient"
private const val LIVE_WS_URL =
    "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"
const val LIVE_TRANSLATE_MODEL = "models/gemini-4-live-translate"

class LiveTranslateClient {

    interface Listener {
        fun onConnected()
        fun onInputTranscript(text: String)
        fun onOutputTranscript(text: String)
        fun onAudioLevel(rms: Float)
        fun onError(message: String)
        fun onDisconnected()
    }

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var scope: CoroutineScope? = null
    private var micJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var isStopped = false

    fun start(
        apiKey: String,
        targetLanguage: TranslationLanguage,
        voiceName: String,
        echoTargetLanguage: Boolean,
        listener: Listener
    ) {
        stop()
        isStopped = false
        val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = sessionScope

        initAudioTrack()

        val request = Request.Builder()
            .url(LIVE_WS_URL)
            .addHeader("x-goog-api-key", apiKey.trim())
            .build()

        webSocket = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val setupPayload = JSONObject().put(
                        "setup",
                        JSONObject()
                            .put("model", LIVE_TRANSLATE_MODEL)
                            .put(
                                "generationConfig",
                                JSONObject()
                                    .put("responseModalities", JSONArray().put("AUDIO"))
                                    .put(
                                        "translationConfig",
                                        JSONObject()
                                            .put("targetLanguageCode", targetLanguage.code)
                                            .put("echoTargetLanguage", echoTargetLanguage)
                                    )
                                    .put(
                                        "speechConfig",
                                        JSONObject().put(
                                            "voiceConfig",
                                            JSONObject().put(
                                                "prebuiltVoiceConfig",
                                                JSONObject().put("voiceName", voiceName)
                                            )
                                        )
                                    )
                            )
                            .put("inputAudioTranscription", JSONObject())
                            .put("outputAudioTranscription", JSONObject())
                    )
                    webSocket.send(setupPayload.toString())
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleServerMessage(text, listener, sessionScope, webSocket)
                }

                override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                    handleServerMessage(bytes.utf8(), listener, sessionScope, webSocket)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (!isStopped) {
                        Log.e(TAG, "Live Translate WebSocket failure", t)
                        listener.onError(t.localizedMessage ?: "Live translation connection failed.")
                        stop()
                    }
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (!isStopped) {
                        listener.onDisconnected()
                        stop()
                    }
                }
            }
        )
    }

    private fun handleServerMessage(
        raw: String,
        listener: Listener,
        sessionScope: CoroutineScope,
        ws: WebSocket
    ) {
        try {
            val json = JSONObject(raw)
            if (json.has("setupComplete")) {
                listener.onConnected()
                startMicStreaming(sessionScope, ws, listener)
                return
            }

            val serverContent = json.optJSONObject("serverContent") ?: return

            serverContent.optJSONObject("inputTranscription")
                ?.optString("text")
                ?.takeIf { it.isNotBlank() }
                ?.let { listener.onInputTranscript(it) }

            serverContent.optJSONObject("outputTranscription")
                ?.optString("text")
                ?.takeIf { it.isNotBlank() }
                ?.let { listener.onOutputTranscript(it) }

            val modelTurn = serverContent.optJSONObject("modelTurn")
            val parts = modelTurn?.optJSONArray("parts")
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val inline = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data")
                    if (inline != null) {
                        val mime = inline.optString("mimeType").ifBlank { inline.optString("mime_type") }
                        val b64 = inline.optString("data")
                        if (b64.isNotBlank() && mime.startsWith("audio/pcm")) {
                            val pcmBytes = Base64.decode(b64, Base64.DEFAULT)
                            audioTrack?.write(pcmBytes, 0, pcmBytes.size)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed parsing live message", e)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startMicStreaming(
        sessionScope: CoroutineScope,
        ws: WebSocket,
        listener: Listener
    ) {
        micJob?.cancel()
        micJob = sessionScope.launch {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(3200)

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                listener.onError("Could not initialize microphone audio capture.")
                return@launch
            }
            audioRecord = recorder
            recorder.startRecording()

            val chunkBuffer = ByteArray(3200)
            while (isActive && !isStopped) {
                val read = recorder.read(chunkBuffer, 0, chunkBuffer.size)
                if (read > 0) {
                    val rms = computeRms(chunkBuffer, read)
                    listener.onAudioLevel(rms)

                    val b64 = Base64.encodeToString(chunkBuffer, 0, read, Base64.NO_WRAP)
                    val msg = JSONObject().put(
                        "realtimeInput",
                        JSONObject().put(
                            "mediaChunks",
                            JSONArray().put(
                                JSONObject()
                                    .put("mimeType", "audio/pcm;rate=16000")
                                    .put("data", b64)
                            )
                        )
                    )
                    ws.send(msg.toString())
                }
            }
        }
    }

    private fun initAudioTrack() {
        val sampleRate = 24000
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4800)

        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(minBuf * 2)
            .build()
            .apply { play() }
    }

    private fun computeRms(bytes: ByteArray, length: Int): Float {
        var sum = 0.0
        var count = 0
        var i = 0
        while (i + 1 < length) {
            val sample = ((bytes[i + 1].toInt() shl 8) or (bytes[i].toInt() and 0xFF)).toShort().toDouble()
            sum += sample * sample
            count++
            i += 2
        }
        if (count == 0) return 0f
        val rms = kotlin.math.sqrt(sum / count) / 32768.0
        return rms.toFloat().coerceIn(0f, 1f)
    }

    fun stop() {
        isStopped = true
        micJob?.cancel()
        micJob = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
        runCatching { webSocket?.close(1000, "Session ended") }
        webSocket = null
        scope?.cancel()
        scope = null
    }
}
