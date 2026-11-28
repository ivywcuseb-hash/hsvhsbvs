package com.example.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class SpeechLanguage(val localeTag: String) {
    ARABIC("ar"),
    ENGLISH("en-US")
}

data class SpeechToTextState(
    val isListening: Boolean = false,
    val isReadyForSpeech: Boolean = false,
    val partialText: String = "",
    val rmsLevel: Float = 0f,
    val language: SpeechLanguage = SpeechLanguage.ARABIC,
    val errorMessage: String? = null
)

class SpeechToTextHelper(
    private val context: Context,
    private val onFinalResult: (String) -> Unit,
    private val onFallbackToSystemIntent: (Intent) -> Unit
) {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null

    private val _state = MutableStateFlow(SpeechToTextState())
    val state: StateFlow<SpeechToTextState> = _state.asStateFlow()

    fun isInAppRecognizerAvailable(): Boolean {
        return try {
            SpeechRecognizer.isRecognitionAvailable(appContext)
        } catch (_: Exception) {
            false
        }
    }

    fun toggleLanguage() {
        val next = if (_state.value.language == SpeechLanguage.ARABIC) {
            SpeechLanguage.ENGLISH
        } else {
            SpeechLanguage.ARABIC
        }
        val wasListening = _state.value.isListening
        if (wasListening) {
            cancelListening()
        }
        _state.update { it.copy(language = next, errorMessage = null) }
        if (wasListening) {
            startListening()
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun buildRecognizerIntent(language: SpeechLanguage = _state.value.language): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                appContext.getString(R.string.chat_voice_listening)
            )
        }
    }

    fun startListening() {
        if (!isInAppRecognizerAvailable()) {
            _state.update { it.copy(isListening = false, errorMessage = null) }
            onFallbackToSystemIntent(buildRecognizerIntent())
            return
        }

        try {
            destroyRecognizer()
            val instance = SpeechRecognizer.createSpeechRecognizer(appContext)
            recognizer = instance
            instance.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.update {
                        it.copy(
                            isListening = true,
                            isReadyForSpeech = true,
                            errorMessage = null
                        )
                    }
                }

                override fun onBeginningOfSpeech() {
                    _state.update { it.copy(isListening = true, isReadyForSpeech = true) }
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = (rmsdB.coerceIn(0f, 12f) / 12f)
                    _state.update { it.copy(rmsLevel = normalized) }
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _state.update { it.copy(isReadyForSpeech = false, rmsLevel = 0f) }
                }

                override fun onError(error: Int) {
                    val lastPartial = _state.value.partialText.trim()
                    if ((error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) &&
                        lastPartial.isNotEmpty()
                    ) {
                        _state.update {
                            it.copy(
                                isListening = false,
                                isReadyForSpeech = false,
                                partialText = "",
                                rmsLevel = 0f,
                                errorMessage = null
                            )
                        }
                        onFinalResult(lastPartial)
                        return
                    }

                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> appContext.getString(R.string.chat_voice_no_match)
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> appContext.getString(R.string.chat_voice_network_error)
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> appContext.getString(R.string.chat_voice_permission_needed)
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                        SpeechRecognizer.ERROR_CLIENT -> null
                        else -> appContext.getString(R.string.chat_voice_no_match)
                    }
                    _state.update {
                        it.copy(
                            isListening = false,
                            isReadyForSpeech = false,
                            partialText = "",
                            rmsLevel = 0f,
                            errorMessage = msg
                        )
                    }
                }

                override fun onResults(results: Bundle?) {
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    val fallbackPartial = _state.value.partialText.trim()
                    val finalText = spoken.ifEmpty { fallbackPartial }

                    _state.update {
                        it.copy(
                            isListening = false,
                            isReadyForSpeech = false,
                            partialText = "",
                            rmsLevel = 0f,
                            errorMessage = null
                        )
                    }
                    if (finalText.isNotEmpty()) {
                        onFinalResult(finalText)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        _state.update { it.copy(partialText = partial) }
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            _state.update {
                it.copy(
                    isListening = true,
                    isReadyForSpeech = false,
                    partialText = "",
                    rmsLevel = 0f,
                    errorMessage = null
                )
            }
            instance.startListening(buildRecognizerIntent())
        } catch (_: Exception) {
            _state.update { it.copy(isListening = false, isReadyForSpeech = false, rmsLevel = 0f) }
            onFallbackToSystemIntent(buildRecognizerIntent())
        }
    }

    fun stopListening() {
        try {
            recognizer?.stopListening()
        } catch (_: Exception) {
        }
        _state.update { it.copy(isReadyForSpeech = false, rmsLevel = 0f) }
    }

    fun cancelListening() {
        try {
            recognizer?.cancel()
        } catch (_: Exception) {
        }
        _state.update {
            it.copy(
                isListening = false,
                isReadyForSpeech = false,
                partialText = "",
                rmsLevel = 0f
            )
        }
    }

    fun destroy() {
        destroyRecognizer()
    }

    private fun destroyRecognizer() {
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            recognizer = null
        }
    }
}
