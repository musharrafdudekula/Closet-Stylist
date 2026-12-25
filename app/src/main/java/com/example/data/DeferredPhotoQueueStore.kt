package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class DeferredPhotoQueue(
    val savedForDayKey: String,
    val uris: List<Uri>
)

/**
 * Persists deferred photo URIs on-device when a user taps "Keep for later" after hitting
 * their daily photo-read limit so the queue can auto-resume after the next Pacific midnight.
 */
class DeferredPhotoQueueStore(context: Context) {
    private val storeFile = File(context.filesDir, FILE_NAME)

    fun save(uris: List<Uri>, savedForDayKey: String) {
        try {
            val array = JSONArray()
            uris.forEach { array.put(it.toString()) }
            val json = JSONObject().apply {
                put("savedForDayKey", savedForDayKey)
                put("uris", array)
            }
            storeFile.writeText(json.toString())
        } catch (e: Exception) {
            Log.w(TAG, "Failed to save deferred photo queue", e)
        }
    }

    fun load(): DeferredPhotoQueue? {
        if (!storeFile.exists()) return null
        return try {
            val text = storeFile.readText()
            if (text.isBlank()) return null
            val json = JSONObject(text)
            val dayKey = json.optString("savedForDayKey", "")
            val array = json.optJSONArray("uris") ?: return null
            val uris = buildList {
                for (i in 0 until array.length()) {
                    val raw = array.optString(i, "")
                    if (raw.isNotBlank()) add(raw.toUri())
                }
            }
            if (dayKey.isBlank() || uris.isEmpty()) null
            else DeferredPhotoQueue(savedForDayKey = dayKey, uris = uris)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load deferred photo queue", e)
            null
        }
    }

    fun shouldAutoResume(currentDayKey: String): List<Uri>? {
        val deferred = load() ?: return null
        return if (currentDayKey > deferred.savedForDayKey) {
            deferred.uris
        } else {
            null
        }
    }

    fun clear() {
        try {
            if (storeFile.exists()) storeFile.delete()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to clear deferred photo queue", e)
        }
    }

    companion object {
        private const val TAG = "DeferredPhotoQueue"
        private const val FILE_NAME = "deferred_photo_queue.json"
    }
}
