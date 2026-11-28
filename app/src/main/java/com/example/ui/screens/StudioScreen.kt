package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ai.AiModelMode
import com.example.ai.ImageGenModelMode
import com.example.ai.StudioResultState
import com.example.ai.StudioTool
import com.example.ui.MainUiState
import com.example.ui.components.ArabicKeyboard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ModelSelectorStrip
import com.example.ui.components.NativeInputController
import com.example.ui.components.NativeTextInput
import com.example.ui.components.PulsingLoadingRow
import com.example.ui.components.VoiceDictationBar
import com.example.ui.components.VoiceMicButton
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.rememberVoiceDictationController
import com.example.ui.components.shareBitmapContent
import com.example.ui.components.shareTextContent

private data class ToolMeta(
    val tool: StudioTool,
    val titleRes: Int,
    val descRes: Int,
    val icon: ImageVector,
    val accentColor: @Composable () -> Color
)

private val ToolCards = listOf(
    ToolMeta(
        tool = StudioTool.SUMMARIZE,
        titleRes = R.string.tool_summarize_title,
        descRes = R.string.tool_summarize_desc,
        icon = Icons.Rounded.Summarize,
        accentColor = { MaterialTheme.colorScheme.primary }
    ),
    ToolMeta(
        tool = StudioTool.PLANNER,
        titleRes = R.string.tool_planner_title,
        descRes = R.string.tool_planner_desc,
        icon = Icons.Rounded.Checklist,
        accentColor = { MaterialTheme.colorScheme.secondary }
    ),
    ToolMeta(
        tool = StudioTool.TRANSLATE,
        titleRes = R.string.tool_translate_title,
        descRes = R.string.tool_translate_desc,
        icon = Icons.Rounded.Translate,
        accentColor = { MaterialTheme.colorScheme.tertiary }
    ),
    ToolMeta(
        tool = StudioTool.POLISH,
        titleRes = R.string.tool_polish_title,
        descRes = R.string.tool_polish_desc,
        icon = Icons.Rounded.EditNote,
        accentColor = { MaterialTheme.colorScheme.primary }
    ),
    ToolMeta(
        tool = StudioTool.CODE_HELPER,
        titleRes = R.string.tool_code_title,
        descRes = R.string.tool_code_desc,
        icon = Icons.Rounded.Code,
        accentColor = { MaterialTheme.colorScheme.secondary }
    ),
    ToolMeta(
        tool = StudioTool.QUIZ,
        titleRes = R.string.tool_quiz_title,
        descRes = R.string.tool_quiz_desc,
        icon = Icons.Rounded.Quiz,
        accentColor = { MaterialTheme.colorScheme.tertiary }
    ),
    ToolMeta(
        tool = StudioTool.IMAGE_GEN,
        titleRes = R.string.tool_image_gen_title,
        descRes = R.string.tool_image_gen_desc,
        icon = Icons.Rounded.Brush,
        accentColor = { MaterialTheme.colorScheme.primary }
    ),
    ToolMeta(
        tool = StudioTool.EMAIL_CV,
        titleRes = R.string.tool_email_cv_title,
        descRes = R.string.tool_email_cv_desc,
        icon = Icons.Rounded.MailOutline,
        accentColor = { MaterialTheme.colorScheme.secondary }
    ),
    ToolMeta(
        tool = StudioTool.STUDY_SOLVER,
        titleRes = R.string.tool_study_title,
        descRes = R.string.tool_study_desc,
        icon = Icons.Rounded.School,
        accentColor = { MaterialTheme.colorScheme.tertiary }
    ),
    ToolMeta(
        tool = StudioTool.IDEA_ANALYZER,
        titleRes = R.string.tool_idea_title,
        descRes = R.string.tool_idea_desc,
        icon = Icons.Rounded.Lightbulb,
        accentColor = { MaterialTheme.colorScheme.primary }
    ),
    ToolMeta(
        tool = StudioTool.FITNESS_MEAL,
        titleRes = R.string.tool_fitness_title,
        descRes = R.string.tool_fitness_desc,
        icon = Icons.Rounded.FitnessCenter,
        accentColor = { MaterialTheme.colorScheme.tertiary }
    )
)

private val TargetLanguages = listOf("الإنجليزية", "العربية", "الفرنسية", "الإسبانية", "التركية")
private val TranslationTones = listOf("احترافي", "ودي", "أكاديمي")
private val PolishTones = listOf("رسمي وواضح", "إبداعي وجذاب", "مختصر ومباشر", "مقنع")
private val CodeLanguages = listOf(
    "Kotlin", "Dart/Flutter", "Python", "JavaScript", "TypeScript", "Java", "HTML/CSS", "SQL", "C++", "عام"
)
private val MessageCategories = listOf("بريد عمل رسمي", "سيرة ذاتية CV", "طلب وظيفة", "رد دبلوماسي", "رسالة واتساب أنيقة")

@Composable
fun StudioScreen(
    uiState: MainUiState,
    speakingId: String?,
    onToggleSpeak: (String, String) -> Unit,
    onSelectModelMode: (AiModelMode) -> Unit,
    onSelectImageModelMode: (ImageGenModelMode) -> Unit,
    onOpenTool: (StudioTool) -> Unit,
    onCloseTool: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectTone: (String) -> Unit,
    onSelectCodeLanguage: (String) -> Unit,
    onSelectMessageCategory: (String) -> Unit,
    onSetImageGenReference: (Uri?) -> Unit,
    onRunTool: (String) -> Unit,
    onTogglePlanStep: (Int) -> Unit,
    onSelectQuizOption: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTool = uiState.activeTool
    if (activeTool != null) {
        BackHandler(onBack = onCloseTool)
        ToolWorkspace(
            tool = activeTool,
            uiState = uiState,
            speakingId = speakingId,
            onToggleSpeak = onToggleSpeak,
            onSelectModelMode = onSelectModelMode,
            onSelectImageModelMode = onSelectImageModelMode,
            onBack = onCloseTool,
            onSelectLanguage = onSelectLanguage,
            onSelectTone = onSelectTone,
            onSelectCodeLanguage = onSelectCodeLanguage,
            onSelectMessageCategory = onSelectMessageCategory,
            onSetImageGenReference = onSetImageGenReference,
            onRunTool = onRunTool,
            onTogglePlanStep = onTogglePlanStep,
            onSelectQuizOption = onSelectQuizOption,
            modifier = modifier
        )
    } else {
        StudioCatalog(
            selectedModelMode = uiState.aiModelMode,
            onSelectModelMode = onSelectModelMode,
            onOpenTool = onOpenTool,
            modifier = modifier
        )
    }
}

@Composable
private fun StudioCatalog(
    selectedModelMode: AiModelMode,
    onSelectModelMode: (AiModelMode) -> Unit,
    onOpenTool: (StudioTool) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 760.dp)) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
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
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.55f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(20.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.studio_hero_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.studio_hero_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            ModelSelectorStrip(
                selectedMode = selectedModelMode,
                onSelectMode = onSelectModelMode,
                contentPadding = PaddingValues(0.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(ToolCards, key = { it.tool.name }) { meta ->
                    val accent = meta.accentColor()
                    Card(
                        onClick = { onOpenTool(meta.tool) },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_tool_card_${meta.tool.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = accent.copy(alpha = 0.16f),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = meta.icon,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Text(
                                text = stringResource(meta.titleRes),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(meta.descRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolWorkspace(
    tool: StudioTool,
    uiState: MainUiState,
    speakingId: String?,
    onToggleSpeak: (String, String) -> Unit,
    onSelectModelMode: (AiModelMode) -> Unit,
    onSelectImageModelMode: (ImageGenModelMode) -> Unit,
    onBack: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectTone: (String) -> Unit,
    onSelectCodeLanguage: (String) -> Unit,
    onSelectMessageCategory: (String) -> Unit,
    onSetImageGenReference: (Uri?) -> Unit,
    onRunTool: (String) -> Unit,
    onTogglePlanStep: (Int) -> Unit,
    onSelectQuizOption: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val softwareKeyboardController = LocalSoftwareKeyboardController.current
    val inputController = rememberSaveable(tool, saver = NativeInputController.Saver) {
        NativeInputController()
    }
    var showArabicKeyboard by rememberSaveable { mutableStateOf(false) }

    val voiceController = rememberVoiceDictationController { spoken ->
        inputController.appendWithSpace(spoken)
    }
    val voiceState by voiceController.helper.state.collectAsStateWithLifecycle()

    BackHandler(enabled = showArabicKeyboard || voiceState.isListening) {
        if (voiceState.isListening) {
            voiceController.cancel()
        } else {
            showArabicKeyboard = false
        }
    }

    val refImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSetImageGenReference(uri)
        }
    }

    val meta = ToolCards.first { it.tool == tool }
    val hintRes = when (tool) {
        StudioTool.SUMMARIZE -> R.string.studio_summarize_hint
        StudioTool.PLANNER -> R.string.studio_planner_hint
        StudioTool.TRANSLATE -> R.string.studio_translate_hint
        StudioTool.POLISH -> R.string.studio_polish_hint
        StudioTool.CODE_HELPER -> R.string.studio_code_hint
        StudioTool.QUIZ -> R.string.studio_quiz_hint
        StudioTool.IMAGE_GEN -> R.string.studio_image_gen_hint
        StudioTool.EMAIL_CV -> R.string.studio_email_hint
        StudioTool.STUDY_SOLVER -> R.string.studio_study_hint
        StudioTool.IDEA_ANALYZER -> R.string.studio_idea_hint
        StudioTool.FITNESS_MEAL -> R.string.studio_fitness_hint
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("studio_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_to_tools_desc)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(meta.titleRes),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    VoiceMicButton(
                        isListening = voiceState.isListening,
                        enabled = uiState.studioResult !is StudioResultState.Loading,
                        onClick = {
                            showArabicKeyboard = false
                            softwareKeyboardController?.hide()
                            inputController.hideIme()
                            voiceController.toggleListening()
                        },
                        testTag = "studio_voice_input_button"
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
                            .testTag("studio_arabic_keyboard_toggle")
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
                }
            }

            item(key = "input_area") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (tool != StudioTool.IMAGE_GEN) {
                        ModelSelectorStrip(
                            selectedMode = uiState.aiModelMode,
                            onSelectMode = onSelectModelMode,
                            contentPadding = PaddingValues(0.dp)
                        )
                    }
                    VoiceDictationBar(controller = voiceController)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = stringResource(R.string.studio_input_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            NativeTextInput(
                                controller = inputController,
                                placeholder = stringResource(hintRes),
                                readOnly = showArabicKeyboard,
                                minLines = 4,
                                maxLines = 8,
                                sendOnImeAction = false,
                                contentAlignment = Alignment.TopStart,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_input_field")
                            )
                        }
                    }

                    if (tool == StudioTool.TRANSLATE) {
                        Text(
                            text = stringResource(R.string.studio_target_language),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TargetLanguages) { lang ->
                                FilterChip(
                                    selected = uiState.targetLanguage == lang,
                                    onClick = { onSelectLanguage(lang) },
                                    label = { Text(lang) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }

                    if (tool == StudioTool.TRANSLATE || tool == StudioTool.POLISH) {
                        val tones = if (tool == StudioTool.TRANSLATE) TranslationTones else PolishTones
                        Text(
                            text = stringResource(R.string.studio_tone_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(tones) { tone ->
                                FilterChip(
                                    selected = uiState.selectedTone == tone,
                                    onClick = { onSelectTone(tone) },
                                    label = { Text(tone) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }

                    if (tool == StudioTool.CODE_HELPER) {
                        Text(
                            text = stringResource(R.string.studio_code_lang_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CodeLanguages) { lang ->
                                FilterChip(
                                    selected = uiState.codeLanguage == lang,
                                    onClick = { onSelectCodeLanguage(lang) },
                                    label = { Text(lang) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }

                    if (tool == StudioTool.EMAIL_CV) {
                        Text(
                            text = stringResource(R.string.studio_message_type_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(MessageCategories) { category ->
                                FilterChip(
                                    selected = uiState.messageCategory == category,
                                    onClick = { onSelectMessageCategory(category) },
                                    label = { Text(category) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }

                    if (tool == StudioTool.IMAGE_GEN) {
                        Text(
                            text = stringResource(R.string.ai_image_models_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.ai_image_blaze_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ImageGenModelMode.entries, key = { it.name }) { imgMode ->
                                FilterChip(
                                    selected = uiState.imageGenModelMode == imgMode,
                                    onClick = { onSelectImageModelMode(imgMode) },
                                    label = { Text("${imgMode.labelAr} (${imgMode.badgeText})") },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }

                        val refUri = uiState.imageGenRefUri
                        if (refUri == null) {
                            OutlinedButton(
                                onClick = {
                                    refImagePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("studio_image_ref_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.studio_image_ref_optional))
                            }
                        } else {
                            Box(modifier = Modifier.size(96.dp)) {
                                AsyncImage(
                                    model = remember(refUri) {
                                        ImageRequest.Builder(context)
                                            .data(refUri)
                                            .size(300)
                                            .build()
                                    },
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Surface(
                                    onClick = { onSetImageGenReference(null) },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.studio_image_ref_remove),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            showArabicKeyboard = false
                            softwareKeyboardController?.hide()
                            inputController.hideIme()
                            onRunTool(inputController.text)
                        },
                        enabled = uiState.studioResult !is StudioResultState.Loading,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("studio_run_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.studio_run_button),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            item(key = "result_area") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                ) {
                    val studioSpeakId = "studio_${tool.name}"
                    when (val result = uiState.studioResult) {
                        StudioResultState.Idle -> Unit
                        StudioResultState.Loading -> {
                            PulsingLoadingRow(label = stringResource(R.string.chat_thinking))
                        }
                        is StudioResultState.StreamingText -> {
                            TextResultCard(
                                text = result.text,
                                isStreaming = true,
                                isSpeaking = false,
                                onToggleSpeak = {},
                                onCopy = {},
                                onShare = {}
                            )
                        }
                        is StudioResultState.SuccessText -> {
                            TextResultCard(
                                text = result.text,
                                isStreaming = false,
                                isSpeaking = speakingId == studioSpeakId,
                                onToggleSpeak = { onToggleSpeak(studioSpeakId, result.text) },
                                onCopy = { copyTextToClipboard(context, result.text) },
                                onShare = { shareTextContent(context, result.text) },
                                onExplainCode = if (tool == StudioTool.CODE_HELPER) {
                                    { lang, code ->
                                        onRunTool("اشرح لي هذا الكود بلغة $lang خطوة بخطوة مع توضيح كل سطر:\n```$lang\n$code\n```")
                                    }
                                } else null,
                                onDebugCode = if (tool == StudioTool.CODE_HELPER) {
                                    { lang, code ->
                                        onRunTool("افحص هذا الكود بلغة $lang واستخرج أي أخطاء برمجية واقترح تحسينات:\n```$lang\n$code\n```")
                                    }
                                } else null
                            )
                        }
                        is StudioResultState.SuccessSummary -> {
                            val formatted = remember(result.summary) {
                                buildString {
                                    appendLine(result.summary.title)
                                    appendLine()
                                    appendLine(result.summary.tldr)
                                    appendLine()
                                    result.summary.keyPoints.forEach { appendLine("• $it") }
                                    appendLine()
                                    result.summary.actionItems.forEach { appendLine("✓ $it") }
                                }
                            }
                            SummaryResultCard(
                                summary = result.summary,
                                isSpeaking = speakingId == studioSpeakId,
                                onToggleSpeak = { onToggleSpeak(studioSpeakId, formatted) },
                                onCopy = { copyTextToClipboard(context, formatted) },
                                onShare = {
                                    shareTextContent(context, "${result.summary.title}\n\n${result.summary.tldr}")
                                }
                            )
                        }
                        is StudioResultState.SuccessPlan -> {
                            val formatted = remember(result.plan) {
                                buildString {
                                    appendLine(result.plan.goalTitle)
                                    appendLine("المدة: ${result.plan.estimatedDuration}")
                                    appendLine()
                                    result.plan.steps.forEachIndexed { idx, step ->
                                        appendLine("${idx + 1}. ${step.stepTitle} (${step.priority})")
                                        appendLine("   ${step.description}")
                                    }
                                    appendLine()
                                    appendLine("نصيحة: ${result.plan.proTip}")
                                }
                            }
                            ActionPlanCard(
                                plan = result.plan,
                                isSpeaking = speakingId == studioSpeakId,
                                onToggleStep = onTogglePlanStep,
                                onToggleSpeak = { onToggleSpeak(studioSpeakId, formatted) },
                                onCopy = { copyTextToClipboard(context, formatted) },
                                onShare = {
                                    shareTextContent(context, "${result.plan.goalTitle}\n${result.plan.proTip}")
                                }
                            )
                        }
                        is StudioResultState.SuccessQuiz -> {
                            val formatted = remember(result.quiz) {
                                buildString {
                                    appendLine(result.quiz.topicTitle)
                                    result.quiz.questions.forEachIndexed { idx, q ->
                                        appendLine("${idx + 1}. ${q.question}")
                                        val correct = q.options.getOrNull(q.correctIndex).orEmpty()
                                        appendLine("الإجابة: $correct")
                                    }
                                }
                            }
                            QuizResultCard(
                                quiz = result.quiz,
                                onSelectOption = onSelectQuizOption,
                                onCopy = { copyTextToClipboard(context, formatted) },
                                onShare = { shareTextContent(context, formatted) }
                            )
                        }
                        is StudioResultState.SuccessImage -> {
                            GeneratedImageCard(
                                bitmap = result.bitmap,
                                caption = result.caption,
                                onShareImage = {
                                    shareBitmapContent(context, result.bitmap, result.caption)
                                }
                            )
                        }
                        is StudioResultState.SuccessIdeaEvaluation -> {
                            val formatted = remember(result.evaluation) {
                                buildString {
                                    appendLine("${result.evaluation.ideaTitle} (${result.evaluation.scoreOutOfTen}/10)")
                                    appendLine(result.evaluation.verdict)
                                    appendLine()
                                    result.evaluation.strengths.forEach { appendLine("• $it") }
                                    appendLine()
                                    result.evaluation.firstSteps.forEachIndexed { i, s -> appendLine("${i + 1}. $s") }
                                }
                            }
                            IdeaEvaluationCard(
                                evaluation = result.evaluation,
                                isSpeaking = speakingId == studioSpeakId,
                                onToggleSpeak = { onToggleSpeak(studioSpeakId, formatted) },
                                onCopy = { copyTextToClipboard(context, formatted) },
                                onShare = { shareTextContent(context, formatted) }
                            )
                        }
                        is StudioResultState.SuccessMealRoutine -> {
                            val formatted = remember(result.routine) {
                                buildString {
                                    appendLine(result.routine.planTitle)
                                    appendLine(result.routine.estimatedCalories)
                                    appendLine()
                                    result.routine.highlights.forEach { appendLine("• $it") }
                                    appendLine()
                                    result.routine.steps.forEachIndexed { i, s -> appendLine("${i + 1}. $s") }
                                }
                            }
                            MealRoutineCard(
                                routine = result.routine,
                                isSpeaking = speakingId == studioSpeakId,
                                onToggleSpeak = { onToggleSpeak(studioSpeakId, formatted) },
                                onCopy = { copyTextToClipboard(context, formatted) },
                                onShare = { shareTextContent(context, formatted) }
                            )
                        }
                        is StudioResultState.Error -> {
                            ErrorBanner(
                                message = result.message,
                                onRetry = { onRunTool(inputController.text) }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = showArabicKeyboard) {
            ArabicKeyboard(
                onKeyPress = { ch -> inputController.append(ch) },
                onBackspace = { inputController.backspace() },
                onSubmit = { inputController.append("\n") },
                onClose = { showArabicKeyboard = false },
                submitIsSend = false
            )
        }
    }
}
