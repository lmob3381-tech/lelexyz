package com.lelexyz.motion.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.Base64
import android.util.LruCache
import com.lelexyz.motion.model.LayerType
import com.lelexyz.motion.model.MotionLayer
import com.lelexyz.motion.model.MotionProject
import com.lelexyz.motion.model.ShapeKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object MotionRenderer {

    private val bitmapCache = object : LruCache<String, Bitmap>(16) {
        override fun sizeOf(key: String, value: Bitmap): Int = 1
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun renderFrame(
        canvas: Canvas,
        project: MotionProject,
        timeMs: Long,
        targetWidth: Int = project.width,
        targetHeight: Int = project.height
    ) {
        val sx = targetWidth.toFloat() / project.width.toFloat()
        val sy = targetHeight.toFloat() / project.height.toFloat()
        val scale = min(sx, sy)
        val offsetX = (targetWidth - project.width * scale) / 2f
        val offsetY = (targetHeight - project.height * scale) / 2f

        canvas.save()
        canvas.drawColor(project.backgroundColor)
        canvas.translate(offsetX, offsetY)
        canvas.scale(scale, scale)
        canvas.clipRect(0f, 0f, project.width.toFloat(), project.height.toFloat())

        for (layer in project.layers) {
            if (!layer.visible || layer.type == LayerType.NULL) continue
            if (timeMs < layer.startMs || timeMs > layer.endMs) continue

            val tr = MotionEvaluator.evaluateLayer(layer, project, timeMs)
            if (tr.opacity <= 0.005f) continue

            val tiles = tr.tileCount
            if (tiles <= 1) {
                drawLayerWithTransform(canvas, layer, tr, tr.x, tr.y)
            } else {
                val stepX = project.width / tiles.toFloat()
                val stepY = project.height / tiles.toFloat()
                for (ix in -(tiles / 2)..(tiles / 2)) {
                    for (iy in -(tiles / 2)..(tiles / 2)) {
                        drawLayerWithTransform(
                            canvas,
                            layer,
                            tr,
                            tr.x + ix * stepX,
                            tr.y + iy * stepY
                        )
                    }
                }
            }
        }

        canvas.restore()
    }

    private fun drawLayerWithTransform(
        canvas: Canvas,
        layer: MotionLayer,
        tr: EvaluatedTransform,
        posX: Float,
        posY: Float
    ) {
        canvas.save()
        canvas.translate(posX, posY)
        canvas.rotate(tr.rotationDeg)
        canvas.scale(tr.scaleX, tr.scaleY)

        val alphaInt = (tr.opacity * 255f).toInt().coerceIn(0, 255)

        when (layer.type) {
            LayerType.SHAPE -> drawShape(canvas, layer, tr, alphaInt)
            LayerType.TEXT -> drawText(canvas, layer, tr, alphaInt)
            LayerType.IMAGE -> drawImage(canvas, layer, tr, alphaInt)
            LayerType.NULL -> Unit
        }

        canvas.restore()
    }

    private fun applyEffects(paint: Paint, tr: EvaluatedTransform) {
        paint.maskFilter = if (tr.blurRadius > 0.5f) {
            BlurMaskFilter(tr.blurRadius.coerceAtMost(40f), BlurMaskFilter.Blur.NORMAL)
        } else {
            null
        }
        if (tr.shadowRadius > 0.5f) {
            paint.setShadowLayer(tr.shadowRadius, 0f, tr.shadowRadius * 0.35f, Color.argb(150, 0, 0, 0))
        } else {
            paint.clearShadowLayer()
        }
        if (tr.hueShiftDeg > 1f) {
            val cm = ColorMatrix()
            cm.setRotate(0, tr.hueShiftDeg)
            cm.setRotate(1, tr.hueShiftDeg)
            cm.setRotate(2, tr.hueShiftDeg)
            paint.colorFilter = ColorMatrixColorFilter(cm)
        } else {
            paint.colorFilter = null
        }
    }

    private fun drawShape(canvas: Canvas, layer: MotionLayer, tr: EvaluatedTransform, alphaInt: Int) {
        val hw = layer.width / 2f
        val hh = layer.height / 2f
        val rect = RectF(-hw, -hh, hw, hh)

        fillPaint.color = applyAlpha(layer.fillColor, alphaInt)
        applyEffects(fillPaint, tr)

        when (layer.shapeKind) {
            ShapeKind.RECT -> canvas.drawRect(rect, fillPaint)
            ShapeKind.ROUNDED_RECT -> canvas.drawRoundRect(rect, layer.cornerRadius, layer.cornerRadius, fillPaint)
            ShapeKind.CIRCLE -> canvas.drawOval(rect, fillPaint)
            ShapeKind.TRIANGLE -> canvas.drawPath(buildPolygonPath(3, min(hw, hh), -90f), fillPaint)
            ShapeKind.STAR -> canvas.drawPath(buildStarPath(5, min(hw, hh), min(hw, hh) * 0.45f), fillPaint)
        }

        if (layer.strokeWidth > 0f) {
            strokePaint.color = applyAlpha(layer.strokeColor, alphaInt)
            strokePaint.strokeWidth = layer.strokeWidth
            when (layer.shapeKind) {
                ShapeKind.RECT -> canvas.drawRect(rect, strokePaint)
                ShapeKind.ROUNDED_RECT -> canvas.drawRoundRect(rect, layer.cornerRadius, layer.cornerRadius, strokePaint)
                ShapeKind.CIRCLE -> canvas.drawOval(rect, strokePaint)
                ShapeKind.TRIANGLE -> canvas.drawPath(buildPolygonPath(3, min(hw, hh), -90f), strokePaint)
                ShapeKind.STAR -> canvas.drawPath(buildStarPath(5, min(hw, hh), min(hw, hh) * 0.45f), strokePaint)
            }
        }
    }

    private fun drawText(canvas: Canvas, layer: MotionLayer, tr: EvaluatedTransform, alphaInt: Int) {
        textPaint.color = applyAlpha(layer.fillColor, alphaInt)
        textPaint.textSize = layer.fontSize
        applyEffects(textPaint, tr)

        val lines = layer.text.split("\n")
        val fm = textPaint.fontMetrics
        val lineHeight = fm.descent - fm.ascent
        val totalHeight = lineHeight * lines.size
        var y = -totalHeight / 2f - fm.ascent

        for (line in lines) {
            canvas.drawText(line, 0f, y, textPaint)
            y += lineHeight
        }
    }

    private fun drawImage(canvas: Canvas, layer: MotionLayer, tr: EvaluatedTransform, alphaInt: Int) {
        val b64 = layer.imageBase64 ?: return
        val bmp = getOrDecodeBitmap(layer.id, b64) ?: return
        imgPaint.alpha = alphaInt
        applyEffects(imgPaint, tr)
        val hw = layer.width / 2f
        val hh = layer.height / 2f
        val dst = RectF(-hw, -hh, hw, hh)
        canvas.drawBitmap(bmp, null, dst, imgPaint)
    }

    private fun getOrDecodeBitmap(key: String, b64: String): Bitmap? {
        bitmapCache.get(key)?.let { if (!it.isRecycled) return it }
        return try {
            val clean = b64.substringAfter("base64,", b64)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bmp != null) bitmapCache.put(key, bmp)
            bmp
        } catch (_: Exception) {
            null
        }
    }

    private fun applyAlpha(color: Int, alpha: Int): Int {
        val origAlpha = Color.alpha(color)
        val combined = (origAlpha * alpha / 255).coerceIn(0, 255)
        return Color.argb(combined, Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun buildPolygonPath(sides: Int, radius: Float, startAngleDeg: Float): Path {
        val path = Path()
        for (i in 0 until sides) {
            val angle = Math.toRadians((startAngleDeg + i * (360f / sides)).toDouble())
            val x = (cos(angle) * radius).toFloat()
            val y = (sin(angle) * radius).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun buildStarPath(points: Int, outerR: Float, innerR: Float): Path {
        val path = Path()
        val total = points * 2
        val step = PI / points
        var angle = -PI / 2.0
        for (i in 0 until total) {
            val r = if (i % 2 == 0) outerR else innerR
            val x = (cos(angle) * r).toFloat()
            val y = (sin(angle) * r).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            angle += step
        }
        path.close()
        return path
    }
}
