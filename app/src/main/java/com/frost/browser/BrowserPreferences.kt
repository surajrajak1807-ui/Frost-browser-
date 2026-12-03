package com.frost.browser

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.frostDataStore: DataStore<Preferences> by preferencesDataStore(name = "frost_prefs")

data class SpeedDialItem(val title: String, val url: String)
data class BookmarkItem(val title: String, val url: String)

class BrowserPreferences(private val context: Context) {

    private object Keys {
        val SHORTCUTS_JSON = stringPreferencesKey("shortcuts_json")
        val BOOKMARKS_JSON = stringPreferencesKey("bookmarks_json")
        val WALLPAPER_PRESET = intPreferencesKey("wallpaper_preset")
        val CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
    }

    private val defaultShortcuts = listOf(
        SpeedDialItem("Wikipedia", "https://wikipedia.org"),
        SpeedDialItem("GitHub", "https://github.com"),
        SpeedDialItem("YouTube", "https://m.youtube.com"),
        SpeedDialItem("Hacker News", "https://news.ycombinator.com")
    )

    val shortcutsFlow: Flow<List<SpeedDialItem>> = context.frostDataStore.data.map { prefs ->
        val raw = prefs[Keys.SHORTCUTS_JSON] ?: return@map defaultShortcuts
        decodeSpeedDials(raw)
    }

    val bookmarksFlow: Flow<List<BookmarkItem>> = context.frostDataStore.data.map { prefs ->
        val raw = prefs[Keys.BOOKMARKS_JSON] ?: return@map emptyList()
        decodeBookmarks(raw)
    }

    val wallpaperPresetFlow: Flow<Int> = context.frostDataStore.data.map { prefs ->
        prefs[Keys.WALLPAPER_PRESET] ?: 0
    }

    val customWallpaperUriFlow: Flow<String?> = context.frostDataStore.data.map { prefs ->
        prefs[Keys.CUSTOM_WALLPAPER_URI]
    }

    suspend fun addShortcut(item: SpeedDialItem) {
        context.frostDataStore.edit { prefs ->
            val current = prefs[Keys.SHORTCUTS_JSON]?.let(::decodeSpeedDials) ?: defaultShortcuts
            prefs[Keys.SHORTCUTS_JSON] = encodeSpeedDials(current + item)
        }
    }

    suspend fun removeShortcut(item: SpeedDialItem) {
        context.frostDataStore.edit { prefs ->
            val current = prefs[Keys.SHORTCUTS_JSON]?.let(::decodeSpeedDials) ?: defaultShortcuts
            val updated = current.filterNot { it.url == item.url && it.title == item.title }
            prefs[Keys.SHORTCUTS_JSON] = encodeSpeedDials(updated)
        }
    }

    suspend fun toggleBookmark(title: String, url: String) {
        if (url.isBlank()) return
        context.frostDataStore.edit { prefs ->
            val current = prefs[Keys.BOOKMARKS_JSON]?.let(::decodeBookmarks) ?: emptyList()
            val exists = current.any { it.url == url }
            val updated = if (exists) {
                current.filterNot { it.url == url }
            } else {
                listOf(BookmarkItem(title.ifBlank { url }, url)) + current
            }
            prefs[Keys.BOOKMARKS_JSON] = encodeBookmarks(updated)
        }
    }

    suspend fun setWallpaperPreset(index: Int) {
        context.frostDataStore.edit { prefs ->
            prefs[Keys.WALLPAPER_PRESET] = index
            prefs.remove(Keys.CUSTOM_WALLPAPER_URI)
        }
    }

    suspend fun setCustomWallpaperUri(uriString: String?) {
        context.frostDataStore.edit { prefs ->
            if (uriString.isNullOrBlank()) {
                prefs.remove(Keys.CUSTOM_WALLPAPER_URI)
            } else {
                prefs[Keys.CUSTOM_WALLPAPER_URI] = uriString
            }
        }
    }

    private fun encodeSpeedDials(items: List<SpeedDialItem>): String {
        val array = JSONArray()
        items.forEach {
            array.put(JSONObject().put("title", it.title).put("url", it.url))
        }
        return array.toString()
    }

    private fun decodeSpeedDials(raw: String): List<SpeedDialItem> = runCatching {
        val array = JSONArray(raw)
        List(array.length()) { i ->
            val obj = array.getJSONObject(i)
            SpeedDialItem(obj.getString("title"), obj.getString("url"))
        }
    }.getOrDefault(defaultShortcuts)

    private fun encodeBookmarks(items: List<BookmarkItem>): String {
        val array = JSONArray()
        items.forEach {
            array.put(JSONObject().put("title", it.title).put("url", it.url))
        }
        return array.toString()
    }

    private fun decodeBookmarks(raw: String): List<BookmarkItem> = runCatching {
        val array = JSONArray(raw)
        List(array.length()) { i ->
            val obj = array.getJSONObject(i)
            BookmarkItem(obj.getString("title"), obj.getString("url"))
        }
    }.getOrDefault(emptyList())
}
