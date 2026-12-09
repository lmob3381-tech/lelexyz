package com.lelexyz.motion.export

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import com.lelexyz.motion.engine.MotionRenderer
import com.lelexyz.motion.model.MotionProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

data class ExportResult(
    val success: Boolean,
    val message: String,
    val outputPath: String? = null
)

object VideoExporter {

    suspend fun exportToMp4(
        context: Context,
        project: MotionProject,
        exportWidth: Int = 720,
        exportHeight: Int = 1280,
        onProgress: (Float) -> Unit
    ): ExportResult = withContext(Dispatchers.Default) {
        val safeW = (exportWidth / 16) * 16
        val safeH = (exportHeight / 16) * 16
        val fps = project.fps.coerceIn(15, 60)
        val totalFrames = ((project.safeDurationMs / 1000.0) * fps).toInt().coerceAtLeast(1)
        val fileName = "${project.title.replace(Regex("[^A-Za-z0-9_-]"), "_")}_${System.currentTimeMillis()}.mp4"
        val tempFile = File(context.cacheDir, fileName)

        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: Surface? = null
        var muxerStarted = false
        var trackIndex = -1

        try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, safeW, safeH).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
                setInteger(MediaFormat.KEY_BIT_RATE, 4_500_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                inputSurface = createInputSurface()
                start()
            }

            muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val bufferInfo = MediaCodec.BufferInfo()

            for (frameIdx in 0 until totalFrames) {
                coroutineContext.ensureActive()
                val timeMs = (frameIdx * 1000L) / fps
                val surface = inputSurface ?: break
                val canvas = surface.lockHardwareCanvas()
                try {
                    MotionRenderer.renderFrame(canvas, project, timeMs, safeW, safeH)
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }

                drainEncoder(encoder, muxer, bufferInfo, false) { idx ->
                    trackIndex = idx
                    muxerStarted = true
                }
                onProgress((frameIdx + 1).toFloat() / totalFrames.toFloat())
            }

            encoder.signalEndOfInputStream()
            drainEncoder(encoder, muxer, bufferInfo, true) { idx ->
                trackIndex = idx
                muxerStarted = true
            }

            val savedPath = saveToMovies(context, tempFile, fileName)
            ExportResult(
                success = true,
                message = "Video berhasil diekspor ($safeW×$safeH @ ${fps}fps)",
                outputPath = savedPath
            )
        } catch (e: Exception) {
            ExportResult(
                success = false,
                message = "Gagal ekspor MP4: ${e.message ?: "kesalahan encoder"}"
            )
        } finally {
            try {
                encoder?.stop()
                encoder?.release()
            } catch (_: Exception) {
            }
            try {
                inputSurface?.release()
            } catch (_: Exception) {
            }
            try {
                if (muxerStarted) muxer?.stop()
                muxer?.release()
            } catch (_: Exception) {
            }
            tempFile.delete()
        }
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        onTrackAdded: (Int) -> Unit
    ) {
        val timeoutUs = 10_000L
        var trackAdded = false
        while (true) {
            val status = encoder.dequeueOutputBuffer(bufferInfo, timeoutUs)
            if (status == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!endOfStream) break
            } else if (status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val newFormat = encoder.outputFormat
                val trackIdx = muxer.addTrack(newFormat)
                muxer.start()
                trackAdded = true
                onTrackAdded(trackIdx)
            } else if (status >= 0) {
                val encodedData = encoder.getOutputBuffer(status)
                if (encodedData != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0) {
                    encodedData.position(bufferInfo.offset)
                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                    if (trackAdded || true) {
                        muxer.writeSampleData(0, encodedData, bufferInfo)
                    }
                }
                encoder.releaseOutputBuffer(status, false)
                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    break
                }
            }
        }
    }

    private fun saveToMovies(context: Context, sourceFile: File, fileName: String): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/LeleMotion")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { it.copyTo(out) }
                }
                "Movies/LeleMotion/$fileName"
            } else {
                sourceFile.absolutePath
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "LeleMotion")
            dir.mkdirs()
            val outFile = File(dir, fileName)
            sourceFile.copyTo(outFile, overwrite = true)
            outFile.absolutePath
        }
    }
}
