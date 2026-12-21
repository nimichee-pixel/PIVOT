package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiDesignType
import com.example.data.model.ConditionTier
import com.example.data.model.DailyUpdate
import com.example.data.model.EstimateLineItem
import com.example.data.model.FinishSpec
import com.example.data.model.FlipProject
import com.example.data.model.FlipTask
import com.example.data.model.MaterialItem
import com.example.data.model.ProjectScale
import com.example.data.model.PropertySector
import com.example.domain.ProjectEstimatorEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiDesignRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface AiListingState {
    data object Idle : AiListingState
    data object Loading : AiListingState
    data class Streaming(val text: String) : AiListingState
    data class Success(val text: String) : AiListingState
    data class Error(val message: String) : AiListingState
}

sealed interface AiImageState {
    data object Idle : AiImageState
    data object Loading : AiImageState
    data class Success(
        val designType: AiDesignType,
        val inputBitmap: Bitmap,
        val outputBitmap: Bitmap,
        val promptUsed: String
    ) : AiImageState
    data class Error(val message: String) : AiImageState
}

data class AiEstimateOutput(
    val title: String,
    val observedConditionSummary: String,
    val regionMultiplier: Double,
    val estimatedWeeks: Long,
    val estimatedArvUplift: Double,
    val items: List<EstimateLineItem>
)

sealed interface AiEstimateState {
    data object Idle : AiEstimateState
    data object Loading : AiEstimateState
    data class Success(val output: AiEstimateOutput) : AiEstimateState
    data class Error(val message: String) : AiEstimateState
}

data class AiTutorialScene(
    val sceneTitle: String,
    val narrationScript: String,
    val visualDiagramHint: String,
    val actionChecklist: List<String>,
    val durationSec: Int
)

data class AiTutorialLesson(
    val lessonTitle: String,
    val keyTakeaway: String,
    val scenes: List<AiTutorialScene>
)

sealed interface AiTutorialState {
    data object Idle : AiTutorialState
    data object Loading : AiTutorialState
    data class Success(val lesson: AiTutorialLesson) : AiTutorialState
    data class Error(val message: String) : AiTutorialState
}

class AiDesignRepository {

    private val listingSystemInstruction = content {
        text(
            "You are a senior real estate marketing copywriter and residential renovation specialist. " +
                "Write accurate, vivid, MLS-ready property descriptions grounded strictly in the provided property data, " +
                "completed scope of work, paint & finish specifications, and attached photos. Avoid fabricating amenities not provided."
        )
    }

    private val primaryTextModel: GenerativeModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW (MINIMAL returns HTTP 400).
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = listingSystemInstruction
        )
    }

    private val fallbackTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = listingSystemInstruction
        )
    }

    private val estimateSchema = Schema.obj(
        properties = mapOf(
            "estimateTitle" to Schema.string(description = "Short title for the rehab estimate"),
            "observedConditionSummary" to Schema.string(description = "2-3 sentence assessment of the space/photo and regional pricing drivers"),
            "regionMultiplier" to Schema.double(description = "Regional labor & material cost index e.g. 0.90 to 1.40"),
            "estimatedWeeks" to Schema.integer(description = "Estimated rehab duration in weeks"),
            "estimatedArvUplift" to Schema.double(description = "Projected property value increase in USD"),
            "lineItems" to Schema.array(
                description = "Detailed renovation scope items breaking down materials, pro labor, and DIY feasibility",
                items = Schema.obj(
                    properties = mapOf(
                        "category" to Schema.string(description = "Trade category e.g. Kitchen, Flooring, Paint, Bath, Electrical, Exterior"),
                        "title" to Schema.string(description = "Clear scope line item description"),
                        "materialCost" to Schema.double(description = "Estimated material cost in USD"),
                        "proLaborCost" to Schema.double(description = "Estimated licensed/pro labor cost in USD"),
                        "diyDifficulty" to Schema.string(description = "One of: Easy DIY, Weekend DIY, Moderate DIY, Pro Recommended, Licensed Trade Required"),
                        "recommendDiy" to Schema.boolean(description = "True if realistic for a beginner investor DIY"),
                        "notes" to Schema.string(description = "Practical spec or safety note")
                    )
                )
            )
        )
    )

    private fun estimateGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = estimateSchema
        maxOutputTokens = 6144
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryEstimateModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = estimateGenerationConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackEstimateModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = estimateGenerationConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val tutorialSchema = Schema.obj(
        properties = mapOf(
            "lessonTitle" to Schema.string(description = "Title of the beginner investor video tutorial"),
            "keyTakeaway" to Schema.string(description = "One-sentence executive takeaway"),
            "scenes" to Schema.array(
                description = "Exactly 4 short instructional storyboard scenes for the video player",
                items = Schema.obj(
                    properties = mapOf(
                        "sceneTitle" to Schema.string(description = "Short scene heading"),
                        "narrationScript" to Schema.string(description = "2-3 concise spoken sentences explaining the concept clearly"),
                        "visualDiagramHint" to Schema.string(description = "One of: DEAL_FUNNEL, BUDGET_STACK, ROI_CURVE, CONTRACTOR_CHECK"),
                        "actionChecklist" to Schema.array(
                            items = Schema.string(),
                            description = "2-3 actionable bullet points shown on screen"
                        ),
                        "durationSec" to Schema.integer(description = "Estimated scene duration in seconds (15-25)")
                    )
                )
            )
        )
    )

    private fun tutorialGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = tutorialSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryTutorialModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = tutorialGenerationConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackTutorialModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = tutorialGenerationConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val imageEditModel: GenerativeModel by lazy {
        // Do NOT set ThinkingLevel.LOW on gemini-nano-banana-2.1 (throws HTTP 400).
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun runJsonStreamWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        requestContent: com.google.firebase.ai.type.Content
    ): String {
        suspend fun collectStream(model: GenerativeModel): String {
            val buffer = StringBuilder()
            model.generateContentStream(requestContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            return buffer.toString()
        }

        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) { collectStream(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary structured model timed out; failing over to gemini-3.5-flash-lite", e)
            withTimeout(FALLBACK_TIMEOUT_MS) { collectStream(fallback) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary structured model transient error; failing over to gemini-3.5-flash-lite", e)
            withTimeout(FALLBACK_TIMEOUT_MS) { collectStream(fallback) }
        }
    }

    fun generateLocationAndPhotoEstimate(
        photoBitmap: Bitmap?,
        locationQuery: String,
        sector: PropertySector,
        scale: ProjectScale,
        sqft: Long,
        condition: ConditionTier,
        extraNotes: String
    ): Flow<AiEstimateState> = flow {
        emit(AiEstimateState.Loading)

        val (resolvedMult, resolvedRegion) = ProjectEstimatorEngine.resolveLocationMultiplier(locationQuery)
        val prompt = buildString {
            appendLine("Produce a realistic, itemized construction & renovation cost estimate in JSON.")
            appendLine("Location: ${locationQuery.ifBlank { "US National Average" }} (reference cost index ~$resolvedMult - $resolvedRegion).")
            appendLine("Sector & Scale: ${sector.label} — ${scale.label}")
            appendLine("Square Footage: $sqft sq ft")
            appendLine("Condition Tier: ${condition.label}")
            if (photoBitmap != null) {
                appendLine("IMPORTANT: Inspect the attached property/room photo closely! Call out visible wear, flooring, cabinets, paint, fixtures, electrical, or exterior items you actually observe in the photo inside observedConditionSummary and reflect them in lineItems.")
            } else {
                appendLine("No photo attached; base the scope on the location, sq ft, sector, scale, and condition tier.")
            }
            if (extraNotes.isNotBlank()) {
                appendLine("Owner/Contractor Notes: ${extraNotes.trim()}")
            }
            appendLine("Return 5 to 9 distinct trade line items separating materialCost and proLaborCost, with realistic DIY feasibility tags.")
        }

        val requestContent = content {
            if (photoBitmap != null) {
                image(photoBitmap)
            }
            text(prompt)
        }

        try {
            val jsonText = runJsonStreamWithFallback(primaryEstimateModel, fallbackEstimateModel, requestContent)
            if (jsonText.isBlank()) {
                emit(AiEstimateState.Error("AI Estimator returned an empty response. Please try again."))
                return@flow
            }
            val root = JSONObject(jsonText)
            val arr = root.optJSONArray("lineItems")
            val items = mutableListOf<EstimateLineItem>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val matCost = obj.optDouble("materialCost", 0.0).coerceAtLeast(0.0)
                    val labCost = obj.optDouble("proLaborCost", 0.0).coerceAtLeast(0.0)
                    items.add(
                        EstimateLineItem(
                            id = "ai_${i}_${System.currentTimeMillis() % 10000}",
                            category = obj.optString("category", "General").ifBlank { "General" },
                            title = obj.optString("title", "Scope Item ${i + 1}").ifBlank { "Scope Item ${i + 1}" },
                            materialCost = matCost,
                            proLaborCost = labCost,
                            diyDifficulty = obj.optString("diyDifficulty", "Weekend DIY"),
                            useDiy = obj.optBoolean("recommendDiy", false),
                            notes = obj.optString("notes", "")
                        )
                    )
                }
            }
            if (items.isEmpty()) {
                emit(AiEstimateState.Error("No line items parsed from AI response. Please retry."))
                return@flow
            }

            val output = AiEstimateOutput(
                title = root.optString("estimateTitle", "${scale.label} AI Estimate"),
                observedConditionSummary = root.optString("observedConditionSummary", ""),
                regionMultiplier = root.optDouble("regionMultiplier", resolvedMult).coerceIn(0.6, 2.5),
                estimatedWeeks = root.optLong("estimatedWeeks", 6L).coerceIn(1L, 104L),
                estimatedArvUplift = root.optDouble("estimatedArvUplift", 0.0).coerceAtLeast(0.0),
                items = items
            )
            emit(AiEstimateState.Success(output))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI Estimate timed out", e)
            emit(AiEstimateState.Error("AI estimate timed out. Please check your connection and try again."))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "AI Estimate quota exceeded", e)
            emit(AiEstimateState.Error("AI quota reached. Please wait a moment and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI Estimate failed", e)
            emit(AiEstimateState.Error(e.localizedMessage ?: "Failed to generate AI cost estimate."))
        }
    }

    fun generateAiVideoTutorial(
        stageTitle: String,
        topicPrompt: String,
        project: FlipProject?
    ): Flow<AiTutorialState> = flow {
        emit(AiTutorialState.Loading)

        val projContext = if (project != null) {
            "Active project context: '${project.title}' (${project.sectorEnum().label}, ${project.scaleEnum().label}, " +
                "Location: ${project.cityStateZip.ifBlank { project.address }}, Purchase: $${project.purchasePrice.toInt()}, " +
                "Rehab Budget: $${project.rehabBudget.toInt()}, Target ARV: $${project.arvEstimate.toInt()})."
        } else {
            "Tailor examples for a first-time real estate investor."
        }

        val prompt = """
            Create a clear, practical 4-scene beginner video tutorial script & visual storyboard for Project Buddy Partner Academy.
            Stage: $stageTitle
            Topic / Question: $topicPrompt
            $projContext
            Make the narration crisp, encouraging, actionable, and beginner-friendly (no jargon without explaining it).
        """.trimIndent()

        val requestContent = content { text(prompt) }

        try {
            val jsonText = runJsonStreamWithFallback(primaryTutorialModel, fallbackTutorialModel, requestContent)
            if (jsonText.isBlank()) {
                emit(AiTutorialState.Error("Tutorial generator returned empty content. Please retry."))
                return@flow
            }
            val root = JSONObject(jsonText)
            val arr = root.optJSONArray("scenes")
            val scenes = mutableListOf<AiTutorialScene>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val checklistArr = obj.optJSONArray("actionChecklist")
                    val checklist = buildList {
                        if (checklistArr != null) {
                            for (j in 0 until checklistArr.length()) {
                                val item = checklistArr.optString(j)
                                if (item.isNotBlank()) add(item)
                            }
                        }
                    }
                    scenes.add(
                        AiTutorialScene(
                            sceneTitle = obj.optString("sceneTitle", "Scene ${i + 1}"),
                            narrationScript = obj.optString("narrationScript", ""),
                            visualDiagramHint = obj.optString("visualDiagramHint", "DEAL_FUNNEL"),
                            actionChecklist = checklist,
                            durationSec = obj.optInt("durationSec", 18).coerceIn(8, 45)
                        )
                    )
                }
            }
            if (scenes.isEmpty()) {
                emit(AiTutorialState.Error("No tutorial scenes generated. Please try again."))
                return@flow
            }
            val lesson = AiTutorialLesson(
                lessonTitle = root.optString("lessonTitle", stageTitle),
                keyTakeaway = root.optString("keyTakeaway", ""),
                scenes = scenes
            )
            emit(AiTutorialState.Success(lesson))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI tutorial timed out", e)
            emit(AiTutorialState.Error("Tutorial generation timed out. Please retry."))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "AI tutorial quota exceeded", e)
            emit(AiTutorialState.Error("AI quota reached. Please wait a moment and retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI tutorial generation failed", e)
            emit(AiTutorialState.Error(e.localizedMessage ?: "Could not generate AI video tutorial."))
        }
    }

    fun streamListingWriteUp(
        project: FlipProject,
        tasks: List<FlipTask>,
        updates: List<DailyUpdate>,
        materials: List<MaterialItem>,
        finishes: List<FinishSpec>,
        photos: List<Bitmap>,
        audienceTone: String,
        extraNotes: String
    ): Flow<AiListingState> = flow {
        emit(AiListingState.Loading)

        val prompt = buildListingPrompt(
            project = project,
            tasks = tasks,
            updates = updates,
            materials = materials,
            finishes = finishes,
            audienceTone = audienceTone,
            extraNotes = extraNotes
        )

        val requestContent = content {
            photos.take(4).forEach { bmp ->
                image(bmp)
            }
            text(prompt)
        }

        suspend fun runStream(model: GenerativeModel): String {
            val accumulated = StringBuilder()
            model.generateContentStream(requestContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(AiListingState.Streaming(accumulated.toString()))
                }
            }
            return accumulated.toString()
        }

        try {
            val finalText = try {
                withTimeout(PRIMARY_TIMEOUT_MS) { runStream(primaryTextModel) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary listing model timed out; failing over to gemini-3.5-flash-lite", e)
                withTimeout(FALLBACK_TIMEOUT_MS) { runStream(fallbackTextModel) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw e
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary listing model transient failure; failing over to gemini-3.5-flash-lite", e)
                withTimeout(FALLBACK_TIMEOUT_MS) { runStream(fallbackTextModel) }
            }

            if (finalText.isNotBlank()) {
                emit(AiListingState.Success(finalText.trim()))
            } else {
                emit(AiListingState.Error("The AI model returned an empty listing draft. Please try again."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Listing generation timed out", e)
            emit(AiListingState.Error("Listing generation timed out. Check your connection and try again."))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Quota exceeded during listing generation", e)
            emit(AiListingState.Error("AI quota reached. Please wait a moment and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Listing generation failed", e)
            emit(AiListingState.Error(e.localizedMessage ?: "Listing generation failed."))
        }
    }

    suspend fun generateRenovationOrStagingImage(
        inputBitmap: Bitmap,
        designType: AiDesignType,
        instruction: String,
        finishes: List<FinishSpec>,
        sectorLabel: String = "Residential",
        scaleLabel: String = "Renovation"
    ): Result<Bitmap> {
        return try {
            val finishContext = finishes.take(8).joinToString("; ") { f ->
                "${f.room} ${f.categoryEnum().label}: ${f.brand} ${f.productName}" +
                    if (f.colorCode.isNotBlank()) " (${f.colorCode})" else ""
            }
            val spaceContext = "$sectorLabel ($scaleLabel)"

            val fullPrompt = when (designType) {
                AiDesignType.RENO_EXTERIOR -> buildString {
                    append("Photorealistic architectural exterior renovation visualization for a $spaceContext property based on this exact 'before' photo. ")
                    append("Preserve the underlying roofline, lot perspective, and footprint while applying these updates: ")
                    append(instruction.trim())
                    if (finishContext.isNotBlank()) {
                        append(". Incorporate saved finishes where relevant: $finishContext.")
                    }
                    append(" Crisp daylight photography, natural shadows, clean curb appeal.")
                }

                AiDesignType.RENO_INTERIOR -> buildString {
                    append("Photorealistic interior remodel visualization based on this exact 'before' room photo. ")
                    append("Preserve room geometry, windows, and camera angle while applying these renovation upgrades: ")
                    append(instruction.trim())
                    if (finishContext.isNotBlank()) {
                        append(". Apply these saved project finishes/colors: $finishContext.")
                    }
                    append(" Natural architectural lighting, clean finished craftsmanship.")
                }

                AiDesignType.VIRTUAL_STAGE_ROOM -> buildString {
                    append("Photorealistic virtual staging of this room photo. ")
                    append("Keep all walls, windows, flooring, and room proportions untouched while furnishing and styling the space: ")
                    append(instruction.trim())
                    append(". Balanced warm real-estate photography lighting, natural shadows under furniture.")
                }

                AiDesignType.VIRTUAL_STAGE_FLOORPLAN -> buildString {
                    append("Transform this floor plan image/sketch into a clean, top-down virtually staged architectural 3D floor plan rendering. ")
                    append("Preserve room walls, doors, and layout proportions while furnishing every room clearly (sofas, beds, dining, kitchen island, rugs, greenery): ")
                    append(instruction.trim())
                    if (finishContext.isNotBlank()) {
                        append(". Coordinate palette with saved finishes: $finishContext.")
                    }
                }

                AiDesignType.LISTING_COPY -> instruction
            }

            val generated = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = imageEditModel.generateContent(
                    content {
                        image(inputBitmap)
                        text(fullPrompt)
                    }
                )
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }

            if (generated != null) {
                Result.success(generated)
            } else {
                Result.failure(IllegalStateException("Model did not return an output image."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out after 60s", e)
            Result.failure(IllegalStateException("Image generation timed out after 60 seconds. Please retry."))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Image generation quota/Blaze error", e)
            Result.failure(IllegalStateException("Image generation quota reached or requires Firebase Blaze plan."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "AI image generation failed."))
        }
    }

    private fun buildListingPrompt(
        project: FlipProject,
        tasks: List<FlipTask>,
        updates: List<DailyUpdate>,
        materials: List<MaterialItem>,
        finishes: List<FinishSpec>,
        audienceTone: String,
        extraNotes: String
    ): String = buildString {
        appendLine("Create a complete real estate listing write-up for this property.")
        appendLine("Tone / Goal: $audienceTone")
        appendLine()
        appendLine("PROPERTY SPECS:")
        appendLine("- Title: ${project.title}")
        appendLine("- Sector & Scope: ${project.sectorEnum().label} • ${project.scaleEnum().label}${if (project.unitCount > 1) " (${project.unitCount} rooms/units)" else ""}")
        appendLine("- Address: ${project.address}, ${project.cityStateZip}")
        if (project.mlsNumber.isNotBlank()) appendLine("- MLS #: ${project.mlsNumber}")
        appendLine("- Beds: ${if (project.beds > 0) project.beds else "N/A"} | Baths: ${if (project.baths > 0) project.baths else "N/A"} | Sq Ft: ${if (project.sqft > 0) project.sqft else "N/A"}")
        if (project.yearBuilt > 0) appendLine("- Year Built: ${project.yearBuilt}")
        if (project.arvEstimate > 0) appendLine("- Target List / ARV: $${project.arvEstimate.toInt()}")
        appendLine()

        val completedTasks = tasks.filter { it.status == "DONE" || it.status == "TODAY" }
        appendLine("COMPLETED SCOPE OF WORK:")
        if (completedTasks.isEmpty() && updates.isEmpty()) {
            appendLine("- General interior & exterior flip renovation")
        } else {
            completedTasks.take(15).forEach { appendLine("- [Task] ${it.title} (${it.phase})") }
            updates.take(10).forEach { appendLine("- [${it.tradeCategory}] ${it.doneToday}") }
        }
        appendLine()

        if (materials.isNotEmpty()) {
            appendLine("INSTALLED / SPECIFIED MATERIALS:")
            materials.take(12).forEach { appendLine("- ${it.name} (${it.category})") }
            appendLine()
        }

        if (finishes.isNotEmpty()) {
            appendLine("SAVED PAINT COLORS & FINISHES:")
            finishes.take(12).forEach { f ->
                appendLine("- ${f.room} (${f.categoryEnum().label}): ${f.brand} ${f.productName} ${f.colorCode} ${f.sheenOrFinish}".trim())
            }
            appendLine()
        }

        if (extraNotes.isNotBlank()) {
            appendLine("ADDITIONAL HIGHLIGHTS FROM OWNER/CONTRACTOR:")
            appendLine(extraNotes.trim())
            appendLine()
        }

        appendLine("OUTPUT FORMAT (clean plain text with clear headings):")
        appendLine("1. Catchy Listing Headline")
        appendLine("2. Full MLS Public Remarks (2 engaging paragraphs highlighting the attached photos & renovations)")
        appendLine("3. Key Upgrades & Finishes (5-7 concise bullet points)")
        appendLine("4. Social Media / Investor Highlight Caption")
    }
}
