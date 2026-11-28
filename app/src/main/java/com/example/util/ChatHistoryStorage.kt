package com.example.util

import android.content.Context
import android.net.Uri
import com.example.ai.ChatMessage
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

object ChatHistoryStorage {
    private const val HISTORY_FILE = "chat_history.json"
    private const val MAX_PERSISTED_MESSAGES = 80

    fun load(context: Context): List<ChatMessage> {
        val file = File(context.applicationContext.filesDir, HISTORY_FILE)
        if (!file.exists()) return emptyList()
        return try {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) return emptyList()
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val text = obj.optString("text", "")
                    val uriStr = obj.optString("imageUri", "").takeIf { it.isNotBlank() }
                    val imageUri = uriStr?.let {
                        try {
                            Uri.parse(it)
                        } catch (_: Exception) {
                            null
                        }
                    }
                    if (text.isNotBlank() || imageUri != null) {
                        add(
                            ChatMessage(
                                id = obj.optString("id", UUID.randomUUID().toString()),
                                isUser = obj.optBoolean("isUser", false),
                                text = text,
                                imageUri = imageUri,
                                isStreaming = false,
                                modelLabel = obj.optString("modelLabel", "").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(context: Context, messages: List<ChatMessage>) {
        try {
            val completed = messages.filter { !it.isStreaming && (it.text.isNotBlank() || it.imageUri != null) }
                .takeLast(MAX_PERSISTED_MESSAGES)
            val array = JSONArray()
            completed.forEach { msg ->
                val obj = JSONObject()
                obj.put("id", msg.id)
                obj.put("isUser", msg.isUser)
                obj.put("text", msg.text)
                msg.imageUri?.let { obj.put("imageUri", it.toString()) }
                msg.modelLabel?.let { obj.put("modelLabel", it) }
                array.put(obj)
            }
            val file = File(context.applicationContext.filesDir, HISTORY_FILE)
            file.writeText(array.toString(), Charsets.UTF_8)
        } catch (_: Exception) {
            // Ignore disk write failures gracefully
        }
    }

    fun clear(context: Context) {
        try {
            val file = File(context.applicationContext.filesDir, HISTORY_FILE)
            if (file.exists()) {
                file.delete()
            }
        } catch (_: Exception) {
        }
    }
}
