package com.lelexyz.motion.xml

import com.lelexyz.motion.model.EasingCurve
import com.lelexyz.motion.model.EffectType
import com.lelexyz.motion.model.Keyframe
import com.lelexyz.motion.model.KeyframeVec2
import com.lelexyz.motion.model.LayerEffect
import com.lelexyz.motion.model.LayerType
import com.lelexyz.motion.model.MotionLayer
import com.lelexyz.motion.model.MotionProject
import com.lelexyz.motion.model.PresetLimits
import com.lelexyz.motion.model.ShapeKind
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import javax.xml.parsers.DocumentBuilderFactory

sealed class XmlImportResult {
    data class Success(val project: MotionProject, val byteSize: Long) : XmlImportResult()
    data class Error(val message: String) : XmlImportResult()
}

object AlightXmlParser {

    fun parseBytes(bytes: ByteArray, fallbackTitle: String = "Imported XML"): XmlImportResult {
        val size = bytes.size.toLong()
        if (size <= 0L) {
            return XmlImportResult.Error("File XML kosong.")
        }
        if (size > PresetLimits.MAX_PRESET_BYTES) {
            return XmlImportResult.Error(
                "Ukuran preset (${PresetLimits.formatSize(size)}) melebihi batas maksimal 5 MB."
            )
        }

        return try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                try {
                    setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                } catch (_: Exception) {
                }
            }
            val doc = factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
            val root = doc.documentElement
                ?: return XmlImportResult.Error("Root tag XML tidak ditemukan.")

            val title = root.getAttribute("title").ifBlank { fallbackTitle }
            val width = root.getAttribute("width").toIntOrNull()?.coerceIn(240, 2160) ?: 1080
            val height = root.getAttribute("height").toIntOrNull()?.coerceIn(240, 3840) ?: 1920
            val fps = root.getAttribute("fps").toIntOrNull()?.coerceIn(15, 60) ?: 30
            val durationMs = root.getAttribute("totalTime").toLongOrNull()
                ?: root.getAttribute("duration").toLongOrNull()
                ?: 5000L
            val bgColor = parseColor(root.getAttribute("bgcolor"), 0xFF0E0F14.toInt())

            val layers = mutableListOf<MotionLayer>()
            val children = root.childNodes
            for (i in 0 until children.length) {
                val node = children.item(i)
                if (node.nodeType != Node.ELEMENT_NODE) continue
                val el = node as Element
                val parsed = parseLayerElement(el, i, width, height, durationMs)
                if (parsed != null) layers.add(parsed)
            }

            XmlImportResult.Success(
                project = MotionProject(
                    id = "xml_${System.currentTimeMillis()}",
                    title = title,
                    width = width,
                    height = height,
                    fps = fps,
                    durationMs = durationMs.coerceAtLeast(500L),
                    backgroundColor = bgColor,
                    layers = layers,
                    sourcePresetBytes = size
                ),
                byteSize = size
            )
        } catch (e: Exception) {
            XmlImportResult.Error("Gagal membaca XML: ${e.message ?: "format tidak valid"}")
        }
    }

    private fun parseLayerElement(
        el: Element,
        index: Int,
        canvasW: Int,
        canvasH: Int,
        projectDurationMs: Long
    ): MotionLayer? {
        val tag = el.tagName.lowercase()
        val type = when (tag) {
            "shape", "rect", "circle", "star", "triangle" -> LayerType.SHAPE
            "text" -> LayerType.TEXT
            "image", "media" -> LayerType.IMAGE
            "nullobj", "null", "group" -> LayerType.NULL
            else -> return null
        }

        val id = el.getAttribute("id").ifBlank { "layer_$index" }
        val parentId = el.getAttribute("parent").ifBlank { null }
        val name = el.getAttribute("label").ifBlank {
            el.getAttribute("name").ifBlank { "${type.name.lowercase().replaceFirstChar { it.uppercase() }} ${index + 1}" }
        }
        val startMs = el.getAttribute("startTime").toLongOrNull() ?: 0L
        val endMs = el.getAttribute("endTime").toLongOrNull() ?: projectDurationMs

        val shapeKind = when {
            tag == "circle" || el.getAttribute("s").equals("circle", true) -> ShapeKind.CIRCLE
            tag == "star" || el.getAttribute("s").equals("star", true) -> ShapeKind.STAR
            tag == "triangle" || el.getAttribute("s").equals("triangle", true) -> ShapeKind.TRIANGLE
            tag == "rect" || el.getAttribute("s").equals("rect", true) -> ShapeKind.RECT
            el.getAttribute("s").equals("roundrect", true) -> ShapeKind.ROUNDED_RECT
            else -> ShapeKind.ROUNDED_RECT
        }

        val layerW = el.getAttribute("width").toFloatOrNull() ?: 360f
        val layerH = el.getAttribute("height").toFloatOrNull() ?: 360f
        val cornerRadius = el.getAttribute("cornerRadius").toFloatOrNull() ?: 32f
        val fillColor = parseColor(el.getAttribute("fillColor"), 0xFF00E5A3.toInt())
        val strokeColor = parseColor(el.getAttribute("strokeColor"), 0xFFFFFFFF.toInt())
        val strokeWidth = el.getAttribute("strokeWidth").toFloatOrNull() ?: 0f
        val fontSize = el.getAttribute("size").toFloatOrNull()
            ?: el.getAttribute("fontSize").toFloatOrNull()
            ?: 72f

        var textContent = el.getAttribute("text").ifBlank { "" }
        val imageBase64 = el.getAttribute("srcBase64").ifBlank { null }

        val posKfs = mutableListOf<KeyframeVec2>()
        val scaleKfs = mutableListOf<KeyframeVec2>()
        val rotKfs = mutableListOf<Keyframe>()
        val opKfs = mutableListOf<Keyframe>()
        val effects = mutableListOf<LayerEffect>()

        val subNodes = el.childNodes
        for (j in 0 until subNodes.length) {
            val child = subNodes.item(j)
            if (child.nodeType != Node.ELEMENT_NODE) continue
            val cEl = child as Element
            when (cEl.tagName.lowercase()) {
                "content" -> if (textContent.isBlank()) textContent = cEl.textContent.trim()
                "transform" -> parseTransformChildren(cEl, posKfs, scaleKfs, rotKfs, opKfs, canvasW, canvasH)
                "property" -> parsePropertyElement(cEl, posKfs, scaleKfs, rotKfs, opKfs, canvasW, canvasH)
                "location" -> parseVec2Container(cEl, posKfs, canvasW / 2f, canvasH / 2f)
                "scale" -> parseVec2Container(cEl, scaleKfs, 1f, 1f)
                "rotation" -> parseScalarContainer(cEl, rotKfs, 0f)
                "opacity" -> parseScalarContainer(cEl, opKfs, 1f)
                "effect" -> parseEffectElement(cEl)?.let { effects.add(it) }
            }
        }

        if (posKfs.isEmpty()) posKfs.add(KeyframeVec2(startMs, canvasW / 2f, canvasH / 2f))
        if (scaleKfs.isEmpty()) scaleKfs.add(KeyframeVec2(startMs, 1f, 1f))
        if (rotKfs.isEmpty()) rotKfs.add(Keyframe(startMs, 0f))
        if (opKfs.isEmpty()) opKfs.add(Keyframe(startMs, 1f))

        return MotionLayer(
            id = id,
            parentId = parentId,
            name = name,
            type = type,
            startMs = startMs,
            endMs = endMs.coerceAtLeast(startMs + 100L),
            shapeKind = shapeKind,
            width = layerW,
            height = layerH,
            cornerRadius = cornerRadius,
            fillColor = fillColor,
            strokeColor = strokeColor,
            strokeWidth = strokeWidth,
            text = textContent.ifBlank { "Text" },
            fontSize = fontSize,
            imageBase64 = imageBase64,
            posKeyframes = posKfs.sortedBy { it.timeMs },
            scaleKeyframes = scaleKfs.sortedBy { it.timeMs },
            rotationKeyframes = rotKfs.sortedBy { it.timeMs },
            opacityKeyframes = opKfs.sortedBy { it.timeMs },
            effects = effects
        )
    }

    private fun parseTransformChildren(
        el: Element,
        posKfs: MutableList<KeyframeVec2>,
        scaleKfs: MutableList<KeyframeVec2>,
        rotKfs: MutableList<Keyframe>,
        opKfs: MutableList<Keyframe>,
        canvasW: Int,
        canvasH: Int
    ) {
        val nodes = el.childNodes
        for (i in 0 until nodes.length) {
            val n = nodes.item(i)
            if (n.nodeType != Node.ELEMENT_NODE) continue
            val c = n as Element
            when (c.tagName.lowercase()) {
                "location" -> parseVec2Container(c, posKfs, canvasW / 2f, canvasH / 2f)
                "scale" -> parseVec2Container(c, scaleKfs, 1f, 1f)
                "rotation" -> parseScalarContainer(c, rotKfs, 0f)
                "opacity" -> parseScalarContainer(c, opKfs, 1f)
                "property" -> parsePropertyElement(c, posKfs, scaleKfs, rotKfs, opKfs, canvasW, canvasH)
            }
        }
    }

    private fun parsePropertyElement(
        el: Element,
        posKfs: MutableList<KeyframeVec2>,
        scaleKfs: MutableList<KeyframeVec2>,
        rotKfs: MutableList<Keyframe>,
        opKfs: MutableList<Keyframe>,
        canvasW: Int,
        canvasH: Int
    ) {
        when (el.getAttribute("name").lowercase()) {
            "location", "pos", "position" -> parseVec2Container(el, posKfs, canvasW / 2f, canvasH / 2f)
            "scale" -> parseVec2Container(el, scaleKfs, 1f, 1f)
            "rotation", "rot" -> parseScalarContainer(el, rotKfs, 0f)
            "opacity", "alpha" -> parseScalarContainer(el, opKfs, 1f)
        }
    }

    private fun parseVec2Container(
        el: Element,
        out: MutableList<KeyframeVec2>,
        defX: Float,
        defY: Float
    ) {
        val staticVal = el.getAttribute("value")
        if (staticVal.isNotBlank()) {
            val (x, y) = parseVec2(staticVal, defX, defY)
            out.add(KeyframeVec2(0L, x, y))
        }
        val nodes = el.childNodes
        for (i in 0 until nodes.length) {
            val n = nodes.item(i)
            if (n.nodeType != Node.ELEMENT_NODE) continue
            val kf = n as Element
            if (kf.tagName.lowercase() in setOf("kf", "keyframe")) {
                val t = kf.getAttribute("t").toLongOrNull()
                    ?: kf.getAttribute("time").toLongOrNull()
                    ?: 0L
                val v = kf.getAttribute("v").ifBlank { kf.getAttribute("value") }
                val (x, y) = parseVec2(v, defX, defY)
                val easing = EasingCurve.parse(kf.getAttribute("e").ifBlank { kf.getAttribute("easing") })
                out.add(KeyframeVec2(t, x, y, easing))
            }
        }
    }

    private fun parseScalarContainer(
        el: Element,
        out: MutableList<Keyframe>,
        defVal: Float
    ) {
        val staticVal = el.getAttribute("value")
        if (staticVal.isNotBlank()) {
            out.add(Keyframe(0L, staticVal.toFloatOrNull() ?: defVal))
        }
        val nodes = el.childNodes
        for (i in 0 until nodes.length) {
            val n = nodes.item(i)
            if (n.nodeType != Node.ELEMENT_NODE) continue
            val kf = n as Element
            if (kf.tagName.lowercase() in setOf("kf", "keyframe")) {
                val t = kf.getAttribute("t").toLongOrNull()
                    ?: kf.getAttribute("time").toLongOrNull()
                    ?: 0L
                val v = kf.getAttribute("v").ifBlank { kf.getAttribute("value") }.toFloatOrNull() ?: defVal
                val easing = EasingCurve.parse(kf.getAttribute("e").ifBlank { kf.getAttribute("easing") })
                out.add(Keyframe(t, v, easing))
            }
        }
    }

    private fun parseEffectElement(el: Element): LayerEffect? {
        val id = el.getAttribute("id").ifBlank { el.getAttribute("type") }.lowercase()
        val type = when {
            "blur" in id -> EffectType.BLUR
            "shadow" in id -> EffectType.DROP_SHADOW
            "oscillate" in id -> EffectType.OSCILLATE
            "swing" in id -> EffectType.SWING
            "pulse" in id -> EffectType.PULSE
            "hue" in id -> EffectType.HUE_SHIFT
            "tile" in id -> EffectType.MOTION_TILE
            else -> return null
        }
        val intensity = el.getAttribute("intensity").toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.5f
        val freq = el.getAttribute("frequency").toFloatOrNull()?.coerceIn(0.2f, 10f) ?: 2f
        return LayerEffect(type = type, intensity = intensity, frequency = freq, enabled = true)
    }

    private fun parseVec2(raw: String, defX: Float, defY: Float): Pair<Float, Float> {
        val parts = raw.split(",").mapNotNull { it.trim().toFloatOrNull() }
        return if (parts.size >= 2) parts[0] to parts[1] else defX to defY
    }

    fun parseColor(raw: String?, fallback: Int): Int {
        if (raw.isNullOrBlank()) return fallback
        val clean = raw.trim().removePrefix("#")
        return try {
            when (clean.length) {
                6 -> (0xFF000000L or clean.toLong(16)).toInt()
                8 -> clean.toLong(16).toInt()
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }
}

object AlightXmlExporter {

    fun exportToXml(project: MotionProject): ByteArray {
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="utf-8"?>""")
        sb.appendLine(
            """<scene title="${escapeXml(project.title)}" width="${project.width}" height="${project.height}" fps="${project.fps}" totalTime="${project.safeDurationMs}" bgcolor="${colorToHex(project.backgroundColor)}">"""
        )

        for (layer in project.layers) {
            val tag = when (layer.type) {
                LayerType.SHAPE -> "shape"
                LayerType.TEXT -> "text"
                LayerType.IMAGE -> "image"
                LayerType.NULL -> "nullobj"
            }
            val parentAttr = layer.parentId?.let { """ parent="${escapeXml(it)}"""" } ?: ""
            val shapeAttr = if (layer.type == LayerType.SHAPE) """ s="${layer.shapeKind.name.lowercase()}"""" else ""
            val textAttr = if (layer.type == LayerType.TEXT) """ text="${escapeXml(layer.text)}" size="${layer.fontSize}"""" else ""
            val imgAttr = if (layer.type == LayerType.IMAGE && !layer.imageBase64.isNullOrBlank()) {
                """ srcBase64="${layer.imageBase64}""""
            } else ""

            sb.appendLine(
                """  <$tag id="${escapeXml(layer.id)}"$parentAttr label="${escapeXml(layer.name)}" startTime="${layer.startMs}" endTime="${layer.endMs}" width="${layer.width}" height="${layer.height}" cornerRadius="${layer.cornerRadius}" fillColor="${colorToHex(layer.fillColor)}" strokeColor="${colorToHex(layer.strokeColor)}" strokeWidth="${layer.strokeWidth}"$shapeAttr$textAttr$imgAttr>"""
            )
            sb.appendLine("    <transform>")
            sb.appendLine("      <location>")
            for (kf in layer.posKeyframes) {
                sb.appendLine("""        <kf t="${kf.timeMs}" v="${kf.x},${kf.y}" e="${kf.easing.toXmlString()}" />""")
            }
            sb.appendLine("      </location>")
            sb.appendLine("      <scale>")
            for (kf in layer.scaleKeyframes) {
                sb.appendLine("""        <kf t="${kf.timeMs}" v="${kf.x},${kf.y}" e="${kf.easing.toXmlString()}" />""")
            }
            sb.appendLine("      </scale>")
            sb.appendLine("      <rotation>")
            for (kf in layer.rotationKeyframes) {
                sb.appendLine("""        <kf t="${kf.timeMs}" v="${kf.value}" e="${kf.easing.toXmlString()}" />""")
            }
            sb.appendLine("      </rotation>")
            sb.appendLine("      <opacity>")
            for (kf in layer.opacityKeyframes) {
                sb.appendLine("""        <kf t="${kf.timeMs}" v="${kf.value}" e="${kf.easing.toXmlString()}" />""")
            }
            sb.appendLine("      </opacity>")
            sb.appendLine("    </transform>")
            for (eff in layer.effects) {
                if (!eff.enabled) continue
                sb.appendLine(
                    """    <effect id="${eff.type.name.lowercase()}" intensity="${eff.intensity}" frequency="${eff.frequency}" />"""
                )
            }
            sb.appendLine("  </$tag>")
        }
        sb.appendLine("</scene>")
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    private fun colorToHex(color: Int): String = String.format("#%08X", color)

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
