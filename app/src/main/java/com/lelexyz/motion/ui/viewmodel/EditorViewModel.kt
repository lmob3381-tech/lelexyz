package com.lelexyz.motion.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lelexyz.motion.export.VideoExporter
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
import com.lelexyz.motion.xml.AlightXmlExporter
import com.lelexyz.motion.xml.AlightXmlParser
import com.lelexyz.motion.xml.SamplePresets
import com.lelexyz.motion.xml.XmlImportResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

data class EditorUiState(
    val activeProject: MotionProject? = null,
    val selectedLayerId: String? = null,
    val currentTimeMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isExportingVideo: Boolean = false,
    val exportProgress: Float = 0f,
    val statusBanner: String? = null
)

class EditorViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var playJob: Job? = null

    fun createNewProject(title: String = "Proyek Baru", width: Int = 1080, height: Int = 1920) {
        val defaultLayer = MotionLayer(
            id = "shape_1",
            name = "Kotak Utama",
            type = LayerType.SHAPE,
            shapeKind = ShapeKind.ROUNDED_RECT,
            width = 420f,
            height = 420f,
            fillColor = 0xFF00E5A3.toInt(),
            posKeyframes = listOf(
                KeyframeVec2(0L, width / 2f, height / 2f),
                KeyframeVec2(2000L, width / 2f, height / 2f - 120f, EasingCurve.SmoothPop)
            ),
            scaleKeyframes = listOf(
                KeyframeVec2(0L, 0.85f, 0.85f),
                KeyframeVec2(2000L, 1.1f, 1.1f, EasingCurve.EaseOut)
            )
        )
        val project = MotionProject(
            id = "proj_${System.currentTimeMillis()}",
            title = title,
            width = width,
            height = height,
            fps = 30,
            durationMs = 5000L,
            layers = listOf(defaultLayer)
        )
        openProject(project, "Proyek baru dibuat (${width}×${height})")
    }

    fun openSamplePreset(index: Int) {
        val sample = SamplePresets.all.getOrNull(index) ?: return
        val bytes = sample.xml.toByteArray(Charsets.UTF_8)
        when (val res = AlightXmlParser.parseBytes(bytes, sample.title)) {
            is XmlImportResult.Success -> openProject(
                res.project,
                "Preset '${sample.title}' dimuat (${PresetLimits.formatSize(res.byteSize)})"
            )
            is XmlImportResult.Error -> setStatus(res.message)
        }
    }

    fun importXmlFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(chunk)
                        if (read <= 0) break
                        total += read
                        if (total > PresetLimits.MAX_PRESET_BYTES) {
                            setStatus("Ditolak: Ukuran file XML melebihi batas maksimal 5 MB.")
                            return@launch
                        }
                        buffer.write(chunk, 0, read)
                    }
                    buffer.toByteArray()
                } ?: run {
                    setStatus("Gagal membuka file XML.")
                    return@launch
                }

                when (val res = AlightXmlParser.parseBytes(bytes)) {
                    is XmlImportResult.Success -> openProject(
                        res.project,
                        "XML berhasil diimpor (${PresetLimits.formatSize(res.byteSize)} / 5 MB)"
                    )
                    is XmlImportResult.Error -> setStatus(res.message)
                }
            } catch (e: Exception) {
                setStatus("Error membaca XML: ${e.message}")
            }
        }
    }

    fun exportXmlToUri(context: Context, uri: Uri) {
        val project = _uiState.value.activeProject ?: return
        val bytes = AlightXmlExporter.exportToXml(project)
        if (bytes.size > PresetLimits.MAX_PRESET_BYTES) {
            setStatus("Ukuran XML (${PresetLimits.formatSize(bytes.size.toLong())}) melebihi batas preset 5 MB.")
            return
        }
        try {
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            setStatus("Preset XML diekspor (${PresetLimits.formatSize(bytes.size.toLong())})")
        } catch (e: Exception) {
            setStatus("Gagal menyimpan XML: ${e.message}")
        }
    }

    fun addImageLayerFromUri(context: Context, uri: Uri) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            try {
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@launch
                val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return@launch
                val maxSide = 720
                val ratio = minOf(maxSide.toFloat() / bmp.width, maxSide.toFloat() / bmp.height, 1f)
                val scaled = if (ratio < 1f) {
                    Bitmap.createScaledBitmap(bmp, (bmp.width * ratio).toInt(), (bmp.height * ratio).toInt(), true)
                } else bmp

                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
                val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)

                val newLayer = MotionLayer(
                    id = "img_${System.currentTimeMillis()}",
                    name = "Gambar ${project.layers.size + 1}",
                    type = LayerType.IMAGE,
                    endMs = project.safeDurationMs,
                    width = scaled.width.toFloat(),
                    height = scaled.height.toFloat(),
                    imageBase64 = b64,
                    posKeyframes = listOf(KeyframeVec2(0L, project.width / 2f, project.height / 2f))
                )

                val updated = project.copy(layers = project.layers + newLayer)
                val xmlSize = AlightXmlExporter.exportToXml(updated).size.toLong()
                if (xmlSize > PresetLimits.MAX_PRESET_BYTES) {
                    setStatus("Gambar terlalu besar untuk batas preset 5 MB (${PresetLimits.formatSize(xmlSize)}).")
                    return@launch
                }
                _uiState.value = _uiState.value.copy(
                    activeProject = updated,
                    selectedLayerId = newLayer.id,
                    statusBanner = "Gambar ditambahkan (total preset ${PresetLimits.formatSize(xmlSize)})"
                )
            } catch (e: Exception) {
                setStatus("Gagal memuat gambar: ${e.message}")
            }
        }
    }

    fun addShapeLayer(kind: ShapeKind = ShapeKind.ROUNDED_RECT) {
        val project = _uiState.value.activeProject ?: return
        val newLayer = MotionLayer(
            id = "shape_${System.currentTimeMillis()}",
            name = "${kind.name.lowercase().replaceFirstChar { it.uppercase() }} ${project.layers.size + 1}",
            type = LayerType.SHAPE,
            endMs = project.safeDurationMs,
            shapeKind = kind,
            fillColor = 0xFF6C5CE7.toInt(),
            posKeyframes = listOf(KeyframeVec2(0L, project.width / 2f, project.height / 2f))
        )
        _uiState.value = _uiState.value.copy(
            activeProject = project.copy(layers = project.layers + newLayer),
            selectedLayerId = newLayer.id
        )
    }

    fun addTextLayer(text: String = "LeleMotion") {
        val project = _uiState.value.activeProject ?: return
        val newLayer = MotionLayer(
            id = "text_${System.currentTimeMillis()}",
            name = "Teks ${project.layers.size + 1}",
            type = LayerType.TEXT,
            endMs = project.safeDurationMs,
            fillColor = 0xFFFFFFFF.toInt(),
            text = text,
            fontSize = 84f,
            posKeyframes = listOf(KeyframeVec2(0L, project.width / 2f, project.height / 2f))
        )
        _uiState.value = _uiState.value.copy(
            activeProject = project.copy(layers = project.layers + newLayer),
            selectedLayerId = newLayer.id
        )
    }

    fun deleteSelectedLayer() {
        val project = _uiState.value.activeProject ?: return
        val selId = _uiState.value.selectedLayerId ?: return
        val remaining = project.layers.filterNot { it.id == selId }
        _uiState.value = _uiState.value.copy(
            activeProject = project.copy(layers = remaining),
            selectedLayerId = remaining.lastOrNull()?.id
        )
    }

    fun selectLayer(id: String) {
        _uiState.value = _uiState.value.copy(selectedLayerId = id)
    }

    fun updateSelectedLayer(transform: (MotionLayer) -> MotionLayer) {
        val project = _uiState.value.activeProject ?: return
        val selId = _uiState.value.selectedLayerId ?: return
        val updatedLayers = project.layers.map { if (it.id == selId) transform(it) else it }
        _uiState.value = _uiState.value.copy(activeProject = project.copy(layers = updatedLayers))
    }

    fun addKeyframeAtPlayhead(
        dx: Float = 0f,
        dy: Float = 0f,
        scaleDelta: Float = 0f,
        rotDelta: Float = 0f,
        easing: EasingCurve = EasingCurve.EaseOut
    ) {
        val t = _uiState.value.currentTimeMs
        updateSelectedLayer { layer ->
            val lastPos = layer.posKeyframes.lastOrNull() ?: KeyframeVec2(0L, 540f, 960f)
            val lastScale = layer.scaleKeyframes.lastOrNull() ?: KeyframeVec2(0L, 1f, 1f)
            val lastRot = layer.rotationKeyframes.lastOrNull() ?: Keyframe(0L, 0f)

            val newPos = (layer.posKeyframes.filterNot { it.timeMs == t } +
                KeyframeVec2(t, lastPos.x + dx, lastPos.y + dy, easing)).sortedBy { it.timeMs }
            val newScale = (layer.scaleKeyframes.filterNot { it.timeMs == t } +
                KeyframeVec2(t, (lastScale.x + scaleDelta).coerceAtLeast(0.1f), (lastScale.y + scaleDelta).coerceAtLeast(0.1f), easing)).sortedBy { it.timeMs }
            val newRot = (layer.rotationKeyframes.filterNot { it.timeMs == t } +
                Keyframe(t, lastRot.value + rotDelta, easing)).sortedBy { it.timeMs }

            layer.copy(
                posKeyframes = newPos,
                scaleKeyframes = newScale,
                rotationKeyframes = newRot
            )
        }
        setStatus("Keyframe ditambahkan di ${t}ms")
    }

    fun toggleEffect(effectType: EffectType) {
        updateSelectedLayer { layer ->
            val exists = layer.effects.any { it.type == effectType }
            val nextEffects = if (exists) {
                layer.effects.filterNot { it.type == effectType }
            } else {
                layer.effects + LayerEffect(type = effectType, intensity = 0.5f, frequency = 2.0f)
            }
            layer.copy(effects = nextEffects)
        }
    }

    fun seekTo(timeMs: Long) {
        val maxMs = _uiState.value.activeProject?.safeDurationMs ?: 5000L
        _uiState.value = _uiState.value.copy(currentTimeMs = timeMs.coerceIn(0L, maxMs))
    }

    fun togglePlay() {
        if (_uiState.value.isPlaying) {
            pause()
        } else {
            play()
        }
    }

    fun play() {
        val project = _uiState.value.activeProject ?: return
        playJob?.cancel()
        _uiState.value = _uiState.value.copy(isPlaying = true)
        playJob = viewModelScope.launch {
            val frameDelay = (1000L / project.fps.coerceIn(15, 60)).coerceAtLeast(16L)
            var lastTick = System.currentTimeMillis()
            while (true) {
                delay(frameDelay)
                val now = System.currentTimeMillis()
                val dt = now - lastTick
                lastTick = now
                val dur = project.safeDurationMs
                val nextTime = (_uiState.value.currentTimeMs + dt) % dur
                _uiState.value = _uiState.value.copy(currentTimeMs = nextTime)
            }
        }
    }

    fun pause() {
        playJob?.cancel()
        playJob = null
        _uiState.value = _uiState.value.copy(isPlaying = false)
    }

    fun closeProject() {
        pause()
        _uiState.value = EditorUiState()
    }

    fun exportVideo(context: Context, width: Int = 720, height: Int = 1280) {
        val project = _uiState.value.activeProject ?: return
        pause()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isExportingVideo = true, exportProgress = 0f)
            val result = VideoExporter.exportToMp4(context, project, width, height) { p ->
                _uiState.value = _uiState.value.copy(exportProgress = p)
            }
            _uiState.value = _uiState.value.copy(
                isExportingVideo = false,
                exportProgress = 0f,
                statusBanner = if (result.success) {
                    "${result.message} → ${result.outputPath}"
                } else {
                    result.message
                }
            )
        }
    }

    fun clearStatus() {
        _uiState.value = _uiState.value.copy(statusBanner = null)
    }

    private fun openProject(project: MotionProject, banner: String) {
        pause()
        _uiState.value = EditorUiState(
            activeProject = project,
            selectedLayerId = project.layers.firstOrNull()?.id,
            currentTimeMs = 0L,
            isPlaying = false,
            statusBanner = banner
        )
    }

    private fun setStatus(msg: String) {
        _uiState.value = _uiState.value.copy(statusBanner = msg)
    }
}
