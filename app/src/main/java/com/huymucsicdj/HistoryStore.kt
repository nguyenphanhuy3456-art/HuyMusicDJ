package com.huymusicdj

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class HistoryItem(val name: String, val timestamp: Long)

class HistoryStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("huy_music_dj", Context.MODE_PRIVATE)

    fun getUploadCount(): Int = prefs.getInt("upload_count", 0)
    fun setUploadCount(n: Int) { prefs.edit().putInt("upload_count", n).apply() }

    fun addHistory(name: String) {
        val arr = JSONArray(prefs.getString("history", "[]"))
        val obj = JSONObject().apply {
            put("name", name)
            put("timestamp", System.currentTimeMillis())
        }
        arr.put(obj)
        while (arr.length() > 100) arr.remove(0)
        prefs.edit().putString("history", arr.toString()).apply()
    }

    fun getHistory(): List<HistoryItem> {
        val arr = JSONArray(prefs.getString("history", "[]"))
        val result = mutableListOf<HistoryItem>()
        for (i in arr.length() - 1 downTo 0) {
            val o = arr.getJSONObject(i)
            result.add(HistoryItem(o.getString("name"), o.getLong("timestamp")))
        }
        return result
    }

    fun clearHistory() {
        prefs.edit().putString("history", "[]").apply()
    }
}
