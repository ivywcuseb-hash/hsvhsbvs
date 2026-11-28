package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ai.AppTab
import com.example.ai.StudioResultState
import com.example.ai.VisionUiState
import com.example.ui.components.AdminDashboardSheet
import com.example.ui.components.AiHubSheet
import com.example.ui.components.ConversationsManagerSheet
import com.example.ui.components.SirajSparkAvatar
import com.example.ui.components.UserProfileAccountSheet
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.ToolkitScreen
import com.example.ui.screens.VisionScreen
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.DynamicIslandBlack
import com.example.ui.theme.DynamicIslandBorder
import com.example.ui.theme.LocalAppThemeStyle
import com.example.util.ChatHistoryStorage
import com.example.util.DeviceNetworkState
import com.example.util.NetworkMonitor
import com.example.util.NetworkTransportType
import com.example.util.SpeechHelper
import com.example.util.openPhoneWifiSettings

private data class NavItem(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NavItems = listOf(
    NavItem(AppTab.CHAT, R.string.nav_chat, Icons.Rounded.Forum, Icons.Outlined.Forum),
    NavItem(AppTab.STUDIO, R.string.nav_studio, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavItem(AppTab.VISION, R.string.nav_vision, Icons.Rounded.ImageSearch, Icons.Outlined.ImageSearch),
    NavItem(AppTab.TOOLKIT, R.string.nav_toolkit, Icons.Rounded.Widgets, Icons.Outlined.Widgets)
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun SirajApp(
    uiState: MainUiState,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.applicationContext.getSharedPreferences("siraj_prefs", Context.MODE_PRIVATE)
    }
    val speechHelper = remember { SpeechHelper(context) }
    val networkMonitor = remember { NetworkMonitor(context) }
    val networkState by networkMonitor.state.collectAsStateWithLifecycle()
    val speakingId by speechHelper.speakingId.collectAsStateWithLifecycle()
    val isPreparingSpeech by speechHelper.isPreparingSpeech.collectAsStateWithLifecycle()

    var showAiHub by remember { mutableStateOf(false) }
    var showConversationsSheet by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showAdminSheet by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }

    var lastAutoSpokenId by remember { mutableStateOf<String?>(null) }
    var previousSpeakingId by remember { mutableStateOf<String?>(null) }
    var voiceRelistenSignal by remember { mutableIntStateOf(0) }

    LaunchedEffect(
        uiState.isDarkTheme,
        uiState.isEyeComfortMode,
        uiState.appThemeStyle,
        uiState.uiScale
    ) {
        prefs.edit()
            .putBoolean("is_dark_theme", uiState.isDarkTheme)
            .putBoolean("is_eye_comfort_mode", uiState.isEyeComfortMode)
            .putString("app_theme_style", uiState.appThemeStyle.name)
            .putFloat("ui_scale", uiState.uiScale)
            .apply()
    }

    LaunchedEffect(uiState.chatMessages, uiState.isChatGenerating) {
        if (!uiState.isChatGenerating) {
            if (uiState.chatMessages.isEmpty()) {
                ChatHistoryStorage.clear(context)
            } else {
                ChatHistoryStorage.save(context, uiState.chatMessages)
            }
        }
    }

    LaunchedEffect(uiState.platformNotice) {
        val notice = uiState.platformNotice
        if (!notice.isNullOrBlank()) {
            Toast.makeText(context, notice, Toast.LENGTH_SHORT).show()
            viewModel.clearPlatformNotice()
        }
    }

    // Auto-speak assistant replies in Hands-Free Voice or VoiceAutoSpeak mode
    val shouldAutoSpeak = uiState.handsFreeVoiceEnabled || (uiState.userAccount?.voiceAutoSpeak == true)
    LaunchedEffect(uiState.chatMessages.size, uiState.isChatGenerating, shouldAutoSpeak) {
        if (!uiState.isChatGenerating && shouldAutoSpeak) {
            val latest = uiState.chatMessages.lastOrNull()
            if (latest != null && !latest.isUser && latest.text.isNotBlank() && latest.id != lastAutoSpokenId) {
                lastAutoSpokenId = latest.id
                speechHelper.toggleSpeak("voice_auto_${latest.id}", latest.text, uiState.selectedVoice)
            }
        }
    }

    // In Hands-Free Voice mode, re-trigger listening automatically once TTS completes
    LaunchedEffect(speakingId, uiState.handsFreeVoiceEnabled, uiState.isChatGenerating, uiState.selectedTab) {
        val prev = previousSpeakingId
        previousSpeakingId = speakingId
        if (prev != null && prev.startsWith("voice_auto_") && speakingId == null) {
            if (uiState.handsFreeVoiceEnabled && !uiState.isChatGenerating && uiState.selectedTab == AppTab.CHAT) {
                voiceRelistenSignal += 1
            }
        }
    }

    val performExit = {
        speechHelper.stop()
        val activity = context.findActivity()
        activity?.moveTaskToBack(true)
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(homeIntent)
        } catch (_: Exception) {
            activity?.finish()
        }
        Unit
    }

    DisposableEffect(Unit) {
        onDispose {
            speechHelper.shutdown()
            networkMonitor.shutdown()
        }
    }

    if (uiState.selectedTab != AppTab.CHAT && uiState.activeTool == null) {
        BackHandler {
            viewModel.selectTab(AppTab.CHAT)
        }
    } else if (
        uiState.selectedTab == AppTab.CHAT &&
        !showAiHub &&
        !showConversationsSheet &&
        !showProfileSheet &&
        !showAdminSheet &&
        !showExitConfirm
    ) {
        BackHandler {
            showExitConfirm = true
        }
    }

    val isBusy = uiState.isChatGenerating ||
        uiState.studioResult is StudioResultState.Loading ||
        uiState.studioResult is StudioResultState.StreamingText ||
        uiState.visionState is VisionUiState.Loading ||
        uiState.visionState is VisionUiState.Streaming

    val themeStyle = LocalAppThemeStyle.current
    val bgColor = MaterialTheme.colorScheme.background
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val backdropBrush = remember(
        themeStyle,
        uiState.isDarkTheme,
        uiState.isEyeComfortMode,
        bgColor,
        primaryColor,
        secondaryColor
    ) {
        if (uiState.isEyeComfortMode) {
            Brush.verticalGradient(listOf(bgColor, bgColor))
        } else {
            val topTintAlpha = when {
                themeStyle == AppThemeStyle.CLASSIC -> if (uiState.isDarkTheme) 0.04f else 0.03f
                uiState.isDarkTheme -> 0.14f
                else -> 0.09f
            }
            val bottomTintAlpha = when {
                themeStyle == AppThemeStyle.CLASSIC -> 0.02f
                uiState.isDarkTheme -> 0.10f
                else -> 0.06f
            }
            val topOverlay = primaryColor.copy(alpha = topTintAlpha)
            val bottomOverlay = secondaryColor.copy(alpha = bottomTintAlpha)
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color(
                        red = bgColor.red * (1f - topOverlay.alpha) + topOverlay.red * topOverlay.alpha,
                        green = bgColor.green * (1f - topOverlay.alpha) + topOverlay.green * topOverlay.alpha,
                        blue = bgColor.blue * (1f - topOverlay.alpha) + topOverlay.blue * topOverlay.alpha,
                        alpha = 1f
                    ),
                    0.42f to bgColor,
                    1.0f to Color(
                        red = bgColor.red * (1f - bottomOverlay.alpha) + bottomOverlay.red * bottomOverlay.alpha,
                        green = bgColor.green * (1f - bottomOverlay.alpha) + bottomOverlay.green * bottomOverlay.alpha,
                        blue = bgColor.blue * (1f - bottomOverlay.alpha) + bottomOverlay.blue * bottomOverlay.alpha,
                        alpha = 1f
                    )
                )
            )
        }
    }

    val assistantDisplayTitle = uiState.userAccount?.assistantName
        ?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.app_name)

    val bannerText = when {
        uiState.appConfig.maintenanceMode -> stringResource(R.string.maintenance_banner_notice)
        uiState.appConfig.announcement.isNotBlank() && (uiState.userAccount?.notificationsEnabled != false) ->
            uiState.appConfig.announcement
        else -> null
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropBrush)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = Color.Transparent,
            topBar = {
                IosTopHeader(
                    assistantDisplayTitle = assistantDisplayTitle,
                    adminBannerText = bannerText,
                    isMaintenanceBanner = uiState.appConfig.maintenanceMode,
                    isDarkTheme = uiState.isDarkTheme,
                    isEyeComfortMode = uiState.isEyeComfortMode,
                    isAiBusy = isBusy,
                    isSpeaking = speakingId != null,
                    isPreparingSpeech = isPreparingSpeech,
                    networkState = networkState,
                    onToggleTheme = viewModel::toggleTheme,
                    onToggleEyeComfort = viewModel::toggleEyeComfortMode,
                    onOpenAiHub = {
                        networkMonitor.refresh()
                        showAiHub = true
                    },
                    onOpenWifiSettings = { openPhoneWifiSettings(context) },
                    onStopSpeech = { speechHelper.stop() },
                    onRequestExit = { showExitConfirm = true }
                )
            },
            bottomBar = {
                if (!useRail) {
                    IosBottomTabBar(
                        selectedTab = uiState.selectedTab,
                        onSelectTab = viewModel::selectTab
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        NavItems.forEach { item ->
                            val selected = uiState.selectedTab == item.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag("nav_rail_${item.tab.route}")
                            )
                        }
                    }
                }

                val tabSaveableHolder = rememberSaveableStateHolder()
                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    tabSaveableHolder.SaveableStateProvider(uiState.selectedTab.route) {
                        when (uiState.selectedTab) {
                            AppTab.CHAT -> ChatScreen(
                                uiState = uiState,
                                streamingTextFlow = viewModel.streamingChatText,
                                speakingId = speakingId,
                                voiceRelistenSignal = voiceRelistenSignal,
                                onToggleSpeak = { id, text -> speechHelper.toggleSpeak(id, text, uiState.selectedVoice) },
                                onAttachImage = viewModel::attachChatImage,
                                onSend = { prompt, useImage ->
                                    viewModel.sendChatMessage(context, prompt, useImage)
                                },
                                onStop = viewModel::stopChatGeneration,
                                onRetry = { viewModel.retryLastChat(context) },
                                onClearChat = {
                                    speechHelper.stop()
                                    ChatHistoryStorage.clear(context)
                                    viewModel.clearChat()
                                },
                                onOpenConversations = { showConversationsSheet = true },
                                onToggleWebSearch = viewModel::toggleWebSearch,
                                onToggleHandsFreeVoice = viewModel::toggleHandsFreeVoice,
                                onSelectModelMode = viewModel::setAiModelMode,
                                onOpenAiHub = { showAiHub = true }
                            )
                            AppTab.STUDIO -> StudioScreen(
                                uiState = uiState,
                                speakingId = speakingId,
                                onToggleSpeak = { id, text -> speechHelper.toggleSpeak(id, text, uiState.selectedVoice) },
                                onSelectModelMode = viewModel::setAiModelMode,
                                onSelectImageModelMode = viewModel::setImageGenModelMode,
                                onOpenTool = viewModel::openStudioTool,
                                onCloseTool = viewModel::closeStudioTool,
                                onSelectLanguage = viewModel::selectTargetLanguage,
                                onSelectTone = viewModel::selectTone,
                                onSelectCodeLanguage = viewModel::selectCodeLanguage,
                                onSelectMessageCategory = viewModel::selectMessageCategory,
                                onSetImageGenReference = viewModel::setImageGenReference,
                                onRunTool = { input -> viewModel.runActiveStudioTool(context, input) },
                                onTogglePlanStep = viewModel::togglePlanStep,
                                onSelectQuizOption = viewModel::selectQuizAnswer
                            )
                            AppTab.VISION -> VisionScreen(
                                uiState = uiState,
                                speakingId = speakingId,
                                onToggleSpeak = { id, text -> speechHelper.toggleSpeak(id, text, uiState.selectedVoice) },
                                onSelectModelMode = viewModel::setAiModelMode,
                                onPickImage = viewModel::setVisionImage,
                                onPickDocument = { uri -> viewModel.setVisionDocument(context, uri) },
                                onAnalyze = { question -> viewModel.analyzeVisionImage(context, question) }
                            )
                            AppTab.TOOLKIT -> ToolkitScreen(
                                networkState = networkState,
                                onAskInChat = { noteText ->
                                    viewModel.selectTab(AppTab.CHAT)
                                    viewModel.sendChatMessage(context, noteText, false)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAiHub) {
        AiHubSheet(
            modelMode = uiState.aiModelMode,
            imageModelMode = uiState.imageGenModelMode,
            persona = uiState.aiPersona,
            selectedVoice = uiState.selectedVoice,
            isPreviewingVoice = speakingId?.startsWith("voice_preview_") == true,
            connectionStatus = uiState.connectionStatus,
            networkState = networkState,
            isDarkTheme = uiState.isDarkTheme,
            isEyeComfortMode = uiState.isEyeComfortMode,
            themeStyle = uiState.appThemeStyle,
            uiScale = uiState.uiScale,
            userAccount = uiState.userAccount,
            onOpenProfile = {
                showAiHub = false
                showProfileSheet = true
            },
            onOpenAdminConsole = {
                showAiHub = false
                showAdminSheet = true
            },
            onSelectAppearanceMode = viewModel::setAppearanceMode,
            onSelectThemeStyle = viewModel::setAppThemeStyle,
            onToggleEyeComfort = viewModel::toggleEyeComfortMode,
            onSelectScale = viewModel::setUiScale,
            onSelectModelMode = viewModel::setAiModelMode,
            onSelectImageModelMode = viewModel::setImageGenModelMode,
            onSelectPersona = viewModel::setAiPersona,
            onSelectVoice = { voice ->
                viewModel.setSelectedVoice(voice)
                prefs.edit().putString("selected_voice_id", voice.voiceId).apply()
            },
            onPreviewVoice = { voice ->
                if (speakingId?.startsWith("voice_preview_") == true) {
                    speechHelper.stop()
                } else {
                    speechHelper.previewVoice(voice)
                }
            },
            onTestConnection = {
                networkMonitor.refresh()
                viewModel.testAiConnection()
            },
            onOpenWifiSettings = { openPhoneWifiSettings(context) },
            onExitApp = {
                showAiHub = false
                showExitConfirm = true
            },
            onDismiss = { showAiHub = false }
        )
    }

    if (showConversationsSheet) {
        ConversationsManagerSheet(
            conversations = uiState.conversations,
            activeConversationId = uiState.activeConversationId,
            onSelectConversation = { conv ->
                speechHelper.stop()
                viewModel.selectConversation(conv)
            },
            onCreateNewConversation = {
                speechHelper.stop()
                ChatHistoryStorage.clear(context)
                viewModel.startNewConversation()
            },
            onRenameConversation = viewModel::renameConversation,
            onDeleteConversation = viewModel::deleteConversation,
            onDismiss = { showConversationsSheet = false }
        )
    }

    if (showProfileSheet) {
        UserProfileAccountSheet(
            userAccount = uiState.userAccount,
            conversationCount = uiState.conversations.size,
            onSavePreferences = viewModel::saveUserPreferences,
            onOpenAdminConsole = {
                showProfileSheet = false
                showAdminSheet = true
            },
            onSignOut = {
                speechHelper.stop()
                showProfileSheet = false
                viewModel.signOutSafely()
            },
            onDismiss = { showProfileSheet = false }
        )
    }

    if (showAdminSheet && uiState.userAccount?.isAdminUser == true) {
        AdminDashboardSheet(
            users = uiState.allUsers,
            systemLogs = uiState.systemLogs,
            auditLogs = uiState.adminAuditLogs,
            appConfig = uiState.appConfig,
            currentUserUid = uiState.userAccount.userId.ifBlank { uiState.userAccount.id },
            onUpdateConfig = viewModel::adminUpdateAppConfig,
            onUpdateUserControl = viewModel::adminUpdateUserControl,
            onDeleteSystemLog = viewModel::adminDeleteSystemLog,
            onDismiss = { showAdminSheet = false }
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text(stringResource(R.string.exit_dialog_title)) },
            text = { Text(stringResource(R.string.exit_dialog_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitConfirm = false
                        performExit()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_exit_button")
                ) {
                    Text(stringResource(R.string.exit_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showExitConfirm = false },
                    modifier = Modifier.testTag("cancel_exit_button")
                ) {
                    Text(stringResource(R.string.exit_cancel))
                }
            }
        )
    }
}

@Composable
private fun IosTopHeader(
    assistantDisplayTitle: String,
    adminBannerText: String?,
    isMaintenanceBanner: Boolean,
    isDarkTheme: Boolean,
    isEyeComfortMode: Boolean,
    isAiBusy: Boolean,
    isSpeaking: Boolean,
    isPreparingSpeech: Boolean,
    networkState: DeviceNetworkState,
    onToggleTheme: () -> Unit,
    onToggleEyeComfort: () -> Unit,
    onOpenAiHub: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onStopSpeech: () -> Unit,
    onRequestExit: () -> Unit
) {
    val islandDotColor by animateColorAsState(
        targetValue = when {
            !networkState.isConnected -> MaterialTheme.colorScheme.error
            isAiBusy -> MaterialTheme.colorScheme.secondary
            isSpeaking -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.tertiary
        },
        label = "islandDotColor"
    )

    val themeStyle = LocalAppThemeStyle.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Leading circular buttons (Exit + Theme)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onRequestExit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("exit_app_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                contentDescription = stringResource(R.string.exit_app_desc),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("theme_toggle_button")
                ) {
                    val isNightActive = isDarkTheme || isEyeComfortMode
                    Surface(
                        shape = CircleShape,
                        color = if (!isNightActive) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        },
                        border = if (!isNightActive) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                        } else {
                            null
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isNightActive) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = stringResource(R.string.toggle_theme_desc),
                                tint = if (!isNightActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            // Center Dynamic Island Capsule
            Surface(
                onClick = {
                    when {
                        !networkState.isConnected -> onOpenWifiSettings()
                        isSpeaking || isPreparingSpeech -> onStopSpeech()
                        else -> onOpenAiHub()
                    }
                },
                shape = RoundedCornerShape(50),
                color = DynamicIslandBlack,
                border = BorderStroke(
                    1.dp,
                    when {
                        !networkState.isConnected -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                        themeStyle != AppThemeStyle.CLASSIC && !isEyeComfortMode ->
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        else -> DynamicIslandBorder
                    }
                ),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(horizontal = 4.dp)
                    .animateContentSize(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    )
                    .testTag("ai_hub_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SirajSparkAvatar(modifier = Modifier.size(18.dp))
                    Text(
                        text = when {
                            !networkState.isConnected -> stringResource(R.string.wifi_status_offline)
                            isAiBusy -> stringResource(R.string.chat_thinking)
                            isPreparingSpeech -> stringResource(R.string.speech_preparing)
                            isSpeaking -> stringResource(R.string.speech_playing)
                            isEyeComfortMode -> stringResource(R.string.eye_comfort_active)
                            else -> assistantDisplayTitle
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    val netIcon = when {
                        !networkState.isConnected -> Icons.Rounded.WifiOff
                        networkState.transportType == NetworkTransportType.WIFI -> Icons.Rounded.Wifi
                        networkState.transportType == NetworkTransportType.CELLULAR -> Icons.Rounded.SignalCellularAlt
                        else -> null
                    }
                    if (netIcon != null) {
                        Icon(
                            imageVector = netIcon,
                            contentDescription = stringResource(R.string.wifi_desc),
                            tint = if (!networkState.isConnected) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            },
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(islandDotColor)
                    )
                }
            }

            // Trailing glass actions (Eye-Comfort Night Mode + Preferences)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleEyeComfort,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("eye_comfort_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isEyeComfortMode) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        },
                        border = if (isEyeComfortMode) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = stringResource(R.string.eye_comfort_desc),
                                tint = if (isEyeComfortMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onOpenAiHub,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_hub_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.ai_hub_desc),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        )

        AnimatedVisibility(visible = !adminBannerText.isNullOrBlank()) {
            Surface(
                color = if (isMaintenanceBanner) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_announcement_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = if (isMaintenanceBanner) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = adminBannerText.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isMaintenanceBanner) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        AnimatedVisibility(visible = !networkState.isConnected) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wifi_offline_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.wifi_offline_banner),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onOpenWifiSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("open_wifi_banner_button")
                    ) {
                        Text(
                            text = stringResource(R.string.wifi_open_settings),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IosBottomTabBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavItems.forEach { item ->
                    val selected = selectedTab == item.tab
                    val tint = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectTab(item.tab) }
                            .padding(vertical = 4.dp)
                            .testTag("nav_tab_${item.tab.route}")
                    ) {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = stringResource(item.labelRes),
                            tint = tint,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(item.labelRes),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = tint
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(126.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f))
                )
            }
        }
    }
}
