package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice as AndroidTtsVoice
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.R
import com.example.ai.SirajVoice
import com.example.ai.VoiceGender
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.coroutines.coroutineContext

private const val TAG = "SpeechHelper"
private const val CLOUD_TTS_MODEL = "gemini-3.1-flash-tts-preview"
private const val DEFAULT_PCM_SAMPLE_RATE = 24_000
private const val TTS_INIT_WAIT_MS = 1_200L
private const val DEVICE_TTS_START_TIMEOUT_MS = 1_800L
private const val CLOUD_TTS_CHUNK_TIMEOUT_MS = 35_000L

private data class SynthesizedAudio(
    val bytes: ByteArray,
    val mimeType: String
)

class SpeechHelper(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var tts: TextToSpeech? = null
    @Volatile
    private var isReady = false
    private val initDeferred = CompletableDeferred<Boolean>()

    private var activeSpeechJob: Job? = null
    private var activeUtteranceId: String? = null
    private var utteranceStartSignal: CompletableDeferred<Boolean>? = null
    private var utteranceDoneSignal: CompletableDeferred<Boolean>? = null

    @Volatile
    private var activeAudioTrack: AudioTrack? = null
    @Volatile
    private var activeMediaPlayer: MediaPlayer? = null

    private var currentFocusRequest: AudioFocusRequest? = null
    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { /* Keep transient playback */ }

    private val _speakingId = MutableStateFlow<String?>(null)
    val speakingId: StateFlow<String?> = _speakingId.asStateFlow()

    private val _isPreparingSpeech = MutableStateFlow(false)
    val isPreparingSpeech: StateFlow<Boolean> = _isPreparingSpeech.asStateFlow()

    private val cloudTtsModelCache = mutableMapOf<String, GenerativeModel>()

    @OptIn(PublicPreviewAPI::class)
    private fun getCloudTtsModel(voice: SirajVoice): GenerativeModel {
        return synchronized(cloudTtsModelCache) {
            cloudTtsModelCache.getOrPut(voice.voiceId) {
                Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = CLOUD_TTS_MODEL,
                    generationConfig = generationConfig {
                        responseModalities = listOf(ResponseModality.AUDIO)
                        speechConfig = SpeechConfig(voice = Voice(voice.voiceId))
                    }
                )
            }
        }
    }

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                val ok = (status == TextToSpeech.SUCCESS)
                isReady = ok
                if (ok) {
                    tts?.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            if (utteranceId == activeUtteranceId) {
                                _isPreparingSpeech.value = false
                                _speakingId.value = utteranceId
                                utteranceStartSignal?.complete(true)
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            if (utteranceId == activeUtteranceId) {
                                utteranceDoneSignal?.complete(true)
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (utteranceId == activeUtteranceId) {
                                utteranceStartSignal?.complete(false)
                                utteranceDoneSignal?.complete(false)
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            Log.w(TAG, "Device TTS utterance error: $errorCode")
                            if (utteranceId == activeUtteranceId) {
                                utteranceStartSignal?.complete(false)
                                utteranceDoneSignal?.complete(false)
                            }
                        }
                    })
                } else {
                    Log.w(TAG, "Device TTS init failed with status=$status")
                }
                if (!initDeferred.isCompleted) {
                    initDeferred.complete(ok)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to construct TextToSpeech", e)
            isReady = false
            if (!initDeferred.isCompleted) {
                initDeferred.complete(false)
            }
        }
    }

    fun previewVoice(voice: SirajVoice) {
        val previewId = "voice_preview_${voice.voiceId}"
        val greeting = if (voice.gender == VoiceGender.FEMALE) {
            "أهلاً بك، أنا ${voice.labelAr} من تطبيق المطور قصي كاظم منديل، جاهزة لقراءة إجاباتك بوضوح."
        } else {
            "أهلاً بك، أنا ${voice.labelAr} من تطبيق المطور قصي كاظم منديل، جاهز لقراءة إجاباتك بوضوح."
        }
        toggleSpeak(id = previewId, text = greeting, voice = voice)
    }

    fun toggleSpeak(id: String, text: String, voice: SirajVoice = SirajVoice.ORUS) {
        if (_speakingId.value == id) {
            stop()
            return
        }

        val cleanText = cleanTextForSpeech(text)
        if (cleanText.isBlank()) {
            stop()
            return
        }

        stopInternal(resetUi = false)
        _speakingId.value = id
        _isPreparingSpeech.value = true

        warnIfMediaVolumeMuted()

        activeSpeechJob = scope.launch {
            try {
                val hasArabic = cleanText.any { ch -> ch in '\u0600'..'\u06FF' }
                val targetLocale = if (hasArabic) Locale("ar") else Locale.US

                // Always prefer Gemini Cloud TTS first so Arabic & English speech works
                // reliably with real audio output on both physical devices and emulators.
                val cloudOk = speakViaGeminiCloudTts(cleanText, voice)
                if (!cloudOk && isActive) {
                    val offlineOk = if (!isLikelyEmulator()) {
                        tryDeviceTtsIfReliable(id, cleanText, targetLocale, voice)
                    } else {
                        false
                    }
                    if (!offlineOk && isActive) {
                        showToast(appContext.getString(R.string.speech_failed_toast))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Speech playback failed", e)
                showToast(appContext.getString(R.string.speech_failed_toast))
            } finally {
                if (_speakingId.value == id) {
                    _speakingId.value = null
                    _isPreparingSpeech.value = false
                }
            }
        }
    }

    private suspend fun speakViaGeminiCloudTts(
        cleanText: String,
        voice: SirajVoice
    ): Boolean = coroutineScope {
        val chunks = splitIntoSpeechChunks(
            text = cleanText,
            firstChunkMaxChars = 180,
            nextChunkMaxChars = 400
        )
        if (chunks.isEmpty()) return@coroutineScope false

        val focusGranted = requestTransientAudioFocus()
        var anyAudioPlayed = false

        try {
            var nextPrefetch: Deferred<SynthesizedAudio?>? = async(Dispatchers.IO) {
                synthesizeChunkWithRetry(chunks[0], voice)
            }

            for (index in chunks.indices) {
                if (!isActive) break

                val audio = nextPrefetch?.await()
                nextPrefetch = if (index + 1 < chunks.size && isActive) {
                    async(Dispatchers.IO) {
                        synthesizeChunkWithRetry(chunks[index + 1], voice)
                    }
                } else {
                    null
                }

                if (audio == null || audio.bytes.isEmpty()) {
                    if (index == 0) {
                        nextPrefetch?.cancel()
                        return@coroutineScope false
                    }
                    continue
                }

                _isPreparingSpeech.value = false
                val played = playSynthesizedAudio(audio)
                if (played) {
                    anyAudioPlayed = true
                }
            }
            anyAudioPlayed
        } finally {
            if (focusGranted) {
                abandonAudioFocus()
            }
        }
    }

    private suspend fun synthesizeChunkWithRetry(
        chunkText: String,
        voice: SirajVoice
    ): SynthesizedAudio? {
        val model = getCloudTtsModel(voice)
        for (attempt in 0..1) {
            if (!coroutineContext.isActive) return null
            val prompt = if (attempt == 0) {
                buildStructuredTtsPrompt(chunkText, voice)
            } else {
                chunkText
            }
            try {
                val result = withTimeout(CLOUD_TTS_CHUNK_TIMEOUT_MS) {
                    val pcmBuffer = ByteArrayOutputStream()
                    var detectedMime = "audio/pcm"

                    model.generateContentStream(prompt).collect { chunk ->
                        if (!coroutineContext.isActive) return@collect
                        val parts = chunk.candidates
                            .firstOrNull()
                            ?.content
                            ?.parts
                            .orEmpty()

                        for (part in parts) {
                            if (part is InlineDataPart &&
                                part.mimeType.startsWith("audio/", ignoreCase = true) &&
                                part.inlineData.isNotEmpty()
                            ) {
                                detectedMime = part.mimeType.lowercase(Locale.US)
                                pcmBuffer.write(part.inlineData)
                            }
                        }
                    }

                    // If stream produced nothing, try unary generateContent once
                    if (pcmBuffer.size() == 0) {
                        val response = model.generateContent(prompt)
                        val parts = response.candidates
                            .firstOrNull()
                            ?.content
                            ?.parts
                            .orEmpty()
                        for (part in parts) {
                            if (part is InlineDataPart &&
                                part.mimeType.startsWith("audio/", ignoreCase = true) &&
                                part.inlineData.isNotEmpty()
                            ) {
                                detectedMime = part.mimeType.lowercase(Locale.US)
                                pcmBuffer.write(part.inlineData)
                            }
                        }
                    }

                    if (pcmBuffer.size() > 0) {
                        SynthesizedAudio(pcmBuffer.toByteArray(), detectedMime)
                    } else {
                        null
                    }
                }
                if (result != null) {
                    Log.d(TAG, "Synthesized ${result.bytes.size} bytes (${result.mimeType}) voice=${voice.voiceId}")
                    return result
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gemini TTS attempt ${attempt + 1} failed: ${e.message}", e)
                if (attempt == 0) delay(200)
            }
        }
        return null
    }

    private fun buildStructuredTtsPrompt(text: String, voice: SirajVoice): String {
        return """
            [Audio Profile: ${voice.audioProfileEn}]
            [Director's Notes: Speak clearly at a natural conversational pace. Read only the transcript below.]
            $text
        """.trimIndent()
    }

    private suspend fun playSynthesizedAudio(audio: SynthesizedAudio): Boolean {
        val isRawPcm = isRawPcmMimeType(audio.mimeType)
        val sampleRate = parseSampleRate(audio.mimeType) ?: DEFAULT_PCM_SAMPLE_RATE

        // Wrap raw PCM into a standard RIFF WAV file and play with MediaPlayer first,
        // because MediaPlayer uses Android's native resampler and AudioFlinger mixer reliably
        // across all emulators and physical hardware.
        val fileBytes: ByteArray
        val extension: String
        if (isRawPcm) {
            fileBytes = wrapPcmAsWav(audio.bytes, sampleRate)
            extension = "wav"
        } else {
            fileBytes = audio.bytes
            extension = when {
                audio.mimeType.contains("mp3") || audio.mimeType.contains("mpeg") -> "mp3"
                audio.mimeType.contains("ogg") -> "ogg"
                audio.mimeType.contains("aac") || audio.mimeType.contains("mp4") -> "m4a"
                else -> "wav"
            }
        }

        val mediaPlayerOk = playFileWithMediaPlayer(fileBytes, extension)
        if (mediaPlayerOk) return true

        // Fallback to AudioTrack upsampled to 48kHz if MediaPlayer failed on raw PCM
        if (isRawPcm && coroutineContext.isActive) {
            return playPcmWithAudioTrack48k(audio.bytes, sampleRate)
        }
        return false
    }

    private suspend fun playFileWithMediaPlayer(bytes: ByteArray, extension: String): Boolean {
        val tempFile = withContext(Dispatchers.IO) {
            File.createTempFile("siraj_tts_", ".$extension", appContext.cacheDir).apply {
                writeBytes(bytes)
            }
        }
        val doneDeferred = CompletableDeferred<Boolean>()
        var player: MediaPlayer? = null
        try {
            withContext(Dispatchers.IO) {
                player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(tempFile.absolutePath)
                    setVolume(1.0f, 1.0f)
                    setOnCompletionListener {
                        if (!doneDeferred.isCompleted) doneDeferred.complete(true)
                    }
                    setOnErrorListener { _, what, extra ->
                        Log.w(TAG, "MediaPlayer error what=$what extra=$extra")
                        if (!doneDeferred.isCompleted) doneDeferred.complete(false)
                        true
                    }
                    prepare()
                    activeMediaPlayer = this
                    start()
                }
            }
            return doneDeferred.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "MediaPlayer playback failed: ${e.message}", e)
            return false
        } finally {
            activeMediaPlayer = null
            withContext(Dispatchers.IO) {
                try {
                    player?.stop()
                } catch (_: Exception) {
                }
                try {
                    player?.release()
                } catch (_: Exception) {
                }
                tempFile.delete()
            }
        }
    }

    private suspend fun playPcmWithAudioTrack48k(pcmBytes: ByteArray, sourceRate: Int): Boolean =
        withContext(Dispatchers.IO) {
            val targetRate = 48_000
            val pcmToPlay = if (sourceRate == 24_000) {
                upsample24kTo48k(pcmBytes)
            } else {
                pcmBytes
            }
            val effectiveRate = if (sourceRate == 24_000) targetRate else sourceRate
            val minBuf = AudioTrack.getMinBufferSize(
                effectiveRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(8192)
            val bufferSize = maxOf(minBuf * 2, 16_384)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(effectiveRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            activeAudioTrack = track
            try {
                track.play()
                var offset = 0
                while (offset < pcmToPlay.size && coroutineContext.isActive) {
                    val written = track.write(
                        pcmToPlay,
                        offset,
                        pcmToPlay.size - offset,
                        AudioTrack.WRITE_BLOCKING
                    )
                    if (written <= 0) break
                    offset += written
                }
                val durationMs = ((offset / 2L) * 1000L / effectiveRate).coerceIn(300L, 25_000L)
                val endWait = System.currentTimeMillis() + durationMs + 500L
                val totalFrames = offset / 2L
                while (coroutineContext.isActive && System.currentTimeMillis() < endWait) {
                    val head = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                    if (head >= totalFrames) break
                    delay(40)
                }
                offset > 0
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "AudioTrack fallback failed: ${e.message}", e)
                false
            } finally {
                releaseAudioTrackImmediately(track)
                if (activeAudioTrack === track) {
                    activeAudioTrack = null
                }
            }
        }

    private suspend fun tryDeviceTtsIfReliable(
        id: String,
        cleanText: String,
        targetLocale: Locale,
        voice: SirajVoice
    ): Boolean {
        if (!isReady && !initDeferred.isCompleted) {
            withTimeoutOrNull(TTS_INIT_WAIT_MS) { initDeferred.await() }
        }
        val engine = tts
        if (!isReady || engine == null) return false

        val installedVoice = findInstalledOfflineVoice(engine, targetLocale) ?: return false

        return try {
            val langStatus = engine.setLanguage(installedVoice.locale)
            if (langStatus < TextToSpeech.LANG_AVAILABLE) {
                return false
            }
            engine.voice = installedVoice
            engine.setSpeechRate(1.0f)
            engine.setPitch(if (voice.gender == VoiceGender.FEMALE) 1.08f else 0.96f)

            val startSignal = CompletableDeferred<Boolean>()
            val doneSignal = CompletableDeferred<Boolean>()
            activeUtteranceId = id
            utteranceStartSignal = startSignal
            utteranceDoneSignal = doneSignal

            val focusGranted = requestTransientAudioFocus()
            try {
                val speakResult = engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, id)
                if (speakResult != TextToSpeech.SUCCESS) {
                    return false
                }

                val started = withTimeoutOrNull(DEVICE_TTS_START_TIMEOUT_MS) {
                    startSignal.await()
                } == true

                if (!started) {
                    engine.stop()
                    return false
                }

                _isPreparingSpeech.value = false
                val maxSpeechMs = (cleanText.length * 140L).coerceIn(8_000L, 45_000L)
                val completed = withTimeoutOrNull(maxSpeechMs) {
                    doneSignal.await()
                } == true
                if (!completed) {
                    engine.stop()
                }
                completed
            } finally {
                if (focusGranted) {
                    abandonAudioFocus()
                }
            }
        } catch (e: CancellationException) {
            engine.stop()
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "On-device TTS failed: ${e.message}", e)
            false
        } finally {
            activeUtteranceId = null
            utteranceStartSignal = null
            utteranceDoneSignal = null
        }
    }

    private fun findInstalledOfflineVoice(
        engine: TextToSpeech,
        targetLocale: Locale
    ): AndroidTtsVoice? {
        val targetLang = targetLocale.language
        val voices = try {
            engine.voices
        } catch (_: Exception) {
            null
        } ?: return null

        val offlineMatches = voices.filter { voice ->
            voice.locale != null &&
                voice.locale.language.equals(targetLang, ignoreCase = true) &&
                !voice.isNetworkConnectionRequired &&
                voice.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
        }
        if (offlineMatches.isEmpty()) return null

        return offlineMatches.firstOrNull {
            it.locale.country.equals("IQ", ignoreCase = true) ||
                it.locale.country.equals("SA", ignoreCase = true) ||
                it.locale.country.equals("EG", ignoreCase = true) ||
                it.locale.country.equals("US", ignoreCase = true)
        } ?: offlineMatches.first()
    }

    private fun isLikelyEmulator(): Boolean {
        return (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic")) ||
            Build.FINGERPRINT.startsWith("generic") ||
            Build.FINGERPRINT.startsWith("unknown") ||
            Build.HARDWARE.contains("goldfish") ||
            Build.HARDWARE.contains("ranchu") ||
            Build.MODEL.contains("google_sdk") ||
            Build.MODEL.contains("Emulator") ||
            Build.MODEL.contains("Android SDK built for") ||
            Build.PRODUCT.contains("sdk") ||
            Build.PRODUCT.contains("emulator")
    }

    private fun isRawPcmMimeType(mime: String): Boolean {
        return mime.contains("pcm") || mime.contains("l16") || mime == "audio/raw"
    }

    private fun parseSampleRate(mime: String): Int? {
        val match = Regex("""rate=(\d+)""").find(mime) ?: return null
        return match.groupValues.getOrNull(1)?.toIntOrNull()?.takeIf { it in 8_000..96_000 }
    }

    private fun releaseAudioTrackImmediately(track: AudioTrack) {
        try {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.pause()
            }
            track.flush()
            track.stop()
        } catch (_: Exception) {
        }
        try {
            track.release()
        } catch (_: Exception) {
        }
    }

    private fun warnIfMediaVolumeMuted() {
        val am = audioManager ?: return
        try {
            val currentVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (currentVol == 0) {
                showToast(appContext.getString(R.string.speech_volume_muted))
            }
        } catch (_: Exception) {
        }
    }

    private fun requestTransientAudioFocus(): Boolean {
        val am = audioManager ?: return false
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setOnAudioFocusChangeListener(focusChangeListener)
                    .build()
                currentFocusRequest = req
                am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    focusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                currentFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                currentFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(focusChangeListener)
            }
        } catch (_: Exception) {
        }
    }

    private fun showToast(message: String) {
        mainHandler.post {
            Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
        }
    }

    fun stop() {
        stopInternal(resetUi = true)
    }

    private fun stopInternal(resetUi: Boolean) {
        activeSpeechJob?.cancel()
        activeSpeechJob = null
        activeUtteranceId = null
        utteranceStartSignal?.cancel()
        utteranceStartSignal = null
        utteranceDoneSignal?.cancel()
        utteranceDoneSignal = null

        try {
            tts?.stop()
        } catch (_: Exception) {
        }

        activeAudioTrack?.let { track ->
            releaseAudioTrackImmediately(track)
            activeAudioTrack = null
        }

        activeMediaPlayer?.let { player ->
            try {
                player.stop()
            } catch (_: Exception) {
            }
            try {
                player.release()
            } catch (_: Exception) {
            }
            activeMediaPlayer = null
        }

        abandonAudioFocus()

        if (resetUi) {
            _speakingId.value = null
            _isPreparingSpeech.value = false
        }
    }

    fun shutdown() {
        stopInternal(resetUi = true)
        scope.cancel()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}

private fun wrapPcmAsWav(pcmData: ByteArray, sampleRate: Int): ByteArray {
    val channels = 1
    val bitsPerSample = 16
    val byteRate = sampleRate * channels * bitsPerSample / 8
    val blockAlign = channels * bitsPerSample / 8
    val dataSize = pcmData.size
    val totalFileSize = 44 + dataSize

    val buffer = ByteBuffer.allocate(totalFileSize).order(ByteOrder.LITTLE_ENDIAN)
    buffer.put(byteArrayOf('R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte()))
    buffer.putInt(36 + dataSize)
    buffer.put(byteArrayOf('W'.code.toByte(), 'A'.code.toByte(), 'V'.code.toByte(), 'E'.code.toByte()))
    buffer.put(byteArrayOf('f'.code.toByte(), 'm'.code.toByte(), 't'.code.toByte(), ' '.code.toByte()))
    buffer.putInt(16) // PCM subchunk size
    buffer.putShort(1) // PCM format = 1
    buffer.putShort(channels.toShort())
    buffer.putInt(sampleRate)
    buffer.putInt(byteRate)
    buffer.putShort(blockAlign.toShort())
    buffer.putShort(bitsPerSample.toShort())
    buffer.put(byteArrayOf('d'.code.toByte(), 'a'.code.toByte(), 't'.code.toByte(), 'a'.code.toByte()))
    buffer.putInt(dataSize)
    buffer.put(pcmData)
    return buffer.array()
}

private fun upsample24kTo48k(pcm24k: ByteArray): ByteArray {
    val sampleCount = pcm24k.size / 2
    if (sampleCount <= 1) return pcm24k
    val inBuf = ByteBuffer.wrap(pcm24k).order(ByteOrder.LITTLE_ENDIAN)
    val outBuf = ByteBuffer.allocate(sampleCount * 4).order(ByteOrder.LITTLE_ENDIAN)
    var prev = inBuf.getShort().toInt()
    for (i in 1 until sampleCount) {
        val next = inBuf.getShort().toInt()
        outBuf.putShort(prev.toShort())
        outBuf.putShort(((prev + next) / 2).toShort())
        prev = next
    }
    outBuf.putShort(prev.toShort())
    outBuf.putShort(prev.toShort())
    return outBuf.array()
}

private fun cleanTextForSpeech(raw: String): String {
    return raw
        .replace(Regex("""```[\s\S]*?```"""), " ")
        .replace(Regex("""\[(.*?)\]\((.*?)\)"""), "$1")
        .replace("**", "")
        .replace("__", "")
        .replace("###", "")
        .replace("##", "")
        .replace("#", "")
        .replace("`", "")
        .replace(Regex("""^\s*[-*•]\s+""", RegexOption.MULTILINE), "")
        .replace(Regex("""\s+"""), " ")
        .trim()
}

private fun splitIntoSpeechChunks(
    text: String,
    firstChunkMaxChars: Int,
    nextChunkMaxChars: Int
): List<String> {
    if (text.length <= firstChunkMaxChars) return listOf(text)

    val sentences = text.split(Regex("""(?<=[.!؟!\n،])\s+"""))
    val chunks = mutableListOf<String>()
    val current = StringBuilder()

    for (sentence in sentences) {
        val part = sentence.trim()
        if (part.isEmpty()) continue

        val limit = if (chunks.isEmpty()) firstChunkMaxChars else nextChunkMaxChars

        if (part.length > limit) {
            if (current.isNotEmpty()) {
                chunks.add(current.toString().trim())
                current.clear()
            }
            var start = 0
            while (start < part.length) {
                val activeLimit = if (chunks.isEmpty()) firstChunkMaxChars else nextChunkMaxChars
                val end = (start + activeLimit).coerceAtMost(part.length)
                val splitAt = if (end < part.length) {
                    val lastSpace = part.lastIndexOf(' ', end)
                    if (lastSpace > start + 40) lastSpace else end
                } else {
                    end
                }
                chunks.add(part.substring(start, splitAt).trim())
                start = splitAt
                while (start < part.length && part[start] == ' ') start++
            }
            continue
        }

        if (current.length + part.length + 1 > limit && current.isNotEmpty()) {
            chunks.add(current.toString().trim())
            current.clear()
        }
        if (current.isNotEmpty()) current.append(' ')
        current.append(part)
    }

    if (current.isNotEmpty()) {
        chunks.add(current.toString().trim())
    }
    return chunks.filter { it.isNotBlank() }
}

fun createTempCameraUri(context: Context): Uri {
    val file = File(context.cacheDir, "siraj_cam_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

fun createShareableBitmapUri(context: Context, bitmap: Bitmap): Uri {
    val file = File(context.cacheDir, "siraj_ai_art_${System.currentTimeMillis()}.png")
    FileOutputStream(file).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
