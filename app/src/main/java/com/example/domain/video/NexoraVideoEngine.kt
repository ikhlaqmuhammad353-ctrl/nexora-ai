package com.example.domain.video

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbFilter
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.domain.model.AutonomousEditPlan
import com.example.domain.model.VideoAspectPreset
import com.example.domain.model.VideoClipSegment
import com.example.domain.model.VideoColorGrade
import com.example.domain.model.VideoExportState
import com.example.domain.model.VideoSourceMetadata
import java.io.File
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

private const val TAG = "NexoraVideoEngine"

class NexoraVideoEngine(
    private val context: Context
) {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun inspectLocalVideo(uri: Uri): VideoSourceMetadata = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(1000L) ?: 30_000L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 1080
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 1920
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }
                ?: (uri.lastPathSegment?.substringAfterLast('/') ?: "Picked Video")

            val frames = mutableListOf<Bitmap>()
            val frameCount = 6
            for (i in 0 until frameCount) {
                val timeUs = ((durationMs * 1000L) * (i + 1) / (frameCount + 1))
                val bmp = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (bmp != null) {
                    val scaled = Bitmap.createScaledBitmap(bmp, 320, (320f * bmp.height / bmp.width.coerceAtLeast(1)).toInt().coerceAtLeast(180), true)
                    frames.add(scaled)
                    if (scaled !== bmp) bmp.recycle()
                }
            }

            VideoSourceMetadata(
                uriString = uri.toString(),
                title = title,
                durationMs = durationMs,
                width = width,
                height = height,
                rotationDegrees = rotation,
                isDirectPlayable = true,
                keyframes = frames
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun inspectVideoLink(rawUrl: String): VideoSourceMetadata = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        require(url.startsWith("https://") || url.startsWith("http://")) {
            "Video/page URL must start with https:// or http://"
        }

        val lower = url.lowercase()
        val isDirectMedia = lower.endsWith(".mp4") || lower.endsWith(".mov") ||
            lower.endsWith(".webm") || lower.endsWith(".m3u8")

        if (isDirectMedia) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(url, emptyMap())
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(1000L) ?: 30_000L
                val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 1280
                val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 720
                val frames = mutableListOf<Bitmap>()
                for (i in 1..4) {
                    val tUs = (durationMs * 1000L) * i / 5L
                    retriever.getFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { bmp ->
                        val scaled = Bitmap.createScaledBitmap(bmp, 320, 180, true)
                        frames.add(scaled)
                        if (scaled !== bmp) bmp.recycle()
                    }
                }
                return@withContext VideoSourceMetadata(
                    uriString = url,
                    linkUrl = url,
                    title = url.substringAfterLast('/').substringBefore('?').ifBlank { "Remote Video" },
                    durationMs = durationMs,
                    width = width,
                    height = height,
                    isDirectPlayable = true,
                    keyframes = frames
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.w(TAG, "Direct media probe failed, falling back to HTTP metadata", e)
            } finally {
                runCatching { retriever.release() }
            }
        }

        // Try YouTube oEmbed if YouTube URL
        if (lower.contains("youtube.com") || lower.contains("youtu.be")) {
            runCatching {
                val encoded = URLEncoder.encode(url, "UTF-8")
                val oembedUrl = "https://www.youtube.com/oembed?url=$encoded&format=json"
                httpClient.newCall(Request.Builder().url(oembedUrl).get().build()).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val json = JSONObject(resp.body?.string().orEmpty())
                        return@withContext VideoSourceMetadata(
                            linkUrl = url,
                            title = json.optString("title", "YouTube Video"),
                            authorOrChannel = json.optString("author_name", ""),
                            description = "YouTube creator video via oEmbed (${json.optString("provider_name", "YouTube")})",
                            durationMs = 120_000L,
                            isDirectPlayable = false
                        )
                    }
                }
            }
        }

        // General OpenGraph / HTML metadata fetch
        var pageTitle = url
        var ogDesc = ""
        runCatching {
            val req = Request.Builder()
                .url(url)
                .addHeader("User-Agent", "Mozilla/5.0 (Android; NEXORA AI Analyzer)")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val html = resp.body?.string().orEmpty().take(48_000)
                val ogTitleMatch = Regex("""property=["']og:title["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
                val titleMatch = Regex("""<title>([^<]+)</title>""", RegexOption.IGNORE_CASE).find(html)
                val ogDescMatch = Regex("""property=["']og:description["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
                pageTitle = ogTitleMatch?.groupValues?.getOrNull(1)?.trim()
                    ?: titleMatch?.groupValues?.getOrNull(1)?.trim()
                    ?: url
                ogDesc = ogDescMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
            }
        }

        VideoSourceMetadata(
            linkUrl = url,
            title = pageTitle.take(120),
            description = ogDesc.take(600),
            durationMs = 90_000L,
            isDirectPlayable = false
        )
    }

    @OptIn(UnstableApi::class)
    fun renderEditedVideo(
        sourceUri: Uri,
        clips: List<VideoClipSegment>,
        colorGrade: VideoColorGrade,
        aspectPreset: VideoAspectPreset,
        removeAudio: Boolean,
        outputPrefix: String
    ): Flow<VideoExportState> = callbackFlow {
        val activeClips = clips.filter { it.selected && it.endMs > it.startMs }
        if (activeClips.isEmpty()) {
            trySend(VideoExportState.Error("Select at least one valid clip segment to render."))
            close()
            return@callbackFlow
        }

        trySend(VideoExportState.Preparing)
        val outDir = File(context.cacheDir, "nexora_exports").apply { mkdirs() }
        val safeName = outputPrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(28).ifBlank { "nexora_edit" }
        val outputFile = File(outDir, "${safeName}_${System.currentTimeMillis()}.mp4")
        val mainHandler = Handler(Looper.getMainLooper())
        var transformerRef: Transformer? = null
        var progressRunnable: Runnable? = null

        mainHandler.post {
            try {
                val videoEffects = buildList<Effect> {
                    if (colorGrade.grayscale) {
                        add(RgbFilter.createGrayscaleFilter())
                    }
                    if (colorGrade.contrastBoost != 0f) {
                        add(Contrast(colorGrade.contrastBoost))
                    }
                    if (colorGrade.saturationBoost != 0f || colorGrade.hueShift != 0f) {
                        add(
                            HslAdjustment.Builder()
                                .adjustSaturation(colorGrade.saturationBoost)
                                .adjustHue(colorGrade.hueShift)
                                .build()
                        )
                    }
                    aspectPreset.ratioFloat?.let { ratio ->
                        add(Presentation.createForAspectRatio(ratio, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP))
                    }
                }

                val editedItems = activeClips.map { clip ->
                    val mediaItem = MediaItem.Builder()
                        .setUri(sourceUri)
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(clip.startMs.coerceAtLeast(0L))
                                .setEndPositionMs(clip.endMs.coerceAtLeast(clip.startMs + 500L))
                                .build()
                        )
                        .build()
                    EditedMediaItem.Builder(mediaItem)
                        .setRemoveAudio(removeAudio)
                        .setEffects(Effects(emptyList<AudioProcessor>(), videoEffects))
                        .build()
                }

                val sequence = EditedMediaItemSequence(editedItems)
                val composition = Composition.Builder(listOf(sequence)).build()

                val listener = object : Transformer.Listener {
                    override fun onCompleted(comp: Composition, exportResult: ExportResult) {
                        progressRunnable?.let { mainHandler.removeCallbacks(it) }
                        val size = if (outputFile.exists()) outputFile.length() else exportResult.fileSizeBytes
                        trySend(
                            VideoExportState.Completed(
                                outputFilePath = outputFile.absolutePath,
                                fileSizeBytes = size,
                                durationMs = exportResult.durationMs
                            )
                        )
                        close()
                    }

                    override fun onError(
                        comp: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        progressRunnable?.let { mainHandler.removeCallbacks(it) }
                        Log.e(TAG, "Media3 Transformer failed", exportException)
                        trySend(
                            VideoExportState.Error(
                                exportException.localizedMessage ?: "Video rendering failed on device codecs."
                            )
                        )
                        close()
                    }
                }

                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .addListener(listener)
                    .build()
                transformerRef = transformer
                transformer.start(composition, outputFile.absolutePath)

                val holder = ProgressHolder()
                val runnable = object : Runnable {
                    override fun run() {
                        val state = transformer.getProgress(holder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            trySend(VideoExportState.Rendering(holder.progress))
                        }
                        if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                            mainHandler.postDelayed(this, 350L)
                        }
                    }
                }
                progressRunnable = runnable
                mainHandler.postDelayed(runnable, 250L)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start Transformer", e)
                trySend(VideoExportState.Error(e.localizedMessage ?: "Failed to initialize video renderer."))
                close()
            }
        }

        awaitClose {
            mainHandler.post {
                progressRunnable?.let { mainHandler.removeCallbacks(it) }
                runCatching { transformerRef?.cancel() }
            }
        }
    }

    companion object {
        fun buildEdlScript(
            projectTitle: String,
            clips: List<VideoClipSegment>
        ): String = buildString {
            appendLine("TITLE: ${projectTitle.uppercase(Locale.US).take(48)}")
            appendLine("FCM: NON-DROP FRAME")
            appendLine()
            var recordCursorMs = 0L
            clips.filter { it.selected }.forEachIndexed { idx, clip ->
                val eventNo = String.format(Locale.US, "%03d", idx + 1)
                val dur = (clip.endMs - clip.startMs).coerceAtLeast(500L)
                val srcIn = formatTimecode(clip.startMs)
                val srcOut = formatTimecode(clip.endMs)
                val recIn = formatTimecode(recordCursorMs)
                val recOut = formatTimecode(recordCursorMs + dur)
                recordCursorMs += dur
                appendLine("$eventNo  AX       V     C        $srcIn $srcOut $recIn $recOut")
                appendLine("* FROM CLIP NAME: ${clip.title}")
                appendLine("* EFFECT: ${clip.effectPreset} | SCORE: ${clip.viralityScore}/100")
            }
        }

        fun formatTimecode(ms: Long): String {
            val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            val frames = ((ms % 1000L) * 30L / 1000L).coerceIn(0L, 29L)
            return String.format(Locale.US, "%02d:%02d:%02d:%02d", hours, minutes, seconds, frames)
        }

        fun formatMmSs(ms: Long): String {
            val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
            val mins = totalSeconds / 60L
            val secs = totalSeconds % 60L
            return String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }
}
