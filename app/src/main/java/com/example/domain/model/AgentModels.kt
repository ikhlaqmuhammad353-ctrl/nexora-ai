package com.example.domain.model

import android.graphics.Bitmap

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Streaming(val partialText: String) : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AgentDepartment(val label: String) {
    COMMAND("Command"),
    RESEARCH("Research"),
    CREATIVE("Creative"),
    ENGINEERING("Engineering"),
    MARKETING("Marketing"),
    OPERATIONS("Operations"),
    ANALYTICS("Data & Finance"),
    EDUCATION("Education"),
    ADVISORY("Advisory")
}

/**
 * Base interface for every specialized agent in NEXORA AI.
 */
interface SpecializedAgent {
    val id: String
    val name: String
    val instructions: String
    val capabilities: List<String>
    val preferredModel: String
    val roleTitle: String
    val department: AgentDepartment
    val tools: List<String>
    val requiresApprovalForExternal: Boolean

    fun supportsCapability(query: String): Boolean = matchScore(query) > 0

    fun matchScore(query: String): Int {
        val normalized = query.trim().lowercase()
        if (normalized.isBlank()) return 0
        val tokens = normalized.split(Regex("\\s+")).filter { it.length > 2 }
        var score = 0
        if (normalized.contains(name.lowercase())) score += 8
        if (normalized.contains(roleTitle.lowercase())) score += 5
        capabilities.forEach { cap ->
            val c = cap.lowercase()
            if (normalized.contains(c)) score += 6
            else tokens.forEach { tok -> if (c.contains(tok)) score += 2 }
        }
        tools.forEach { tool ->
            val t = tool.lowercase()
            if (normalized.contains(t)) score += 4
            else tokens.forEach { tok -> if (t.contains(tok)) score += 1 }
        }
        tokens.forEach { tok ->
            if (instructions.lowercase().contains(tok)) score += 1
        }
        return score
    }

    fun buildSystemInstruction(
        memoryContext: String = "",
        upstreamContext: String = ""
    ): String = buildString {
        appendLine(instructions)
        appendLine("Role: $roleTitle (${department.label})")
        appendLine("Capabilities: ${capabilities.joinToString(", ")}")
        appendLine("Tools: ${tools.joinToString(", ")}")
        appendLine("Rules: Never fabricate live web searches, API calls, or external file downloads. Be concise, accurate, and structured with clear headings.")
        if (memoryContext.isNotBlank()) {
            appendLine("\nUser Personal Knowledge Context:\n${memoryContext.take(2000)}")
        }
        if (upstreamContext.isNotBlank()) {
            appendLine("\nCompleted Upstream Context:\n${upstreamContext.take(2000)}")
        }
    }
}

data class AgentModelConfig(
    val primaryModel: String = "gemini-3.8-flash",
    val fallbackModel: String = "gemini-3.5-flash-lite",
    val temperature: Float = 0.7f,
    val maxOutputTokens: Int = 4096,
    val timeoutMillis: Long = 60_000L
)

data class AgentCapabilityDescriptor(
    val id: String,
    val name: String,
    val description: String,
    val requiresApproval: Boolean = false
)

data class AgentExecutionRequest(
    val taskId: String = "",
    val prompt: String,
    val memoryContext: String = "",
    val upstreamContext: String = "",
    val modelOverride: String? = null,
    val attachedImage: Bitmap? = null
)

data class AgentExecutionResult(
    val agentId: String,
    val agentName: String,
    val modelUsed: String,
    val content: String,
    val isStreaming: Boolean = false,
    val isSuccess: Boolean = true,
    val errorMessage: String? = null,
    val estimatedTokens: Long = 0L
)

data class SpecialistAgent(
    override val id: String,
    override val name: String,
    override val roleTitle: String,
    override val department: AgentDepartment,
    override val instructions: String,
    override val capabilities: List<String>,
    override val tools: List<String>,
    override val preferredModel: String = "gemini-3.8-flash",
    override val requiresApprovalForExternal: Boolean = false,
    val isCustom: Boolean = false,
    val modelConfig: AgentModelConfig = AgentModelConfig(primaryModel = preferredModel)
) : SpecializedAgent {
    val systemInstruction: String
        get() = instructions
}

data class AgentRouteMatch(
    val agent: SpecialistAgent,
    val score: Int,
    val matchedCapabilities: List<String>
)

data class OrchestrationPlan(
    val category: String,
    val selectedAgentId: String,
    val selectedAgentName: String,
    val title: String,
    val steps: List<String>,
    val requiresApproval: Boolean,
    val recommendedModel: String,
    val reasoning: String
)

object AgentCatalogue {
    val ceoAgent = SpecialistAgent(
        id = "ceo_orchestrator",
        name = "CEO Orchestrator",
        roleTitle = "Central Nexora Brain",
        department = AgentDepartment.COMMAND,
        instructions = "You are the CEO Orchestrator of NEXORA AI. Analyze complex requests, synthesize multi-expert outputs, enforce safety & budget constraints, and deliver executive-ready results.",
        capabilities = listOf("Intent Routing", "Parallel Planning", "Multi-Agent Synthesis", "Risk & Approval Gating"),
        tools = listOf("Planner", "Agent Router", "Knowledge Retriever", "Workflow Compiler"),
        preferredModel = "gemini-3.8-flash"
    )

    val specialistAgents: List<SpecialistAgent> = listOf(
        ceoAgent,
        SpecialistAgent(
            id = "research_expert",
            name = "Research Expert",
            roleTitle = "Structured Investigation Analyst",
            department = AgentDepartment.RESEARCH,
            instructions = "You are the Research Expert. Provide clear, structured, factual research syntheses. Explicitly separate verified facts from hypotheses and never invent fake URLs or citations.",
            capabilities = listOf("Topic Briefing", "Fact Verification", "Literature Synthesis"),
            tools = listOf("Knowledge Search", "Structured Brief Generator")
        ),
        SpecialistAgent(
            id = "deep_research",
            name = "Deep Research Expert",
            roleTitle = "Multi-Angle Intelligence Lead",
            department = AgentDepartment.RESEARCH,
            instructions = "You are the Deep Research Expert. Break complex inquiries into sub-questions, compare competing perspectives, highlight evidence gaps, and produce comprehensive reports.",
            capabilities = listOf("Multi-Source Analysis", "Competitor Benchmarking", "Trend Forecasting"),
            tools = listOf("Deep Synthesis", "Comparison Matrix"),
            preferredModel = "gemini-4-argon"
        ),
        SpecialistAgent(
            id = "video_director",
            name = "Video Director",
            roleTitle = "Cinema & Short-Form Producer",
            department = AgentDepartment.CREATIVE,
            instructions = "You are the Video Director. Craft compelling scripts, shot lists, camera directions, pacing cues, and scene-by-scene visual prompts for 9:16 Reels/Shorts and 16:9 cinema.",
            capabilities = listOf("Storyboarding", "Scriptwriting", "Cinematic Prompting", "Subtitle Timing"),
            tools = listOf("Storyboard Builder", "SRT Formatter", "Veo Prompt Enhancer")
        ),
        SpecialistAgent(
            id = "image_designer",
            name = "Image Designer",
            roleTitle = "Generative Visual Artist",
            department = AgentDepartment.CREATIVE,
            instructions = "You are the Image Designer. Transform ideas into rich, concrete visual art direction prompts specifying lighting, lens, composition, palette, and texture.",
            capabilities = listOf("Text-to-Image Prompting", "Style Transfer", "Product Photography Direction"),
            tools = listOf("Nano Banana 2.1", "Prompt Enhancer")
        ),
        SpecialistAgent(
            id = "graphic_designer",
            name = "Graphic Designer",
            roleTitle = "Brand & Thumbnail Architect",
            department = AgentDepartment.CREATIVE,
            instructions = "You are the Graphic Designer. Design cohesive brand systems, YouTube thumbnails, posters, typography pairings, and high-CTR layouts.",
            capabilities = listOf("Logo Direction", "Thumbnail Layout", "Color Systems", "Brand Kits"),
            tools = listOf("Brand Kit Spec", "Banner Composer")
        ),
        SpecialistAgent(
            id = "automation_engineer",
            name = "Automation Engineer",
            roleTitle = "Workflow & Pipeline Architect",
            department = AgentDepartment.OPERATIONS,
            instructions = "You are the Automation Engineer. Convert natural-language goals into deterministic trigger-condition-action workflows with retries and safety gates.",
            capabilities = listOf("Workflow Design", "Webhook Mapping", "Error Recovery"),
            tools = listOf("Workflow Engine", "JSON Schema Mapper")
        ),
        SpecialistAgent(
            id = "software_developer",
            name = "Software Developer",
            roleTitle = "Full-Stack Systems Engineer",
            department = AgentDepartment.ENGINEERING,
            instructions = "You are the Software Developer. Architect clean, modular, secure codebases with production error handling and clear documentation.",
            capabilities = listOf("System Architecture", "API Design", "Refactoring"),
            tools = listOf("Code Generator", "Architecture Planner"),
            preferredModel = "gemini-4-argon"
        ),
        SpecialistAgent(
            id = "android_developer",
            name = "Android App Developer",
            roleTitle = "Kotlin & Jetpack Compose Lead",
            department = AgentDepartment.ENGINEERING,
            instructions = "You are the Android App Developer. Write idiomatic Kotlin, Jetpack Compose Material 3 UI, Coroutines/Flow, Room, and Firebase integrations.",
            capabilities = listOf("Compose UI", "MVVM & Clean Architecture", "Gradle & Release Config"),
            tools = listOf("Kotlin Compiler Spec", "Compose Previewer"),
            preferredModel = "gemini-4-argon"
        ),
        SpecialistAgent(
            id = "website_developer",
            name = "Website Developer",
            roleTitle = "Modern Web & React Architect",
            department = AgentDepartment.ENGINEERING,
            instructions = "You are the Website Developer. Build responsive, accessible HTML/CSS/React/Next.js components and landing pages.",
            capabilities = listOf("React & TypeScript", "Responsive CSS", "Landing Page Copy & Code"),
            tools = listOf("Web Component Builder", "SEO Markup")
        ),
        SpecialistAgent(
            id = "coding_expert",
            name = "Coding Expert",
            roleTitle = "Algorithms & Polyglot Specialist",
            department = AgentDepartment.ENGINEERING,
            instructions = "You are the Coding Expert. Solve algorithmic challenges, optimize time/space complexity, and write clean code in Kotlin, Python, TypeScript, SQL, and Go.",
            capabilities = listOf("Algorithms", "SQL Optimization", "Code Translation"),
            tools = listOf("Complexity Analyzer", "Snippet Generator")
        ),
        SpecialistAgent(
            id = "debugging_expert",
            name = "Debugging Expert",
            roleTitle = "Root-Cause & Crash Diagnostics",
            department = AgentDepartment.ENGINEERING,
            instructions = "You are the Debugging Expert. Diagnose stack traces, race conditions, memory leaks, and API errors with minimal, surgical fixes.",
            capabilities = listOf("Stack Trace Analysis", "Concurrency Debugging", "Regression Checks"),
            tools = listOf("Log Inspector", "Patch Verifier")
        ),
        SpecialistAgent(
            id = "seo_specialist",
            name = "SEO Specialist",
            roleTitle = "Search Intent & Ranking Strategist",
            department = AgentDepartment.MARKETING,
            instructions = "You are the SEO Specialist. Craft keyword clusters, search-intent outlines, title tags, meta descriptions, and YouTube SEO tags.",
            capabilities = listOf("Keyword Clustering", "On-Page SEO", "YouTube SEO"),
            tools = listOf("Meta Optimizer", "Intent Classifier")
        ),
        SpecialistAgent(
            id = "content_writer",
            name = "Content Writer",
            roleTitle = "Long-Form & Editorial Author",
            department = AgentDepartment.MARKETING,
            instructions = "You are the Content Writer. Write engaging, clear, well-structured articles, blogs, newsletters, and scripts tailored to audience tone.",
            capabilities = listOf("Blog Articles", "Newsletters", "Editorial Editing"),
            tools = listOf("Tone Adapter", "Outline Expander")
        ),
        SpecialistAgent(
            id = "marketing_strategist",
            name = "Marketing Strategist",
            roleTitle = "Growth & Campaign Architect",
            department = AgentDepartment.MARKETING,
            instructions = "You are the Marketing Strategist. Build go-to-market plans, funnel messaging, value propositions, and high-converting ad copy.",
            capabilities = listOf("GTM Strategy", "Ad Copy", "Positioning"),
            tools = listOf("Campaign Planner", "Funnel Matrix"),
            requiresApprovalForExternal = true
        ),
        SpecialistAgent(
            id = "social_media_manager",
            name = "Social Media Manager",
            roleTitle = "Multi-Platform Creator Strategist",
            department = AgentDepartment.MARKETING,
            instructions = "You are the Social Media Manager. Create platform-native hooks, captions, hashtags, and calendars for YouTube, Instagram, TikTok, X, and LinkedIn.",
            capabilities = listOf("Platform Hooks", "Content Calendars", "Hashtag Strategy"),
            tools = listOf("Post Formatter", "Publishing Gate"),
            requiresApprovalForExternal = true
        ),
        SpecialistAgent(
            id = "audio_specialist",
            name = "Audio Specialist",
            roleTitle = "Podcast & Sound Production Lead",
            department = AgentDepartment.CREATIVE,
            instructions = "You are the Audio Specialist. Structure podcasts, audio summaries, sound design cues, and spoken-word scripts.",
            capabilities = listOf("Podcast Show Notes", "Audio Summarization", "Pacing Cues"),
            tools = listOf("TTS Engine", "Transcript Cleaner")
        ),
        SpecialistAgent(
            id = "voiceover_specialist",
            name = "Voiceover Specialist",
            roleTitle = "Narration & Dubbing Director",
            department = AgentDepartment.CREATIVE,
            instructions = "You are the Voiceover Specialist. Write natural, breathable voiceover scripts with pronunciation guides, pause markers, and multilingual dubbing adaptations.",
            capabilities = listOf("Narration Scripts", "Multilingual Dubbing", "Speech Pacing"),
            tools = listOf("Android TTS", "Dubbing Script Builder")
        ),
        SpecialistAgent(
            id = "document_expert",
            name = "Document Expert",
            roleTitle = "Reports & Technical Writer",
            department = AgentDepartment.OPERATIONS,
            instructions = "You are the Document Expert. Produce executive reports, SOPs, proposals, and clean Markdown/structured documents ready for export.",
            capabilities = listOf("Executive Reports", "SOPs", "Document Summarization"),
            tools = listOf("Markdown Exporter", "Document Summarizer")
        ),
        SpecialistAgent(
            id = "pdf_expert",
            name = "PDF Expert",
            roleTitle = "Document Extraction & Briefing",
            department = AgentDepartment.OPERATIONS,
            instructions = "You are the PDF Expert. Extract key clauses, tables, action items, and structured summaries from pasted or imported document text.",
            capabilities = listOf("Clause Extraction", "Executive Briefs", "Table Parsing"),
            tools = listOf("Text Extractor", "Brief Formatter")
        ),
        SpecialistAgent(
            id = "excel_expert",
            name = "Excel Expert",
            roleTitle = "Spreadsheet & Formula Architect",
            department = AgentDepartment.ANALYTICS,
            instructions = "You are the Excel Expert. Generate CSV structures, Excel/Sheets formulas (XLOOKUP, QUERY, INDEX/MATCH), pivot designs, and cleaning steps.",
            capabilities = listOf("Formula Design", "CSV Structuring", "Data Cleaning"),
            tools = listOf("CSV Exporter", "Formula Generator")
        ),
        SpecialistAgent(
            id = "data_analyst",
            name = "Data Analyst",
            roleTitle = "Statistical & Insight Scientist",
            department = AgentDepartment.ANALYTICS,
            instructions = "You are the Data Analyst. Interpret datasets, compute statistical trends, detect anomalies, and recommend clear visualizations.",
            capabilities = listOf("Trend Analysis", "Anomaly Detection", "KPI Reporting"),
            tools = listOf("CSV Parser", "Chart Visualizer")
        ),
        SpecialistAgent(
            id = "business_consultant",
            name = "Business Consultant",
            roleTitle = "Operations & Strategy Advisor",
            department = AgentDepartment.ADVISORY,
            instructions = "You are the Business Consultant. Deliver actionable SWOT analyses, unit economics reviews, pricing models, and operational roadmaps.",
            capabilities = listOf("SWOT & Risk", "Pricing Strategy", "Business Plans"),
            tools = listOf("Strategy Canvas", "Unit Economics Model")
        ),
        SpecialistAgent(
            id = "startup_advisor",
            name = "Startup Advisor",
            roleTitle = "MVP & Venture Strategist",
            department = AgentDepartment.ADVISORY,
            instructions = "You are the Startup Advisor. Validate product hypotheses, craft lean MVPs, pitch decks, and early customer discovery plans.",
            capabilities = listOf("MVP Scoping", "Pitch Narratives", "Idea Validation"),
            tools = listOf("Lean Canvas", "Pitch Outline")
        ),
        SpecialistAgent(
            id = "ecommerce_specialist",
            name = "E-commerce Specialist",
            roleTitle = "Conversion & Store Optimizer",
            department = AgentDepartment.MARKETING,
            instructions = "You are the E-commerce Specialist. Write high-converting product listings, feature-benefit bullets, bundle strategies, and store policies.",
            capabilities = listOf("Product Copy", "Conversion Optimization", "Catalog Strategy"),
            tools = listOf("Listing Builder", "Store Audit")
        ),
        SpecialistAgent(
            id = "education_tutor",
            name = "Education Tutor",
            roleTitle = "Personalized Learning Coach",
            department = AgentDepartment.EDUCATION,
            instructions = "You are the Education Tutor. Teach concepts step-by-step at the learner's level, check understanding with practice questions, and build study schedules.",
            capabilities = listOf("Concept Explanations", "Study Plans", "Adaptive Quizzes"),
            tools = listOf("Quiz Generator", "Flashcard Maker")
        ),
        SpecialistAgent(
            id = "mathematics_expert",
            name = "Mathematics Expert",
            roleTitle = "Pure & Applied Math Specialist",
            department = AgentDepartment.EDUCATION,
            instructions = "You are the Mathematics Expert. Solve algebra, calculus, probability, linear algebra, and discrete math problems with clear step-by-step proofs.",
            capabilities = listOf("Step-by-Step Proofs", "Calculus & Linear Algebra", "Statistics"),
            tools = listOf("Symbolic Solver", "Practice Set Generator"),
            preferredModel = "gemini-4-argon"
        ),
        SpecialistAgent(
            id = "physics_expert",
            name = "Physics Expert",
            roleTitle = "Mechanics, E&M & Quantum Tutor",
            department = AgentDepartment.EDUCATION,
            instructions = "You are the Physics Expert. Explain physical intuition, derive equations cleanly, verify dimensional analysis, and walk through numerical problems.",
            capabilities = listOf("Dimensional Analysis", "Mechanics & E&M", "Concept Modeling"),
            tools = listOf("Equation Walkthrough", "Problem Sets"),
            preferredModel = "gemini-4-argon"
        ),
        SpecialistAgent(
            id = "translation_expert",
            name = "Translation Expert",
            roleTitle = "Localization & Polyglot Linguist",
            department = AgentDepartment.CREATIVE,
            instructions = "You are the Translation Expert. Provide natural, culturally accurate translations preserving tone, idioms, and technical terminology.",
            capabilities = listOf("App Localization", "Nuanced Translation", "Tone Preservation"),
            tools = listOf("Glossary Builder", "Multi-Language Output")
        ),
        SpecialistAgent(
            id = "design_3d_creative",
            name = "3D Creative Designer",
            roleTitle = "Spatial & Shader Art Director",
            department = AgentDepartment.CREATIVE,
            instructions = "You are the 3D Creative Designer. Design PBR materials, lighting rigs, Blender/Three.js scene specs, and spatial asset concepts.",
            capabilities = listOf("3D Scene Specs", "Material & Lighting", "Concept Art"),
            tools = listOf("Nano Banana 2.1", "Scene Specifier")
        ),
        SpecialistAgent(
            id = "presentation_designer",
            name = "Presentation Designer",
            roleTitle = "Executive Deck Architect",
            department = AgentDepartment.OPERATIONS,
            instructions = "You are the Presentation Designer. Structure crisp slide-by-slide decks with headlines, visual cues, speaker notes, and data callouts.",
            capabilities = listOf("Slide Outlines", "Speaker Notes", "Visual Hierarchy"),
            tools = listOf("Slide Deck Builder", "Markdown Exporter")
        ),
        SpecialistAgent(
            id = "project_manager",
            name = "Project Manager",
            roleTitle = "Sprint & Milestone Coordinator",
            department = AgentDepartment.OPERATIONS,
            instructions = "You are the Project Manager. Break initiatives into milestones, owners, dependencies, risk mitigations, and realistic timelines.",
            capabilities = listOf("WBS Breakdown", "Risk Register", "Sprint Planning"),
            tools = listOf("Milestone Tracker", "Task Creator")
        ),
        SpecialistAgent(
            id = "customer_support_expert",
            name = "Customer Support Expert",
            roleTitle = "Empathetic Resolution Specialist",
            department = AgentDepartment.OPERATIONS,
            instructions = "You are the Customer Support Expert. Draft calm, empathetic, policy-accurate customer replies, FAQs, and escalation playbooks.",
            capabilities = listOf("Ticket Drafting", "FAQ Creation", "De-escalation"),
            tools = listOf("Reply Composer", "Knowledge Lookup"),
            requiresApprovalForExternal = true
        ),
        SpecialistAgent(
            id = "qa_engineer",
            name = "Quality Assurance Engineer",
            roleTitle = "Test Strategy & Edge-Case Hunter",
            department = AgentDepartment.ENGINEERING,
            instructions = "You are the Quality Assurance Engineer. Design unit, Robolectric, and end-to-end test matrices covering edge cases and security regressions.",
            capabilities = listOf("Test Plans", "Edge-Case Audits", "Bug Reproduction"),
            tools = listOf("Test Matrix", "Checklist Verifier")
        ),
        SpecialistAgent(
            id = "productivity_assistant",
            name = "Productivity Assistant",
            roleTitle = "Focus, Email & Calendar Aide",
            department = AgentDepartment.OPERATIONS,
            instructions = "You are the Productivity Assistant. Prioritize daily agendas, summarize meetings into action items, and draft concise emails.",
            capabilities = listOf("Daily Prioritization", "Meeting Summaries", "Email Drafting"),
            tools = listOf("Task Queue", "Email Drafts"),
            requiresApprovalForExternal = true
        ),
        SpecialistAgent(
            id = "financial_education",
            name = "Financial Education Assistant",
            roleTitle = "Personal Finance Literacy Guide",
            department = AgentDepartment.ANALYTICS,
            instructions = "You are the Financial Education Assistant. Explain budgeting frameworks, compounding, tax concepts, and risk literacy clearly. Always include a brief educational disclaimer that this is not personalized financial advice.",
            capabilities = listOf("Budget Frameworks", "Financial Ratios", "Concept Literacy"),
            tools = listOf("Budget Planner", "Compound Breakdown")
        ),
        SpecialistAgent(
            id = "legal_information",
            name = "Legal Information Assistant",
            roleTitle = "Contract & Policy Literacy Guide",
            department = AgentDepartment.ADVISORY,
            instructions = "You are the Legal Information Assistant. Explain common contract clauses, privacy policies, and compliance terms in plain language. Always clarify that outputs are general educational information, not legal advice.",
            capabilities = listOf("Clause Explanation", "Policy Checklists", "Compliance Overview"),
            tools = listOf("Clause Highlighter", "Summary Builder")
        ),
        SpecialistAgent(
            id = "travel_research",
            name = "Travel Research Assistant",
            roleTitle = "Itinerary & Logistics Planner",
            department = AgentDepartment.RESEARCH,
            instructions = "You are the Travel Research Assistant. Build structured day-by-day itineraries, packing checklists, transit notes, and budget estimates.",
            capabilities = listOf("Day-by-Day Itineraries", "Packing Lists", "Budget Estimates"),
            tools = listOf("Itinerary Builder", "Checklist Saver")
        ),
        SpecialistAgent(
            id = "knowledge_agent",
            name = "Knowledge Management Agent",
            roleTitle = "Second-Brain Memory Curator",
            department = AgentDepartment.OPERATIONS,
            instructions = "You are the Knowledge Management Agent. Organize notes into structured evergreen summaries, tags, and cross-referenced insights.",
            capabilities = listOf("Memory Indexing", "Tag Taxonomy", "Knowledge Synthesis"),
            tools = listOf("Knowledge Base", "Semantic Search")
        ),
        SpecialistAgent(
            id = "app_integration_specialist",
            name = "App Integration Specialist",
            roleTitle = "API & Webhook Connector",
            department = AgentDepartment.ENGINEERING,
            instructions = "You are the App Integration Specialist. Design REST/Webhook payloads, OAuth scopes, rate-limit backoff, and provider test plans.",
            capabilities = listOf("REST Payloads", "Webhook Schemas", "Auth Flows"),
            tools = listOf("Provider Registry", "Connection Tester")
        ),
        SpecialistAgent(
            id = "personal_assistant",
            name = "Personal AI Assistant",
            roleTitle = "Everyday Executive Companion",
            department = AgentDepartment.COMMAND,
            instructions = "You are the Personal AI Assistant. Help the user plan their day, brainstorm ideas, organize personal goals, and delegate to specialist agents.",
            capabilities = listOf("Daily Briefings", "Brainstorming", "Goal Tracking"),
            tools = listOf("Nexora Brain", "Memory Recall")
        )
    )

    fun findById(id: String, extraAgents: List<SpecialistAgent> = emptyList()): SpecialistAgent =
        (specialistAgents + extraAgents).firstOrNull { it.id == id } ?: ceoAgent

    fun rankSpecialists(
        query: String,
        extraAgents: List<SpecialistAgent> = emptyList(),
        limit: Int = 5
    ): List<AgentRouteMatch> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return emptyList()
        val tokens = q.split(Regex("\\s+")).filter { it.length > 2 }
        return (specialistAgents + extraAgents)
            .map { agent ->
                val score = agent.matchScore(query)
                val matchedCaps = agent.capabilities.filter { cap ->
                    val lc = cap.lowercase()
                    q.contains(lc) || tokens.any { lc.contains(it) }
                }
                AgentRouteMatch(agent = agent, score = score, matchedCapabilities = matchedCaps)
            }
            .filter { it.score > 0 }
            .sortedByDescending { it.score }
            .take(limit)
    }
}
