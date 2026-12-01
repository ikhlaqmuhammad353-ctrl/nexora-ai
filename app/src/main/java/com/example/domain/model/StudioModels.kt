package com.example.domain.model

enum class StudioDepartment(
    val id: String,
    val title: String,
    val subtitle: String,
    val agentId: String,
    val samplePrompt: String
) {
    VIDEO("video", "Video Studio", "Scripts, storyboards, 9:16/16:9 scenes & SRT", "video_director", "Create a 45-second 9:16 YouTube Shorts storyboard about future AI smartphones"),
    VIDEO_EDITOR("video_editor", "AI Video Clipper", "Link/video auto-clip, DaVinci grade & MP4 edit", "video_director", "Auto-cut high-retention viral hooks with cinematic color grade and captions"),
    IMAGE("image", "Image & Design", "Nano Banana 2.1 generation & photo editing", "image_designer", "A sleek futuristic obsidian smartwatch floating in electric cyan studio light, 8k product shot"),
    AUDIO("audio", "Audio & Voice", "TTS voiceovers, speech-to-text & podcast scripts", "voiceover_specialist", "Write and narrate a 30-second product launch voiceover for NEXORA AI"),
    AUTOMATION("automation", "Automation", "Natural-language to multi-step workflows", "automation_engineer", "When a new research report completes, summarize key findings and save to Knowledge Base"),
    RESEARCH("research", "Deep Research", "Multi-angle analysis & competitor briefs", "deep_research", "Analyze key architectural differences between edge AI and cloud LLM inference in 2026"),
    CODING("coding", "Coding & Apps", "Kotlin, Compose, React, SQL & debugging", "android_developer", "Write a clean Jetpack Compose ViewModel with Room + Flow caching and retry logic"),
    WEBSITE("website", "Website Builder", "Responsive HTML/React UI & landing pages", "website_developer", "Build a responsive dark-mode SaaS landing hero component in React & Tailwind"),
    SEO("seo", "SEO & Content", "Keywords, meta tags, YouTube SEO & articles", "seo_specialist", "Create an SEO keyword cluster and meta pack for an AI productivity Android app"),
    SOCIAL("social", "Social & Marketing", "Captions, hooks, calendars & approval gate", "social_media_manager", "Draft a 5-day launch campaign for YouTube Shorts, Instagram Reels, and LinkedIn"),
    DOCUMENTS("documents", "Documents & Office", "Reports, SOPs, CSVs & Markdown export", "document_expert", "Draft an executive Q4 product launch readiness report with risk matrix"),
    ANALYTICS("analytics", "Data Analytics", "CSV parsing, stats, charts & AI insights", "data_analyst", "Month,Revenue,Users\nJan,12400,410\nFeb,15800,530\nMar,19200,680\nApr,24500,890"),
    BUSINESS("business", "Business & E-Com", "Business plans, pricing & product listings", "business_consultant", "Design a freemium-to-pro SaaS pricing tier strategy for a personal AI app"),
    EDUCATION("education", "Education & Tutor", "Math, Physics, Languages & AI Quizzes", "education_tutor", "Quantum mechanics wave-particle duality and Heisenberg uncertainty principle"),
    PRODUCTIVITY("productivity", "Productivity", "Agendas, meeting notes & email drafts", "productivity_assistant", "Turn these rough meeting notes into an action-item table and follow-up email"),
    TRANSLATION("translation", "Translation", "Culturally accurate localization", "translation_expert", "Translate our app onboarding copy into Spanish, Japanese, and Arabic while preserving brand tone"),
    DESIGN_3D("design_3d", "3D Creative", "Blender/Three.js scene specs & shaders", "design_3d_creative", "Specify lighting, PBR materials, and camera rig for a floating cybernetic crystal core"),
    PRESENTATIONS("presentations", "Presentations", "Slide-by-slide decks & speaker notes", "presentation_designer", "Create a 10-slide investor pitch deck outline for a mobile AI super-app"),
    TRAVEL("travel", "Travel Research", "Itineraries, transit & packing checklists", "travel_research", "Plan a 5-day tech & culture itinerary in Tokyo with transit tips"),
    FINANCE("finance", "Financial Ed", "Budgeting frameworks & ratio breakdowns", "financial_education", "Explain the 50/30/20 rule and SaaS unit economics LTV:CAC ratio with examples"),
    LEGAL("legal", "Legal Info", "Plain-English contract & policy literacy", "legal_information", "Explain key clauses to check in a SaaS Terms of Service and Privacy Policy")
}

data class StoryboardScene(
    val sceneNumber: Int,
    val durationSeconds: Int,
    val visualPrompt: String,
    val voiceoverLine: String,
    val cameraDirection: String
)

data class StoryboardResult(
    val title: String,
    val aspectRatio: String,
    val hook: String,
    val scenes: List<StoryboardScene>,
    val srtSubtitles: String
)

data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class AnalyticsDataPoint(
    val label: String,
    val value: Double
)

data class AnalyticsSummary(
    val columnNames: List<String>,
    val rowCount: Int,
    val metricColumn: String,
    val min: Double,
    val max: Double,
    val average: Double,
    val sum: Double,
    val points: List<AnalyticsDataPoint>
)
