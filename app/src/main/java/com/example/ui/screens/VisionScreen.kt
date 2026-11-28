package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ai.AiModelMode
import com.example.ai.VisionMediaKind
import com.example.ai.VisionUiState
import com.example.ui.MainUiState
import com.example.ui.components.ArabicKeyboard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ModelSelectorStrip
import com.example.ui.components.NativeInputController
import com.example.ui.components.NativeTextInput
import com.example.ui.components.PulsingLoadingRow
import com.example.ui.components.ResultActionBar
import com.example.ui.components.RichMarkdownMessageBody
import com.example.ui.components.StreamingTypingBadge
import com.example.ui.components.VoiceDictationBar
import com.example.ui.components.VoiceMicButton
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.rememberVoiceDictationController
import com.example.ui.components.shareTextContent
import com.example.util.createTempCameraUri

private val ImagePresets = listOf(
    "وصف شامل" to "صف هذه الصورة بدقة واذكر أهم العناصر والأجواء الظاهرة فيها.",
    "قراءة وترجمة النص" to "استخرج كل النصوص المكتوبة في هذه الصورة، وإذا كانت بلغة أجنبية ترجمها إلى العربية.",
    "تحليل وتفاصيل" to "ما هي أهم الملاحظات أو المعلومات المفيدة التي يمكن استنتاجها من هذه الصورة؟"
)

private val DocumentPresets = listOf(
    "ملخص شامل" to "اقرأ هذا المستند بدقة وقدّم ملخصاً منظماً لأهم الأفكار والنقاط الأساسية فيه.",
    "استخراج المهام" to "استخرج من هذا المستند أهم التواريخ أو الأرقام أو الخطوات العملية المطلوبة.",
    "أسئلة وأجوبة" to "اشرح محتوى هذا المستند بأسلوب مبسط على شكل سؤال وجواب."
)

@Composable
fun VisionScreen(
    uiState: MainUiState,
    speakingId: String?,
    onToggleSpeak: (String, String) -> Unit,
    onSelectModelMode: (AiModelMode) -> Unit,
    onPickImage: (Uri?) -> Unit,
    onPickDocument: (Uri?) -> Unit,
    onAnalyze: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val softwareKeyboardController = LocalSoftwareKeyboardController.current
    val questionController = rememberSaveable(saver = NativeInputController.Saver) {
        NativeInputController()
    }
    var showArabicKeyboard by rememberSaveable { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val voiceController = rememberVoiceDictationController { spoken ->
        questionController.appendWithSpace(spoken)
    }
    val voiceState by voiceController.helper.state.collectAsStateWithLifecycle()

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
            onPickImage(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingCameraUri
        if (success && captured != null) {
            onPickImage(captured)
        }
        pendingCameraUri = null
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onPickDocument(uri)
        }
    }

    val launchCamera = {
        val uri = createTempCameraUri(context)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                ) {
                    Text(
                        text = stringResource(R.string.vision_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.vision_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ModelSelectorStrip(
                        selectedMode = uiState.aiModelMode,
                        onSelectMode = onSelectModelMode,
                        contentPadding = PaddingValues(0.dp)
                    )
                }
            }

            item(key = "media_card") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                ) {
                    if (uiState.visionMediaKind == VisionMediaKind.NONE) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .testTag("vision_empty_picker_card")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier.size(60.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.ImageSearch,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = stringResource(R.string.vision_empty_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.vision_empty_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = launchCamera,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("vision_camera_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.vision_take_photo))
                                }

                                OutlinedButton(
                                    onClick = {
                                        documentPickerLauncher.launch(
                                            arrayOf(
                                                "application/pdf",
                                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                                "application/msword",
                                                "text/*"
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("vision_pick_doc_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Description,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.vision_pick_doc))
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (uiState.visionMediaKind == VisionMediaKind.IMAGE && uiState.visionImageUri != null) {
                                AsyncImage(
                                    model = remember(uiState.visionImageUri) {
                                        ImageRequest.Builder(context)
                                            .data(uiState.visionImageUri)
                                            .size(800)
                                            .build()
                                    },
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(230.dp)
                                        .clip(RoundedCornerShape(22.dp))
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Description,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = uiState.visionDocumentName ?: "مستند",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "ملف جاهز للقراءة والتحليل",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (uiState.visionMediaKind == VisionMediaKind.DOCUMENT) {
                                            documentPickerLauncher.launch(
                                                arrayOf(
                                                    "application/pdf",
                                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                                    "application/msword",
                                                    "text/*"
                                                )
                                            )
                                        } else {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("vision_change_media_button")
                                ) {
                                    Icon(
                                        imageVector = if (uiState.visionMediaKind == VisionMediaKind.DOCUMENT) {
                                            Icons.Rounded.Description
                                        } else {
                                            Icons.Rounded.PhotoLibrary
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        stringResource(
                                            if (uiState.visionMediaKind == VisionMediaKind.DOCUMENT) {
                                                R.string.vision_change_doc
                                            } else {
                                                R.string.vision_change_photo
                                            }
                                        )
                                    )
                                }

                                Button(
                                    onClick = {
                                        showArabicKeyboard = false
                                        softwareKeyboardController?.hide()
                                        questionController.hideIme()
                                        onAnalyze(questionController.text)
                                    },
                                    enabled = uiState.visionState !is VisionUiState.Loading,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("vision_analyze_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DocumentScanner,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.vision_analyze_button))
                                }
                            }

                            val presets = if (uiState.visionMediaKind == VisionMediaKind.DOCUMENT) {
                                DocumentPresets
                            } else {
                                ImagePresets
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(presets) { (label, prompt) ->
                                    AssistChip(
                                        onClick = {
                                            showArabicKeyboard = false
                                            softwareKeyboardController?.hide()
                                            questionController.hideIme()
                                            onAnalyze(prompt)
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    )
                                }
                            }

                            VoiceDictationBar(controller = voiceController)

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NativeTextInput(
                                        controller = questionController,
                                        placeholder = stringResource(R.string.vision_custom_question_hint),
                                        readOnly = showArabicKeyboard,
                                        minLines = 1,
                                        maxLines = 3,
                                        sendOnImeAction = false,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(vertical = 8.dp)
                                            .testTag("vision_question_input")
                                    )

                                    VoiceMicButton(
                                        isListening = voiceState.isListening,
                                        enabled = uiState.visionState !is VisionUiState.Loading,
                                        onClick = {
                                            showArabicKeyboard = false
                                            softwareKeyboardController?.hide()
                                            questionController.hideIme()
                                            voiceController.toggleListening()
                                        },
                                        testTag = "vision_voice_input_button"
                                    )

                                    IconButton(
                                        onClick = {
                                            val next = !showArabicKeyboard
                                            showArabicKeyboard = next
                                            if (next) {
                                                softwareKeyboardController?.hide()
                                                questionController.hideIme()
                                            } else {
                                                questionController.focusAndShowIme()
                                            }
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("vision_arabic_keyboard_toggle")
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
                        }
                    }
                }
            }

            item(key = "vision_result") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                ) {
                    val visionSpeakId = "vision_result"
                    when (val state = uiState.visionState) {
                        VisionUiState.Idle -> Unit
                        VisionUiState.Loading -> {
                            PulsingLoadingRow(label = stringResource(R.string.chat_thinking))
                        }
                        is VisionUiState.Streaming -> {
                            VisionResultCard(
                                text = state.text,
                                isStreaming = true,
                                isSpeaking = false,
                                onToggleSpeak = {},
                                onCopy = {},
                                onShare = {}
                            )
                        }
                        is VisionUiState.Success -> {
                            VisionResultCard(
                                text = state.text,
                                isStreaming = false,
                                isSpeaking = speakingId == visionSpeakId,
                                onToggleSpeak = { onToggleSpeak(visionSpeakId, state.text) },
                                onCopy = { copyTextToClipboard(context, state.text) },
                                onShare = { shareTextContent(context, state.text) }
                            )
                        }
                        is VisionUiState.Error -> {
                            ErrorBanner(
                                message = state.message,
                                onRetry = { onAnalyze(questionController.text) }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = showArabicKeyboard) {
            ArabicKeyboard(
                onKeyPress = { ch -> questionController.append(ch) },
                onBackspace = { questionController.backspace() },
                onSubmit = {
                    showArabicKeyboard = false
                    onAnalyze(questionController.text)
                },
                onClose = { showArabicKeyboard = false },
                submitIsSend = true
            )
        }
    }
}

@Composable
private fun VisionResultCard(
    text: String,
    isStreaming: Boolean,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.vision_result_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            RichMarkdownMessageBody(
                text = text,
                textColor = MaterialTheme.colorScheme.onSurface
            )
            if (isStreaming) {
                StreamingTypingBadge()
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                ResultActionBar(
                    onCopy = onCopy,
                    onShare = onShare,
                    isSpeaking = isSpeaking,
                    onToggleSpeak = onToggleSpeak,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}
