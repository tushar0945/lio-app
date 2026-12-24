package com.cravita.lio.domain.validation

import java.net.URI

sealed interface ValidationResult {
    data class Valid(val normalizedUrl: String) : ValidationResult
    data class Invalid(val error: String) : ValidationResult
}

object ServerUrlValidator {
    fun validate(rawUrl: String): ValidationResult {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) {
            return ValidationResult.Invalid("Server URL cannot be empty")
        }
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return ValidationResult.Invalid("Invalid server URL format")
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            return ValidationResult.Invalid("URL must start with http:// or https://")
        }
        val host = uri.host
        if (host.isNullOrBlank()) {
            return ValidationResult.Invalid("Please enter a valid HTTP/HTTPS host")
        }
        return ValidationResult.Valid(trimmed)
    }
}
