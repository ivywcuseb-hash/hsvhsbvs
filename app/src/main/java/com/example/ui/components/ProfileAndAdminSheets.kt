package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AdminAuditEntry
import com.example.data.AppConfigLimits
import com.example.data.SystemLogEntry
import com.example.data.UserAccount

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileAccountSheet(
    userAccount: UserAccount?,
    conversationCount: Int,
    onSavePreferences: (
        assistantName: String,
        preferredLanguage: String,
        voiceAutoSpeak: Boolean,
        notificationsEnabled: Boolean,
        privacySaveCloud: Boolean
    ) -> Unit,
    onOpenAdminConsole: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val profile = userAccount ?: UserAccount()
    var assistantName by remember(profile.assistantName) { mutableStateOf(profile.assistantName) }
    var preferredLang by remember(profile.preferredLanguage) { mutableStateOf(profile.preferredLanguage) }
    var voiceAutoSpeak by remember(profile.voiceAutoSpeak) { mutableStateOf(profile.voiceAutoSpeak) }
    var notificationsEnabled by remember(profile.notificationsEnabled) { mutableStateOf(profile.notificationsEnabled) }
    var privacySaveCloud by remember(profile.privacySaveCloud) { mutableStateOf(profile.privacySaveCloud) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.displayName.ifBlank { "حساب المستخدم" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = profile.email.ifBlank { "متصل بالسحابة" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (profile.isAdminUser) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ) {
                    Text(
                        text = if (profile.isAdminUser) "مسؤول النظام" else "حساب موثّق",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (profile.isAdminUser) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Usage Quota Progress
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.profile_usage_today),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "${profile.usageCountToday} / ${profile.dailyLimit}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    val progress = (profile.usageCountToday.toFloat() / profile.dailyLimit.coerceAtLeast(1L))
                        .coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )
                    Text(
                        text = "المحادثات المحفوظة سحابياً: $conversationCount • إجمالي الطلبات: ${profile.totalRequests}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = assistantName,
                onValueChange = { assistantName = it.take(60) },
                singleLine = true,
                label = { Text(stringResource(R.string.profile_assistant_name_label)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_assistant_name_input")
            )

            Text(
                text = stringResource(R.string.profile_language_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("iq" to "عراقي ومرن", "ar" to "العربية الفصحى", "en" to "English").forEach { (code, label) ->
                    FilterChip(
                        selected = preferredLang == code,
                        onClick = { preferredLang = code },
                        label = { Text(label) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }

            ProfileToggleRow(
                title = stringResource(R.string.profile_cloud_sync_title),
                subtitle = stringResource(R.string.profile_cloud_sync_desc),
                checked = privacySaveCloud,
                onCheckedChange = { privacySaveCloud = it }
            )
            ProfileToggleRow(
                title = stringResource(R.string.profile_auto_speak_title),
                subtitle = stringResource(R.string.profile_auto_speak_desc),
                checked = voiceAutoSpeak,
                onCheckedChange = { voiceAutoSpeak = it }
            )
            ProfileToggleRow(
                title = stringResource(R.string.profile_notifications_title),
                subtitle = stringResource(R.string.profile_notifications_desc),
                checked = notificationsEnabled,
                onCheckedChange = { notificationsEnabled = it }
            )

            Button(
                onClick = {
                    onSavePreferences(
                        assistantName,
                        preferredLang,
                        voiceAutoSpeak,
                        notificationsEnabled,
                        privacySaveCloud
                    )
                    onDismiss()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("profile_save_button")
            ) {
                Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.profile_save_prefs))
            }

            if (profile.isAdminUser) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenAdminConsole()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("profile_open_admin_button")
                ) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.admin_console_open))
                }
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onSignOut()
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("profile_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.profile_sign_out))
            }
        }
    }
}

@Composable
private fun ProfileToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardSheet(
    users: List<UserAccount>,
    systemLogs: List<SystemLogEntry>,
    auditLogs: List<AdminAuditEntry>,
    appConfig: AppConfigLimits,
    currentUserUid: String,
    onUpdateConfig: (AppConfigLimits) -> Unit,
    onUpdateUserControl: (target: UserAccount, role: String, status: String, limit: Long) -> Unit,
    onDeleteSystemLog: (logId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    var defaultLimitText by remember(appConfig.defaultDailyLimit) {
        mutableStateOf(appConfig.defaultDailyLimit.toString())
    }
    var announcementDraft by remember(appConfig.announcement) { mutableStateOf(appConfig.announcement) }
    var maintenanceDraft by remember(appConfig.maintenanceMode) { mutableStateOf(appConfig.maintenanceMode) }
    var webSearchAllowedDraft by remember(appConfig.webSearchAllowed) { mutableStateOf(appConfig.webSearchAllowed) }
    var voiceAllowedDraft by remember(appConfig.voiceConversationAllowed) {
        mutableStateOf(appConfig.voiceConversationAllowed)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AdminPanelSettings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.admin_console_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = stringResource(R.string.admin_console_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Live KPIs Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val totalReqs = remember(users) { users.sumOf { it.totalRequests } }
                val todayReqs = remember(users) { users.sumOf { it.usageCountToday } }
                AdminStatTile(label = "المستخدمون", value = "${users.size}", modifier = Modifier.weight(1f))
                AdminStatTile(label = "طلبات اليوم", value = "$todayReqs", modifier = Modifier.weight(1f))
                AdminStatTile(label = "الإجمالي", value = "$totalReqs", modifier = Modifier.weight(1f))
                AdminStatTile(label = "الأخطاء", value = "${systemLogs.size}", modifier = Modifier.weight(1f))
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("المستخدمون") },
                    icon = { Icon(Icons.Rounded.People, null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("الحدود") },
                    icon = { Icon(Icons.Rounded.Tune, null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("الأخطاء") },
                    icon = { Icon(Icons.Rounded.ErrorOutline, null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("السجل") },
                    icon = { Icon(Icons.Rounded.History, null, modifier = Modifier.size(18.dp)) }
                )
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(users, key = { it.userId.ifBlank { it.id } }) { account ->
                            val uid = account.userId.ifBlank { account.id }
                            val isSelf = uid == currentUserUid
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = account.displayName,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = account.email,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "اليوم: ${account.usageCountToday}/${account.dailyLimit}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = account.isAdminUser,
                                            enabled = !isSelf,
                                            onClick = {
                                                val nextRole = if (account.isAdminUser) "user" else "admin"
                                                onUpdateUserControl(account, nextRole, account.status, account.dailyLimit)
                                            },
                                            leadingIcon = { Icon(Icons.Rounded.Shield, null, Modifier.size(15.dp)) },
                                            label = { Text(if (account.isAdminUser) "مشرف" else "ترقية لمشرف") },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                        FilterChip(
                                            selected = account.isSuspended,
                                            enabled = !isSelf,
                                            onClick = {
                                                val nextStatus = if (account.isSuspended) "active" else "suspended"
                                                onUpdateUserControl(account, account.role, nextStatus, account.dailyLimit)
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    if (account.isSuspended) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                                                    null,
                                                    Modifier.size(15.dp)
                                                )
                                            },
                                            label = { Text(if (account.isSuspended) "تفعيل" else "إيقاف مؤقت") },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                val bumped = (account.dailyLimit + 50L).coerceAtMost(5000L)
                                                onUpdateUserControl(account, account.role, account.status, bumped)
                                            },
                                            label = { Text("+50 حد") },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = defaultLimitText,
                            onValueChange = { ch ->
                                defaultLimitText = ch.filter { it.isDigit() }.take(4)
                            },
                            singleLine = true,
                            label = { Text("الحد اليومي الافتراضي للطلبات (1 - 5000)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = announcementDraft,
                            onValueChange = { announcementDraft = it.take(300) },
                            label = { Text("رسالة إدارية عامة للمستخدمين (اختياري)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        ProfileToggleRow(
                            title = "وضع الصيانة العام",
                            subtitle = "إيقاف الطلبات مؤقتاً لغير المشرفين",
                            checked = maintenanceDraft,
                            onCheckedChange = { maintenanceDraft = it }
                        )
                        ProfileToggleRow(
                            title = "السماح بالبحث المباشر عبر الإنترنت",
                            subtitle = "تفعيل ميزة المصادر الحية للمستخدمين",
                            checked = webSearchAllowedDraft,
                            onCheckedChange = { webSearchAllowedDraft = it }
                        )
                        ProfileToggleRow(
                            title = "السماح بالمحادثة الصوتية المستمرة",
                            subtitle = "التحدث ذهاباً وإياباً بالصوت مع المساعد",
                            checked = voiceAllowedDraft,
                            onCheckedChange = { voiceAllowedDraft = it }
                        )
                        Button(
                            onClick = {
                                val parsed = defaultLimitText.toLongOrNull()?.coerceIn(1L, 5000L) ?: 100L
                                onUpdateConfig(
                                    AppConfigLimits(
                                        defaultDailyLimit = parsed,
                                        maintenanceMode = maintenanceDraft,
                                        webSearchAllowed = webSearchAllowedDraft,
                                        voiceConversationAllowed = voiceAllowedDraft,
                                        announcement = announcementDraft.trim()
                                    )
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_save_config_button")
                        ) {
                            Text("حفظ وتطبيق الإعدادات العامة")
                        }
                    }
                }
                2 -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (systemLogs.isEmpty()) {
                            item {
                                Text(
                                    "لا توجد أخطاء مسجلة حالياً — المنصة مستقرة.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            items(systemLogs, key = { it.id }) { log ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${log.category} • ${log.screen}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.error
                                            )
                                            Text(
                                                text = log.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        IconButton(onClick = { onDeleteSystemLog(log.id) }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "حذف السجل",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                3 -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(auditLogs, key = { it.id }) { audit ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = audit.action,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (audit.details.isNotBlank()) {
                                        Text(
                                            text = audit.details,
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
        }
    }
}

@Composable
private fun AdminStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
