package com.voicetodocs.cos

import com.voicetodocs.cos.data.CosException
import com.voicetodocs.cos.data.RedactedErrors
import com.voicetodocs.cos.data.VisibleFailure
import com.voicetodocs.cos.data.auth.CosScopes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityReviewTest {
    @Test
    fun scopesStayLeastPrivilege() {
        assertEquals(
            listOf(
                "https://www.googleapis.com/auth/gmail.readonly",
                "https://www.googleapis.com/auth/calendar.readonly",
                "https://www.googleapis.com/auth/drive.file"
            ),
            CosScopes.all
        )
        assertFalse(CosScopes.all.any { it == "https://www.googleapis.com/auth/drive" })
        assertFalse(CosScopes.all.any { it.contains("drive.readonly") })
        assertFalse(CosScopes.all.any { it.contains("/documents") })
        assertFalse(CosScopes.all.any { it.contains("gmail.send") || it.contains("gmail.compose") })
        assertFalse(CosScopes.all.any { it.contains("calendar.events") && !it.contains("readonly") })
    }

    @Test
    fun httpErrorsKeepStatusAndDropBodies() {
        val template = "Google returned an error: %1\$s"
        val message = RedactedErrors.statusOnly(template, 403)
        assertEquals("Google returned an error: 403", message)
        assertFalse(message.contains("alice@example.com"))
        assertFalse(message.contains("transcript"))
    }

    @Test
    fun visibleFailureRedactsCredentials() {
        val leaked = VisibleFailure.of(
            CosException(
                "Google returned an error: 401 Bearer ya29.secret-token " +
                    "x-goog-api-key: AIzaSyCANARYKEY0123456789 body from alice@example.com"
            )
        )
        assertFalse(leaked.message.contains("ya29"))
        assertFalse(leaked.message.contains("AIza"))
        assertTrue(leaked.message.contains("Bearer [redacted]"))
        assertTrue(
            leaked.message.contains("x-goog-api-key [redacted]") ||
                leaked.message.contains("[redacted-key]")
        )
        assertTrue(leaked.message.contains("alice@example.com"))
    }

    @Test
    fun buildConfigDoesNotExposeAClientSecret() {
        val names = com.voicetodocs.cos.BuildConfig::class.java.fields.map { it.name }
        assertFalse(names.any { it.contains("SECRET", ignoreCase = true) })
        assertFalse(names.contains("ANDROID_CLIENT_ID"))
    }
}
