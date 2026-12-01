package com.example.wakeywakey.ui

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class FavoriteLocation(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val latitude: Double,
    val longitude: Double,
    val snippet: String = ""
) {
    fun toJson(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("title", title)
            put("latitude", latitude)
            put("longitude", longitude)
            put("snippet", snippet)
        }
    }

    companion object {
        fun fromJson(json: JSONObject): FavoriteLocation {
            return FavoriteLocation(
                id = json.optString("id", UUID.randomUUID().toString()),
                title = json.optString("title", "Saved Place"),
                latitude = json.optDouble("latitude", 0.0),
                longitude = json.optDouble("longitude", 0.0),
                snippet = json.optString("snippet", "")
            )
        }

        fun loadFromPrefs(context: Context): List<FavoriteLocation> {
            val prefs = context.getSharedPreferences("wakeywakey_prefs", Context.MODE_PRIVATE)
            val jsonString = prefs.getString("saved_favorites", "[]") ?: "[]"
            val list = mutableListOf<FavoriteLocation>()
            try {
                val jsonArray = JSONArray(jsonString)
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    list.add(fromJson(obj))
                }
            } catch (_: Exception) {
            }
            return list
        }

        fun saveToPrefs(context: Context, favorites: List<FavoriteLocation>) {
            val prefs = context.getSharedPreferences("wakeywakey_prefs", Context.MODE_PRIVATE)
            val jsonArray = JSONArray()
            favorites.forEach { jsonArray.put(it.toJson()) }
            prefs.edit().putString("saved_favorites", jsonArray.toString()).apply()
        }
    }
}