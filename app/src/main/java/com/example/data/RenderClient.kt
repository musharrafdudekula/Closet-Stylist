package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/** Thrown when the Worker says a daily render limit is reached. [resetAtIso] is a UTC ISO time. */
class RenderLimitException(val code: String, val resetAtIso: String?) : Exception(code)

/**
 * Calls the Closet Stylist render Worker on Cloudflare (free Workers AI allowance).
 * No API key lives in the app: the Worker trusts the signed-in user's Firebase ID token.
 */
object RenderClient {
    // Replace with your Worker address, e.g. https://closet-render.<your-subdomain>.workers.dev
    const val WORKER_URL = "https://closet-render.YOUR-SUBDOMAIN.workers.dev"

    /** True only when [WORKER_URL] has been replaced with a real deployed Cloudflare Worker URL. */
    val isConfigured: Boolean
        get() = WORKER_URL.startsWith("https://") && !WORKER_URL.contains("YOUR-SUBDOMAIN", ignoreCase = true)

    /** [reference] must be smaller than 512x512 (it is scaled down to fit 504x504 here). */
    suspend fun render(reference: Bitmap, prompt: String): Result<Bitmap> = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("Mannequin renderer URL isn't set up yet. Add your Cloudflare Worker URL in RenderClient.kt."),
            )
        }
        try {
            val user = FirebaseAuth.getInstance().currentUser
                ?: return@withContext Result.failure(IllegalStateException("Sign in first."))
            val idToken = user.getIdToken(false).await().token
                ?: return@withContext Result.failure(IllegalStateException("Sign in again."))

            val png = ByteArrayOutputStream().use { out ->
                fitWithin(reference, 504).compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }

            val boundary = "----closet" + UUID.randomUUID().toString().replace("-", "")
            val conn = (URL("$WORKER_URL/render").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 90_000
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }
            conn.outputStream.use { os ->
                fun write(s: String) = os.write(s.toByteArray(Charsets.UTF_8))
                write("--$boundary\r\nContent-Disposition: form-data; name=\"prompt\"\r\n\r\n$prompt\r\n")
                write("--$boundary\r\nContent-Disposition: form-data; name=\"image\"; filename=\"reference.png\"\r\n")
                write("Content-Type: image/png\r\n\r\n")
                os.write(png)
                write("\r\n--$boundary--\r\n")
            }

            val status = conn.responseCode
            val body = (if (status in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            val json = runCatching { JSONObject(body) }.getOrNull() ?: JSONObject()

            when {
                status == 429 -> Result.failure(
                    RenderLimitException(json.optString("code", "SHARED_DAILY_LIMIT"), json.optString("resetAt").ifBlank { null }),
                )
                status !in 200..299 -> Result.failure(
                    IllegalStateException(json.optString("message").ifBlank { "Couldn't make the mannequin view." }),
                )
                else -> {
                    val bytes = Base64.decode(json.optString("image"), Base64.DEFAULT)
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: return@withContext Result.failure(IllegalStateException("Couldn't read the render."))
                    Result.success(bmp)
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("RenderClient", "Render request failed", e)
            Result.failure(IllegalStateException("Couldn't reach the renderer. Check your connection."))
        }
    }

    private fun fitWithin(src: Bitmap, maxSide: Int): Bitmap {
        val longSide = maxOf(src.width, src.height)
        if (longSide <= maxSide) return src
        val scale = maxSide.toFloat() / longSide
        return Bitmap.createScaledBitmap(
            src,
            (src.width * scale).toInt().coerceAtLeast(1),
            (src.height * scale).toInt().coerceAtLeast(1),
            true,
        )
    }
}
