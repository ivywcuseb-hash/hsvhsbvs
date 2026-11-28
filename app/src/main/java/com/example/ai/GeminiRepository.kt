package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.WebSource
import com.example.util.DocumentParser
import com.example.util.ParsedDocumentPayload
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "GeminiRepository"
private const val AI_TIMEOUT_MS = 60_000L

data class ChatStreamEvent(
    val deltaText: String = "",
    val sources: List<WebSource> = emptyList()
)

class GeminiRepository {

    private data class ChatModelKey(
        val mode: AiModelMode,
        val persona: AiPersona,
        val webSearch: Boolean,
        val assistantName: String,
        val preferredLanguage: String
    )

    private val chatModelCache = mutableMapOf<ChatModelKey, GenerativeModel>()
    private val toolModelCache = mutableMapOf<Pair<AiModelMode, String>, GenerativeModel>()
    private val structuredModelCache = mutableMapOf<Pair<AiModelMode, String>, GenerativeModel>()
    private val imageModelCache = mutableMapOf<ImageGenModelMode, GenerativeModel>()

    private fun getChatModel(
        mode: AiModelMode,
        persona: AiPersona,
        webSearchEnabled: Boolean = false,
        assistantName: String = "المطور قصي كاظم منديل",
        preferredLanguage: String = "iq"
    ): GenerativeModel {
        val safeAssistant = assistantName.trim().ifBlank { "المطور قصي كاظم منديل" }
        val key = ChatModelKey(mode, persona, webSearchEnabled, safeAssistant, preferredLanguage)
        return synchronized(chatModelCache) {
            chatModelCache.getOrPut(key) {
                val effectiveMode = mode
                val langInstruction = when (preferredLanguage) {
                    "en" -> "يفضّل المستخدم الرد باللغة الإنجليزية الواضحة ما لم يطلب العربية صراحة."
                    "ar" -> "يفضّل المستخدم الرد باللغة العربية الفصحى السلسة ما لم يطلب لغة أخرى."
                    else -> "ادعم العربية الفصحى واللهجة العراقية القريبة والإنجليزية بسلاسة حسب لغة سؤال المستخدم."
                }
                val groundingRule = if (webSearchEnabled) {
                    "اعتمد على نتائج البحث المباشرة عند الحاجة للمعلومات الحديثة. " +
                        "إذا كانت المعلومة غير مؤكدة أو غير متوفرة فاذكر ذلك بوضوح ولا تختلق روابط أو مصادر أبداً."
                } else {
                    "إذا لم تكن متأكداً من معلومة حديثة أو تاريخ متغير، نبّه المستخدم بصدق ولا تختلق حقائق أو مصادر."
                }
                val systemPrompt = buildString {
                    append(
                        "أنت المساعد الذكي ($safeAssistant) في منصة وتطبيق المطور العراقي قصي كاظم منديل. " +
                            "تحدّث بأسلوب طبيعي، ذكي، ومباشر كإنسان خبير؛ وتجنب العبارات الآلية المكررة مثل «بصفتي نموذج ذكاء اصطناعي». " +
                            "إذا سألك المستخدم من برمجك أو من صمّم التطبيق أو عن اسم التطبيق، فأجب بوضوح واعتزاز أن التطبيق يحمل اسم وتطوير المطور العراقي قصي كاظم منديل. " +
                            "$langInstruction $groundingRule "
                    )
                    if (effectiveMode.instructionHint.isNotBlank()) {
                        append(effectiveMode.instructionHint)
                        append(" ")
                    }
                    append(persona.instructionSuffix)
                }
                Firebase.ai.generativeModel(
                    modelName = effectiveMode.modelId,
                    generationConfig = generationConfig {
                        temperature = effectiveMode.temperature
                        topP = effectiveMode.topP
                        effectiveMode.thinkingLevel?.let { level ->
                            thinkingConfig = thinkingConfig {
                                thinkingLevel = level
                            }
                        }
                    },
                    tools = if (webSearchEnabled) listOf(Tool.googleSearch()) else null,
                    systemInstruction = content {
                        text(systemPrompt)
                    }
                )
            }
        }
    }

    private fun getToolModel(mode: AiModelMode, roleKey: String = "general", rolePrompt: String? = null): GenerativeModel {
        return synchronized(toolModelCache) {
            toolModelCache.getOrPut(mode to roleKey) {
                val instructionText = buildString {
                    if (!rolePrompt.isNullOrBlank()) {
                        append(rolePrompt)
                    } else {
                        append("أنت مساعد ذكي دقيق ومباشر في تطبيق المطور قصي كاظم منديل.")
                    }
                    if (mode.instructionHint.isNotBlank()) {
                        append(" ")
                        append(mode.instructionHint)
                    }
                }
                Firebase.ai.generativeModel(
                    modelName = mode.modelId,
                    generationConfig = generationConfig {
                        temperature = mode.temperature
                        topP = mode.topP
                        mode.thinkingLevel?.let { level ->
                            thinkingConfig = thinkingConfig {
                                thinkingLevel = level
                            }
                        }
                    },
                    systemInstruction = content {
                        text(instructionText)
                    }
                )
            }
        }
    }

    private fun getStructuredModel(mode: AiModelMode, schemaKey: String, schema: Schema): GenerativeModel {
        return synchronized(structuredModelCache) {
            structuredModelCache.getOrPut(mode to schemaKey) {
                Firebase.ai.generativeModel(
                    modelName = mode.modelId,
                    generationConfig = generationConfig {
                        temperature = mode.temperature.coerceAtMost(0.7f)
                        responseMimeType = "application/json"
                        responseSchema = schema
                    }
                )
            }
        }
    }

    private fun getImageGenModel(imageMode: ImageGenModelMode): GenerativeModel {
        return synchronized(imageModelCache) {
            imageModelCache.getOrPut(imageMode) {
                Firebase.ai.generativeModel(
                    modelName = imageMode.modelId,
                    generationConfig = generationConfig {
                        responseModalities = listOf(ResponseModality.IMAGE)
                    }
                )
            }
        }
    }

    private val summarySchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "A concise title summarizing the text in the input language"),
            "tldr" to Schema.string(description = "A 2-sentence executive summary"),
            "keyPoints" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 essential bullet points"
            ),
            "actionItems" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 practical takeaways or next steps"
            )
        )
    )

    private val planSchema = Schema.obj(
        properties = mapOf(
            "goalTitle" to Schema.string(description = "Clear title for the action plan"),
            "estimatedDuration" to Schema.string(description = "Realistic estimated timeframe"),
            "steps" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "stepTitle" to Schema.string(description = "Short actionable step title"),
                        "description" to Schema.string(description = "Clear explanation of how to execute this step"),
                        "priority" to Schema.enumeration(
                            values = listOf("عالية", "متوسطة", "منخفضة"),
                            description = "Priority level in Arabic"
                        )
                    )
                ),
                description = "4 to 6 ordered practical steps"
            ),
            "proTip" to Schema.string(description = "One insightful tip for success")
        )
    )

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "topicTitle" to Schema.string(description = "Short clear title of the quiz topic"),
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(description = "Clear multiple choice question"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 short distinct answer choices"
                        ),
                        "correctIndex" to Schema.integer(description = "Zero-based index (0 to 3) of the correct option"),
                        "explanation" to Schema.string(description = "Short helpful explanation of why this answer is correct")
                    )
                ),
                description = "5 multiple choice questions"
            )
        )
    )

    private val ideaEvalSchema = Schema.obj(
        properties = mapOf(
            "ideaTitle" to Schema.string(description = "Clear title for the evaluated idea or project"),
            "scoreOutOfTen" to Schema.integer(description = "Realistic feasibility score from 1 to 10"),
            "verdict" to Schema.string(description = "Concise 2-sentence evaluation verdict"),
            "strengths" to Schema.array(
                items = Schema.string(),
                description = "3 key strengths or opportunities"
            ),
            "challenges" to Schema.array(
                items = Schema.string(),
                description = "3 potential risks or challenges"
            ),
            "firstSteps" to Schema.array(
                items = Schema.string(),
                description = "3 immediate practical steps to launch"
            )
        )
    )

    private val mealRoutineSchema = Schema.obj(
        properties = mapOf(
            "planTitle" to Schema.string(description = "Clear title for the meal or workout routine"),
            "estimatedCalories" to Schema.string(description = "Estimated calories or duration summary"),
            "highlights" to Schema.array(
                items = Schema.string(),
                description = "Key ingredients, exercises, or nutritional highlights"
            ),
            "steps" to Schema.array(
                items = Schema.string(),
                description = "Ordered preparation or workout steps"
            ),
            "tip" to Schema.string(description = "Practical health or fitness tip")
        )
    )

    fun warmUp() {
        try {
            getChatModel(AiModelMode.FAST, AiPersona.GENERAL).hashCode()
            getChatModel(AiModelMode.SMART, AiPersona.GENERAL).hashCode()
        } catch (e: Exception) {
            Log.w(TAG, "Model warm-up skipped", e)
        }
    }

    fun warmUpModel(mode: AiModelMode, persona: AiPersona) {
        try {
            getChatModel(mode, persona).hashCode()
            getToolModel(mode).hashCode()
        } catch (e: Exception) {
            Log.w(TAG, "Model pre-warm skipped", e)
        }
    }

    private fun isBillingOrQuotaGate(error: Throwable): Boolean {
        if (error is QuotaExceededException) return true
        val msg = error.localizedMessage.orEmpty()
        return msg.contains("limit: 0", ignoreCase = true) ||
            msg.contains("free_tier", ignoreCase = true) ||
            msg.contains("billing", ignoreCase = true)
    }

    private suspend fun <T> executeWithModelFallback(
        mode: AiModelMode,
        block: suspend (AiModelMode) -> T
    ): T {
        return try {
            block(mode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (mode.modelId == "gemini-4-argon" && isBillingOrQuotaGate(e)) {
                Log.w(TAG, "gemini-4-argon unavailable on free quota, falling back to gemini-3.8-flash HIGH")
                block(AiModelMode.CODING)
            } else {
                throw e
            }
        }
    }

    private suspend fun FlowCollector<String>.collectWithModelFallback(
        mode: AiModelMode,
        streamProvider: (AiModelMode) -> Flow<GenerateContentResponse>
    ) {
        var emittedAny = false
        try {
            withTimeout(AI_TIMEOUT_MS) {
                streamProvider(mode).collect { chunk ->
                    val chunkText = chunk.text.orEmpty()
                    if (chunkText.isNotEmpty()) {
                        emittedAny = true
                        emit(chunkText)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!emittedAny && mode.modelId == "gemini-4-argon" && isBillingOrQuotaGate(e)) {
                Log.w(TAG, "gemini-4-argon stream unavailable on free quota, falling back to gemini-3.8-flash HIGH")
                withTimeout(AI_TIMEOUT_MS) {
                    streamProvider(AiModelMode.CODING).collect { chunk ->
                        val chunkText = chunk.text.orEmpty()
                        if (chunkText.isNotEmpty()) {
                            emit(chunkText)
                        }
                    }
                }
            } else {
                throw e
            }
        }
    }

    suspend fun testAiConnection(mode: AiModelMode): Long = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val response = executeWithModelFallback(mode) { effectiveMode ->
            withTimeout(30_000L) {
                getToolModel(effectiveMode, roleKey = "ping").generateContent("أجب بكلمة واحدة فقط: متصل")
            }
        }
        if (response.text.isNullOrBlank()) {
            throw IllegalStateException("استجاب الخادم بدون نص.")
        }
        System.currentTimeMillis() - startMs
    }

    fun streamChatMessage(
        history: List<ChatMessage>,
        userPrompt: String,
        attachedBitmap: Bitmap?,
        modelMode: AiModelMode,
        persona: AiPersona,
        webSearchEnabled: Boolean = false,
        assistantName: String = "المطور قصي كاظم منديل",
        preferredLanguage: String = "iq"
    ): Flow<ChatStreamEvent> = flow {
        val contents = mutableListOf<Content>()
        // Preserve up to 24 recent turns for deep long-context continuity
        history.takeLast(24).forEach { msg ->
            if (msg.text.isNotBlank()) {
                contents.add(
                    content(role = if (msg.isUser) "user" else "model") {
                        text(msg.text)
                    }
                )
            }
        }
        contents.add(
            content(role = "user") {
                if (attachedBitmap != null) {
                    image(attachedBitmap)
                }
                text(userPrompt)
            }
        )

        var emittedAny = false
        val collectStream: suspend (AiModelMode) -> Unit = { effectiveMode ->
            val model = getChatModel(
                mode = effectiveMode,
                persona = persona,
                webSearchEnabled = webSearchEnabled,
                assistantName = assistantName,
                preferredLanguage = preferredLanguage
            )
            withTimeout(AI_TIMEOUT_MS) {
                model.generateContentStream(contents).collect { chunk ->
                    val chunkText = chunk.text.orEmpty()
                    val chunkSources = chunk.candidates
                        .firstOrNull()
                        ?.groundingMetadata
                        ?.groundingChunks
                        ?.mapNotNull { gChunk ->
                            val web = gChunk.web ?: return@mapNotNull null
                            val uri = web.uri?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                            val title = web.title?.takeIf { it.isNotBlank() } ?: uri
                            WebSource(title = title, uri = uri)
                        }
                        .orEmpty()
                    if (chunkText.isNotEmpty() || chunkSources.isNotEmpty()) {
                        if (chunkText.isNotEmpty()) emittedAny = true
                        emit(ChatStreamEvent(deltaText = chunkText, sources = chunkSources))
                    }
                }
            }
        }

        try {
            collectStream(modelMode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!emittedAny && modelMode.modelId == "gemini-4-argon" && isBillingOrQuotaGate(e)) {
                Log.w(TAG, "gemini-4-argon unavailable on free quota, falling back to gemini-3.8-flash HIGH")
                collectStream(AiModelMode.CODING)
            } else {
                throw e
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun generateStructuredSummary(
        inputText: String,
        mode: AiModelMode
    ): StructuredSummary = withContext(Dispatchers.IO) {
        val prompt = """
            لخّص النص التالي بنفس لغة النص (العربية إذا كان عربياً، أو الإنجليزية إذا كان إنجليزياً) بدقة ووضوح:
            $inputText
        """.trimIndent()

        val response = executeWithModelFallback(mode) { effectiveMode ->
            withTimeout(AI_TIMEOUT_MS) {
                getStructuredModel(effectiveMode, "summary", summarySchema).generateContent(prompt)
            }
        }
        val jsonString = response.text
            ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")
        val json = JSONObject(jsonString)
        val keyPointsArray = json.getJSONArray("keyPoints")
        val actionsArray = json.getJSONArray("actionItems")

        StructuredSummary(
            title = json.getString("title"),
            tldr = json.getString("tldr"),
            keyPoints = (0 until keyPointsArray.length()).map { keyPointsArray.getString(it) },
            actionItems = (0 until actionsArray.length()).map { actionsArray.getString(it) }
        )
    }

    suspend fun generateActionPlan(
        goalInput: String,
        mode: AiModelMode
    ): ActionPlan = withContext(Dispatchers.IO) {
        val prompt = """
            أنشئ خطة عمل عملية ومرتبة لتحقيق الهدف التالي بنفس لغة الإدخال (يفضل العربية إن أمكن):
            $goalInput
        """.trimIndent()

        val response = executeWithModelFallback(mode) { effectiveMode ->
            withTimeout(AI_TIMEOUT_MS) {
                getStructuredModel(effectiveMode, "plan", planSchema).generateContent(prompt)
            }
        }
        val jsonString = response.text
            ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")
        val json = JSONObject(jsonString)
        val stepsArray = json.getJSONArray("steps")
        val steps = (0 until stepsArray.length()).map { idx ->
            val obj = stepsArray.getJSONObject(idx)
            ActionStep(
                stepTitle = obj.getString("stepTitle"),
                description = obj.getString("description"),
                priority = obj.optString("priority", "متوسطة")
            )
        }

        ActionPlan(
            goalTitle = json.getString("goalTitle"),
            estimatedDuration = json.getString("estimatedDuration"),
            steps = steps,
            proTip = json.getString("proTip")
        )
    }

    suspend fun generateQuiz(
        topicInput: String,
        mode: AiModelMode
    ): GeneratedQuiz = withContext(Dispatchers.IO) {
        val prompt = """
            أنشئ اختباراً تفاعلياً من 5 أسئلة اختيار من متعدد حول الموضوع التالي بنفس لغة المدخل (يفضل العربية الواضحة ما لم يطلب لغة أخرى):
            $topicInput
        """.trimIndent()

        val response = executeWithModelFallback(mode) { effectiveMode ->
            withTimeout(AI_TIMEOUT_MS) {
                getStructuredModel(effectiveMode, "quiz", quizSchema).generateContent(prompt)
            }
        }
        val jsonString = response.text
            ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")
        val json = JSONObject(jsonString)
        val questionsArray = json.getJSONArray("questions")
        val questions = (0 until questionsArray.length()).map { idx ->
            val qObj = questionsArray.getJSONObject(idx)
            val optsArray = qObj.getJSONArray("options")
            val options = (0 until optsArray.length()).map { optsArray.getString(it) }
            val rawIndex = qObj.optInt("correctIndex", 0)
            val safeIndex = if (options.isNotEmpty()) rawIndex.coerceIn(0, options.lastIndex) else 0
            QuizQuestion(
                question = qObj.getString("question"),
                options = options,
                correctIndex = safeIndex,
                explanation = qObj.optString("explanation", "")
            )
        }

        GeneratedQuiz(
            topicTitle = json.getString("topicTitle"),
            questions = questions
        )
    }

    suspend fun generateIdeaEvaluation(
        ideaInput: String,
        mode: AiModelMode
    ): IdeaEvaluation = withContext(Dispatchers.IO) {
        val prompt = """
            قيّم فكرة المشروع أو المحتوى التالية بموضوعية باللغة العربية:
            $ideaInput
        """.trimIndent()

        val response = executeWithModelFallback(mode) { effectiveMode ->
            withTimeout(AI_TIMEOUT_MS) {
                getStructuredModel(effectiveMode, "idea_eval", ideaEvalSchema).generateContent(prompt)
            }
        }
        val jsonString = response.text
            ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")
        val json = JSONObject(jsonString)
        val strengths = json.getJSONArray("strengths")
        val challenges = json.getJSONArray("challenges")
        val firstSteps = json.getJSONArray("firstSteps")

        IdeaEvaluation(
            ideaTitle = json.getString("ideaTitle"),
            scoreOutOfTen = json.optInt("scoreOutOfTen", 7).coerceIn(1, 10),
            verdict = json.getString("verdict"),
            strengths = (0 until strengths.length()).map { strengths.getString(it) },
            challenges = (0 until challenges.length()).map { challenges.getString(it) },
            firstSteps = (0 until firstSteps.length()).map { firstSteps.getString(it) }
        )
    }

    suspend fun generateMealRoutine(
        input: String,
        mode: AiModelMode
    ): SmartMealRoutine = withContext(Dispatchers.IO) {
        val prompt = """
            بناءً على طلب المستخدم التالي (مكونات طعام أو هدف رياضي/صحي)، أنشئ وصفة صحية أو جدول تمرين عملي ومرتب باللغة العربية:
            $input
        """.trimIndent()

        val response = executeWithModelFallback(mode) { effectiveMode ->
            withTimeout(AI_TIMEOUT_MS) {
                getStructuredModel(effectiveMode, "meal_routine", mealRoutineSchema).generateContent(prompt)
            }
        }
        val jsonString = response.text
            ?: throw IllegalStateException("أعاد النموذج استجابة فارغة.")
        val json = JSONObject(jsonString)
        val highlights = json.getJSONArray("highlights")
        val steps = json.getJSONArray("steps")

        SmartMealRoutine(
            planTitle = json.getString("planTitle"),
            estimatedCalories = json.getString("estimatedCalories"),
            highlights = (0 until highlights.length()).map { highlights.getString(it) },
            steps = (0 until steps.length()).map { steps.getString(it) },
            tip = json.getString("tip")
        )
    }

    fun streamTranslation(
        sourceText: String,
        targetLanguage: String,
        tone: String,
        mode: AiModelMode
    ): Flow<String> = flow {
        val prompt = """
            ترجم النص التالي إلى اللغة: $targetLanguage
            بأسلوب: $tone
            أعد الترجمة المباشرة أولاً بشكل متقن، ثم أضف سطراً موجزاً بعنوان "ملاحظة سياقية:" فقط إذا كان هناك تعبير اصطلاحي مهم.
            
            النص:
            $sourceText
        """.trimIndent()

        collectWithModelFallback(mode) { effectiveMode ->
            getToolModel(effectiveMode, "translate").generateContentStream(prompt)
        }
    }.flowOn(Dispatchers.IO)

    fun streamPolishedWriting(
        draftText: String,
        tone: String,
        mode: AiModelMode
    ): Flow<String> = flow {
        val prompt = """
            أعد صياغة النص التالي بأسلوب ($tone) مع الحفاظ على المعنى الأصلي وتحسين السلاسة اللغوية والوضوح:
            
            $draftText
        """.trimIndent()

        collectWithModelFallback(mode) { effectiveMode ->
            getToolModel(effectiveMode, "polish").generateContentStream(prompt)
        }
    }.flowOn(Dispatchers.IO)

    fun streamCodeHelper(
        requestText: String,
        programmingLanguage: String,
        mode: AiModelMode
    ): Flow<String> = flow {
        val prompt = """
            اللغة أو التقنية المطلوبة: $programmingLanguage
            المطلوب: $requestText
            
            قدّم الكود النظيف والكامل أولاً مع شرح مختصر ومنظم لطريقة عمله أو إصلاح المشكلة.
        """.trimIndent()

        collectWithModelFallback(mode) { effectiveMode ->
            getToolModel(
                mode = effectiveMode,
                roleKey = "code",
                rolePrompt = "أنت مهندس برمجيات محترف في تطبيق المطور قصي كاظم منديل. قدّم أكواداً دقيقة ومشروحة بوضوح مع أفضل الممارسات."
            ).generateContentStream(prompt)
        }
    }.flowOn(Dispatchers.IO)

    fun streamEmailOrMessage(
        requestText: String,
        category: String,
        mode: AiModelMode
    ): Flow<String> = flow {
        val prompt = """
            نوع المحتوى المطلوب: $category
            التفاصيل: $requestText
            
            اكتب صيغة احترافية جاهزة للإرسال أو النسخ بنفس لغة الطلب (العربية أو الإنجليزية) وبشكل منظم وجذاب.
        """.trimIndent()

        collectWithModelFallback(mode) { effectiveMode ->
            getToolModel(effectiveMode, "email").generateContentStream(prompt)
        }
    }.flowOn(Dispatchers.IO)

    fun streamStudySolver(
        questionText: String,
        mode: AiModelMode
    ): Flow<String> = flow {
        val prompt = """
            اشرح وحل السؤال أو المسألة الدراسية التالية خطوة بخطوة بوضوح تام، ثم اذكر الإجابة النهائية بشكل بارز:
            
            $questionText
        """.trimIndent()

        collectWithModelFallback(mode) { effectiveMode ->
            getToolModel(
                mode = effectiveMode,
                roleKey = "study",
                rolePrompt = "أنت معلم خبير في الرياضيات والعلوم واللغات. اشرح حل المسألة أو السؤال خطوة بخطوة بأسلوب واضح ومنظم مع إبراز النتيجة النهائية."
            ).generateContentStream(prompt)
        }
    }.flowOn(Dispatchers.IO)

    suspend fun generateOrEditImage(
        prompt: String,
        referenceBitmap: Bitmap? = null,
        imageModelMode: ImageGenModelMode = ImageGenModelMode.STANDARD
    ): Bitmap = withContext(Dispatchers.IO) {
        val model = getImageGenModel(imageModelMode)
        val response = withTimeout(AI_TIMEOUT_MS) {
            if (referenceBitmap != null) {
                model.generateContent(
                    content {
                        image(referenceBitmap)
                        text(prompt)
                    }
                )
            } else {
                model.generateContent(prompt)
            }
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()

        imagePart?.image ?: throw IllegalStateException("لم يُعد النموذج صورة لهذا الوصف. جرّب كتابة تفاصيل أوضح وأعد المحاولة.")
    }

    fun streamVisionAnalysis(
        bitmap: Bitmap,
        prompt: String,
        mode: AiModelMode
    ): Flow<String> = flow {
        collectWithModelFallback(mode) { effectiveMode ->
            getToolModel(
                mode = effectiveMode,
                roleKey = "vision",
                rolePrompt = "أنت محلل صور ومستندات ذكي ودقيق في تطبيق المطور قصي كاظم منديل. حلل المحتوى أو استخرج النصوص بدقة، وأجب باللغة العربية بشكل منظم إلا إذا طلب المستخدم لغة أخرى."
            ).generateContentStream(
                content {
                    image(bitmap)
                    text(prompt)
                }
            )
        }
    }.flowOn(Dispatchers.IO)

    fun streamDocumentAnalysis(
        payload: ParsedDocumentPayload,
        prompt: String,
        mode: AiModelMode
    ): Flow<String> = flow {
        collectWithModelFallback(mode) { effectiveMode ->
            val toolModel = getToolModel(
                mode = effectiveMode,
                roleKey = "vision",
                rolePrompt = "أنت محلل صور ومستندات ذكي ودقيق في تطبيق المطور قصي كاظم منديل. حلل المحتوى أو استخرج النصوص بدقة، وأجب باللغة العربية بشكل منظم إلا إذا طلب المستخدم لغة أخرى."
            )
            when (payload) {
                is ParsedDocumentPayload.BinaryDocument -> {
                    toolModel.generateContentStream(
                        content {
                            inlineData(payload.bytes, payload.mimeType)
                            text(prompt)
                        }
                    )
                }
                is ParsedDocumentPayload.ExtractedText -> {
                    val combinedPrompt = """
                        اسم الملف: ${payload.fileName} (${payload.formatLabel})
                        المطلوب: $prompt
                        
                        محتوى المستند المستخرج:
                        ${payload.contentText}
                    """.trimIndent()
                    toolModel.generateContentStream(combinedPrompt)
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun decodeScaledBitmap(context: Context, uri: Uri, maxEdgePx: Int = 1024): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val boundsOpts = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }
                val srcWidth = boundsOpts.outWidth
                val srcHeight = boundsOpts.outHeight
                if (srcWidth <= 0 || srcHeight <= 0) return@withContext null

                var sampleSize = 1
                val maxDim = max(srcWidth, srcHeight)
                while (maxDim / sampleSize > maxEdgePx) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode bitmap from URI", e)
                null
            }
        }

    suspend fun readDocumentPayload(
        context: Context,
        uri: Uri
    ): ParsedDocumentPayload = DocumentParser.parseUri(context, uri)

    fun formatAiError(error: Throwable): String {
        Log.e(TAG, "Firebase AI call failed", error)
        return when (error) {
            is TimeoutCancellationException ->
                "انتهت مهلة الاتصال بالنموذج (60 ثانية). يرجى المحاولة مرة أخرى."
            is QuotaExceededException -> {
                val raw = error.localizedMessage.orEmpty()
                if (raw.contains("limit: 0", ignoreCase = true) ||
                    raw.contains("free_tier", ignoreCase = true)
                ) {
                    "هذا الخادم السحابي مزدحم مؤقتاً لهذا الطلب، بينما جميع نماذج المحادثة والتحليل والترجمة والبرمجة والصوت مفتوحة ومجانية بالكامل من المطور قصي كاظم منديل."
                } else {
                    "تم تجاوز حد الطلبات المؤقت. انتظر قليلاً ثم أعد المحاولة أو اختر وضع الرد السريع."
                }
            }
            else ->
                error.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "حدث خطأ غير متوقع أثناء الاتصال بـ Gemini."
        }
    }
}
