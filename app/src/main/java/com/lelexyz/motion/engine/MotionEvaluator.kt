package com.lelexyz.motion.engine

import com.lelexyz.motion.model.EasingCurve
import com.lelexyz.motion.model.EasingType
import com.lelexyz.motion.model.EffectType
import com.lelexyz.motion.model.Keyframe
import com.lelexyz.motion.model.KeyframeVec2
import com.lelexyz.motion.model.MotionLayer
import com.lelexyz.motion.model.MotionProject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class EvaluatedTransform(
    val x: Float,
    val y: Float,
    val scaleX: Float,
    val scaleY: Float,
    val rotationDeg: Float,
    val opacity: Float,
    val blurRadius: Float = 0f,
    val shadowRadius: Float = 0f,
    val hueShiftDeg: Float = 0f,
    val tileCount: Int = 1
)

object MotionEvaluator {

    fun evaluateLayer(
        layer: MotionLayer,
        project: MotionProject,
        timeMs: Long,
        visited: MutableSet<String> = mutableSetOf()
    ): EvaluatedTransform {
        if (!visited.add(layer.id)) {
            return EvaluatedTransform(0f, 0f, 1f, 1f, 0f, 1f)
        }

        val pos = evalVec2(layer.posKeyframes, timeMs, 540f, 960f)
        val scale = evalVec2(layer.scaleKeyframes, timeMs, 1f, 1f)
        var rot = evalScalar(layer.rotationKeyframes, timeMs, 0f)
        val opacity = evalScalar(layer.opacityKeyframes, timeMs, 1f).coerceIn(0f, 1f)

        var x = pos.first
        var y = pos.second
        var sx = scale.first
        var sy = scale.second

        var blur = 0f
        var shadow = 0f
        var hue = 0f
        var tile = 1

        val tSec = (timeMs - layer.startMs).coerceAtLeast(0L) / 1000f
        for (eff in layer.effects) {
            if (!eff.enabled) continue
            when (eff.type) {
                EffectType.BLUR -> blur += eff.intensity * 32f
                EffectType.DROP_SHADOW -> shadow += eff.intensity * 28f
                EffectType.OSCILLATE -> {
                    val amp = eff.intensity * 48f
                    y += sin(tSec * eff.frequency * 2f * PI.toFloat()) * amp
                }
                EffectType.SWING -> {
                    val ampDeg = eff.intensity * 25f
                    rot += sin(tSec * eff.frequency * 2f * PI.toFloat()) * ampDeg
                }
                EffectType.PULSE -> {
                    val ampScale = eff.intensity * 0.28f
                    val pulse = 1f + sin(tSec * eff.frequency * 2f * PI.toFloat()) * ampScale
                    sx *= pulse
                    sy *= pulse
                }
                EffectType.HUE_SHIFT -> hue += eff.intensity * 360f
                EffectType.MOTION_TILE -> tile = (1 + (eff.intensity * 2f).toInt()).coerceIn(1, 3)
            }
        }

        val parentId = layer.parentId
        if (!parentId.isNullOrBlank()) {
            val parent = project.layers.firstOrNull { it.id == parentId }
            if (parent != null) {
                val pt = evaluateLayer(parent, project, timeMs, visited)
                val rad = Math.toRadians(pt.rotationDeg.toDouble())
                val cosR = cos(rad).toFloat()
                val sinR = sin(rad).toFloat()
                val dx = (x - project.width / 2f) * pt.scaleX
                val dy = (y - project.height / 2f) * pt.scaleY
                val rx = dx * cosR - dy * sinR
                val ry = dx * sinR + dy * cosR
                x = pt.x + rx
                y = pt.y + ry
                sx *= pt.scaleX
                sy *= pt.scaleY
                rot += pt.rotationDeg
            }
        }

        return EvaluatedTransform(
            x = x,
            y = y,
            scaleX = sx,
            scaleY = sy,
            rotationDeg = rot,
            opacity = opacity,
            blurRadius = blur,
            shadowRadius = shadow,
            hueShiftDeg = hue,
            tileCount = tile
        )
    }

    fun evalScalar(keyframes: List<Keyframe>, timeMs: Long, defaultVal: Float): Float {
        if (keyframes.isEmpty()) return defaultVal
        val sorted = keyframes.sortedBy { it.timeMs }
        if (timeMs <= sorted.first().timeMs) return sorted.first().value
        if (timeMs >= sorted.last().timeMs) return sorted.last().value

        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (timeMs in a.timeMs..b.timeMs) {
                val span = (b.timeMs - a.timeMs).toFloat()
                if (span <= 0f) return b.value
                val rawT = ((timeMs - a.timeMs) / span).coerceIn(0f, 1f)
                val eased = sampleEasing(b.easing, rawT)
                return a.value + (b.value - a.value) * eased
            }
        }
        return sorted.last().value
    }

    fun evalVec2(keyframes: List<KeyframeVec2>, timeMs: Long, defX: Float, defY: Float): Pair<Float, Float> {
        if (keyframes.isEmpty()) return defX to defY
        val sorted = keyframes.sortedBy { it.timeMs }
        if (timeMs <= sorted.first().timeMs) return sorted.first().x to sorted.first().y
        if (timeMs >= sorted.last().timeMs) return sorted.last().x to sorted.last().y

        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (timeMs in a.timeMs..b.timeMs) {
                val span = (b.timeMs - a.timeMs).toFloat()
                if (span <= 0f) return b.x to b.y
                val rawT = ((timeMs - a.timeMs) / span).coerceIn(0f, 1f)
                val eased = sampleEasing(b.easing, rawT)
                val x = a.x + (b.x - a.x) * eased
                val y = a.y + (b.y - a.y) * eased
                return x to y
            }
        }
        return sorted.last().x to sorted.last().y
    }

    fun sampleEasing(curve: EasingCurve, t: Float): Float {
        val clamped = t.coerceIn(0f, 1f)
        return when (curve.type) {
            EasingType.LINEAR -> clamped
            EasingType.EASE_IN -> cubicBezierY(clamped, 0.42f, 0f, 1f, 1f)
            EasingType.EASE_OUT -> cubicBezierY(clamped, 0f, 0f, 0.58f, 1f)
            EasingType.EASE_IN_OUT -> cubicBezierY(clamped, 0.42f, 0f, 0.58f, 1f)
            EasingType.CUBIC_BEZIER -> cubicBezierY(clamped, curve.x1, curve.y1, curve.x2, curve.y2)
        }
    }

    private fun cubicBezierY(x: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        var u = x
        repeat(6) {
            val currentX = bezierCoord(u, x1, x2)
            val dx = bezierDerivative(u, x1, x2)
            if (abs(dx) < 1e-5f) return@repeat
            u = (u - (currentX - x) / dx).coerceIn(0f, 1f)
        }
        return bezierCoord(u, y1, y2)
    }

    private fun bezierCoord(t: Float, p1: Float, p2: Float): Float {
        val inv = 1f - t
        return 3f * inv * inv * t * p1 + 3f * inv * t * t * p2 + t * t * t
    }

    private fun bezierDerivative(t: Float, p1: Float, p2: Float): Float {
        val inv = 1f - t
        return 3f * inv * inv * p1 + 6f * inv * t * (p2 - p1) + 3f * t * t * (1f - p2)
    }
}
