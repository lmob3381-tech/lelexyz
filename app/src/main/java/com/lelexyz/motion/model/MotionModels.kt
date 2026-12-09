package com.lelexyz.motion.model

import kotlin.math.max

object PresetLimits {
    const val MAX_PRESET_BYTES: Long = 5L * 1024L * 1024L // 5 MB
    const val MAX_PRESET_MB: Float = 5.0f

    fun formatSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format("%.1f KB", bytes / 1024.0)
            else -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }
}

enum class EasingType {
    LINEAR,
    EASE_IN,
    EASE_OUT,
    EASE_IN_OUT,
    CUBIC_BEZIER
}

data class EasingCurve(
    val type: EasingType = EasingType.LINEAR,
    val x1: Float = 0.25f,
    val y1: Float = 0.1f,
    val x2: Float = 0.25f,
    val y2: Float = 1.0f
) {
    companion object {
        val Linear = EasingCurve(EasingType.LINEAR, 0f, 0f, 1f, 1f)
        val EaseIn = EasingCurve(EasingType.EASE_IN, 0.42f, 0f, 1f, 1f)
        val EaseOut = EasingCurve(EasingType.EASE_OUT, 0f, 0f, 0.58f, 1f)
        val EaseInOut = EasingCurve(EasingType.EASE_IN_OUT, 0.42f, 0f, 0.58f, 1f)
        val SmoothPop = EasingCurve(EasingType.CUBIC_BEZIER, 0.22f, 1.28f, 0.36f, 1f)

        fun parse(raw: String?): EasingCurve {
            if (raw.isNullOrBlank()) return Linear
            val trimmed = raw.trim().lowercase()
            return when {
                trimmed == "linear" -> Linear
                trimmed == "easein" || trimmed == "ease_in" || trimmed == "in" -> EaseIn
                trimmed == "easeout" || trimmed == "ease_out" || trimmed == "out" -> EaseOut
                trimmed == "easeinout" || trimmed == "ease_in_out" || trimmed == "inout" -> EaseInOut
                trimmed.startsWith("cubic") -> {
                    val inside = trimmed.substringAfter("(", "").substringBefore(")", "")
                    val parts = inside.split(",").mapNotNull { it.trim().toFloatOrNull() }
                    if (parts.size == 4) {
                        EasingCurve(EasingType.CUBIC_BEZIER, parts[0], parts[1], parts[2], parts[3])
                    } else {
                        EaseInOut
                    }
                }
                else -> {
                    val parts = trimmed.split(",").mapNotNull { it.trim().toFloatOrNull() }
                    if (parts.size == 4) {
                        EasingCurve(EasingType.CUBIC_BEZIER, parts[0], parts[1], parts[2], parts[3])
                    } else {
                        Linear
                    }
                }
            }
        }
    }

    fun toXmlString(): String = when (type) {
        EasingType.LINEAR -> "linear"
        EasingType.EASE_IN -> "easeIn"
        EasingType.EASE_OUT -> "easeOut"
        EasingType.EASE_IN_OUT -> "easeInOut"
        EasingType.CUBIC_BEZIER -> "cubicBezier($x1,$y1,$x2,$y2)"
    }
}

data class Keyframe(
    val timeMs: Long,
    val value: Float,
    val easing: EasingCurve = EasingCurve.Linear
)

data class KeyframeVec2(
    val timeMs: Long,
    val x: Float,
    val y: Float,
    val easing: EasingCurve = EasingCurve.Linear
)

enum class EffectType(val label: String) {
    BLUR("Gaussian Blur"),
    DROP_SHADOW("Drop Shadow"),
    OSCILLATE("Oscillate"),
    SWING("Swing"),
    PULSE("Pulse Scale"),
    HUE_SHIFT("Hue Shift"),
    MOTION_TILE("Motion Tile")
}

data class LayerEffect(
    val type: EffectType,
    val intensity: Float = 0.5f,
    val frequency: Float = 2.0f,
    val enabled: Boolean = true
)

enum class LayerType {
    SHAPE,
    TEXT,
    IMAGE,
    NULL
}

enum class ShapeKind {
    RECT,
    ROUNDED_RECT,
    CIRCLE,
    STAR,
    TRIANGLE
}

data class MotionLayer(
    val id: String,
    val parentId: String? = null,
    val name: String,
    val type: LayerType,
    val startMs: Long = 0L,
    val endMs: Long = 5000L,
    val shapeKind: ShapeKind = ShapeKind.ROUNDED_RECT,
    val width: Float = 360f,
    val height: Float = 360f,
    val cornerRadius: Float = 36f,
    val fillColor: Int = 0xFF00E5A3.toInt(),
    val strokeColor: Int = 0xFFFFFFFF.toInt(),
    val strokeWidth: Float = 0f,
    val text: String = "LeleMotion",
    val fontSize: Float = 72f,
    val imageBase64: String? = null,
    val posKeyframes: List<KeyframeVec2> = listOf(KeyframeVec2(0L, 540f, 960f)),
    val scaleKeyframes: List<KeyframeVec2> = listOf(KeyframeVec2(0L, 1f, 1f)),
    val rotationKeyframes: List<Keyframe> = listOf(Keyframe(0L, 0f)),
    val opacityKeyframes: List<Keyframe> = listOf(Keyframe(0L, 1f)),
    val effects: List<LayerEffect> = emptyList(),
    val visible: Boolean = true
)

data class MotionProject(
    val id: String = "proj_1",
    val title: String = "Untitled Project",
    val width: Int = 1080,
    val height: Int = 1920,
    val fps: Int = 30,
    val durationMs: Long = 5000L,
    val backgroundColor: Int = 0xFF0E0F14.toInt(),
    val layers: List<MotionLayer> = emptyList(),
    val sourcePresetBytes: Long = 0L
) {
    val safeDurationMs: Long get() = max(500L, durationMs)
}
