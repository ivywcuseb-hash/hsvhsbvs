package com.example.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ai.AiConnectionStatus
import com.example.ai.AiModelMode
import com.example.ai.AiPersona
import com.example.ai.AppTab
import com.example.ai.ChatMessage
import com.example.ai.GeminiRepository
import com.example.ai.ImageGenModelMode
import com.example.ai.SirajVoice
import com.example.ai.StudioResultState
import com.example.ai.StudioTool
import com.example.ai.VisionMediaKind
import com.example.ai.VisionUiState
import com.example.data.AdminAuditEntry
import com.example.data.AppConfigLimits
import com.example.data.ConversationSummary
import com.example.data.FirestorePlatformRepository
import com.example.data.OperationType
import com.example.data.SystemLogEntry
import com.example.data.UserAccount
import com.example.data.WebSource
import com.example.data.handleFirestoreError
import com.example.ui.theme.AppThemeStyle
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.Firebase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "MainViewModel"

data class MainUiState(
    val isDarkTheme: Boolean = true,
    val isEyeComfortMode: Boolean = false,
    val appThemeStyle: AppThemeStyle = AppThemeStyle.CLASSIC,
    val uiScale: Float = 1.0f,
    val selectedTab: AppTab = AppTab.CHAT,

    // AI Hub & Connection
    val aiModelMode: AiModelMode = AiModelMode.SMART,
    val imageGenModelMode: ImageGenModelMode = ImageGenModelMode.STANDARD,
    val aiPersona: AiPersona = AiPersona.GENERAL,
    val selectedVoice: SirajVoice = SirajVoice.ORUS,
    val connectionStatus: AiConnectionStatus = AiConnectionStatus.Idle,

    // Platform User, Cloud Sync, Web Search & Admin State
    val userAccount: UserAccount? = null,
    val appConfig: AppConfigLimits = AppConfigLimits(),
    val conversations: List<ConversationSummary> = emptyList(),
    val activeConversationId: String? = null,
    val webSearchEnabled: Boolean = false,
    val handsFreeVoiceEnabled: Boolean = false,
    val allUsers: List<UserAccount> = emptyList(),
    val systemLogs: List<SystemLogEntry> = emptyList(),
    val adminAuditLogs: List<AdminAuditEntry> = emptyList(),
    val platformNotice: String? = null,

    // Chat state (text input lives locally in the composable to eliminate keystroke recompositions)
    val chatMessages: List<ChatMessage> = emptyList(),
    val chatAttachedImageUri: Uri? = null,
    val isChatGenerating: Boolean = false,
    val chatError: String? = null,

    // Studio state
    val activeTool: StudioTool? = null,
    val targetLanguage: String = "الإنجليزية",
    val selectedTone: String = "احترافي",
    val codeLanguage: String = "Kotlin",
    val messageCategory: String = "بريد عمل رسمي",
    val imageGenRefUri: Uri? = null,
    val studioResult: StudioResultState = StudioResultState.Idle,

    // Vision & Documents state
    val visionImageUri: Uri? = null,
    val visionDocumentUri: Uri? = null,
    val visionDocumentName: String? = null,
    val visionMediaKind: VisionMediaKind = VisionMediaKind.NONE,
    val visionState: VisionUiState = VisionUiState.Idle
)

class MainViewModel(
    private val repository: GeminiRepository = GeminiRepository(),
    private val firestoreRepo: FirestorePlatformRepository? = null,
    private val currentUserId: String? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _streamingChatText = MutableStateFlow("")
    val streamingChatText: StateFlow<String> = _streamingChatText.asStateFlow()

    private var chatJob: Job? = null
    private var studioJob: Job? = null
    private var visionJob: Job? = null
    private var pingJob: Job? = null
    private var cloudSyncJobs: MutableList<Job> = mutableListOf()
    private var adminSyncJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.warmUp()
        }
        startCloudObserversIfAuthenticated()
    }

    private fun startCloudObserversIfAuthenticated() {
        val repo = firestoreRepo ?: return
        val uid = currentUserId?.takeIf { it.isNotBlank() } ?: return

        viewModelScope.launch {
            val firebaseUser = Firebase.auth.currentUser
            if (firebaseUser != null && firebaseUser.uid == uid) {
                repo.ensureUserProfile(firebaseUser).onSuccess { account ->
                    _uiState.update { it.copy(userAccount = account) }
                    if (account.isAdminUser) {
                        startAdminObservers(repo)
                    }
                }
            }
        }

        cloudSyncJobs += viewModelScope.launch {
            repo.observeUserProfile(uid)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.GET, "users/$uid")
                }
                .collect { account ->
                    if (account != null) {
                        _uiState.update { it.copy(userAccount = account) }
                        if (account.isAdminUser && adminSyncJob == null) {
                            startAdminObservers(repo)
                        } else if (!account.isAdminUser && adminSyncJob != null) {
                            stopAdminObservers()
                        }
                    }
                }
        }

        cloudSyncJobs += viewModelScope.launch {
            repo.observeAppConfig()
                .collect { config ->
                    _uiState.update { state ->
                        state.copy(
                            appConfig = config,
                            webSearchEnabled = if (config.webSearchAllowed) state.webSearchEnabled else false,
                            handsFreeVoiceEnabled = if (config.voiceConversationAllowed) state.handsFreeVoiceEnabled else false
                        )
                    }
                }
        }

        cloudSyncJobs += viewModelScope.launch {
            repo.observeConversations(uid)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "users/$uid/conversations")
                }
                .collect { items ->
                    _uiState.update { it.copy(conversations = items) }
                }
        }
    }

    private fun startAdminObservers(repo: FirestorePlatformRepository) {
        if (adminSyncJob != null) return
        adminSyncJob = viewModelScope.launch {
            launch {
                repo.observeAllUsers()
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "users")
                    }
                    .collect { users ->
                        _uiState.update { it.copy(allUsers = users) }
                    }
            }
            launch {
                repo.observeSystemLogs()
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "systemLogs")
                    }
                    .collect { logs ->
                        _uiState.update { it.copy(systemLogs = logs) }
                    }
            }
            launch {
                repo.observeAdminAuditLogs()
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "adminLogs")
                    }
                    .collect { audits ->
                        _uiState.update { it.copy(adminAuditLogs = audits) }
                    }
            }
        }
    }

    private fun stopAdminObservers() {
        adminSyncJob?.cancel()
        adminSyncJob = null
        _uiState.update {
            it.copy(
                allUsers = emptyList(),
                systemLogs = emptyList(),
                adminAuditLogs = emptyList()
            )
        }
    }

    fun toggleTheme() {
        _uiState.update {
            val nextDark = if (it.isEyeComfortMode) false else !it.isDarkTheme
            it.copy(
                isDarkTheme = nextDark,
                isEyeComfortMode = false
            )
        }
    }

    fun setAppearanceMode(isDark: Boolean, isEyeComfort: Boolean) {
        _uiState.update {
            it.copy(
                isDarkTheme = isDark,
                isEyeComfortMode = isEyeComfort
            )
        }
    }

    fun toggleEyeComfortMode() {
        _uiState.update { it.copy(isEyeComfortMode = !it.isEyeComfortMode) }
    }

    fun setAppThemeStyle(style: AppThemeStyle) {
        _uiState.update {
            it.copy(
                appThemeStyle = style,
                isEyeComfortMode = false
            )
        }
    }

    fun setUiScale(scale: Float) {
        _uiState.update { it.copy(uiScale = scale.coerceIn(0.85f, 1.25f)) }
    }

    fun restorePreferences(
        isDarkTheme: Boolean,
        isEyeComfortMode: Boolean,
        uiScale: Float,
        selectedVoice: SirajVoice?,
        themeStyle: AppThemeStyle? = null
    ) {
        _uiState.update {
            it.copy(
                isDarkTheme = isDarkTheme,
                isEyeComfortMode = isEyeComfortMode,
                uiScale = uiScale.coerceIn(0.85f, 1.25f),
                selectedVoice = selectedVoice ?: it.selectedVoice,
                appThemeStyle = themeStyle ?: it.appThemeStyle
            )
        }
    }

    fun restoreChatHistory(savedMessages: List<ChatMessage>) {
        if (savedMessages.isEmpty()) return
        _uiState.update { state ->
            if (state.chatMessages.isEmpty() && state.activeConversationId == null) {
                state.copy(chatMessages = savedMessages)
            } else {
                state
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun clearPlatformNotice() {
        _uiState.update { it.copy(platformNotice = null) }
    }

    // ---- AI HUB ----

    fun setAiModelMode(mode: AiModelMode) {
        _uiState.update { it.copy(aiModelMode = mode) }
        val persona = _uiState.value.aiPersona
        viewModelScope.launch(Dispatchers.IO) {
            repository.warmUpModel(mode, persona)
        }
    }

    fun setImageGenModelMode(mode: ImageGenModelMode) {
        _uiState.update { it.copy(imageGenModelMode = mode) }
    }

    fun setAiPersona(persona: AiPersona) {
        _uiState.update { it.copy(aiPersona = persona) }
        val mode = _uiState.value.aiModelMode
        viewModelScope.launch(Dispatchers.IO) {
            repository.warmUpModel(mode, persona)
        }
    }

    fun setSelectedVoice(voice: SirajVoice) {
        _uiState.update { it.copy(selectedVoice = voice) }
    }

    fun toggleWebSearch() {
        _uiState.update { state ->
            if (!state.appConfig.webSearchAllowed && !state.webSearchEnabled) {
                state.copy(platformNotice = "تم تعطيل البحث المباشر مؤقتاً من إعدادات الإدارة.")
            } else {
                state.copy(webSearchEnabled = !state.webSearchEnabled)
            }
        }
    }

    fun toggleHandsFreeVoice() {
        _uiState.update { state ->
            if (!state.appConfig.voiceConversationAllowed && !state.handsFreeVoiceEnabled) {
                state.copy(platformNotice = "المحادثة الصوتية المستمرة مقيدة حالياً من قِبل الإدارة.")
            } else {
                state.copy(handsFreeVoiceEnabled = !state.handsFreeVoiceEnabled)
            }
        }
    }

    fun testAiConnection() {
        val currentMode = _uiState.value.aiModelMode
        pingJob?.cancel()
        pingJob = viewModelScope.launch {
            _uiState.update { it.copy(connectionStatus = AiConnectionStatus.Testing) }
            try {
                val latency = repository.testAiConnection(currentMode)
                _uiState.update {
                    it.copy(
                        connectionStatus = AiConnectionStatus.Connected(
                            latencyMs = latency,
                            modelId = currentMode.modelId
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI connection check failed", e)
                val formatted = repository.formatAiError(e)
                _uiState.update {
                    it.copy(connectionStatus = AiConnectionStatus.Failed(formatted))
                }
                val uid = currentUserId
                if (uid != null) {
                    firestoreRepo?.logSanitizedError(uid, "network_error", formatted, "ai_hub")
                }
            }
        }
    }

    // ---- CONVERSATION CLOUD MANAGEMENT ----

    fun startNewConversation() {
        chatJob?.cancel()
        _streamingChatText.value = ""
        _uiState.update {
            it.copy(
                activeConversationId = null,
                chatMessages = emptyList(),
                chatAttachedImageUri = null,
                isChatGenerating = false,
                chatError = null
            )
        }
    }

    fun selectConversation(conv: ConversationSummary) {
        val repo = firestoreRepo ?: return
        val uid = currentUserId ?: return
        chatJob?.cancel()
        _streamingChatText.value = ""
        viewModelScope.launch {
            repo.loadConversationMessages(uid, conv.id)
                .onSuccess { messages ->
                    val parsedMode = AiModelMode.entries.firstOrNull { it.name == conv.modelMode }
                    val parsedPersona = AiPersona.entries.firstOrNull { it.name == conv.persona }
                    _uiState.update { state ->
                        state.copy(
                            activeConversationId = conv.id,
                            chatMessages = messages,
                            aiModelMode = parsedMode ?: state.aiModelMode,
                            aiPersona = parsedPersona ?: state.aiPersona,
                            webSearchEnabled = conv.webSearchEnabled && state.appConfig.webSearchAllowed,
                            isChatGenerating = false,
                            chatError = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(platformNotice = err.localizedMessage ?: "تعذر تحميل المحادثة المختارة.")
                    }
                }
        }
    }

    fun renameConversation(convId: String, newTitle: String) {
        val repo = firestoreRepo ?: return
        val uid = currentUserId ?: return
        viewModelScope.launch {
            repo.renameConversation(uid, convId, newTitle)
                .onFailure { err ->
                    _uiState.update {
                        it.copy(platformNotice = err.localizedMessage ?: "تعذر إعادة تسمية المحادثة.")
                    }
                }
        }
    }

    fun deleteConversation(convId: String) {
        val repo = firestoreRepo ?: return
        val uid = currentUserId ?: return
        viewModelScope.launch {
            repo.deleteConversation(uid, convId)
                .onSuccess {
                    if (_uiState.value.activeConversationId == convId) {
                        startNewConversation()
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(platformNotice = err.localizedMessage ?: "تعذر حذف المحادثة.")
                    }
                }
        }
    }

    // ---- PROFILE & ADMIN ACTIONS ----

    fun saveUserPreferences(
        assistantName: String,
        preferredLanguage: String,
        voiceAutoSpeak: Boolean,
        notificationsEnabled: Boolean,
        privacySaveCloud: Boolean
    ) {
        val repo = firestoreRepo ?: return
        val uid = currentUserId ?: return
        viewModelScope.launch {
            repo.updateUserPreferences(
                userId = uid,
                assistantName = assistantName,
                preferredLanguage = preferredLanguage,
                voiceAutoSpeak = voiceAutoSpeak,
                notificationsEnabled = notificationsEnabled,
                privacySaveCloud = privacySaveCloud
            ).onSuccess {
                _uiState.update { it.copy(platformNotice = "تم حفظ تفضيلات الحساب بنجاح.") }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(platformNotice = err.localizedMessage ?: "تعذر حفظ التفضيلات حالياً.")
                }
            }
        }
    }

    fun adminUpdateAppConfig(config: AppConfigLimits) {
        val repo = firestoreRepo ?: return
        val uid = currentUserId ?: return
        viewModelScope.launch {
            repo.adminUpdateAppConfig(uid, config)
                .onSuccess {
                    _uiState.update { it.copy(platformNotice = "تم تطبيق الإعدادات العامة للمنصة.") }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(platformNotice = err.localizedMessage ?: "تعذر تحديث الإعدادات العامة.")
                    }
                }
        }
    }

    fun adminUpdateUserControl(target: UserAccount, role: String, status: String, limit: Long) {
        val repo = firestoreRepo ?: return
        val uid = currentUserId ?: return
        viewModelScope.launch {
            repo.adminUpdateUserControl(
                adminUid = uid,
                targetUser = target,
                newRole = role,
                newStatus = status,
                newDailyLimit = limit
            ).onSuccess {
                _uiState.update { it.copy(platformNotice = "تم تحديث صلاحيات وحدود ${target.displayName}.") }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(platformNotice = err.localizedMessage ?: "تعذر تحديث بيانات المستخدم.")
                }
            }
        }
    }

    fun adminDeleteSystemLog(logId: String) {
        val repo = firestoreRepo ?: return
        val uid = currentUserId ?: return
        viewModelScope.launch {
            repo.adminDeleteSystemLog(uid, logId)
                .onFailure { err ->
                    _uiState.update {
                        it.copy(platformNotice = err.localizedMessage ?: "تعذر حذف السجل.")
                    }
                }
        }
    }

    fun signOutSafely() {
        chatJob?.cancel()
        studioJob?.cancel()
        visionJob?.cancel()
        pingJob?.cancel()
        stopAdminObservers()
        cloudSyncJobs.forEach { it.cancel() }
        cloudSyncJobs.clear()
        viewModelScope.launch {
            withContext(NonCancellable) {
                try {
                    Firebase.auth.signOut()
                } catch (e: Exception) {
                    Log.w(TAG, "Sign out warning: ${e.message}")
                }
            }
        }
    }

    // ---- CHAT ----

    fun attachChatImage(uri: Uri?) {
        _uiState.update { it.copy(chatAttachedImageUri = uri, chatError = null) }
    }

    fun clearChat() {
        startNewConversation()
    }

    fun stopChatGeneration() {
        chatJob?.cancel()
        val partial = _streamingChatText.value.trim()
        _streamingChatText.value = ""
        _uiState.update { state ->
            val updatedMessages = if (partial.isNotEmpty()) {
                state.chatMessages + ChatMessage(isUser = false, text = partial, isStreaming = false)
            } else {
                state.chatMessages
            }
            state.copy(
                chatMessages = updatedMessages,
                isChatGenerating = false
            )
        }
    }

    fun retryLastChat(context: Context) {
        val lastUserMsg = _uiState.value.chatMessages.lastOrNull { it.isUser } ?: return
        _uiState.update { state ->
            state.copy(
                chatMessages = state.chatMessages.dropLastWhile { !it.isUser }.dropLast(1),
                chatError = null
            )
        }
        sendChatMessage(context, prompt = lastUserMsg.text, useAttachedImage = false)
    }

    fun sendChatMessage(
        context: Context,
        prompt: String,
        useAttachedImage: Boolean = true
    ) {
        val currentState = _uiState.value
        if (currentState.isChatGenerating) return

        val promptText = prompt.trim()
        val imageUri = if (useAttachedImage) currentState.chatAttachedImageUri else null
        if (promptText.isBlank() && imageUri == null) return

        val effectivePrompt = promptText.ifBlank { "حلل هذه الصورة واشرح محتواها بوضوح." }
        val userMsg = ChatMessage(
            isUser = true,
            text = effectivePrompt,
            imageUri = imageUri
        )

        val historyBeforeTurn = currentState.chatMessages
        val modelMode = currentState.aiModelMode
        val persona = currentState.aiPersona
        val useWebSearch = currentState.webSearchEnabled && currentState.appConfig.webSearchAllowed
        val assistantName = currentState.userAccount?.assistantName?.takeIf { it.isNotBlank() }
            ?: "المطور قصي كاظم منديل"
        val preferredLanguage = currentState.userAccount?.preferredLanguage ?: "iq"
        val shouldSyncCloud = currentState.userAccount?.privacySaveCloud != false

        _streamingChatText.value = ""

        _uiState.update {
            it.copy(
                chatMessages = it.chatMessages + userMsg,
                chatAttachedImageUri = if (useAttachedImage) null else it.chatAttachedImageUri,
                isChatGenerating = true,
                chatError = null
            )
        }

        chatJob = viewModelScope.launch {
            try {
                if (firestoreRepo != null && currentUserId != null) {
                    val quotaResult = firestoreRepo.checkAndConsumeQuota(currentUserId)
                    if (quotaResult.isFailure) {
                        val msg = quotaResult.exceptionOrNull()?.localizedMessage
                            ?: "تعذر التحقق من حد الاستخدام اليومي."
                        _uiState.update { state ->
                            state.copy(
                                isChatGenerating = false,
                                chatError = msg
                            )
                        }
                        firestoreRepo.logSanitizedError(currentUserId, "rate_limit", msg, "chat")
                        return@launch
                    }
                }

                val bitmap = if (imageUri != null) {
                    repository.decodeScaledBitmap(context, imageUri)
                        ?: throw IllegalStateException(context.getString(R.string.error_image_decode))
                } else {
                    null
                }

                val accumulated = StringBuilder()
                val collectedSources = linkedMapOf<String, WebSource>()
                var lastUiUpdateMs = 0L

                repository.streamChatMessage(
                    history = historyBeforeTurn,
                    userPrompt = effectivePrompt,
                    attachedBitmap = bitmap,
                    modelMode = modelMode,
                    persona = persona,
                    webSearchEnabled = useWebSearch,
                    assistantName = assistantName,
                    preferredLanguage = preferredLanguage
                ).collect { event ->
                    if (event.deltaText.isNotEmpty()) {
                        accumulated.append(event.deltaText)
                    }
                    event.sources.forEach { src ->
                        collectedSources[src.uri] = src
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastUiUpdateMs >= 30L || lastUiUpdateMs == 0L) {
                        _streamingChatText.value = accumulated.toString()
                        lastUiUpdateMs = now
                    }
                }

                val finalText = accumulated.toString().trim()
                val sourcesList = collectedSources.values.toList()
                _streamingChatText.value = ""

                if (finalText.isBlank()) {
                    _uiState.update { state ->
                        state.copy(
                            isChatGenerating = false,
                            chatError = "لم يرد النموذج بنص. حاول مرة أخرى."
                        )
                    }
                } else {
                    val modelMessage = ChatMessage(
                        isUser = false,
                        text = finalText,
                        isStreaming = false,
                        modelLabel = "${modelMode.labelAr} • ${modelMode.modelDisplayName}",
                        sources = sourcesList
                    )
                    _uiState.update { state ->
                        state.copy(
                            chatMessages = state.chatMessages + modelMessage,
                            isChatGenerating = false
                        )
                    }

                    if (firestoreRepo != null && currentUserId != null && shouldSyncCloud) {
                        val existingId = _uiState.value.activeConversationId
                        firestoreRepo.saveChatTurn(
                            userId = currentUserId,
                            existingConvId = existingId,
                            userMessage = userMsg,
                            assistantMessage = modelMessage,
                            modelMode = modelMode,
                            persona = persona,
                            webSearchEnabled = useWebSearch
                        ).onSuccess { savedConvId ->
                            _uiState.update { state ->
                                if (state.activeConversationId == null) {
                                    state.copy(activeConversationId = savedConvId)
                                } else {
                                    state
                                }
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation error", e)
                val partial = _streamingChatText.value.trim()
                _streamingChatText.value = ""
                val errorMessage = repository.formatAiError(e)
                _uiState.update { state ->
                    val updated = if (partial.isNotEmpty()) {
                        state.chatMessages + ChatMessage(isUser = false, text = partial)
                    } else {
                        state.chatMessages
                    }
                    state.copy(
                        chatMessages = updated,
                        isChatGenerating = false,
                        chatError = errorMessage
                    )
                }
                if (firestoreRepo != null && currentUserId != null) {
                    firestoreRepo.logSanitizedError(currentUserId, "ai_error", errorMessage, "chat")
                }
            }
        }
    }

    // ---- STUDIO TOOLS ----

    fun openStudioTool(tool: StudioTool) {
        studioJob?.cancel()
        val defaultTone = when (tool) {
            StudioTool.TRANSLATE -> "احترافي"
            StudioTool.POLISH -> "رسمي وواضح"
            else -> "احترافي"
        }
        _uiState.update {
            it.copy(
                activeTool = tool,
                selectedTone = defaultTone,
                imageGenRefUri = null,
                studioResult = StudioResultState.Idle
            )
        }
    }

    fun closeStudioTool() {
        studioJob?.cancel()
        _uiState.update {
            it.copy(
                activeTool = null,
                imageGenRefUri = null,
                studioResult = StudioResultState.Idle
            )
        }
    }

    fun selectTargetLanguage(language: String) {
        _uiState.update { it.copy(targetLanguage = language) }
    }

    fun selectTone(tone: String) {
        _uiState.update { it.copy(selectedTone = tone) }
    }

    fun selectCodeLanguage(language: String) {
        _uiState.update { it.copy(codeLanguage = language) }
    }

    fun selectMessageCategory(category: String) {
        _uiState.update { it.copy(messageCategory = category) }
    }

    fun setImageGenReference(uri: Uri?) {
        _uiState.update { it.copy(imageGenRefUri = uri) }
    }

    fun togglePlanStep(index: Int) {
        val currentResult = _uiState.value.studioResult
        if (currentResult is StudioResultState.SuccessPlan) {
            val updatedSteps = currentResult.plan.steps.mapIndexed { idx, step ->
                if (idx == index) step.copy(isCompleted = !step.isCompleted) else step
            }
            _uiState.update {
                it.copy(
                    studioResult = StudioResultState.SuccessPlan(
                        currentResult.plan.copy(steps = updatedSteps)
                    )
                )
            }
        }
    }

    fun selectQuizAnswer(questionIndex: Int, optionIndex: Int) {
        val currentResult = _uiState.value.studioResult
        if (currentResult is StudioResultState.SuccessQuiz) {
            val updatedQuestions = currentResult.quiz.questions.mapIndexed { idx, q ->
                if (idx == questionIndex && q.selectedIndex == null) {
                    q.copy(selectedIndex = optionIndex)
                } else {
                    q
                }
            }
            _uiState.update {
                it.copy(
                    studioResult = StudioResultState.SuccessQuiz(
                        currentResult.quiz.copy(questions = updatedQuestions)
                    )
                )
            }
        }
    }

    fun runActiveStudioTool(context: Context, rawInput: String) {
        val state = _uiState.value
        val tool = state.activeTool ?: return
        val input = rawInput.trim()
        if (input.isBlank()) {
            _uiState.update {
                it.copy(studioResult = StudioResultState.Error(context.getString(R.string.error_empty_input)))
            }
            return
        }

        studioJob?.cancel()
        studioJob = viewModelScope.launch {
            _uiState.update { it.copy(studioResult = StudioResultState.Loading) }
            try {
                if (firestoreRepo != null && currentUserId != null) {
                    val quotaResult = firestoreRepo.checkAndConsumeQuota(currentUserId)
                    if (quotaResult.isFailure) {
                        val msg = quotaResult.exceptionOrNull()?.localizedMessage
                            ?: "تم استنفاد الحد اليومي مؤقتاً."
                        _uiState.update { it.copy(studioResult = StudioResultState.Error(msg)) }
                        firestoreRepo.logSanitizedError(currentUserId, "rate_limit", msg, "studio_${tool.name}")
                        return@launch
                    }
                }

                when (tool) {
                    StudioTool.SUMMARIZE -> {
                        val summary = repository.generateStructuredSummary(input, state.aiModelMode)
                        _uiState.update {
                            it.copy(studioResult = StudioResultState.SuccessSummary(summary))
                        }
                    }
                    StudioTool.PLANNER -> {
                        val plan = repository.generateActionPlan(input, state.aiModelMode)
                        _uiState.update {
                            it.copy(studioResult = StudioResultState.SuccessPlan(plan))
                        }
                    }
                    StudioTool.QUIZ -> {
                        val quiz = repository.generateQuiz(input, state.aiModelMode)
                        _uiState.update {
                            it.copy(studioResult = StudioResultState.SuccessQuiz(quiz))
                        }
                    }
                    StudioTool.IMAGE_GEN -> {
                        val refBitmap = state.imageGenRefUri?.let { uri ->
                            repository.decodeScaledBitmap(context, uri)
                        }
                        val generated = repository.generateOrEditImage(
                            prompt = input,
                            referenceBitmap = refBitmap,
                            imageModelMode = state.imageGenModelMode
                        )
                        _uiState.update {
                            it.copy(studioResult = StudioResultState.SuccessImage(generated, input))
                        }
                    }
                    StudioTool.TRANSLATE -> {
                        streamStudioText {
                            repository.streamTranslation(
                                sourceText = input,
                                targetLanguage = state.targetLanguage,
                                tone = state.selectedTone,
                                mode = state.aiModelMode
                            )
                        }
                    }
                    StudioTool.POLISH -> {
                        streamStudioText {
                            repository.streamPolishedWriting(
                                draftText = input,
                                tone = state.selectedTone,
                                mode = state.aiModelMode
                            )
                        }
                    }
                    StudioTool.CODE_HELPER -> {
                        streamStudioText {
                            repository.streamCodeHelper(
                                requestText = input,
                                programmingLanguage = state.codeLanguage,
                                mode = state.aiModelMode
                            )
                        }
                    }
                    StudioTool.EMAIL_CV -> {
                        streamStudioText {
                            repository.streamEmailOrMessage(
                                requestText = input,
                                category = state.messageCategory,
                                mode = state.aiModelMode
                            )
                        }
                    }
                    StudioTool.STUDY_SOLVER -> {
                        streamStudioText {
                            repository.streamStudySolver(
                                questionText = input,
                                mode = state.aiModelMode
                            )
                        }
                    }
                    StudioTool.IDEA_ANALYZER -> {
                        val evaluation = repository.generateIdeaEvaluation(input, state.aiModelMode)
                        _uiState.update {
                            it.copy(studioResult = StudioResultState.SuccessIdeaEvaluation(evaluation))
                        }
                    }
                    StudioTool.FITNESS_MEAL -> {
                        val routine = repository.generateMealRoutine(input, state.aiModelMode)
                        _uiState.update {
                            it.copy(studioResult = StudioResultState.SuccessMealRoutine(routine))
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Studio tool failed", e)
                val formatted = repository.formatAiError(e)
                _uiState.update {
                    it.copy(studioResult = StudioResultState.Error(formatted))
                }
                if (firestoreRepo != null && currentUserId != null) {
                    firestoreRepo.logSanitizedError(currentUserId, "ai_error", formatted, "studio_${tool.name}")
                }
            }
        }
    }

    private suspend fun streamStudioText(flowProvider: () -> kotlinx.coroutines.flow.Flow<String>) {
        val accumulated = StringBuilder()
        var lastUpdate = 0L
        flowProvider().collect { chunk ->
            accumulated.append(chunk)
            val now = System.currentTimeMillis()
            if (now - lastUpdate >= 60L || lastUpdate == 0L) {
                _uiState.update {
                    it.copy(studioResult = StudioResultState.StreamingText(accumulated.toString()))
                }
                lastUpdate = now
            }
        }
        val finalText = accumulated.toString().trim()
        if (finalText.isBlank()) {
            _uiState.update {
                it.copy(studioResult = StudioResultState.Error("أعاد النموذج نتيجة فارغة."))
            }
        } else {
            _uiState.update {
                it.copy(studioResult = StudioResultState.SuccessText(finalText))
            }
        }
    }

    // ---- VISION & DOCUMENT LENS ----

    fun setVisionImage(uri: Uri?) {
        visionJob?.cancel()
        _uiState.update {
            it.copy(
                visionImageUri = uri,
                visionDocumentUri = null,
                visionDocumentName = null,
                visionMediaKind = if (uri != null) VisionMediaKind.IMAGE else VisionMediaKind.NONE,
                visionState = VisionUiState.Idle
            )
        }
    }

    fun setVisionDocument(context: Context, uri: Uri?) {
        visionJob?.cancel()
        if (uri == null) {
            _uiState.update {
                it.copy(
                    visionDocumentUri = null,
                    visionDocumentName = null,
                    visionMediaKind = VisionMediaKind.NONE,
                    visionState = VisionUiState.Idle
                )
            }
            return
        }

        var displayName = "مستند PDF / Word / نصي"
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        displayName = cursor.getString(idx) ?: displayName
                    }
                }
            }
        } catch (_: Exception) {
        }

        _uiState.update {
            it.copy(
                visionImageUri = null,
                visionDocumentUri = uri,
                visionDocumentName = displayName,
                visionMediaKind = VisionMediaKind.DOCUMENT,
                visionState = VisionUiState.Idle
            )
        }
    }

    fun analyzeVisionImage(context: Context, question: String) {
        val state = _uiState.value
        val kind = state.visionMediaKind
        if (kind == VisionMediaKind.NONE) return

        visionJob?.cancel()
        visionJob = viewModelScope.launch {
            _uiState.update { it.copy(visionState = VisionUiState.Loading) }
            try {
                if (firestoreRepo != null && currentUserId != null) {
                    val quotaResult = firestoreRepo.checkAndConsumeQuota(currentUserId)
                    if (quotaResult.isFailure) {
                        val msg = quotaResult.exceptionOrNull()?.localizedMessage
                            ?: "تم استنفاد الحد اليومي مؤقتاً."
                        _uiState.update { it.copy(visionState = VisionUiState.Error(msg)) }
                        firestoreRepo.logSanitizedError(currentUserId, "rate_limit", msg, "vision")
                        return@launch
                    }
                }

                val flow = when (kind) {
                    VisionMediaKind.IMAGE -> {
                        val uri = state.visionImageUri ?: return@launch
                        val bitmap = repository.decodeScaledBitmap(context, uri)
                            ?: throw IllegalStateException(context.getString(R.string.error_image_decode))
                        val prompt = question.trim().ifBlank {
                            "صف هذه الصورة بالتفصيل، واستخرج أي نصوص ظاهرة فيها مع تلخيص أهم المعلومات."
                        }
                        repository.streamVisionAnalysis(bitmap, prompt, state.aiModelMode)
                    }
                    VisionMediaKind.DOCUMENT -> {
                        val uri = state.visionDocumentUri ?: return@launch
                        val payload = repository.readDocumentPayload(context, uri)
                        val prompt = question.trim().ifBlank {
                            "اقرأ هذا المستند بالكامل، وقدّم ملخصاً منظماً لأهم الأفكار والنقاط الواردة فيه باللغة العربية."
                        }
                        repository.streamDocumentAnalysis(payload, prompt, state.aiModelMode)
                    }
                    VisionMediaKind.NONE -> return@launch
                }

                val accumulated = StringBuilder()
                var lastUpdate = 0L
                flow.collect { chunk ->
                    accumulated.append(chunk)
                    val now = System.currentTimeMillis()
                    if (now - lastUpdate >= 60L || lastUpdate == 0L) {
                        _uiState.update {
                            it.copy(visionState = VisionUiState.Streaming(accumulated.toString()))
                        }
                        lastUpdate = now
                    }
                }

                val finalText = accumulated.toString().trim()
                if (finalText.isBlank()) {
                    _uiState.update {
                        it.copy(visionState = VisionUiState.Error("تعذر الحصول على تحليل من النموذج."))
                    }
                } else {
                    _uiState.update {
                        it.copy(visionState = VisionUiState.Success(finalText))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision/Document analysis failed", e)
                val formatted = repository.formatAiError(e)
                _uiState.update {
                    it.copy(visionState = VisionUiState.Error(formatted))
                }
                if (firestoreRepo != null && currentUserId != null) {
                    val cat = if (kind == VisionMediaKind.DOCUMENT) "document_error" else "ai_error"
                    firestoreRepo.logSanitizedError(currentUserId, cat, formatted, "vision")
                }
            }
        }
    }
}
