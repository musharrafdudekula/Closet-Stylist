package com.example.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private const val TAG = "ChangelogStore"
private const val CHANGELOG_ASSET = "changelog.json"
private const val UNSET_VERSION_CODE = -1

private val Context.changelogDataStore: DataStore<Preferences> by preferencesDataStore(name = "changelog_state")

data class ChangelogEntry(
    val versionCode: Int,
    val versionName: String,
    val date: String,
    val newItems: List<String>,
    val improvedItems: List<String>,
    val fixedItems: List<String>,
) {
    val hasContent: Boolean
        get() = newItems.isNotEmpty() || improvedItems.isNotEmpty() || fixedItems.isNotEmpty()
}

class ChangelogStore(private val context: Context) {
    private object Keys {
        val LAST_SEEN_VERSION_CODE = intPreferencesKey("last_seen_version_code")
    }

    val lastSeenVersionCodeFlow: Flow<Int?> = context.changelogDataStore.data.map { prefs ->
        val raw = prefs[Keys.LAST_SEEN_VERSION_CODE] ?: UNSET_VERSION_CODE
        if (raw == UNSET_VERSION_CODE) null else raw
    }

    suspend fun saveLastSeenVersionCode(versionCode: Int) {
        context.changelogDataStore.edit { prefs ->
            prefs[Keys.LAST_SEEN_VERSION_CODE] = versionCode
        }
    }
}

object ChangelogParser {

    fun loadFromAssets(context: Context): List<ChangelogEntry> = try {
        val rawJson = context.assets.open(CHANGELOG_ASSET).bufferedReader().use { it.readText() }
        parseJson(rawJson)
    } catch (e: Exception) {
        Log.w(TAG, "Skipping What's new popup: couldn't load $CHANGELOG_ASSET", e)
        emptyList()
    }

    internal fun parseJson(rawJson: String): List<ChangelogEntry> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        val array = JSONArray(trimmed)
        val entries = mutableListOf<ChangelogEntry>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val versionCode = obj.optInt("versionCode", -1)
            val versionName = obj.optString("versionName").trim()
            if (versionCode <= 0 || versionName.isEmpty()) continue
            entries.add(
                ChangelogEntry(
                    versionCode = versionCode,
                    versionName = versionName,
                    date = obj.optString("date").trim(),
                    newItems = obj.optJSONArray("new").toStringList(),
                    improvedItems = obj.optJSONArray("improved").toStringList(),
                    fixedItems = obj.optJSONArray("fixed").toStringList(),
                ),
            )
        }
        return entries.sortedByDescending { it.versionCode }
    }

    /**
     * Returns changelog entries strictly newer than [lastSeenVersionCode] and at most
     * [installedVersionCode], ordered newest first, omitting empty entries.
     */
    internal fun entriesToShowAfterUpdate(
        entries: List<ChangelogEntry>,
        lastSeenVersionCode: Int,
        installedVersionCode: Int,
    ): List<ChangelogEntry> {
        if (installedVersionCode <= lastSeenVersionCode) return emptyList()
        return entries
            .filter { it.versionCode in (lastSeenVersionCode + 1)..installedVersionCode && it.hasContent }
            .sortedByDescending { it.versionCode }
    }

    /**
     * Returns the entry for the current version (for Profile > About > What's new).
     * Falls back to the latest non-empty entry <= [installedVersionCode] if the exact match is empty.
     */
    internal fun entriesForCurrentVersion(
        entries: List<ChangelogEntry>,
        installedVersionCode: Int,
    ): List<ChangelogEntry> {
        val exact = entries.firstOrNull { it.versionCode == installedVersionCode && it.hasContent }
        if (exact != null) return listOf(exact)
        return entries
            .filter { it.versionCode <= installedVersionCode && it.hasContent }
            .sortedByDescending { it.versionCode }
            .take(1)
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        val result = mutableListOf<String>()
        for (i in 0 until length()) {
            val s = optString(i).trim()
            if (s.isNotEmpty()) result.add(s)
        }
        return result
    }
}
