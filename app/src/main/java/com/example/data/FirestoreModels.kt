package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class WebSource(
    val title: String = "",
    val uri: String = ""
)

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val assistantName: String = "المطور قصي كاظم منديل",
    val preferredLanguage: String = "iq",
    val role: String = "user",
    val status: String = "active",
    val dailyLimit: Long = 100L,
    val usageCountToday: Long = 0L,
    val usageDayKey: String = "",
    val totalRequests: Long = 0L,
    val voiceAutoSpeak: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val privacySaveCloud: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isAdminUser: Boolean
        get() = role == "admin"

    val isSuspended: Boolean
        get() = status == "suspended"
}

@Keep
@IgnoreExtraProperties
data class ConversationSummary(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "محادثة جديدة",
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    val modelMode: String = "SMART",
    val persona: String = "GENERAL",
    val webSearchEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SystemLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "ai_error",
    val message: String = "",
    val screen: String = "chat",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppConfigLimits(
    val defaultDailyLimit: Long = 100L,
    val maintenanceMode: Boolean = false,
    val webSearchAllowed: Boolean = true,
    val voiceConversationAllowed: Boolean = true,
    val announcement: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAuditEntry(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val action: String = "",
    val targetUid: String? = null,
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
