package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.util.SpeechLanguage
import com.example.util.SpeechToTextHelper
import com.example.util.SpeechToTextState

@Stable
class VoiceDictationController(
    val helper: SpeechToTextHelper,
    val onRequestStart: () -> Unit
) {
    fun toggleListening() {
        if (helper.state.value.isListening) {
            helper.stopListening()
        } else {
            onRequestStart()
        }
    }

    fun stop() = helper.stopListening()
    fun cancel() = helper.cancelListening()
    fun toggleLanguage() = helper.toggleLanguage()
    fun clearError() = helper.clearError()
}

@Composable
fun rememberVoiceDictationController(
    onTranscribed: (String) -> Unit
): VoiceDictationController {
    val context = LocalContext.current
    val latestOnTranscribed by rememberUpdatedState(onTranscribed)

    val systemIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim()
            if (!spoken.isNullOrBlank()) {
                latestOnTranscribed(spoken)
            }
        }
    }

    val helper = remember(context) {
        SpeechToTextHelper(
            context = context,
            onFinalResult = { text -> latestOnTranscribed(text) },
            onFallbackToSystemIntent = { intent ->
                try {
                    systemIntentLauncher.launch(intent)
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.chat_voice_unavailable),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            helper.startListening()
        } else {
            // Fall back to system speech activity if available, otherwise inform user
            try {
                systemIntentLauncher.launch(helper.buildRecognizerIntent())
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(
                    context,
                    context.getString(R.string.chat_voice_permission_needed),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    DisposableEffect(helper) {
        onDispose {
            helper.destroy()
        }
    }

    return remember(helper) {
        VoiceDictationController(
            helper = helper,
            onRequestStart = {
                if (helper.isInAppRecognizerAvailable()) {
                    val hasPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasPermission) {
                        helper.startListening()
                    } else {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                } else {
                    try {
                        systemIntentLauncher.launch(helper.buildRecognizerIntent())
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.chat_voice_unavailable),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        )
    }
}

@Composable
fun VoiceDictationBar(
    controller: VoiceDictationController,
    autoSendEnabled: Boolean? = null,
    onToggleAutoSend: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val voiceState by controller.helper.state.collectAsStateWithLifecycle()

    AnimatedVisibility(
        visible = voiceState.isListening || voiceState.errorMessage != null,
        modifier = modifier
    ) {
        if (voiceState.isListening) {
            ActiveListeningCard(
                voiceState = voiceState,
                autoSendEnabled = autoSendEnabled,
                onToggleAutoSend = onToggleAutoSend,
                onToggleLanguage = controller::toggleLanguage,
                onStop = controller::stop,
                onCancel = controller::cancel
            )
        } else if (voiceState.errorMessage != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = voiceState.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = controller::clearError,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.exit_cancel),
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveListeningCard(
    voiceState: SpeechToTextState,
    autoSendEnabled: Boolean?,
    onToggleAutoSend: (() -> Unit)?,
    onToggleLanguage: () -> Unit,
    onStop: () -> Unit,
    onCancel: () -> Unit
) {
    val animatedLevel by animateFloatAsState(
        targetValue = voiceState.rmsLevel,
        animationSpec = tween(durationMillis = 120),
        label = "voiceRmsLevel"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("voice_dictation_bar")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Live level bars
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.height(24.dp)
                ) {
                    val multipliers = listOf(0.45f, 0.85f, 1.0f, 0.7f, 0.5f)
                    multipliers.forEach { mult ->
                        val barHeight = (6f + (16f * animatedLevel * mult)).dp
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(barHeight)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (voiceState.isReadyForSpeech) {
                            stringResource(R.string.chat_voice_listening)
                        } else {
                            stringResource(R.string.chat_voice_processing)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (voiceState.partialText.isNotBlank()) {
                        Text(
                            text = voiceState.partialText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onStop,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_dictation_stop_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = stringResource(R.string.chat_voice_stop_desc),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_dictation_cancel_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.exit_cancel),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onToggleLanguage,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.testTag("voice_dictation_lang_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(
                                if (voiceState.language == SpeechLanguage.ARABIC) {
                                    R.string.chat_voice_lang_ar
                                } else {
                                    R.string.chat_voice_lang_en
                                }
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (autoSendEnabled != null && onToggleAutoSend != null) {
                    FilterChip(
                        selected = autoSendEnabled,
                        onClick = onToggleAutoSend,
                        label = {
                            Text(
                                text = stringResource(R.string.chat_voice_auto_send),
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        modifier = Modifier.testTag("voice_dictation_autosend_chip")
                    )
                }
            }
        }
    }
}

@Composable
fun VoiceMicButton(
    isListening: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Icon(
            imageVector = if (isListening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
            contentDescription = stringResource(
                if (isListening) R.string.chat_voice_stop_desc else R.string.chat_voice_input_desc
            ),
            tint = if (isListening) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}
