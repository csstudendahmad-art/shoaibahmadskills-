package com.example.model

import android.graphics.Bitmap

enum class AspectRatioOption(val apiValue: String, val label: String) {
    SQUARE_1_1("1:1", "1:1"),
    PORTRAIT_3_4("3:4", "3:4"),
    LANDSCAPE_4_3("4:3", "4:3"),
    PORTRAIT_9_16("9:16", "9:16"),
    LANDSCAPE_16_9("16:9", "16:9")
}

enum class VideoAspectRatio(val apiValue: String, val label: String) {
    LANDSCAPE_16_9("16:9", "16:9 Landscape"),
    PORTRAIT_9_16("9:16", "9:16 Portrait")
}

enum class ImageModelOption(
    val modelId: String,
    val displayName: String,
    val subtitle: String
) {
    NANO_BANANA("gemini-nano-banana-2.1", "Nano Banana 2.1", "Fast & balanced"),
    PRO_IMAGE("gemini-3-pro-image", "Gemini 3 Pro Image", "Studio fidelity"),
    FLASH_LITE_IMAGE("gemini-3.1-flash-lite-image", "Flash-Lite Image", "Ultra-low latency");

    companion object {
        fun fromId(id: String?): ImageModelOption =
            entries.firstOrNull { it.modelId == id } ?: NANO_BANANA
    }
}

enum class ChatModelOption(
    val modelId: String,
    val displayName: String,
    val badge: String
) {
    HYDROGEN("gemini-4-hydrogen", "Gemini 4 Hydrogen", "General tasks"),
    CARBON("gemini-4-carbon", "Gemini 4 Carbon", "Deep reasoning"),
    NEON("gemini-4-neon", "Gemini 4 Neon", "Complex interactive"),
    FLASH_LITE("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", "Fast responses")
}

enum class ChatRolePreset(
    val label: String,
    val systemInstruction: String
) {
    CREATIVE_DIRECTOR(
        label = "Creative Director",
        systemInstruction = "You are an editorial Creative Director and visual concept artist. Help brainstorm vivid photography, lighting, composition, and prompt craft."
    ),
    COLORIST_COACH(
        label = "Colorist Coach",
        systemInstruction = "You are a master film colorist. Give practical advice on contrast curves, warmth, hue balance, and cinematic color grading."
    ),
    DEEP_STRATEGIST(
        label = "Deep Strategist",
        systemInstruction = "You are an analytical systems thinker. Break down complex problems step-by-step with rigorous reasoning and clear structure."
    ),
    STORYBOARD_WRITER(
        label = "Storyboarder",
        systemInstruction = "You are a film director and storyboard writer. Turn ideas into shot lists, camera movements, pacing, and visual scripts."
    ),
    GENERAL_COPILOT(
        label = "Studio Assistant",
        systemInstruction = "You are a concise, helpful creative studio assistant. Answer clearly and accurately."
    )
}

enum class TranslationLanguage(val code: String, val label: String) {
    SPANISH("es", "Spanish"),
    FRENCH("fr", "French"),
    JAPANESE("ja", "Japanese"),
    ARABIC("ar", "Arabic"),
    URDU("ur", "Urdu"),
    HINDI("hi", "Hindi"),
    GERMAN("de", "German"),
    CHINESE("zh", "Mandarin"),
    KOREAN("ko", "Korean"),
    PORTUGUESE("pt", "Portuguese"),
    ITALIAN("it", "Italian"),
    ENGLISH("en", "English")
}

data class FilterConfig(
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val hueShift: Float = 0f,
    val fade: Float = 0f,
    val vignette: Float = 0f,
    val sepia: Float = 0f
) {
    val isIdentity: Boolean
        get() = brightness == 0f &&
            contrast == 1f &&
            saturation == 1f &&
            warmth == 0f &&
            hueShift == 0f &&
            fade == 0f &&
            vignette == 0f &&
            sepia == 0f
}

data class FilterPreset(
    val id: String,
    val name: String,
    val config: FilterConfig,
    val isBuiltIn: Boolean = true
)

enum class VideoAnalysisMode(val label: String, val instruction: String) {
    KEY_INFO(
        label = "Key Info",
        instruction = "Extract the essential information, main narrative, key moments with timestamps, visual details, topics, and practical takeaways from this video."
    ),
    TIMELINE(
        label = "Timeline",
        instruction = "Break down the video chronologically scene-by-scene with accurate timestamps, visual transitions, and key events."
    ),
    ACTION_ITEMS(
        label = "Takeaways",
        instruction = "Identify all actionable steps, instructions, recommendations, tools, or decisions demonstrated or discussed in the video."
    ),
    VISUAL_AUDIO(
        label = "Visual & Style",
        instruction = "Analyze the cinematography, lighting, color palette, subjects, text overlays, and audio/spoken context in detail."
    )
}

data class VideoMoment(
    val timestamp: String,
    val description: String
)

data class VideoAnalysisResult(
    val title: String,
    val summary: String,
    val keyMoments: List<VideoMoment>,
    val keyTopics: List<String>,
    val visualDetails: String,
    val actionItems: List<String>,
    val followUpAnswer: String? = null
)

data class GeneratedImageResponse(
    val bitmap: Bitmap,
    val caption: String?
)

data class ChatMessageItem(
    val id: Long = 0,
    val role: String, // "user" or "model"
    val text: String,
    val modelId: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class AudioTranscriptResult(
    val transcript: String,
    val summary: String,
    val language: String,
    val modelUsed: String
)

data class ResearchCitation(
    val title: String,
    val url: String
)

data class DeepResearchResult(
    val query: String,
    val report: String,
    val citations: List<ResearchCitation>,
    val interactionId: String
)

data class LiveTranscriptEntry(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String
)
