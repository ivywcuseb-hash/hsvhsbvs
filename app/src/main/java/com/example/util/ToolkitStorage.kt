package com.example.util

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val PREFS_NAME = "siraj_prefs"
private const val KEY_NOTES_JSON = "iraqi_notes_json"
private const val KEY_USD_RATE_100 = "iraqi_usd_rate_100"
private const val KEY_TASBIH_COUNT = "iraqi_tasbih_count"
private const val KEY_TASBIH_TARGET = "iraqi_tasbih_target"

data class SavedNote(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val category: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isDone: Boolean = false
)

object ToolkitStorage {
    val noteCategories = listOf("شغل", "دراسة", "مصاريف", "تسوق", "فكرة")

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadNotes(context: Context): List<SavedNote> {
        val raw = prefs(context).getString(KEY_NOTES_JSON, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val text = obj.optString("text", "").trim()
                    if (text.isNotEmpty()) {
                        add(
                            SavedNote(
                                id = obj.optString("id", UUID.randomUUID().toString()),
                                text = text,
                                category = obj.optString("category", "شغل"),
                                timestampMillis = obj.optLong("ts", System.currentTimeMillis()),
                                isDone = obj.optBoolean("done", false)
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveNotes(context: Context, notes: List<SavedNote>) {
        val array = JSONArray()
        notes.take(150).forEach { note ->
            val obj = JSONObject()
            obj.put("id", note.id)
            obj.put("text", note.text)
            obj.put("category", note.category)
            obj.put("ts", note.timestampMillis)
            obj.put("done", note.isDone)
            array.put(obj)
        }
        prefs(context).edit().putString(KEY_NOTES_JSON, array.toString()).apply()
    }

    fun appendNote(context: Context, text: String, category: String = "شغل"): List<SavedNote> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return loadNotes(context)
        val current = loadNotes(context)
        val updated = listOf(SavedNote(text = trimmed, category = category)) + current
        saveNotes(context, updated)
        return updated
    }

    fun loadExchangeRatePer100Usd(context: Context): Long =
        prefs(context).getLong(KEY_USD_RATE_100, 150_000L).coerceIn(10_000L, 1_000_000L)

    fun saveExchangeRatePer100Usd(context: Context, ratePer100Usd: Long) {
        prefs(context).edit()
            .putLong(KEY_USD_RATE_100, ratePer100Usd.coerceIn(10_000L, 1_000_000L))
            .apply()
    }

    fun loadTasbihCount(context: Context): Int =
        prefs(context).getInt(KEY_TASBIH_COUNT, 0).coerceAtLeast(0)

    fun saveTasbihCount(context: Context, count: Int) {
        prefs(context).edit().putInt(KEY_TASBIH_COUNT, count.coerceAtLeast(0)).apply()
    }

    fun loadTasbihTarget(context: Context): Int =
        prefs(context).getInt(KEY_TASBIH_TARGET, 33)

    fun saveTasbihTarget(context: Context, target: Int) {
        prefs(context).edit().putInt(KEY_TASBIH_TARGET, target).apply()
    }
}
