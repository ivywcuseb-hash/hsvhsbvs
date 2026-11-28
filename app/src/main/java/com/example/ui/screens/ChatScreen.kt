package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ai.AiModelMode
import com.example.ai.AiPersona
import com.example.ai.ChatMessage
import com.example.ui.MainUiState
import com.example.ui.components.ArabicKeyboard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ModelSelectorStrip
import com.example.ui.components.NativeInputController
import com.example.ui.components.NativeTextInput
import com.example.ui.components.PulsingLoadingRow
import com.example.ui.components.ResultActionBar
import com.example.ui.components.RichMarkdownMessageBody
import com.example.ui.components.SirajSparkAvatar
import com.example.ui.components.StreamingTypingBadge
import com.example.ui.components.VoiceDictationBar
import com.example.ui.components.VoiceMicButton
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.rememberVoiceDictationController
import com.example.ui.components.shareTextContent
import com.example.ui.theme.SirajTheme
import com.example.util.ChatExportColors
import com.example.util.ChatExporter
import com.example.util.ToolkitStorage
import com.example.util.createTempCameraUri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private data class StarterItem(
    val title: String,
    val prompt: String,
    val icon: ImageVector
)

private val StarterPrompts = listOf(
    StarterItem(
        title = "صياغة رسالة مرتبة",
        prompt = "اكتب لي رسالة طلب أو اعتذار رسمية مرتبة وبسيطة.",
        icon = Icons.Rounded.EditNote
    ),
    StarterItem(
        title = "جدول شغل أو دراسة",
        prompt = "نظّم لي جدول يومي متوازن للدراسة والشغل والراحة.",
        icon = Icons.Rounded.CalendarMonth
    ),
    StarterItem(
        title = "مساعدة برمجية",
        prompt = "اشرح لي كيفية تنظيم مشروع أندرويد نظيف بـ Kotlin و Jetpack Compose.",
        icon = Icons.Rounded.Code
    ),
    StarterItem(
        title = "فكرة مشروع عملي",
        prompt = "اقترح لي 3 أفكار مشاريع صغيرة عملية ومناسبة للسوق العراقي.",
        icon = Icons.Rounded.Lightbulb
    ),
    StarterItem(
        title = "تلخيص موضوع",
        prompt = "لخّص لي أساسيات إدارة الوقت في 5 نقاط عملية واضحة.",
        icon = Icons.Rounded.Summarize
    ),
    StarterItem(
        title = "ترجمة طبيعية",
        prompt = "ترجم هذه العبارة للإنكليزية بأسلوب طبيعي ومهذب: نعتذر عن التأخير، سيتم تسليم العمل غداً.",
        icon = Icons.Rounded.Translate
    )
)

private data class SuggestedQuestion(
    val label: String,
    val prompt: String,
    val icon: ImageVector
)

private fun buildContextualSuggestions(
    messages: List<ChatMessage>,
    attachedImageUri: Uri?,
    modelMode: AiModelMode,
    persona: AiPersona
): List<SuggestedQuestion> {
    if (attachedImageUri != null) {
        return listOf(
            SuggestedQuestion(
                label = "اشرح لي هذه الصورة",
                prompt = "اشرح لي محتوى هذه الصورة بالتفصيل وما الذي يظهر فيها.",
                icon = Icons.Rounded.Image
            ),
            SuggestedQuestion(
                label = "استخرج النص المكتوب",
                prompt = "استخرج كل النصوص المكتوبة في هذه الصورة بدقة.",
                icon = Icons.Rounded.Description
            ),
            SuggestedQuestion(
                label = "ترجم النص للعربية",
                prompt = "اقرأ أي نص أجنبي في هذه الصورة وترجمه إلى العربية بشكل طبيعي.",
                icon = Icons.Rounded.Translate
            ),
            SuggestedQuestion(
                label = "أهم الملاحظات",
                prompt = "ما أهم الملاحظات أو التفاصيل التي يمكن استنتاجها من هذه الصورة؟",
                icon = Icons.Rounded.Lightbulb
            )
        )
    }

    if (messages.isEmpty()) {
        return when {
            modelMode == AiModelMode.CODING || persona == AiPersona.CODER -> listOf(
                SuggestedQuestion(
                    label = "هندسة تطبيق أندرويد",
                    prompt = "كيف أنظم مشروع Kotlin و Jetpack Compose وفق بنية MVVM نظيفة؟",
                    icon = Icons.Rounded.Code
                ),
                SuggestedQuestion(
                    label = "فحص وتصحيح كود",
                    prompt = "ساعدني في مراجعة كود برمجي وإيجاد الأخطاء الشائعة فيه.",
                    icon = Icons.Rounded.AutoAwesome
                ),
                SuggestedQuestion(
                    label = "مقارنة تقنيات",
                    prompt = "ما الفرق بين StateFlow و SharedFlow ومتى أستخدم كل منهما؟",
                    icon = Icons.Rounded.Psychology
                ),
                SuggestedQuestion(
                    label = "تحسين الأداء",
                    prompt = "أعطني أهم النصائح لتقليل Recomposition وتسريع واجهات Compose.",
                    icon = Icons.Rounded.Lightbulb
                )
            )
            persona == AiPersona.IRAQI -> listOf(
                SuggestedQuestion(
                    label = "فكرة مشروع بالعراق",
                    prompt = "اقترح لي 3 أفكار مشاريع صغيرة عملية ومربحة تناسب السوق العراقي.",
                    icon = Icons.Rounded.Lightbulb
                ),
                SuggestedQuestion(
                    label = "رتّب لي يومي",
                    prompt = "ساعدني أرتب جدول يومي متوازن للشغل والدراسة والراحة.",
                    icon = Icons.Rounded.CalendarMonth
                ),
                SuggestedQuestion(
                    label = "صياغة رسالة مرتبة",
                    prompt = "اكتب لي رسالة اعتذار أو طلب رسمي بأسلوب محترم ومرتب.",
                    icon = Icons.Rounded.EditNote
                ),
                SuggestedQuestion(
                    label = "ترجمة طبيعية",
                    prompt = "ترجم لي هذه العبارة للإنكليزية بأسلوب طبيعي: شكراً لتعاونكم، سنوافيكم بالتفاصيل غداً.",
                    icon = Icons.Rounded.Translate
                )
            )
            persona == AiPersona.TEACHER -> listOf(
                SuggestedQuestion(
                    label = "اشرح لي مفهوماً",
                    prompt = "اشرح لي موضوع الذكاء الاصطناعي التوليدي بأسلوب مبسط مع أمثلة.",
                    icon = Icons.Rounded.Psychology
                ),
                SuggestedQuestion(
                    label = "خطة دراسة مركّزة",
                    prompt = "ضع لي خطة مراجعة عملية قبل الامتحان خلال 7 أيام.",
                    icon = Icons.Rounded.CalendarMonth
                ),
                SuggestedQuestion(
                    label = "لخّص موضوعاً",
                    prompt = "لخّص لي أساسيات التفكير النقدي وحل المشكلات في 5 نقاط.",
                    icon = Icons.Rounded.Summarize
                ),
                SuggestedQuestion(
                    label = "أسئلة اختبار سريعة",
                    prompt = "اطرح عليّ 5 أسئلة تدريبية لاختبار معلوماتي العامة.",
                    icon = Icons.Rounded.AutoAwesome
                )
            )
            persona == AiPersona.WRITER -> listOf(
                SuggestedQuestion(
                    label = "صياغة بريد رسمي",
                    prompt = "اكتب لي رسالة بريد إلكتروني رسمية ومقنعة لطلب تعاون مهني.",
                    icon = Icons.Rounded.EditNote
                ),
                SuggestedQuestion(
                    label = "تحسين أسلوب نص",
                    prompt = "أريد تحسين صياغة نص مكتوب ليكون أكثر بلاغة ووضوحاً.",
                    icon = Icons.Rounded.AutoAwesome
                ),
                SuggestedQuestion(
                    label = "أفكار منشورات",
                    prompt = "اقترح لي 5 أفكار محتوى جذابة للنشر على منصات التواصل.",
                    icon = Icons.Rounded.Lightbulb
                ),
                SuggestedQuestion(
                    label = "ترجمة أدبية",
                    prompt = "ترجم عبارة ملهمة بين العربية والإنكليزية مع الحفاظ على المعنى الأدبي.",
                    icon = Icons.Rounded.Translate
                )
            )
            persona == AiPersona.BUSINESS -> listOf(
                SuggestedQuestion(
                    label = "تقييم فكرة مشروع",
                    prompt = "كيف أقيّم فكرة مشروع جديد وأحدد نقاط القوة والمخاطر؟",
                    icon = Icons.Rounded.Lightbulb
                ),
                SuggestedQuestion(
                    label = "خطة تسويق بسيطة",
                    prompt = "اقترح لي خطة تسويق رقمي بميزانية محدودة لإطلاق منتج جديد.",
                    icon = Icons.Rounded.CalendarMonth
                ),
                SuggestedQuestion(
                    label = "جذب العملاء",
                    prompt = "ما أفضل الطرق لزيادة ثقة الزبائن ورفع المبيعات في السوق المحلي؟",
                    icon = Icons.Rounded.AutoAwesome
                ),
                SuggestedQuestion(
                    label = "ملخص خطة عمل",
                    prompt = "لخّص لي العناصر الأساسية لكتابة خطة عمل احترافية في صفحة واحدة.",
                    icon = Icons.Rounded.Summarize
                )
            )
            else -> listOf(
                SuggestedQuestion(
                    label = "ابدأ بسؤال سريع",
                    prompt = "اقترح لي 3 عادات يومية عملية تزيد الإنتاجية والتركيز.",
                    icon = Icons.Rounded.Lightbulb
                ),
                SuggestedQuestion(
                    label = "صياغة رسالة مهذبة",
                    prompt = "ساعدني في كتابة رسالة رسمية قصيرة وواضحة لجهة عمل.",
                    icon = Icons.Rounded.EditNote
                ),
                SuggestedQuestion(
                    label = "خطة يوم متوازن",
                    prompt = "نظّم لي جدولاً يومياً عملياً يجمع بين العمل والتعلم والراحة.",
                    icon = Icons.Rounded.CalendarMonth
                ),
                SuggestedQuestion(
                    label = "ترجم للإنكليزية",
                    prompt = "ترجم للإنكليزية بأسلوب احترافي: يسعدني العمل معكم ومناقشة الخطوات القادمة.",
                    icon = Icons.Rounded.Translate
                )
            )
        }
    }

    val lastContext = messages.lastOrNull()?.text?.lowercase().orEmpty()
    val isCodeContext = lastContext.contains("kotlin") ||
        lastContext.contains("compose") ||
        lastContext.contains("كود") ||
        lastContext.contains("برمج") ||
        lastContext.contains("function") ||
        lastContext.contains("class ") ||
        lastContext.contains("```") ||
        modelMode == AiModelMode.CODING ||
        persona == AiPersona.CODER

    val isPlanOrBusinessContext = lastContext.contains("خطة") ||
        lastContext.contains("جدول") ||
        lastContext.contains("مشروع") ||
        lastContext.contains("خطوات") ||
        lastContext.contains("تسويق")

    return when {
        isCodeContext -> listOf(
            SuggestedQuestion(
                label = "أعطني مثالاً عملياً",
                prompt = "أعطني مثالاً برمجياً كاملاً وواضحاً يطبّق هذا الكلام.",
                icon = Icons.Rounded.Code
            ),
            SuggestedQuestion(
                label = "هل هناك أخطاء شائعة؟",
                prompt = "ما الأخطاء الشائعة أو الحالات الحرجة التي يجب أن أنتبه لها هنا؟",
                icon = Icons.Rounded.Lightbulb
            ),
            SuggestedQuestion(
                label = "بسّط الحل أكثر",
                prompt = "بسّط هذا الشرح والكود ليكون أقصر وأسهل للفهم.",
                icon = Icons.Rounded.Summarize
            ),
            SuggestedQuestion(
                label = "حسّن الأداء",
                prompt = "كيف يمكن تحسين أداء وجودة هذا الحل البرمجي؟",
                icon = Icons.Rounded.AutoAwesome
            )
        )
        isPlanOrBusinessContext -> listOf(
            SuggestedQuestion(
                label = "ما أول خطوة الآن؟",
                prompt = "ما هي أول خطوة عملية أقدر أبدأ بها اليوم فوراً؟",
                icon = Icons.Rounded.AutoAwesome
            ),
            SuggestedQuestion(
                label = "رتبها كجدول زمني",
                prompt = "حوّل هذه النقاط إلى جدول زمني عملي ومرتب.",
                icon = Icons.Rounded.CalendarMonth
            ),
            SuggestedQuestion(
                label = "التحديات المتوقعة",
                prompt = "ما أبرز التحديات المتوقعة وكيف أتجنبها؟",
                icon = Icons.Rounded.Lightbulb
            ),
            SuggestedQuestion(
                label = "اختصرها بـ 3 نقاط",
                prompt = "اختصر لي هذه الخطة في أهم 3 نقاط أساسية فقط.",
                icon = Icons.Rounded.Summarize
            )
        )
        else -> listOf(
            SuggestedQuestion(
                label = "فصّل أكثر بأمثلة",
                prompt = "اشرح هذه النقطة بتفصيل أكبر مع أمثلة عملية واضحة.",
                icon = Icons.Rounded.Psychology
            ),
            SuggestedQuestion(
                label = "اختصرها أكثر",
                prompt = "لخّص إجابتك السابقة في نقاط قصيرة جداً وسريعة القراءة.",
                icon = Icons.Rounded.Summarize
            ),
            SuggestedQuestion(
                label = "رتبها كخطوات",
                prompt = "حوّل هذا الكلام إلى خطوات عمل مرقمة ومرتبة.",
                icon = Icons.Rounded.CalendarMonth
            ),
            SuggestedQuestion(
                label = "ترجم للإنكليزية",
                prompt = "ترجم ردك السابق إلى الإنكليزية بأسلوب طبيعي وسلس.",
                icon = Icons.Rounded.Translate
            )
        )
    }
}

@Composable
fun ChatScreen(
    uiState: MainUiState,
    streamingTextFlow: StateFlow<String> = MutableStateFlow(""),
    speakingId: String? = null,
    voiceRelistenSignal: Int = 0,
    onToggleSpeak: (String, String) -> Unit = { _, _ -> },
    onAttachImage: (Uri?) -> Unit,
    onSend: (prompt: String, useAttachedImage: Boolean) -> Unit,
    onStop: () -> Unit = {},
    onRetry: () -> Unit = {},
    onClearChat: () -> Unit = {},
    onOpenConversations: () -> Unit = {},
    onToggleWebSearch: () -> Unit = {},
    onToggleHandsFreeVoice: () -> Unit = {},
    onSelectModelMode: (AiModelMode) -> Unit = {},
    onOpenAiHub: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var showExportSheet by remember { mutableStateOf(false) }
    var exportingFormat by remember { mutableStateOf<ChatExportFormat?>(null) }

    LaunchedEffect(uiState.chatMessages.size, uiState.isChatGenerating) {
        val totalItems = uiState.chatMessages.size + (if (uiState.isChatGenerating) 1 else 0)
        if (totalItems > 0) {
            listState.scrollToItem(totalItems - 1)
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 720.dp)
        ) {
            if (uiState.chatMessages.isEmpty() && !uiState.isChatGenerating) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f)) {
                        ChatWelcomeState(
                            modelMode = uiState.aiModelMode,
                            persona = uiState.aiPersona,
                            conversationsCount = uiState.conversations.size,
                            onSelectModelMode = onSelectModelMode,
                            onOpenAiHub = onOpenAiHub,
                            onOpenConversations = onOpenConversations,
                            onStarterClick = { prompt -> onSend(prompt, false) }
                        )
                    }
                    if (uiState.chatError != null) {
                        ErrorBanner(
                            message = uiState.chatError,
                            onRetry = onRetry,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("chat_message_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "chat_header_actions", contentType = "actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onOpenAiHub,
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                Text(
                                    text = "${uiState.aiModelMode.labelAr} • ${uiState.aiPersona.labelAr}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    onClick = onOpenConversations,
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("chat_conversations_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.conversations_history_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                if (uiState.chatMessages.isNotEmpty() && !uiState.isChatGenerating) {
                                    val shareDesc = stringResource(R.string.share_chat_desc)
                                    Surface(
                                        onClick = { showExportSheet = true },
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .semantics { contentDescription = shareDesc }
                                            .testTag("share_chat_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.share_chat_label),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    onClick = onClearChat,
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("clear_chat_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.clear_chat_desc),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    items(
                        items = uiState.chatMessages,
                        key = { it.id },
                        contentType = { if (it.isUser) "user" else "model" }
                    ) { message ->
                        ChatBubble(
                            message = message,
                            isSpeaking = speakingId == message.id,
                            onToggleSpeak = { onToggleSpeak(message.id, message.text) },
                            onCopy = { copyTextToClipboard(context, message.text) },
                            onShare = { shareTextContent(context, message.text) },
                            onSendPrompt = { followUp -> onSend(followUp, false) }
                        )
                    }

                    if (uiState.isChatGenerating) {
                        item(key = "streaming_slot", contentType = "streaming") {
                            StreamingChatSlot(streamingTextFlow = streamingTextFlow)
                        }
                    }

                    if (uiState.chatError != null) {
                        item(key = "error", contentType = "error") {
                            ErrorBanner(
                                message = uiState.chatError,
                                onRetry = onRetry
                            )
                        }
                    }
                }
            }
        }

        val contextualSuggestions = remember(
            uiState.chatMessages,
            uiState.chatAttachedImageUri,
            uiState.aiModelMode,
            uiState.aiPersona
        ) {
            buildContextualSuggestions(
                messages = uiState.chatMessages,
                attachedImageUri = uiState.chatAttachedImageUri,
                modelMode = uiState.aiModelMode,
                persona = uiState.aiPersona
            )
        }

        ChatComposerBar(
            attachedImageUri = uiState.chatAttachedImageUri,
            isGenerating = uiState.isChatGenerating,
            webSearchEnabled = uiState.webSearchEnabled,
            handsFreeVoiceEnabled = uiState.handsFreeVoiceEnabled,
            webSearchAllowed = uiState.appConfig.webSearchAllowed,
            voiceConversationAllowed = uiState.appConfig.voiceConversationAllowed,
            voiceRelistenSignal = voiceRelistenSignal,
            suggestions = contextualSuggestions,
            onAttachImage = onAttachImage,
            onToggleWebSearch = onToggleWebSearch,
            onToggleHandsFreeVoice = onToggleHandsFreeVoice,
            onSend = { text -> onSend(text, true) },
            onStop = onStop
        )
    }

    if (showExportSheet) {
        val scheme = MaterialTheme.colorScheme
        val exportColors = ChatExportColors(
            background = scheme.background.toArgb(),
            surface = scheme.surface.toArgb(),
            surfaceVariant = scheme.surfaceVariant.toArgb(),
            primary = scheme.primary.toArgb(),
            primaryContainer = scheme.primaryContainer.toArgb(),
            onPrimaryContainer = scheme.onPrimaryContainer.toArgb(),
            onBackground = scheme.onBackground.toArgb(),
            onSurface = scheme.onSurface.toArgb(),
            onSurfaceVariant = scheme.onSurfaceVariant.toArgb(),
            outline = scheme.outline.copy(alpha = 0.55f).toArgb()
        )
        val sheetTitle = stringResource(R.string.share_chat_sheet_title)
        val appTitle = stringResource(R.string.app_name)
        val exportErrMsg = stringResource(R.string.share_chat_error)

        ChatExportSheet(
            messageCount = uiState.chatMessages.size,
            exportingFormat = exportingFormat,
            onDismiss = {
                if (exportingFormat == null) {
                    showExportSheet = false
                }
            },
            onExportFormat = { format ->
                if (exportingFormat == null) {
                    exportingFormat = format
                    coroutineScope.launch {
                        try {
                            val messagesSnapshot = uiState.chatMessages.toList()
                            when (format) {
                                ChatExportFormat.TEXT -> {
                                    val uri = ChatExporter.exportChatAsTextFile(context, messagesSnapshot)
                                    showExportSheet = false
                                    ChatExporter.launchFileShareChooser(
                                        context = context,
                                        uri = uri,
                                        mimeType = "text/plain",
                                        chooserTitle = sheetTitle,
                                        subject = appTitle
                                    )
                                }
                                ChatExportFormat.IMAGE -> {
                                    val uri = ChatExporter.exportChatAsImageFile(
                                        context = context,
                                        messages = messagesSnapshot,
                                        colors = exportColors
                                    )
                                    showExportSheet = false
                                    ChatExporter.launchFileShareChooser(
                                        context = context,
                                        uri = uri,
                                        mimeType = "image/png",
                                        chooserTitle = sheetTitle,
                                        subject = appTitle
                                    )
                                }
                            }
                        } catch (_: Exception) {
                            Toast.makeText(context, exportErrMsg, Toast.LENGTH_SHORT).show()
                        } finally {
                            exportingFormat = null
                        }
                    }
                }
            }
        )
    }
}

private enum class ChatExportFormat {
    TEXT,
    IMAGE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatExportSheet(
    messageCount: Int,
    exportingFormat: ChatExportFormat?,
    onDismiss: () -> Unit,
    onExportFormat: (ChatExportFormat) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.share_chat_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.share_chat_sheet_subtitle, messageCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ExportOptionCard(
                icon = Icons.Rounded.Description,
                title = stringResource(R.string.export_chat_txt_title),
                subtitle = if (exportingFormat == ChatExportFormat.TEXT) {
                    stringResource(R.string.export_chat_preparing)
                } else {
                    stringResource(R.string.export_chat_txt_desc)
                },
                isLoading = exportingFormat == ChatExportFormat.TEXT,
                enabled = exportingFormat == null,
                onClick = { onExportFormat(ChatExportFormat.TEXT) },
                testTag = "export_chat_txt_button"
            )

            ExportOptionCard(
                icon = Icons.Rounded.Image,
                title = stringResource(R.string.export_chat_image_title),
                subtitle = if (exportingFormat == ChatExportFormat.IMAGE) {
                    stringResource(R.string.export_chat_preparing)
                } else {
                    stringResource(R.string.export_chat_image_desc)
                },
                isLoading = exportingFormat == ChatExportFormat.IMAGE,
                enabled = exportingFormat == null,
                onClick = { onExportFormat(ChatExportFormat.IMAGE) },
                testTag = "export_chat_image_button"
            )

            TextButton(
                onClick = onDismiss,
                enabled = exportingFormat == null,
                modifier = Modifier
                    .align(Alignment.End)
                    .minimumInteractiveComponentSize()
                    .testTag("export_chat_cancel_button")
            ) {
                Text(stringResource(R.string.exit_cancel))
            }
        }
    }
}

@Composable
private fun ExportOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ChatComposerBar(
    attachedImageUri: Uri?,
    isGenerating: Boolean,
    webSearchEnabled: Boolean,
    handsFreeVoiceEnabled: Boolean,
    webSearchAllowed: Boolean,
    voiceConversationAllowed: Boolean,
    voiceRelistenSignal: Int,
    suggestions: List<SuggestedQuestion>,
    onAttachImage: (Uri?) -> Unit,
    onToggleWebSearch: () -> Unit,
    onToggleHandsFreeVoice: () -> Unit,
    onSend: (String) -> Unit,
    onStop: () -> Unit
) {
    val context = LocalContext.current
    val softwareKeyboardController = LocalSoftwareKeyboardController.current
    val inputController = rememberSaveable(saver = NativeInputController.Saver) {
        NativeInputController()
    }
    var showArabicKeyboard by rememberSaveable { mutableStateOf(false) }
    var autoSendVoice by rememberSaveable { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val voiceController = rememberVoiceDictationController { spoken ->
        if ((autoSendVoice || handsFreeVoiceEnabled) && !isGenerating) {
            val prefix = inputController.text.trim()
            val combined = if (prefix.isNotEmpty()) "$prefix $spoken" else spoken
            inputController.clear()
            onSend(combined)
        } else {
            inputController.appendWithSpace(spoken)
        }
    }
    val voiceState by voiceController.helper.state.collectAsStateWithLifecycle()

    LaunchedEffect(voiceRelistenSignal) {
        if (voiceRelistenSignal > 0 && handsFreeVoiceEnabled && !isGenerating && !voiceState.isListening) {
            voiceController.toggleListening()
        }
    }

    BackHandler(enabled = showArabicKeyboard || voiceState.isListening) {
        if (voiceState.isListening) {
            voiceController.cancel()
        } else {
            showArabicKeyboard = false
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAttachImage(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingCameraUri
        if (success && captured != null) {
            onAttachImage(captured)
        }
        pendingCameraUri = null
    }

    val submitCurrent = {
        val currentText = inputController.text
        if (!isGenerating && (currentText.isNotBlank() || attachedImageUri != null)) {
            if (voiceState.isListening) {
                voiceController.cancel()
            }
            inputController.clear()
            onSend(currentText)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        VoiceDictationBar(
            controller = voiceController,
            autoSendEnabled = autoSendVoice || handsFreeVoiceEnabled,
            onToggleAutoSend = { autoSendVoice = !autoSendVoice }
        )

        AnimatedVisibility(
            visible = !isGenerating && !voiceState.isListening && !showArabicKeyboard && suggestions.isNotEmpty()
        ) {
            SuggestedQuestionsStrip(
                suggestions = suggestions,
                onSuggestionClick = { suggestion ->
                    if (!isGenerating) {
                        onSend(suggestion.prompt)
                    }
                }
            )
        }

        if (webSearchAllowed || voiceConversationAllowed) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (webSearchAllowed) {
                    Surface(
                        onClick = onToggleWebSearch,
                        shape = RoundedCornerShape(50),
                        color = if (webSearchEnabled) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (webSearchEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            }
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_web_search_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = if (webSearchEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.web_search_label),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (webSearchEnabled) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (webSearchEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }

                if (voiceConversationAllowed) {
                    Surface(
                        onClick = {
                            val turningOn = !handsFreeVoiceEnabled
                            onToggleHandsFreeVoice()
                            if (turningOn && !voiceState.isListening && !isGenerating) {
                                voiceController.toggleListening()
                            }
                        },
                        shape = RoundedCornerShape(50),
                        color = if (handsFreeVoiceEnabled) {
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (handsFreeVoiceEnabled) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            }
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_hands_free_voice_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = if (handsFreeVoiceEnabled) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.hands_free_voice_label),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (handsFreeVoiceEnabled) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (handsFreeVoiceEnabled) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                if (attachedImageUri != null) {
                    Box(
                        modifier = Modifier
                            .padding(start = 6.dp, bottom = 8.dp)
                            .size(72.dp)
                    ) {
                        AsyncImage(
                            model = remember(attachedImageUri) {
                                ImageRequest.Builder(context)
                                    .data(attachedImageUri)
                                    .size(300)
                                    .build()
                            },
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Surface(
                            onClick = { onAttachImage(null) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(24.dp)
                                .testTag("remove_chat_photo_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.chat_remove_photo_desc),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        IconButton(
                            onClick = { showAttachMenu = true },
                            enabled = !isGenerating,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_attach_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = stringResource(R.string.chat_attach_photo_desc),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }

                        DropdownMenu(
                            expanded = showAttachMenu,
                            onDismissRequest = { showAttachMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_camera_photo)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                                },
                                onClick = {
                                    showAttachMenu = false
                                    val uri = createTempCameraUri(context)
                                    pendingCameraUri = uri
                                    cameraLauncher.launch(uri)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_gallery_photo)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                                },
                                onClick = {
                                    showAttachMenu = false
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                        }
                    }

                    VoiceMicButton(
                        isListening = voiceState.isListening,
                        enabled = !isGenerating,
                        onClick = {
                            showArabicKeyboard = false
                            softwareKeyboardController?.hide()
                            inputController.hideIme()
                            voiceController.toggleListening()
                        },
                        testTag = "chat_voice_input_button"
                    )

                    IconButton(
                        onClick = {
                            val next = !showArabicKeyboard
                            showArabicKeyboard = next
                            if (next) {
                                softwareKeyboardController?.hide()
                                inputController.hideIme()
                            } else {
                                inputController.focusAndShowIme()
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_arabic_keyboard_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = stringResource(R.string.toggle_arabic_keyboard_desc),
                            tint = if (showArabicKeyboard) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    NativeTextInput(
                        controller = inputController,
                        placeholder = stringResource(R.string.chat_input_hint),
                        readOnly = showArabicKeyboard,
                        minLines = 1,
                        maxLines = 4,
                        sendOnImeAction = true,
                        onImeSend = submitCurrent,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp, vertical = 10.dp)
                            .testTag("chat_message_input")
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    val canSend = inputController.isNotBlank || attachedImageUri != null

                    if (isGenerating) {
                        FilledIconButton(
                            onClick = onStop,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_stop_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = stringResource(R.string.chat_stop_desc)
                            )
                        }
                    } else {
                        FilledIconButton(
                            onClick = submitCurrent,
                            enabled = canSend,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = stringResource(R.string.chat_send_desc)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = showArabicKeyboard) {
            ArabicKeyboard(
                onKeyPress = { ch ->
                    inputController.append(ch)
                },
                onBackspace = {
                    inputController.backspace()
                },
                onSubmit = submitCurrent,
                onClose = { showArabicKeyboard = false },
                submitIsSend = true
            )
        }
    }
}

@Composable
private fun SuggestedQuestionsStrip(
    suggestions: List<SuggestedQuestion>,
    onSuggestionClick: (SuggestedQuestion) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .testTag("suggested_questions_strip"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = stringResource(R.string.suggested_questions_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            items(
                count = suggestions.size,
                key = { idx -> "${idx}_${suggestions[idx].label}" }
            ) { index ->
                val item = suggestions[index]
                Surface(
                    onClick = { onSuggestionClick(item) },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.38f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = item.label }
                        .testTag("suggested_question_chip_$index")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingChatSlot(
    streamingTextFlow: StateFlow<String>
) {
    val streamingText by streamingTextFlow.collectAsStateWithLifecycle()

    if (streamingText.isBlank()) {
        PulsingLoadingRow(label = stringResource(R.string.chat_thinking))
    } else {
        ChatBubble(
            message = ChatMessage(
                id = "streaming_preview",
                isUser = false,
                text = streamingText,
                isStreaming = true
            ),
            isSpeaking = false,
            onToggleSpeak = {},
            onCopy = {},
            onShare = {}
        )
    }
}

@Composable
private fun ChatWelcomeState(
    modelMode: AiModelMode,
    persona: AiPersona,
    conversationsCount: Int,
    onSelectModelMode: (AiModelMode) -> Unit,
    onOpenAiHub: () -> Unit,
    onOpenConversations: () -> Unit,
    onStarterClick: (String) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        val showBanner = maxHeight >= 310.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (showBanner) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(136.dp),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_siraj),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.background.copy(alpha = 0.90f)
                                        )
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SirajSparkAvatar(modifier = Modifier.size(38.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.chat_welcome_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = stringResource(R.string.developer_credit),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Text(
                text = stringResource(R.string.chat_welcome_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onOpenAiHub,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.testTag("chat_ai_status_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${modelMode.labelAr} • ${persona.labelAr}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    onClick = onOpenConversations,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("welcome_conversations_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (conversationsCount > 0) {
                                "${stringResource(R.string.conversations_history_label)} ($conversationsCount)"
                            } else {
                                stringResource(R.string.conversations_history_label)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            ModelSelectorStrip(
                selectedMode = modelMode,
                onSelectMode = onSelectModelMode,
                contentPadding = PaddingValues(0.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StarterPrompts.chunked(2).forEachIndexed { rowIdx, rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEachIndexed { colIdx, item ->
                            val chipIndex = rowIdx * 2 + colIdx
                            Surface(
                                onClick = { onStarterClick(item.prompt) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("starter_chip_$chipIndex")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatBubble(
    message: ChatMessage,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSendPrompt: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val isUser = message.isUser

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isUser) {
            SirajSparkAvatar(modifier = Modifier.padding(top = 4.dp, end = 8.dp))
        }

        Surface(
            modifier = Modifier.widthIn(max = 520.dp),
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isUser) 20.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 20.dp
            ),
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = if (isUser) {
                null
            } else {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            }
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (message.imageUri != null) {
                    AsyncImage(
                        model = remember(message.imageUri) {
                            ImageRequest.Builder(context)
                                .data(message.imageUri)
                                .size(600)
                                .build()
                        },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                if (message.text.isNotBlank()) {
                    RichMarkdownMessageBody(
                        text = message.text,
                        textColor = if (isUser) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        onExplainCode = if (!isUser && !message.isStreaming && onSendPrompt != null) {
                            { lang, code ->
                                onSendPrompt("اشرح لي هذا الكود بلغة $lang خطوة بخطوة بوضوح:\n```$lang\n$code\n```")
                            }
                        } else {
                            null
                        },
                        onDebugCode = if (!isUser && !message.isStreaming && onSendPrompt != null) {
                            { lang, code ->
                                onSendPrompt("افحص هذا الكود بلغة $lang وحدد أي أخطاء برمجية واقترح تحسينات عملية:\n```$lang\n$code\n```")
                            }
                        } else {
                            null
                        }
                    )
                }

                if (!isUser && message.sources.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.web_search_sources_title),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        message.sources.forEach { src ->
                            Surface(
                                onClick = {
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(src.uri)).apply {
                                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                        }
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInNew,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = src.title.take(36),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (!isUser && message.isStreaming) {
                    StreamingTypingBadge()
                } else if (!isUser && !message.isStreaming && message.text.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!message.modelLabel.isNullOrBlank()) {
                            Text(
                                text = message.modelLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }
                        ResultActionBar(
                            onCopy = onCopy,
                            onShare = onShare,
                            isSpeaking = isSpeaking,
                            onToggleSpeak = onToggleSpeak,
                            onSaveToNotes = {
                                ToolkitStorage.appendNote(context, message.text, "شغل")
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.saved_to_notes_toast),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ChatScreenPreview() {
    SirajTheme(darkTheme = true) {
        ChatScreen(
            uiState = MainUiState(
                chatMessages = listOf(
                    ChatMessage(isUser = true, text = "أهلاً! اقترح لي فكرة سريعة."),
                    ChatMessage(isUser = false, text = "أهلاً بك! يمكنك بناء تطبيق ذكي لتنظيم المهام اليومية مع اقتراحات مخصصة.")
                )
            ),
            onAttachImage = {},
            onSend = { _, _ -> }
        )
    }
}
