package com.sizllle.warehouseinventory.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class ActivityLogEntry(
    val id: String,
    val timestamp: String,
    val actionTitle: String,
    val details: String
)

class ActivityHistoryPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getHistory(): List<ActivityLogEntry> {
        val rawJson = prefs.getString(KEY_HISTORY_JSON, null) ?: return emptyList()
        return try {
            val array = JSONArray(rawJson)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        ActivityLogEntry(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            timestamp = obj.optString("timestamp", ""),
                            actionTitle = obj.optString("actionTitle", ""),
                            details = obj.optString("details", "")
                        )
                    )
                }
            }.take(MAX_ITEMS)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun recordAction(actionTitle: String, details: String = "") {
        val cleanTitle = actionTitle.trim()
        if (cleanTitle.isEmpty()) return

        val formatter = SimpleDateFormat("HH:mm:ss dd.MM.yyyy", Locale.getDefault())
        val newEntry = ActivityLogEntry(
            id = UUID.randomUUID().toString(),
            timestamp = formatter.format(Date()),
            actionTitle = cleanTitle,
            details = details.trim()
        )

        val updated = (listOf(newEntry) + getHistory()).take(MAX_ITEMS)
        saveHistory(updated)
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY_JSON).apply()
    }

    private fun saveHistory(entries: List<ActivityLogEntry>) {
        val array = JSONArray()
        for (entry in entries.take(MAX_ITEMS)) {
            val obj = JSONObject().apply {
                put("id", entry.id)
                put("timestamp", entry.timestamp)
                put("actionTitle", entry.actionTitle)
                put("details", entry.details)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_HISTORY_JSON, array.toString()).apply()
    }

    companion object {
        const val MAX_ITEMS = 30
        private const val PREFS_NAME = "warehouse_activity_history"
        private const val KEY_HISTORY_JSON = "history_entries_json"
    }
}