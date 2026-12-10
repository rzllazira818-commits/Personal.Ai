package com.example.data.json

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.view.Surface
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Generates a playable 3:4 H.264 MP4 short video clip from an AI-generated scene frame
 * with smooth cinematic Ken Burns zoom, subtle camera sway, and warm studio vignette.
 */
object VideoClipGenerator {
    private const val WIDTH = 480
    private const val HEIGHT = 640
    private const val FPS = 24
    private const val DURATION_SECONDS = 4
    private const val TOTAL_FRAMES = FPS * DURATION_SECONDS
    private const val BIT_RATE = 1_400_000
    private const val I_FRAME_INTERVAL = 1
    private const val TIMEOUT_US = 10_000L

    suspend fun createMp4FromImageFile(
        sourceImagePath: String,
        outputVideoFile: File,
        characterName: String
    ): Result<String> = withContext(Dispatchers.Default) {
        val rawBitmap = BitmapFactory.decodeFile(sourceImagePath)
            ?: return@withContext Result.failure(IllegalStateException("Gagal membaca frame gambar video."))

        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: Surface? = null
        var muxerStarted = false

        try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, WIDTH, HEIGHT).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
                setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
                setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, I_FRAME_INTERVAL)
            }

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = encoder.createInputSurface()
            encoder.start()

            muxer = MediaMuxer(outputVideoFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            val bufferInfo = MediaCodec.BufferInfo()

            val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(145, 9, 13, 22)
            }
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(244, 114, 182)
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 20f
                isFakeBoldText = true
            }
            val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 28f
                color = Color.argb(95, 5, 8, 17)
            }

            val baseScale = maxOf(
                WIDTH.toFloat() / rawBitmap.width.toFloat(),
                HEIGHT.toFloat() / rawBitmap.height.toFloat()
            )
            val matrix = Matrix()

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    encoder.signalEndOfInputStream()
                }
                while (true) {
                    val outputIndex = encoder.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                    if (outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!endOfStream) break
                    } else if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (muxerStarted) continue
                        val newFormat = encoder.outputFormat
                        trackIndex = muxer.addTrack(newFormat)
                        muxer.start()
                        muxerStarted = true
                    } else if (outputIndex >= 0) {
                        val encodedData = encoder.getOutputBuffer(outputIndex)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            bufferInfo.size = 0
                        }
                        if (bufferInfo.size > 0 && muxerStarted && encodedData != null) {
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(outputIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            break
                        }
                    }
                }
            }

            for (frameIndex in 0 until TOTAL_FRAMES) {
                val progress = frameIndex.toFloat() / (TOTAL_FRAMES - 1).coerceAtLeast(1)
                val eased = (0.5f - 0.5f * cos(progress * PI)).toFloat()

                val zoom = 1.0f + 0.14f * eased
                val swayX = sin(progress * 2f * PI).toFloat() * 10f
                val panY = -12f * eased

                val canvas: Canvas = inputSurface.lockCanvas(null)
                try {
                    canvas.drawColor(Color.BLACK)

                    matrix.reset()
                    val scale = baseScale * zoom
                    val scaledW = rawBitmap.width * scale
                    val scaledH = rawBitmap.height * scale
                    val dx = (WIDTH - scaledW) / 2f + swayX
                    val dy = (HEIGHT - scaledH) / 2f + panY
                    matrix.postScale(scale, scale)
                    matrix.postTranslate(dx, dy)
                    canvas.drawBitmap(rawBitmap, matrix, imagePaint)

                    // Subtle dark frame edge
                    canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), vignettePaint)

                    // Compact live camera watermark pill at top-left
                    val pillRect = RectF(18f, 18f, 226f, 54f)
                    canvas.drawRoundRect(pillRect, 18f, 18f, badgePaint)
                    if ((frameIndex / 8) % 2 == 0) {
                        canvas.drawCircle(36f, 36f, 5f, dotPaint)
                    }
                    canvas.drawText(
                        characterName.take(14).ifBlank { "VelvetCam" },
                        50f,
                        43f,
                        textPaint
                    )
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drainEncoder(endOfStream = false)
            }

            drainEncoder(endOfStream = true)
            Result.success(outputVideoFile.absolutePath)
        } catch (t: Throwable) {
            runCatching { outputVideoFile.delete() }
            Result.failure(
                IllegalStateException(
                    "Gagal merender video pendek MP4: ${t.localizedMessage ?: "codec error"}",
                    t
                )
            )
        } finally {
            runCatching { rawBitmap.recycle() }
            runCatching { inputSurface?.release() }
            runCatching {
                encoder?.stop()
                encoder?.release()
            }
            runCatching {
                if (muxerStarted) muxer?.stop()
                muxer?.release()
            }
        }
    }
}
