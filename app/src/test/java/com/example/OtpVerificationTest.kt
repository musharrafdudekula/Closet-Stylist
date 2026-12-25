package com.example

import com.example.data.OtpClient
import com.example.data.isValidOtpCode
import com.example.data.sanitizeOtpInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OtpVerificationTest {

    @Test
    fun sanitizeOtpInput_stripsNonDigitsAndCapsAtSix() {
        assertEquals("123456", sanitizeOtpInput("123 456"))
        assertEquals("987654", sanitizeOtpInput("Code: 98-76-54! extra 99"))
        assertEquals("42", sanitizeOtpInput("4a2b"))
        assertEquals("", sanitizeOtpInput("abcdef"))
    }

    @Test
    fun isValidOtpCode_requiresExactlySixDigits() {
        assertTrue(isValidOtpCode("000000"))
        assertTrue(isValidOtpCode("482913"))
        assertFalse(isValidOtpCode(""))
        assertFalse(isValidOtpCode("12345"))
        assertFalse(isValidOtpCode("1234567"))
        assertFalse(isValidOtpCode("12345a"))
        assertFalse(isValidOtpCode("123 56"))
    }

    @Test
    fun isConfiguredWorkerUrl_rejectsPlaceholderAndHttp() {
        assertFalse(OtpClient.isConfiguredWorkerUrl("https://closet-otp.YOUR-SUBDOMAIN.workers.dev"))
        assertFalse(OtpClient.isConfiguredWorkerUrl("http://closet-otp.example.workers.dev"))
        assertFalse(OtpClient.isConfiguredWorkerUrl(""))
        assertTrue(OtpClient.isConfiguredWorkerUrl("https://closet-otp.mycloset.workers.dev"))
    }
}
