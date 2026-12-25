package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Two-tier on-device cache (memory LRU + app cache directory) analogous to IndexedDB.
 * Keyed by itemId + imageVersion so every thumbnail/cutout downloads from Firestore once per device.
 */
class LocalImageCache(context: Context) {
    private val cacheDir = File(context.applicationContext.cacheDir, "closet_images").apply { mkdirs() }
    private val memoryCache = LruCache<String, Bitmap>(128)

    private fun thumbKey(itemId: String, version: Int) = "${itemId}_v${version}_thumb"
    private fun cutoutKey(itemId: String, version: Int) = "${itemId}_v${version}_cutout"
    private fun photoKey(photoId: String) = "photo_$photoId"

    private fun fileForKey(key: String, ext: String): File {
        val safe = key.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return File(cacheDir, "$safe.$ext")
    }

    fun getMemoryThumb(itemId: String, version: Int): Bitmap? =
        memoryCache.get(thumbKey(itemId, version))

    fun getMemoryCutout(itemId: String, version: Int): Bitmap? =
        memoryCache.get(cutoutKey(itemId, version))

    fun getMemoryPhoto(photoId: String): Bitmap? =
        memoryCache.get(photoKey(photoId))

    suspend fun getOrDecodeThumb(
        itemId: String,
        version: Int,
        loader: (suspend () -> String?)? = null,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val key = thumbKey(itemId, version)
        memoryCache.get(key)?.let { return@withContext it }

        val file = fileForKey(key, "webp")
        if (file.exists() && file.length() > 0L) {
            BitmapFactory.decodeFile(file.absolutePath)?.let { bmp ->
                memoryCache.put(key, bmp)
                return@withContext bmp
            }
        }

        val dataUrl = loader?.invoke() ?: return@withContext null
        val bytes = decodeDataUrlBytes(dataUrl) ?: return@withContext null
        saveBytesAndDecode(key, file, bytes)
    }

    suspend fun getOrDecodeCutout(
        itemId: String,
        version: Int,
        loader: (suspend () -> String?)? = null,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val key = cutoutKey(itemId, version)
        memoryCache.get(key)?.let { return@withContext it }

        val file = fileForKey(key, "webp")
        if (file.exists() && file.length() > 0L) {
            BitmapFactory.decodeFile(file.absolutePath)?.let { bmp ->
                memoryCache.put(key, bmp)
                return@withContext bmp
            }
        }

        val dataUrl = loader?.invoke() ?: return@withContext null
        val bytes = decodeDataUrlBytes(dataUrl) ?: return@withContext null
        saveBytesAndDecode(key, file, bytes)
    }

    suspend fun getOrDecodePhoto(
        photoId: String,
        dataUrl: String?,
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (dataUrl.isNullOrBlank()) return@withContext null
        val key = photoKey(photoId)
        memoryCache.get(key)?.let { return@withContext it }

        val file = fileForKey(key, "jpg")
        if (file.exists() && file.length() > 0L) {
            BitmapFactory.decodeFile(file.absolutePath)?.let { bmp ->
                memoryCache.put(key, bmp)
                return@withContext bmp
            }
        }

        val bytes = decodeDataUrlBytes(dataUrl) ?: return@withContext null
        saveBytesAndDecode(key, file, bytes)
    }

    suspend fun putItemImages(
        itemId: String,
        version: Int,
        cutoutDataUrl: String,
        thumbDataUrl: String,
        cutoutBitmap: Bitmap? = null,
    ) = withContext(Dispatchers.IO) {
        decodeDataUrlBytes(cutoutDataUrl)?.let { bytes ->
            val file = fileForKey(cutoutKey(itemId, version), "webp")
            runCatching { file.writeBytes(bytes) }
            val bmp = cutoutBitmap ?: BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bmp != null) memoryCache.put(cutoutKey(itemId, version), bmp)
        }
        decodeDataUrlBytes(thumbDataUrl)?.let { bytes ->
            val file = fileForKey(thumbKey(itemId, version), "webp")
            runCatching { file.writeBytes(bytes) }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { bmp ->
                memoryCache.put(thumbKey(itemId, version), bmp)
            }
        }
    }

    fun removeItemImages(itemId: String) {
        val prefix = "${itemId}_v"
        cacheDir.listFiles()?.forEach { file ->
            if (file.name.startsWith(prefix)) runCatching { file.delete() }
        }
        val snapshot = memoryCache.snapshot().keys.toList()
        snapshot.forEach { key ->
            if (key.startsWith(prefix)) memoryCache.remove(key)
        }
    }

    fun removePhoto(photoId: String) {
        val key = photoKey(photoId)
        memoryCache.remove(key)
        fileForKey(key, "jpg").let { if (it.exists()) runCatching { it.delete() } }
    }

    fun clearAll() {
        memoryCache.evictAll()
        cacheDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    private fun saveBytesAndDecode(key: String, file: File, bytes: ByteArray): Bitmap? {
        runCatching { file.writeBytes(bytes) }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { bmp ->
            memoryCache.put(key, bmp)
        }
    }

    companion object {
        fun decodeDataUrlBytes(dataUrlOrBase64: String?): ByteArray? {
            if (dataUrlOrBase64.isNullOrBlank()) return null
            val b64 = dataUrlOrBase64.substringAfter("base64,", missingDelimiterValue = dataUrlOrBase64)
            return runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
        }
    }
}
