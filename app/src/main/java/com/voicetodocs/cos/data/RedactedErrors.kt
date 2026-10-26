package com.voicetodocs.cos.data

/**
 * User-visible failures stay on screen, but response bodies, transcripts,
 * and credentials must not ride along in the message (UI, DataStore, or logcat).
 */
object RedactedErrors {
    private val bearer = Regex("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+")
    private val googleKey = Regex("AIza[0-9A-Za-z_\\-]{10,}")
    private val keyedHeader = Regex("(?i)(x-goog-api-key|api[_-]?key)[\"'\\s:=]+\\S+")

    fun statusOnly(template: String, httpCode: Int): String = fill(template, httpCode.toString())

    fun unexpected(template: String): String = fill(template, "unexpected response")

    fun redact(message: String): String {
        return message
            .replace(bearer, "Bearer [redacted]")
            .replace(keyedHeader) { match ->
                val label = match.groupValues[1]
                "$label [redacted]"
            }
            .replace(googleKey, "[redacted-key]")
    }

    private fun fill(template: String, value: String): String {
        return if (template.contains('%')) template.format(value) else "$template $value"
    }
}
