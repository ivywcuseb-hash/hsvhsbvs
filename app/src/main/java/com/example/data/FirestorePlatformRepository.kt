package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.ai.AiModelMode
import com.example.ai.AiPersona
import com.example.ai.ChatMessage
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.Firebase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "FirestoreRepo"
private const val BOOTSTRAP_ADMIN_EMAIL = "ivywcuseb@gmail.com"

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        Firebase.auth.currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

class FirestorePlatformRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun currentDayKey(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    private fun requireSignedInUid(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول أولاً لإتمام هذه العملية.")
    }

    private fun isVerifiedBootstrapAdmin(user: FirebaseUser): Boolean {
        return user.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<UserAccount> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireSignedInUid()
            check(uid == user.uid) { "تغير الحساب المسجل، تعذرت المزامنة." }
            val userRef = db.collection("users").document(uid)
            val snapshot = userRef.get().await()
            val today = currentDayKey()
            val email = (user.email ?: "user@siraj.app").take(200)
            val displayName = user.displayName?.takeIf { it.isNotBlank() }?.take(80)
                ?: email.substringBefore("@").take(80).ifBlank { "مستخدم سراج" }
            val isBootstrapAdmin = isVerifiedBootstrapAdmin(user)

            if (!snapshot.exists()) {
                val configSnap = try {
                    db.collection("appConfig").document("limits").get().await()
                } catch (_: Exception) {
                    null
                }
                val defaultLimit = (configSnap?.getLong("defaultDailyLimit") ?: 100L).coerceIn(1L, 5000L)
                val initialRole = if (isBootstrapAdmin) "admin" else "user"
                val createPayload = mapOf(
                    "userId" to uid,
                    "email" to email,
                    "displayName" to displayName,
                    "assistantName" to "المطور قصي كاظم منديل",
                    "preferredLanguage" to "iq",
                    "role" to initialRole,
                    "status" to "active",
                    "dailyLimit" to defaultLimit,
                    "usageCountToday" to 0L,
                    "usageDayKey" to today,
                    "totalRequests" to 0L,
                    "voiceAutoSpeak" to false,
                    "notificationsEnabled" to true,
                    "privacySaveCloud" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(createPayload).await()

                if (isBootstrapAdmin) {
                    ensureAdminMarker(uid, email, uid)
                }
            } else if (isBootstrapAdmin) {
                val existingRole = snapshot.getString("role") ?: "user"
                if (existingRole != "admin") {
                    userRef.update(
                        mapOf(
                            "role" to "admin",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                ensureAdminMarker(uid, email, uid)
            }

            val updatedSnap = userRef.get().await()
            val account = updatedSnap.toObject(
                UserAccount::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: UserAccount(
                id = uid,
                userId = uid,
                email = email,
                displayName = displayName,
                role = if (isBootstrapAdmin) "admin" else "user",
                usageDayKey = today
            )
            Result.success(account)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun ensureAdminMarker(targetUid: String, email: String, grantedBy: String) {
        val adminRef = db.collection("admins").document(targetUid)
        try {
            val snap = adminRef.get().await()
            if (!snap.exists()) {
                adminRef.set(
                    mapOf(
                        "userId" to targetUid,
                        "email" to email.take(200),
                        "grantedBy" to grantedBy.take(128),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "admins/$targetUid")
        }
    }

    fun observeUserProfile(userId: String): Flow<UserAccount?> {
        return db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) {
                    null
                } else {
                    snapshot.toObject(
                        UserAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            }
    }

    fun observeAppConfig(): Flow<AppConfigLimits> {
        return db.collection("appConfig").document("limits")
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) {
                    AppConfigLimits()
                } else {
                    snapshot.toObject(
                        AppConfigLimits::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: AppConfigLimits()
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.GET, "appConfig/limits")
                emit(AppConfigLimits())
            }
    }

    fun observeConversations(userId: String): Flow<List<ConversationSummary>> {
        return db.collection("users").document(userId)
            .collection("conversations")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ConversationSummary::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
    }

    suspend fun loadConversationMessages(userId: String, convId: String): Result<List<ChatMessage>> {
        val path = "users/$userId/conversations/$convId/messages"
        return try {
            val uid = requireSignedInUid()
            check(uid == userId) { "Unauthorized conversation access" }
            val querySnap = db.collection("users").document(userId)
                .collection("conversations").document(convId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .get()
                .await()

            val messages = querySnap.documents.map { doc ->
                val rawSources = (doc.get("sources") as? List<*>)
                    ?.mapNotNull { item ->
                        val map = item as? Map<*, *> ?: return@mapNotNull null
                        val title = (map["title"] as? String).orEmpty()
                        val uri = (map["uri"] as? String).orEmpty()
                        if (uri.isBlank()) null else WebSource(title = title.ifBlank { uri }, uri = uri)
                    }
                    .orEmpty()

                ChatMessage(
                    id = doc.id,
                    isUser = doc.getBoolean("isUser") ?: false,
                    text = doc.getString("text").orEmpty(),
                    imageUri = null,
                    isStreaming = false,
                    modelLabel = doc.getString("modelLabel")?.takeIf { it.isNotBlank() },
                    sources = rawSources
                )
            }
            Result.success(messages)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun saveChatTurn(
        userId: String,
        existingConvId: String?,
        userMessage: ChatMessage,
        assistantMessage: ChatMessage,
        modelMode: AiModelMode,
        persona: AiPersona,
        webSearchEnabled: Boolean
    ): Result<String> {
        val convCollection = db.collection("users").document(userId).collection("conversations")
        val targetPath = "users/$userId/conversations/${existingConvId ?: "new"}"
        return try {
            val uid = requireSignedInUid()
            check(uid == userId) { "Signed-in user changed" }

            val convRef = if (existingConvId.isNullOrBlank()) {
                convCollection.document()
            } else {
                convCollection.document(existingConvId)
            }

            val title = userMessage.text.trim()
                .replace("\n", " ")
                .take(54)
                .ifBlank { "محادثة جديدة" }
            val preview = assistantMessage.text.trim()
                .replace("\n", " ")
                .take(140)

            val existingSnap = if (!existingConvId.isNullOrBlank()) {
                convRef.get().await()
            } else {
                null
            }

            val batch = db.batch()
            if (existingSnap == null || !existingSnap.exists()) {
                batch.set(
                    convRef,
                    mapOf(
                        "userId" to uid,
                        "title" to title,
                        "lastMessagePreview" to preview,
                        "messageCount" to 2L,
                        "modelMode" to modelMode.name,
                        "persona" to persona.name,
                        "webSearchEnabled" to webSearchEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val oldCount = existingSnap.getLong("messageCount") ?: 0L
                val existingTitle = existingSnap.getString("title")?.takeIf { it.isNotBlank() } ?: title
                batch.update(
                    convRef,
                    mapOf(
                        "title" to existingTitle,
                        "lastMessagePreview" to preview,
                        "messageCount" to (oldCount + 2L).coerceAtMost(10000L),
                        "modelMode" to modelMode.name,
                        "persona" to persona.name,
                        "webSearchEnabled" to webSearchEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val msgCollection = convRef.collection("messages")
            val userDocRef = msgCollection.document(userMessage.id.take(64).ifBlank { "u_${System.currentTimeMillis()}" })
            batch.set(
                userDocRef,
                mapOf(
                    "userId" to uid,
                    "isUser" to true,
                    "text" to userMessage.text.take(29000),
                    "hasAttachment" to (userMessage.imageUri != null),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            val modelDocRef = msgCollection.document(assistantMessage.id.take(64).ifBlank { "m_${System.currentTimeMillis()}" })
            val modelPayload = buildMap<String, Any> {
                put("userId", uid)
                put("isUser", false)
                put("text", assistantMessage.text.take(29000))
                assistantMessage.modelLabel?.take(80)?.takeIf { it.isNotBlank() }?.let {
                    put("modelLabel", it)
                }
                if (assistantMessage.sources.isNotEmpty()) {
                    put(
                        "sources",
                        assistantMessage.sources.take(10).map { src ->
                            mapOf(
                                "title" to src.title.take(120),
                                "uri" to src.uri.take(400)
                            )
                        }
                    )
                }
                put("hasAttachment", false)
                put("createdAt", FieldValue.serverTimestamp())
            }
            batch.set(modelDocRef, modelPayload)
            batch.commit().await()
            Result.success(convRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, targetPath)
            Result.failure(e)
        }
    }

    suspend fun renameConversation(userId: String, convId: String, newTitle: String): Result<Unit> {
        val cleanTitle = newTitle.trim().take(120)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("العنوان فارغ"))
        val path = "users/$userId/conversations/$convId"
        return try {
            val uid = requireSignedInUid()
            check(uid == userId)
            db.collection("users").document(userId)
                .collection("conversations").document(convId)
                .update(
                    mapOf(
                        "title" to cleanTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(userId: String, convId: String): Result<Unit> {
        val path = "users/$userId/conversations/$convId"
        return try {
            val uid = requireSignedInUid()
            check(uid == userId)
            val convRef = db.collection("users").document(userId)
                .collection("conversations").document(convId)
            val messages = convRef.collection("messages").get().await()
            if (!messages.isEmpty) {
                messages.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        userId: String,
        assistantName: String,
        preferredLanguage: String,
        voiceAutoSpeak: Boolean,
        notificationsEnabled: Boolean,
        privacySaveCloud: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireSignedInUid()
            check(uid == userId)
            val safeAssistant = assistantName.trim().ifBlank { "المطور قصي كاظم منديل" }.take(60)
            val safeLang = if (preferredLanguage in listOf("ar", "iq", "en")) preferredLanguage else "iq"
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "assistantName" to safeAssistant,
                        "preferredLanguage" to safeLang,
                        "voiceAutoSpeak" to voiceAutoSpeak,
                        "notificationsEnabled" to notificationsEnabled,
                        "privacySaveCloud" to privacySaveCloud,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun checkAndConsumeQuota(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireSignedInUid()
            check(uid == userId)
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            val configSnap = try {
                db.collection("appConfig").document("limits").get().await()
            } catch (_: Exception) {
                null
            }

            val role = userSnap.getString("role") ?: "user"
            val status = userSnap.getString("status") ?: "active"
            if (status == "suspended") {
                return Result.failure(IllegalStateException("تم تقييد هذا الحساب مؤقتاً من قِبل الإدارة."))
            }

            val maintenance = configSnap?.getBoolean("maintenanceMode") ?: false
            if (maintenance && role != "admin") {
                return Result.failure(IllegalStateException("المنصة في وضع الصيانة المجدولة حالياً. يرجى المحاولة لاحقاً."))
            }

            val today = currentDayKey()
            val storedDay = userSnap.getString("usageDayKey") ?: ""
            val currentCount = if (storedDay == today) {
                (userSnap.getLong("usageCountToday") ?: 0L).coerceAtLeast(0L)
            } else {
                0L
            }
            val userLimit = (userSnap.getLong("dailyLimit") ?: 100L).coerceIn(1L, 5000L)
            val totalRequests = (userSnap.getLong("totalRequests") ?: 0L).coerceAtLeast(0L)

            if (currentCount >= userLimit && role != "admin") {
                return Result.failure(
                    IllegalStateException("وصلت للحد اليومي المسموح ($userLimit طلب/يوم). يتجدد تلقائياً غداً.")
                )
            }

            if (userSnap.exists()) {
                userRef.update(
                    mapOf(
                        "usageDayKey" to today,
                        "usageCountToday" to (currentCount + 1L).coerceAtMost(10000L),
                        "totalRequests" to (totalRequests + 1L).coerceAtMost(1000000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun logSanitizedError(
        userId: String,
        category: String,
        rawMessage: String,
        screen: String
    ) {
        try {
            val uid = auth.currentUser?.uid ?: return
            if (uid != userId) return
            val validCat = if (category in listOf("ai_error", "firestore_error", "network_error", "rate_limit", "document_error")) {
                category
            } else {
                "ai_error"
            }
            val sanitized = rawMessage
                .replace(Regex("""AIza[0-9A-Za-z\-_]{20,}"""), "[REDACTED_KEY]")
                .replace(Regex("""Bearer\s+[A-Za-z0-9\-._~+/]+=*""", RegexOption.IGNORE_CASE), "[REDACTED_TOKEN]")
                .trim()
                .ifBlank { "خطأ تشغيلي" }
                .take(480)

            db.collection("systemLogs").add(
                mapOf(
                    "userId" to uid,
                    "category" to validCat,
                    "message" to sanitized,
                    "screen" to screen.take(50).ifBlank { "app" },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Non-fatal error logging skipped: ${e.message}")
        }
    }

    // ---- ADMIN OPERATIONS ----

    fun observeAllUsers(): Flow<List<UserAccount>> {
        return db.collection("users")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    UserAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
    }

    fun observeSystemLogs(): Flow<List<SystemLogEntry>> {
        return db.collection("systemLogs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(80)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    SystemLogEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
    }

    fun observeAdminAuditLogs(): Flow<List<AdminAuditEntry>> {
        return db.collection("adminLogs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(80)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AdminAuditEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
    }

    suspend fun adminUpdateAppConfig(adminUid: String, config: AppConfigLimits): Result<Unit> {
        val path = "appConfig/limits"
        return try {
            val uid = requireSignedInUid()
            check(uid == adminUid)
            db.collection("appConfig").document("limits").set(
                mapOf(
                    "defaultDailyLimit" to config.defaultDailyLimit.coerceIn(1L, 5000L),
                    "maintenanceMode" to config.maintenanceMode,
                    "webSearchAllowed" to config.webSearchAllowed,
                    "voiceConversationAllowed" to config.voiceConversationAllowed,
                    "announcement" to config.announcement.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAdminAudit(
                adminUid = uid,
                action = "تحديث إعدادات المنصة والحدود",
                targetUid = null,
                details = "الحد: ${config.defaultDailyLimit} • الصيانة: ${config.maintenanceMode} • البحث: ${config.webSearchAllowed}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateUserControl(
        adminUid: String,
        targetUser: UserAccount,
        newRole: String,
        newStatus: String,
        newDailyLimit: Long
    ): Result<Unit> {
        val targetUid = targetUser.userId.ifBlank { targetUser.id }
        val path = "users/$targetUid"
        return try {
            val uid = requireSignedInUid()
            check(uid == adminUid)
            val safeRole = if (newRole == "admin") "admin" else "user"
            val safeStatus = if (newStatus == "suspended") "suspended" else "active"
            val safeLimit = newDailyLimit.coerceIn(1L, 5000L)

            db.collection("users").document(targetUid).update(
                mapOf(
                    "role" to safeRole,
                    "status" to safeStatus,
                    "dailyLimit" to safeLimit,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (safeRole == "admin") {
                ensureAdminMarker(targetUid, targetUser.email, uid)
            } else if (targetUid != uid) {
                try {
                    db.collection("admins").document(targetUid).delete().await()
                } catch (_: Exception) {
                }
            }

            writeAdminAudit(
                adminUid = uid,
                action = "تعديل صلاحيات وحدود مستخدم",
                targetUid = targetUid,
                details = "${targetUser.email} -> الدور: $safeRole • الحالة: $safeStatus • الحد: $safeLimit"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteSystemLog(adminUid: String, logId: String): Result<Unit> {
        val path = "systemLogs/$logId"
        return try {
            val uid = requireSignedInUid()
            check(uid == adminUid)
            db.collection("systemLogs").document(logId).delete().await()
            writeAdminAudit(
                adminUid = uid,
                action = "حذف سجل خطأ",
                targetUid = null,
                details = "تم أرشفة/حذف السجل $logId"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun writeAdminAudit(
        adminUid: String,
        action: String,
        targetUid: String?,
        details: String
    ) {
        val payload = buildMap<String, Any> {
            put("adminUid", adminUid)
            put("action", action.take(120))
            targetUid?.takeIf { it.isNotBlank() }?.let { put("targetUid", it.take(128)) }
            put("details", details.take(400))
            put("createdAt", FieldValue.serverTimestamp())
        }
        db.collection("adminLogs").add(payload).await()
    }
}
