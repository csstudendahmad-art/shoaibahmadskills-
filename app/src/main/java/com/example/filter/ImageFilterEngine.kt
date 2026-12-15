package com.example.filter

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.model.FilterConfig
import com.example.model.FilterPreset
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

object ImageFilterEngine {

    val builtInPresets: List<FilterPreset> = listOf(
        FilterPreset(
            id = "builtin_original",
            name = "Original",
            config = FilterConfig()
        ),
        FilterPreset(
            id = "builtin_kodachrome",
            name = "Kodachrome",
            config = FilterConfig(
                brightness = 4f,
                contrast = 1.24f,
                saturation = 1.22f,
                warmth = 22f,
                vignette = 0.25f
            )
        ),
        FilterPreset(
            id = "builtin_noir",
            name = "Noir B&W",
            config = FilterConfig(
                brightness = -6f,
                contrast = 1.42f,
                saturation = 0f,
                fade = 0.08f,
                vignette = 0.55f
            )
        ),
        FilterPreset(
            id = "builtin_cyber",
            name = "Cyber Neon",
            config = FilterConfig(
                contrast = 1.28f,
                saturation = 1.42f,
                warmth = -28f,
                hueShift = -16f,
                vignette = 0.35f
            )
        ),
        FilterPreset(
            id = "builtin_golden",
            name = "Golden Hour",
            config = FilterConfig(
                brightness = 10f,
                contrast = 1.12f,
                saturation = 1.18f,
                warmth = 48f,
                vignette = 0.20f
            )
        ),
        FilterPreset(
            id = "builtin_matte",
            name = "Matte Film",
            config = FilterConfig(
                brightness = 6f,
                contrast = 0.94f,
                saturation = 0.88f,
                warmth = 16f,
                fade = 0.24f
            )
        ),
        FilterPreset(
            id = "builtin_arctic",
            name = "Arctic",
            config = FilterConfig(
                brightness = 8f,
                contrast = 1.15f,
                saturation = 0.92f,
                warmth = -45f
            )
        ),
        FilterPreset(
            id = "builtin_sepia",
            name = "Vintage Sepia",
            config = FilterConfig(
                contrast = 1.12f,
                saturation = 0.85f,
                fade = 0.14f,
                vignette = 0.38f,
                sepia = 0.78f
            )
        ),
        FilterPreset(
            id = "builtin_vivid",
            name = "Vivid Pop",
            config = FilterConfig(
                brightness = 5f,
                contrast = 1.20f,
                saturation = 1.48f
            )
        ),
        FilterPreset(
            id = "builtin_moody",
            name = "Moody Fade",
            config = FilterConfig(
                brightness = -10f,
                contrast = 1.18f,
                saturation = 0.72f,
                warmth = -12f,
                fade = 0.28f,
                vignette = 0.48f
            )
        )
    )

    fun buildAndroidColorMatrix(config: FilterConfig): ColorMatrix {
        val combined = ColorMatrix()

        // 1. Hue shift
        if (config.hueShift != 0f) {
            combined.postConcat(createHueMatrix(config.hueShift))
        }

        // 2. Saturation
        if (config.saturation != 1f) {
            val satMatrix = ColorMatrix()
            satMatrix.setSaturation(config.saturation.coerceIn(0f, 2.5f))
            combined.postConcat(satMatrix)
        }

        // 3. Sepia blend
        if (config.sepia > 0f) {
            val s = config.sepia.coerceIn(0f, 1f)
            val inv = 1f - s
            val sepiaMatrix = ColorMatrix(
                floatArrayOf(
                    inv + s * 0.393f, s * 0.769f, s * 0.189f, 0f, 0f,
                    s * 0.349f, inv + s * 0.686f, s * 0.168f, 0f, 0f,
                    s * 0.272f, s * 0.534f, inv + s * 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            combined.postConcat(sepiaMatrix)
        }

        // 4. Warmth (red/blue balance)
        if (config.warmth != 0f) {
            val w = (config.warmth / 100f).coerceIn(-1f, 1f)
            val rScale = (1f + w * 0.24f).coerceAtLeast(0.5f)
            val gScale = (1f + w * 0.04f).coerceAtLeast(0.7f)
            val bScale = (1f - w * 0.24f).coerceAtLeast(0.5f)
            val warmthMatrix = ColorMatrix(
                floatArrayOf(
                    rScale, 0f, 0f, 0f, 0f,
                    0f, gScale, 0f, 0f, 0f,
                    0f, 0f, bScale, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            combined.postConcat(warmthMatrix)
        }

        // 5. Contrast & Brightness
        if (config.contrast != 1f || config.brightness != 0f) {
            val c = config.contrast.coerceIn(0.3f, 2.5f)
            val translate = (1f - c) * 127.5f + (config.brightness * 1.25f)
            val cbMatrix = ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, translate,
                    0f, c, 0f, 0f, translate,
                    0f, 0f, c, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            combined.postConcat(cbMatrix)
        }

        // 6. Matte Fade (lifts blacks while compressing range slightly)
        if (config.fade > 0f) {
            val f = config.fade.coerceIn(0f, 0.7f)
            val scale = 1f - f * 0.35f
            val lift = f * 85f
            val fadeMatrix = ColorMatrix(
                floatArrayOf(
                    scale, 0f, 0f, 0f, lift,
                    0f, scale, 0f, 0f, lift,
                    0f, 0f, scale, 0f, lift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            combined.postConcat(fadeMatrix)
        }

        return combined
    }

    fun toComposeColorMatrix(config: FilterConfig): androidx.compose.ui.graphics.ColorMatrix {
        return androidx.compose.ui.graphics.ColorMatrix(buildAndroidColorMatrix(config).array)
    }

    fun applyFilterToBitmap(source: Bitmap, config: FilterConfig): Bitmap {
        val width = source.width
        val height = source.height
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.colorFilter = ColorMatrixColorFilter(buildAndroidColorMatrix(config))
        canvas.drawBitmap(source, 0f, 0f, paint)

        if (config.vignette > 0.01f) {
            val radius = max(width, height) * 0.78f
            val centerAlpha = 0
            val edgeAlpha = (config.vignette.coerceIn(0f, 1f) * 210f).toInt() shl 24
            val gradient = RadialGradient(
                width / 2f,
                height / 2f,
                radius,
                intArrayOf(centerAlpha, centerAlpha, edgeAlpha),
                floatArrayOf(0.38f, 0.72f, 1.0f),
                Shader.TileMode.CLAMP
            )
            val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = gradient
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vignettePaint)
        }

        return output
    }

    private fun createHueMatrix(degrees: Float): ColorMatrix {
        val rad = Math.toRadians(degrees.toDouble())
        val cosVal = cos(rad).toFloat()
        val sinVal = sin(rad).toFloat()
        val lumR = 0.213f
        val lumG = 0.715f
        val lumB = 0.072f

        return ColorMatrix(
            floatArrayOf(
                lumR + cosVal * (1 - lumR) + sinVal * (-lumR),
                lumG + cosVal * (-lumG) + sinVal * (-lumG),
                lumB + cosVal * (-lumB) + sinVal * (1 - lumB),
                0f, 0f,

                lumR + cosVal * (-lumR) + sinVal * 0.143f,
                lumG + cosVal * (1 - lumG) + sinVal * 0.140f,
                lumB + cosVal * (-lumB) + sinVal * (-0.283f),
                0f, 0f,

                lumR + cosVal * (-lumR) + sinVal * (-(1 - lumR)),
                lumG + cosVal * (-lumG) + sinVal * lumG,
                lumB + cosVal * (1 - lumB) + sinVal * lumB,
                0f, 0f,

                0f, 0f, 0f, 1f, 0f
            )
        )
    }
}
