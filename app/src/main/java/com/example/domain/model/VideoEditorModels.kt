package com.example.domain.model

import android.graphics.Bitmap

enum class VideoColorGrade(
    val label: String,
    val description: String,
    val contrastBoost: Float = 0f,
    val saturationBoost: Float = 0f,
    val hueShift: Float = 0f,
    val grayscale: Boolean = false
) {
    NATURAL("Natural", "Original color balance", contrastBoost = 0f, saturationBoost = 0f),
    CINEMATIC_TEAL_ORANGE("Teal & Orange", "Hollywood DaVinci look", contrastBoost = 0.22f, saturationBoost = 16f, hueShift = -4f),
    HIGHSFIELD_NEON("Higgsfield Neon", "Cyberpunk high-contrast glow", contrastBoost = 0.28f, saturationBoost = 28f, hueShift = 8f),
    DAVINCI_FILM_NOIR("Film Noir", "High-contrast monochrome cinema", contrastBoost = 0.35f, grayscale = true),
    CAPCUT_VIBRANT("CapCut Pop", "Punchy Reels & Shorts color", contrastBoost = 0.16f, saturationBoost = 24f),
    WARM_SUNSET("Golden Hour", "Warm golden cinematic grade", contrastBoost = 0.12f, saturationBoost = 14f, hueShift = -10f)
}

enum class VideoAspectPreset(
    val label: String,
    val ratioFloat: Float?
) {
    ORIGINAL("Original", null),
    VERTICAL_9_16("9:16 Shorts/Reels", 9f / 16f),
    WIDESCREEN_16_9("16:9 YouTube", 16f / 9f),
    SQUARE_1_1("1:1 Square", 1f)
}

data class VideoSourceMetadata(
    val uriString: String = "",
    val linkUrl: String = "",
    val title: String = "Untitled Video",
    val authorOrChannel: String = "",
    val description: String = "",
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val rotationDegrees: Int = 0,
    val isDirectPlayable: Boolean = false,
    val keyframes: List<Bitmap> = emptyList()
)

data class VideoClipSegment(
    val id: String,
    val index: Int,
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val viralityScore: Int,
    val hookReason: String,
    val captionText: String,
    val effectPreset: String,
    val speedMultiplier: Float = 1.0f,
    val selected: Boolean = true
)

data class AutonomousEditPlan(
    val projectTitle: String,
    val styleSummary: String,
    val recommendedGrade: VideoColorGrade,
    val recommendedAspect: VideoAspectPreset,
    val recommendedSpeed: Float,
    val removeAudio: Boolean,
    val clips: List<VideoClipSegment>,
    val srtSubtitles: String,
    val edlScript: String,
    val directorNotes: String
)

sealed interface VideoExportState {
    data object Idle : VideoExportState
    data object Preparing : VideoExportState
    data class Rendering(val progressPercent: Int) : VideoExportState
    data class Completed(
        val outputFilePath: String,
        val fileSizeBytes: Long,
        val durationMs: Long
    ) : VideoExportState
    data class Error(val message: String) : VideoExportState
}
