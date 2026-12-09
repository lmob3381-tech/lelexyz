package com.lelexyz.motion.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lelexyz.motion.engine.MotionRenderer
import com.lelexyz.motion.model.EffectType
import com.lelexyz.motion.model.LayerType
import com.lelexyz.motion.model.ShapeKind
import com.lelexyz.motion.ui.theme.AccentMint
import com.lelexyz.motion.ui.theme.AccentViolet
import com.lelexyz.motion.ui.theme.BgDark
import com.lelexyz.motion.ui.theme.DangerRed
import com.lelexyz.motion.ui.theme.SurfaceDark
import com.lelexyz.motion.ui.theme.SurfaceElevated
import com.lelexyz.motion.ui.theme.TextMuted
import com.lelexyz.motion.ui.viewmodel.EditorUiState

@Composable
fun EditorScreen(
    state: EditorUiState,
    onBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onSelectLayer: (String) -> Unit,
    onAddShape: (ShapeKind) -> Unit,
    onAddText: () -> Unit,
    onAddImage: () -> Unit,
    onDeleteLayer: () -> Unit,
    onUpdateText: (String) -> Unit,
    onAddKeyframe: (dx: Float, dy: Float, scaleDelta: Float, rotDelta: Float) -> Unit,
    onToggleEffect: (EffectType) -> Unit,
    onExportMp4: (Int, Int) -> Unit,
    onExportXml: () -> Unit
) {
    val project = state.activeProject ?: return
    val selectedLayer = project.layers.firstOrNull { it.id == state.selectedLayerId }
    var showExportDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
    ) {
        // Top Studio Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceDark)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                }
                Column {
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${project.width}×${project.height} • ${project.fps}fps",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
            Button(
                onClick = { showExportDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = AccentMint),
                modifier = Modifier.height(36.dp)
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Ekspor", fontWeight = FontWeight.Bold)
            }
        }

        // Viewport Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.46f)
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            val ratio = (project.width.toFloat() / project.height.toFloat()).coerceIn(0.4f, 2.2f)
            Canvas(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(ratio)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, SurfaceElevated, RoundedCornerShape(12.dp))
            ) {
                drawIntoCanvas { canvas ->
                    MotionRenderer.renderFrame(
                        canvas = canvas.nativeCanvas,
                        project = project,
                        timeMs = state.currentTimeMs,
                        targetWidth = size.width.toInt().coerceAtLeast(1),
                        targetHeight = size.height.toInt().coerceAtLeast(1)
                    )
                }
            }
        }

        // Transport & Scrubber
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceDark)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onTogglePlay, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = AccentMint
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${formatTime(state.currentTimeMs)} / ${formatTime(project.safeDurationMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = { onAddShape(ShapeKind.ROUNDED_RECT) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Add, contentDescription = "Tambah Shape", tint = AccentMint)
                    }
                    IconButton(onClick = onAddText, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.TextFields, contentDescription = "Tambah Teks", tint = AccentViolet)
                    }
                    IconButton(onClick = onAddImage, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Image, contentDescription = "Tambah Gambar")
                    }
                    if (selectedLayer != null) {
                        IconButton(onClick = onDeleteLayer, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus Layer", tint = DangerRed)
                        }
                    }
                }
            }

            Slider(
                value = state.currentTimeMs.toFloat(),
                onValueChange = { onSeek(it.toLong()) },
                valueRange = 0f..project.safeDurationMs.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = AccentMint,
                    activeTrackColor = AccentMint
                ),
                modifier = Modifier.height(28.dp)
            )
        }

        // Layers Strip + Inspector
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.54f)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Layer (${project.layers.size})",
                style = MaterialTheme.typography.labelLarge,
                color = TextMuted
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                project.layers.forEach { layer ->
                    val isSelected = layer.id == state.selectedLayerId
                    Surface(
                        color = if (isSelected) AccentViolet.copy(alpha = 0.25f) else SurfaceDark,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) AccentViolet else SurfaceElevated,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectLayer(layer.id) }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = layer.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = layer.type.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentMint
                            )
                        }
                    }
                }
            }

            if (selectedLayer != null) {
                if (selectedLayer.type == LayerType.TEXT) {
                    OutlinedTextField(
                        value = selectedLayer.text,
                        onValueChange = onUpdateText,
                        label = { Text("Isi Teks") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = "Tambah Keyframe di ${state.currentTimeMs}ms",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextMuted
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = { onAddKeyframe(0f, -90f, 0f, 0f) }) {
                        Text("Geser Atas")
                    }
                    OutlinedButton(onClick = { onAddKeyframe(0f, 90f, 0f, 0f) }) {
                        Text("Geser Bawah")
                    }
                    OutlinedButton(onClick = { onAddKeyframe(0f, 0f, 0.2f, 0f) }) {
                        Text("Zoom +20%")
                    }
                    OutlinedButton(onClick = { onAddKeyframe(0f, 0f, 0f, 90f) }) {
                        Text("Putar 90°")
                    }
                }

                Text(
                    text = "Efek Ringan",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextMuted
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EffectType.entries.forEach { effectType ->
                        val active = selectedLayer.effects.any { it.type == effectType && it.enabled }
                        FilterChip(
                            selected = active,
                            onClick = { onToggleEffect(effectType) },
                            label = { Text(effectType.label) }
                        )
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = SurfaceDark,
            title = { Text("Ekspor Proyek", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Pilih format ekspor. Video MP4 dirender menggunakan hardware MediaCodec (ringan tanpa FFmpeg).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                    Button(
                        onClick = {
                            showExportDialog = false
                            onExportMp4(720, 1280)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentMint)
                    ) {
                        Text("Ekspor MP4 (720p Cepat)", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            showExportDialog = false
                            onExportMp4(project.width, project.height)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Ekspor MP4 (${project.width}×${project.height})")
                    }
                    OutlinedButton(
                        onClick = {
                            showExportDialog = false
                            onExportXml()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Ekspor Preset XML (Maks 5 MB)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }

    if (state.isExportingVideo) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = SurfaceDark,
            title = { Text("Merender MP4...", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LinearProgressIndicator(
                        progress = { state.exportProgress },
                        color = AccentMint,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "${(state.exportProgress * 100).toInt()}% selesai",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            },
            confirmButton = {}
        )
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    val centi = (ms % 1000) / 10
    return String.format("%02d:%02d.%02d", min, sec, centi)
}
