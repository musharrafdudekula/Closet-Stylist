package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class OtpSendResult(
    val sent: Boolean,
    val alreadyVerified: Boolean = false,
    val cooldownSec: Int = 60,
)

data class OtpVerifyResult(
    val verified: Boolean,
    val firebaseUpdated: Boolean = false,
)

class OtpApiException(
    val code: String,
    override val message: String,
    val cooldownSec: Int = 0,
) : Exception(message)

/** Sanitizes user/pasted OTP text down to at most 6 ASCII digits. */
fun sanitizeOtpInput(raw: String): String =
    raw.filter { it in '0'..'9' }.take(6)

/** Returns true only when [code] is exactly 6 ASCII digits. */
fun isValidOtpCode(code: String): Boolean =
    code.length == 6 && code.all { it in '0'..'9' }

/**
 * Calls the Closet Stylist email OTP Cloudflare Worker (`worker/closet-otp-worker.js`).
 * No secrets live in the app: the Worker authenticates every call via the signed-in
 * user's Firebase ID token and emails only the account's verified token email claim.
 */
object OtpClient {
    // Replace with your deployed OTP Worker URL, e.g. https://closet-otp.<your-subdomain>.workers.dev
    const val WORKER_URL = "https://closet-otp.musharrafdudekula1.workers.dev"

    /** True only when [WORKER_URL] has been replaced with a real deployed HTTPS Worker URL. */
    /**
     * 6-digit code emails need a domain verified in Resend. Until then the app uses Firebase's
     * free email verification link. Set to true once OTP_FROM_EMAIL uses your own domain.
     */
    const val CODE_EMAILS_ENABLED = false

    val isConfigured: Boolean
        get() = CODE_EMAILS_ENABLED && isConfiguredWorkerUrl(WORKER_URL)

    internal fun isConfiguredWorkerUrl(url: String): Boolean =
        url.startsWith("https://") && !url.contains("YOUR-SUBDOMAIN", ignoreCase = true)

    suspend fun sendOtp(): Result<OtpSendResult> = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext Result.failure(
                OtpApiException(
                    code = "UNCONFIGURED",
                    message = "6-digit OTP email delivery isn't set up yet. Deploy worker/closet-otp-worker.js and update OtpClient.WORKER_URL.",
                ),
            )
        }
        try {
            val idToken = getFreshIdToken()
                ?: return@withContext Result.failure(OtpApiException("UNAUTHORIZED", "Please sign in again."))

            val (status, json) = executeJsonRequest(
                path = "/otp/send",
                method = "POST",
                idToken = idToken,
                body = JSONObject(),
            )
            if (status in 200..299) {
                Result.success(
                    OtpSendResult(
                        sent = json.optBoolean("sent", false),
                        alreadyVerified = json.optBoolean("alreadyVerified", false),
                        cooldownSec = json.optInt("cooldownSec", 60),
                    ),
                )
            } else {
                Result.failure(parseApiError(json))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(
                OtpApiException("NETWORK", "Couldn't reach the verification service. Check your connection and try again."),
            )
        }
    }

    suspend fun verifyOtp(code: String): Result<OtpVerifyResult> = withContext(Dispatchers.IO) {
        val clean = sanitizeOtpInput(code)
        if (!isValidOtpCode(clean)) {
            return@withContext Result.failure(
                OtpApiException("INVALID_CODE", "Enter the 6-digit code from your email."),
            )
        }
        if (!isConfigured) {
            return@withContext Result.failure(
                OtpApiException("UNCONFIGURED", "OTP verification service is not configured yet."),
            )
        }
        try {
            val idToken = getFreshIdToken()
                ?: return@withContext Result.failure(OtpApiException("UNAUTHORIZED", "Please sign in again."))

            val (status, json) = executeJsonRequest(
                path = "/otp/verify",
                method = "POST",
                idToken = idToken,
                body = JSONObject().put("code", clean),
            )
            if (status in 200..299 && json.optBoolean("verified", false)) {
                val firebaseUpdated = json.optBoolean("firebaseUpdated", false)
                if (firebaseUpdated) {
                    runCatching { Firebase.auth.currentUser?.reload()?.await() }
                }
                Result.success(OtpVerifyResult(verified = true, firebaseUpdated = firebaseUpdated))
            } else {
                Result.failure(parseApiError(json))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(
                OtpApiException("NETWORK", "Couldn't verify right now. Check your connection and try again."),
            )
        }
    }

    suspend fun checkVerifiedStatus(): Result<Boolean> = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext Result.success(false)
        }
        try {
            val idToken = getFreshIdToken()
                ?: return@withContext Result.success(false)
            val (status, json) = executeJsonRequest(
                path = "/otp/status",
                method = "GET",
                idToken = idToken,
                body = null,
            )
            if (status in 200..299) {
                Result.success(json.optBoolean("verified", false))
            } else {
                Result.success(false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(false)
        }
    }

    private suspend fun getFreshIdToken(): String? {
        val user = Firebase.auth.currentUser ?: return null
        return user.getIdToken(false).await().token
    }

    private fun executeJsonRequest(
        path: String,
        method: String,
        idToken: String,
        body: JSONObject?,
    ): Pair<Int, JSONObject> {
        val base = WORKER_URL.trimEnd('/')
        val conn = (URL("$base$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Authorization", "Bearer $idToken")
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                outputStream.use { os ->
                    os.write(body.toString().toByteArray(Charsets.UTF_8))
                }
            }
        }
        return try {
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = try {
                if (raw.isBlank()) JSONObject() else JSONObject(raw)
            } catch (_: Exception) {
                JSONObject()
            }
            status to json
        } finally {
            conn.disconnect()
        }
    }

    private fun parseApiError(json: JSONObject): OtpApiException {
        val code = json.optString("code", "ERROR")
        val msg = json.optString("message", "").ifBlank {
            "Verification failed. Please try again."
        }
        val cooldown = json.optInt("cooldownSec", 0)
        return OtpApiException(code = code, message = msg, cooldownSec = cooldown)
    }
}
