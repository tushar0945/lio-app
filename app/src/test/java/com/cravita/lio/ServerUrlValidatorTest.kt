package com.cravita.lio

import com.cravita.lio.domain.validation.ServerUrlValidator
import com.cravita.lio.domain.validation.ValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerUrlValidatorTest {
    @Test
    fun `accepts valid https and http urls and trims trailing slash`() {
        val r1 = ServerUrlValidator.validate("https://lio.cravitaindia.com/")
        assertTrue(r1 is ValidationResult.Valid)
        assertEquals("https://lio.cravitaindia.com", (r1 as ValidationResult.Valid).normalizedUrl)

        val r2 = ServerUrlValidator.validate("http://192.168.1.10:9099")
        assertTrue(r2 is ValidationResult.Valid)
    }

    @Test
    fun `rejects empty, scheme-less, and malformed urls`() {
        assertTrue(ServerUrlValidator.validate("") is ValidationResult.Invalid)
        assertTrue(ServerUrlValidator.validate("lio.cravitaindia.com") is ValidationResult.Invalid)
        assertTrue(ServerUrlValidator.validate("ftp://example.com") is ValidationResult.Invalid)
        assertTrue(ServerUrlValidator.validate("not a url") is ValidationResult.Invalid)
    }
}
