package com.example

import com.example.data.friendlyAiError
import com.example.data.isBillingOrCreditExhausted
import com.example.data.isRateLimitFailure
import com.example.data.isRecoverableUnknownException
import com.example.data.isTransientFailure
import com.example.data.rootCauseLabel
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.UnknownException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.EOFException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AiErrorHandlingTest {

    private fun newUnknownException(message: String, cause: Throwable?): UnknownException {
        val ctor = UnknownException::class.java.getDeclaredConstructor(String::class.java, Throwable::class.java)
        return ctor.newInstance(message, cause)
    }

    private fun newServerException(message: String, cause: Throwable? = null): ServerException {
        val ctor = ServerException::class.java.getDeclaredConstructor(String::class.java, Throwable::class.java)
        return ctor.newInstance(message, cause)
    }

    @Test
    fun unknownExceptionWithSocketTimeoutIsRecoverableAndTransient() {
        val err = newUnknownException("Something unexpected happened.", SocketTimeoutException("read timed out"))
        assertTrue(isRecoverableUnknownException(err))
        assertTrue(isTransientFailure(err))
        assertEquals("SocketTimeoutException: read timed out", rootCauseLabel(err))
        assertEquals(
            "The stylist took too long to respond. Please try again.",
            friendlyAiError(err, "Momo couldn't scan that photo."),
        )
    }

    @Test
    fun unknownExceptionWithEofIsRecoverable() {
        val err = newUnknownException("Something unexpected happened.", EOFException("unexpected end of stream"))
        assertTrue(isRecoverableUnknownException(err))
        assertTrue(isTransientFailure(err))
        assertEquals(
            "Momo couldn't scan that photo. (unexpected end of stream)",
            friendlyAiError(err, "Momo couldn't scan that photo."),
        )
    }

    @Test
    fun unknownExceptionWithUnknownHostFailsFastWithNetworkMessage() {
        val err = newUnknownException("Something unexpected happened.", UnknownHostException("firebasevertexai.googleapis.com"))
        assertFalse(isRecoverableUnknownException(err))
        assertFalse(isTransientFailure(err))
        assertEquals(
            "Couldn't reach the stylist. Check your internet connection and try again.",
            friendlyAiError(err, "Momo couldn't scan that photo."),
        )
    }

    @Test
    fun unknownExceptionWithAppCheckIsNeverRetried() {
        val err = newUnknownException("Something unexpected happened.", IllegalStateException("App Check token failed: 403"))
        assertFalse(isRecoverableUnknownException(err))
        assertFalse(isTransientFailure(err))
        assertEquals(
            "AI verification failed (App Check). Please check Firebase setup.",
            friendlyAiError(err, "Momo couldn't scan that photo."),
        )
    }

    @Test
    fun unknownExceptionWithoutCauseIsNotRetried() {
        val err = newUnknownException("Something unexpected happened.", null)
        assertFalse(isRecoverableUnknownException(err))
        assertFalse(isTransientFailure(err))
        assertEquals("Momo couldn't scan that photo.", friendlyAiError(err, "Momo couldn't scan that photo."))
    }

    @Test
    fun serverException503IsTransientAnd400IsNot() {
        assertTrue(isTransientFailure(newServerException("HTTP 503 service unavailable")))
        assertFalse(isTransientFailure(newServerException("HTTP 400 invalid argument")))
        assertFalse(isTransientFailure(newServerException("HTTP 403 app check rejected")))
    }

    @Test
    fun quotaExceededAllowsFallbackAndDistinguishesBillingExhaustion() {
        val ctor = QuotaExceededException::class.java.getDeclaredConstructor(String::class.java, Throwable::class.java)
        val creditErr = ctor.newInstance("Your AI credits have been depleted. Please check billing.", null)
        val rateLimitErr = ctor.newInstance("HTTP 429 too many requests per minute", null)

        assertTrue(isTransientFailure(creditErr))
        assertTrue(isBillingOrCreditExhausted(creditErr))
        assertTrue(friendlyAiError(creditErr, "Couldn't finish").startsWith("Today's free AI limit is used up."))

        assertTrue(isTransientFailure(rateLimitErr))
        assertTrue(isRateLimitFailure(rateLimitErr))
        assertFalse(isBillingOrCreditExhausted(rateLimitErr))
        assertEquals(
            "AI rate limit reached right now. Please wait a moment and try again.",
            friendlyAiError(rateLimitErr, "Couldn't finish"),
        )
    }

    @Test
    fun unknownExceptionWithTruncatedJsonStreamIsRecoverableAndTransient() {
        val truncated = RuntimeException("Expected end of the object '}', but had 'EOF' instead at path: \$\nJSON input: {")
        val err = newUnknownException("Something unexpected happened.", truncated)
        assertTrue(isRecoverableUnknownException(err))
        assertTrue(isTransientFailure(err))
        assertEquals(
            "The stylist's response was interrupted. Please try again.",
            friendlyAiError(err, "The stylist couldn't finish that. Please try again."),
        )
    }
}
