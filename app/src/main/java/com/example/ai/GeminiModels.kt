package com.example.ai

import android.graphics.Bitmap
import android.net.Uri
import com.example.data.WebSource
import com.google.firebase.ai.type.ThinkingLevel
import java.util.UUID

enum class AppTab(val route: String) {
    CHAT("chat"),
    STUDIO("studio"),
    VISION("vision"),
    TOOLKIT("toolkit")
}

enum class AiModelMode(
    val modelId: String,
    val modelDisplayName: String,
    val badgeText: String,
    val labelAr: String,
    val descAr: String,
    val temperature: Float,
    val topP: Float = 0.9f,
    val thinkingLevel: ThinkingLevel? = null,
    val instructionHint: String = ""
) {
    FAST(
        modelId = "gemini-3.5-flash-lite",
        modelDisplayName = "Gemini 3.5 Lite",
        badgeText = "سريع",
        labelAr = "رد فوري",
        descAr = "إجابات فورية وخفيفة للأسئلة اليومية",
        temperature = 0.6f,
        thinkingLevel = null
    ),
    SMART(
        modelId = "gemini-3.8-flash",
        modelDisplayName = "Gemini 3.8 Flash",
        badgeText = "متوازن",
        labelAr = "متوازن",
        descAr = "النموذج الافتراضي القوي للذكاء والسرعة",
        temperature = 0.7f,
        thinkingLevel = ThinkingLevel.LOW
    ),
    PRECISE(
        modelId = "gemini-3.8-flash",
        modelDisplayName = "Gemini 3.8 • منطقي",
        badgeText = "منطقي",
        labelAr = "دقيق",
        descAr = "تفكير متوسط ودقة عالية للحقائق والأرقام",
        temperature = 0.12f,
        topP = 0.8f,
        thinkingLevel = ThinkingLevel.MEDIUM,
        instructionHint = "اعتمد الدقة المنطقية الصارمة والحقائق الواضحة وتجنب الإطالة أو التخمين."
    ),
    CREATIVE(
        modelId = "gemini-3.8-flash",
        modelDisplayName = "Gemini 3.8 • إبداعي",
        badgeText = "أدبي",
        labelAr = "إبداعي",
        descAr = "صياغة راقية وأفكار مبتكرة وأسلوب أدبي",
        temperature = 1.0f,
        topP = 0.95f,
        thinkingLevel = ThinkingLevel.LOW,
        instructionHint = "أبدع في الصياغة وابتكر أفكاراً جذابة وبأسلوب طبيعي غني."
    ),
    CODING(
        modelId = "gemini-3.8-flash",
        modelDisplayName = "Gemini 3.8 • عميق",
        badgeText = "أكواد",
        labelAr = "برمجة",
        descAr = "تفكير برمجي عميق لكتابة وتصحيح الأكواد",
        temperature = 0.15f,
        topP = 0.85f,
        thinkingLevel = ThinkingLevel.HIGH,
        instructionHint = "ركّز على تقديم أكواد احترافية نظيفة، خالية من الأخطاء، ومشروحة بوضوح."
    ),
    DEEP(
        modelId = "gemini-4-argon",
        modelDisplayName = "Gemini 4 Argon",
        badgeText = "أقوى نموذج",
        labelAr = "تحليلي فائق",
        descAr = "أقوى نموذج للتحليل المعقد والرياضيات والهندسة",
        temperature = 0.25f,
        topP = 0.85f,
        thinkingLevel = ThinkingLevel.HIGH,
        instructionHint = "فكّر بعمق ومنهجية متسلسلة خطوة بخطوة قبل كتابة الخلاصة النهائية."
    )
}

enum class ImageGenModelMode(
    val modelId: String,
    val badgeText: String,
    val labelAr: String,
    val descAr: String
) {
    LITE(
        modelId = "gemini-3.1-flash-lite-image",
        badgeText = "سريعة",
        labelAr = "رسم سريع",
        descAr = "توليد سريع للأفكار"
    ),
    STANDARD(
        modelId = "gemini-nano-banana-2.1",
        badgeText = "متوازنة",
        labelAr = "جودة متوازنة",
        descAr = "وضوح وألوان متناسقة"
    ),
    PRO(
        modelId = "gemini-3-pro-image",
        badgeText = "عالية",
        labelAr = "دقة عالية",
        descAr = "تفاصيل دقيقة واحترافية"
    )
}

enum class AiPersona(
    val labelAr: String,
    val instructionSuffix: String
) {
    GENERAL(
        labelAr = "فصحى واضحة",
        instructionSuffix = "أجب بلغة المستخدم بوضوح واختصار وتنظيم طبيعي بعيداً عن التكلف أو العبارات المكررة."
    ),
    IRAQI(
        labelAr = "عراقي قريب",
        instructionSuffix = "تحدث باللهجة العراقية البغدادية الطبيعية القريبة والمحترمة عندما يسأل المستخدم بالعربية، وبأسلوب مباشر وعملي بدون مبالغة أو تصنّع."
    ),
    CODER(
        labelAr = "مهندس برمجيات",
        instructionSuffix = "أنت مهندس برمجيات خبير. قدّم أكواداً نظيفة وعملية وخالية من الأخطاء مع شرح مختصر ومباشر."
    ),
    TEACHER(
        labelAr = "أستاذ مبسّط",
        instructionSuffix = "اشرح المفاهيم بأسلوب تعليمي مبسط وواضح خطوة بخطوة مع أمثلة عملية."
    ),
    WRITER(
        labelAr = "كاتب محترف",
        instructionSuffix = "استخدم أسلوباً لغوياً أنيقاً وبليغاً في الصياغة والأفكار والرسائل."
    ),
    BUSINESS(
        labelAr = "مستشار مشاريع",
        instructionSuffix = "أنت مستشار أعمال وتسويق عملي. قدّم تحليلات واقعية ونصائح قابلة للتنفيذ."
    )
}

enum class VoiceGender(val labelAr: String) {
    MALE("ولد (رجالي)"),
    FEMALE("بنت (نسائي)")
}

enum class SirajVoice(
    val voiceId: String,
    val labelAr: String,
    val styleAr: String,
    val gender: VoiceGender,
    val audioProfileEn: String
) {
    ORUS(
        voiceId = "Orus",
        labelAr = "طارق",
        styleAr = "رصين وواثق",
        gender = VoiceGender.MALE,
        audioProfileEn = "Firm, confident adult male native Arabic and bilingual narrator"
    ),
    PUCK(
        voiceId = "Puck",
        labelAr = "زيد",
        styleAr = "شبابي وحيوي",
        gender = VoiceGender.MALE,
        audioProfileEn = "Upbeat, energetic young male native Arabic and bilingual narrator"
    ),
    ACHIRD(
        voiceId = "Achird",
        labelAr = "كريم",
        styleAr = "ودود وقريب",
        gender = VoiceGender.MALE,
        audioProfileEn = "Warm, friendly young male native Arabic and bilingual narrator"
    ),
    CHARON(
        voiceId = "Charon",
        labelAr = "راشد",
        styleAr = "هادئ وعميق",
        gender = VoiceGender.MALE,
        audioProfileEn = "Calm, informative deep male native Arabic and bilingual narrator"
    ),
    KORE(
        voiceId = "Kore",
        labelAr = "سارة",
        styleAr = "واضح ومتزن",
        gender = VoiceGender.FEMALE,
        audioProfileEn = "Clear, firm adult female native Arabic and bilingual narrator"
    ),
    SULAFAT(
        voiceId = "Sulafat",
        labelAr = "ليلى",
        styleAr = "دافئ وهادئ",
        gender = VoiceGender.FEMALE,
        audioProfileEn = "Warm, gentle female native Arabic and bilingual narrator"
    ),
    LEDA(
        voiceId = "Leda",
        labelAr = "نور",
        styleAr = "بناتي وشبابي",
        gender = VoiceGender.FEMALE,
        audioProfileEn = "Youthful, expressive young female native Arabic and bilingual narrator"
    ),
    ZEPHYR(
        voiceId = "Zephyr",
        labelAr = "داليا",
        styleAr = "مشرق وسلس",
        gender = VoiceGender.FEMALE,
        audioProfileEn = "Bright, clear female native Arabic and bilingual narrator"
    )
}

sealed interface AiConnectionStatus {
    data object Idle : AiConnectionStatus
    data object Testing : AiConnectionStatus
    data class Connected(val latencyMs: Long, val modelId: String) : AiConnectionStatus
    data class Failed(val message: String) : AiConnectionStatus
}

enum class StudioTool {
    SUMMARIZE,
    PLANNER,
    TRANSLATE,
    POLISH,
    CODE_HELPER,
    QUIZ,
    IMAGE_GEN,
    EMAIL_CV,
    STUDY_SOLVER,
    IDEA_ANALYZER,
    FITNESS_MEAL
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val imageUri: Uri? = null,
    val isStreaming: Boolean = false,
    val modelLabel: String? = null,
    val sources: List<WebSource> = emptyList()
)

data class StructuredSummary(
    val title: String,
    val tldr: String,
    val keyPoints: List<String>,
    val actionItems: List<String>
)

data class ActionStep(
    val stepTitle: String,
    val description: String,
    val priority: String,
    val isCompleted: Boolean = false
)

data class ActionPlan(
    val goalTitle: String,
    val estimatedDuration: String,
    val steps: List<ActionStep>,
    val proTip: String
)

data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val selectedIndex: Int? = null
)

data class GeneratedQuiz(
    val topicTitle: String,
    val questions: List<QuizQuestion>
)

data class IdeaEvaluation(
    val ideaTitle: String,
    val scoreOutOfTen: Int,
    val verdict: String,
    val strengths: List<String>,
    val challenges: List<String>,
    val firstSteps: List<String>
)

data class SmartMealRoutine(
    val planTitle: String,
    val estimatedCalories: String,
    val highlights: List<String>,
    val steps: List<String>,
    val tip: String
)

sealed interface StudioResultState {
    data object Idle : StudioResultState
    data object Loading : StudioResultState
    data class StreamingText(val text: String) : StudioResultState
    data class SuccessText(val text: String) : StudioResultState
    data class SuccessSummary(val summary: StructuredSummary) : StudioResultState
    data class SuccessPlan(val plan: ActionPlan) : StudioResultState
    data class SuccessQuiz(val quiz: GeneratedQuiz) : StudioResultState
    data class SuccessIdeaEvaluation(val evaluation: IdeaEvaluation) : StudioResultState
    data class SuccessMealRoutine(val routine: SmartMealRoutine) : StudioResultState
    data class SuccessImage(val bitmap: Bitmap, val caption: String? = null) : StudioResultState
    data class Error(val message: String) : StudioResultState
}

enum class VisionMediaKind {
    NONE,
    IMAGE,
    DOCUMENT
}

sealed interface VisionUiState {
    data object Idle : VisionUiState
    data object Loading : VisionUiState
    data class Streaming(val text: String) : VisionUiState
    data class Success(val text: String) : VisionUiState
    data class Error(val message: String) : VisionUiState
}
