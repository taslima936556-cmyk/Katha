package com.example.video

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.model.CharacterEmotion
import com.example.model.DialogueScene
import com.example.model.StageEnvironment
import com.example.model.VideoCharacter
import com.example.model.VideoProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val VIDEO_WIDTH = 1280
private const val VIDEO_HEIGHT = 720
private const val FPS = 20
private const val BIT_RATE = 2_400_000

/**
 * Renders the animated 3D-perspective storyboard into a real H.264 MP4 video saved to Movies/Katha3D.
 * Zero broad storage permissions needed on Android 10+.
 */
object Mp4VideoExporter {

    suspend fun exportProjectToGallery(
        context: Context,
        project: VideoProject,
        onProgress: (Float) -> Unit
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = project.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "katha3d" }
            val tempFile = File(context.cacheDir, "${safeName}_${System.currentTimeMillis()}.mp4")
            try {
                encodeProjectToFile(context, project, tempFile, onProgress)
                val savedUri = saveVideoToMediaStore(context, tempFile, "${safeName}_${System.currentTimeMillis()}.mp4")
                savedUri
            } finally {
                if (tempFile.exists()) tempFile.delete()
            }
        }
    }

    private fun encodeProjectToFile(
        context: Context,
        project: VideoProject,
        outputFile: File,
        onProgress: (Float) -> Unit
    ) {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, VIDEO_WIDTH, VIDEO_HEIGHT).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = encoder.createInputSurface()
        encoder.start()

        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false
        val bufferInfo = MediaCodec.BufferInfo()

        val stageBitmaps = mutableMapOf<StageEnvironment, Bitmap>()
        project.scenes.map { it.stage }.distinct().forEach { env ->
            BitmapFactory.decodeResource(context.resources, env.backdropRes)?.let { raw ->
                stageBitmaps[env] = Bitmap.createScaledBitmap(raw, VIDEO_WIDTH + 160, VIDEO_HEIGHT + 90, true)
                if (raw != stageBitmaps[env]) raw.recycle()
            }
        }

        val totalFrames = project.scenes.sumOf { (it.durationSec.coerceIn(2.0f, 8.0f) * FPS).toInt() }.coerceAtLeast(1)
        var frameIdx = 0

        try {
            for (scene in project.scenes) {
                val sceneFrames = (scene.durationSec.coerceIn(2.0f, 8.0f) * FPS).toInt().coerceAtLeast(FPS)
                val backdrop = stageBitmaps[scene.stage]
                val speaker = project.characters.firstOrNull { it.id == scene.speakerId }
                    ?: project.characters.firstOrNull()

                for (f in 0 until sceneFrames) {
                    val t = f.toFloat() / sceneFrames.toFloat()
                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        drawExportFrame(
                            canvas = canvas,
                            backdrop = backdrop,
                            project = project,
                            scene = scene,
                            speaker = speaker,
                            sceneProgress = t,
                            globalFrame = frameIdx
                        )
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }
                    drainEncoder(encoder, muxer, bufferInfo, endOfStream = false,
                        onFormat = { newFormat ->
                            if (!muxerStarted) {
                                trackIndex = muxer.addTrack(newFormat)
                                muxer.start()
                                muxerStarted = true
                            }
                        },
                        trackIndexProvider = { trackIndex },
                        isMuxerStarted = { muxerStarted }
                    )
                    frameIdx++
                    if (frameIdx % 4 == 0 || frameIdx == totalFrames) {
                        onProgress((frameIdx.toFloat() / totalFrames.toFloat()).coerceIn(0f, 0.99f))
                    }
                }
            }

            encoder.signalEndOfInputStream()
            drainEncoder(encoder, muxer, bufferInfo, endOfStream = true,
                onFormat = { newFormat ->
                    if (!muxerStarted) {
                        trackIndex = muxer.addTrack(newFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                },
                trackIndexProvider = { trackIndex },
                isMuxerStarted = { muxerStarted }
            )
            onProgress(1f)
        } finally {
            stageBitmaps.values.forEach { if (!it.isRecycled) it.recycle() }
            try { encoder.stop() } catch (_: Exception) {}
            try { encoder.release() } catch (_: Exception) {}
            try { inputSurface.release() } catch (_: Exception) {}
            if (muxerStarted) {
                try { muxer.stop() } catch (_: Exception) {}
            }
            try { muxer.release() } catch (_: Exception) {}
        }
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        onFormat: (MediaFormat) -> Unit,
        trackIndexProvider: () -> Int,
        isMuxerStarted: () -> Boolean
    ) {
        while (true) {
            val status = encoder.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
            when {
                status == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                }
                status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    onFormat(encoder.outputFormat)
                }
                status >= 0 -> {
                    val data = encoder.getOutputBuffer(status)
                    if (data != null && bufferInfo.size > 0 && isMuxerStarted()) {
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            data.position(bufferInfo.offset)
                            data.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndexProvider(), data, bufferInfo)
                        }
                    }
                    encoder.releaseOutputBuffer(status, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
    }

    private fun drawExportFrame(
        canvas: Canvas,
        backdrop: Bitmap?,
        project: VideoProject,
        scene: DialogueScene,
        speaker: VideoCharacter?,
        sceneProgress: Float,
        globalFrame: Int
    ) {
        canvas.drawColor(Color.parseColor("#080B10"))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Subtle animated parallax zoom & pan on backdrop
        if (backdrop != null) {
            val scale = 1.0f + sceneProgress * 0.08f
            val panX = (sceneProgress - 0.5f) * 60f
            val w = VIDEO_WIDTH * scale
            val h = VIDEO_HEIGHT * scale
            val left = (VIDEO_WIDTH - w) / 2f + panX
            val top = (VIDEO_HEIGHT - h) / 2f
            canvas.drawBitmap(backdrop, null, RectF(left, top, left + w, top + h), paint)
        }

        // Atmospheric cinema vignette
        paint.shader = RadialGradient(
            VIDEO_WIDTH / 2f, VIDEO_HEIGHT * 0.42f, VIDEO_WIDTH * 0.7f,
            intArrayOf(Color.TRANSPARENT, Color.argb(185, 8, 11, 16)),
            floatArrayOf(0.35f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, VIDEO_WIDTH.toFloat(), VIDEO_HEIGHT.toFloat(), paint)
        paint.shader = null

        // Emotion tint strip at bottom
        paint.shader = LinearGradient(
            0f, VIDEO_HEIGHT * 0.5f, 0f, VIDEO_HEIGHT.toFloat(),
            intArrayOf(Color.TRANSPARENT, Color.argb(225, 8, 11, 16)),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, VIDEO_HEIGHT * 0.5f, VIDEO_WIDTH.toFloat(), VIDEO_HEIGHT.toFloat(), paint)
        paint.shader = null

        // Draw floating particles
        val accent = scene.emotion.accentHex.toInt()
        paint.color = Color.argb(140, Color.red(accent), Color.green(accent), Color.blue(accent))
        for (i in 0..16) {
            val px = ((i * 97 + globalFrame * 2) % VIDEO_WIDTH).toFloat()
            val py = ((i * 71 - globalFrame * 3 + VIDEO_HEIGHT * 4) % (VIDEO_HEIGHT - 120)).toFloat()
            val r = 2.5f + (i % 4) * 1.4f
            canvas.drawCircle(px, py, r, paint)
        }

        // Draw speaking 3D-shaded stylized character
        if (speaker != null) {
            val bob = sin(globalFrame * 0.25).toFloat() * 7f
            val cx = VIDEO_WIDTH / 2f
            val cy = VIDEO_HEIGHT * 0.48f + bob
            drawCharacterForExport(canvas, cx, cy, speaker, scene.emotion, globalFrame)
        }

        // Header badge
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(175, 16, 22, 33) }
        val headerRect = RectF(44f, 36f, 430f, 92f)
        canvas.drawRoundRect(headerRect, 28f, 28f, badgePaint)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(project.title.take(26), 68f, 72f, titlePaint)

        // Emotion pill
        val emoRect = RectF(VIDEO_WIDTH - 240f, 36f, VIDEO_WIDTH - 44f, 88f)
        badgePaint.color = Color.argb(215, Color.red(accent), Color.green(accent), Color.blue(accent))
        canvas.drawRoundRect(emoRect, 26f, 26f, badgePaint)
        val emoText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#080B10")
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(scene.emotion.label.uppercase(), emoRect.centerX(), emoRect.centerY() + 8f, emoText)

        // Subtitle card
        val subBox = RectF(90f, VIDEO_HEIGHT - 190f, VIDEO_WIDTH - 90f, VIDEO_HEIGHT - 36f)
        badgePaint.color = Color.argb(210, 12, 16, 24)
        canvas.drawRoundRect(subBox, 24f, 24f, badgePaint)

        val speakerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(scene.speakerName.uppercase(), subBox.left + 32f, subBox.top + 42f, speakerPaint)

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val layout = StaticLayout.Builder.obtain(
            scene.dialogue, 0, scene.dialogue.length, textPaint, (subBox.width() - 64f).toInt()
        )
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(subBox.left + 32f, subBox.top + 56f)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawCharacterForExport(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        character: VideoCharacter,
        emotion: CharacterEmotion,
        frame: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val primary = character.primaryColorHex.toInt()
        val skin = character.skinToneHex.toInt()

        // Spotlight halo
        paint.shader = RadialGradient(
            cx, cy - 30f, 230f,
            intArrayOf(Color.argb(85, Color.red(primary), Color.green(primary), Color.blue(primary)), Color.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy - 30f, 230f, paint)
        paint.shader = null

        // Torso
        paint.shader = RadialGradient(
            cx - 25f, cy + 50f, 120f,
            intArrayOf(primary, darken(primary, 0.55f)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(RectF(cx - 86f, cy + 16f, cx + 86f, cy + 180f), 64f, 64f, paint)
        paint.shader = null

        // Head
        paint.shader = RadialGradient(
            cx - 22f, cy - 110f, 110f,
            intArrayOf(skin, darken(skin, 0.65f)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy - 78f, 76f, paint)
        paint.shader = null

        // Hair cap
        paint.color = Color.parseColor("#1D2433")
        canvas.drawArc(RectF(cx - 78f, cy - 156f, cx + 78f, cy - 36f), 180f, 180f, true, paint)

        // Eyes
        paint.color = Color.parseColor("#0D131E")
        val eyeH = if (frame % 48 in 0..2) 3f else 12f
        canvas.drawOval(RectF(cx - 34f, cy - 86f - eyeH / 2f, cx - 14f, cy - 86f + eyeH / 2f), paint)
        canvas.drawOval(RectF(cx + 14f, cy - 86f - eyeH / 2f, cx + 34f, cy - 86f + eyeH / 2f), paint)

        // Animated mouth (lip-sync)
        val mouthOpen = 6f + abs(sin(frame * 0.65)).toFloat() * 14f
        paint.color = Color.parseColor("#2B0E14")
        val mRect = RectF(cx - 22f, cy - 52f - mouthOpen / 2f, cx + 22f, cy - 52f + mouthOpen / 2f)
        canvas.drawOval(mRect, paint)

        // Subtle emotion rim line
        paint.color = emotion.accentHex.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        canvas.drawCircle(cx, cy - 78f, 80f, paint)
        paint.style = Paint.Style.FILL
    }

    private fun darken(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }

    private fun saveVideoToMediaStore(context: Context, tempFile: File, displayName: String): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Katha3D")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Could not create MediaStore video entry.")

        resolver.openOutputStream(uri)?.use { out ->
            tempFile.inputStream().use { input ->
                input.copyTo(out)
            }
        } ?: throw IllegalStateException("Could not write exported MP4 stream.")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        }
        return uri
    }
}
