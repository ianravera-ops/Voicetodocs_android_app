package com.voicetodocs.cos.data.google

/**
 * Reads a From-style header as RFC 5322 and returns its one addr-spec, or null when the
 * header does not name exactly one mailbox. Replies are only ever sent to that one address.
 */
internal object MailAddress {

    fun singleMailbox(header: String): String? {
        if (header.any { it == '\r' || it == '\n' }) return null
        val outside = StringBuilder()
        var angle: String? = null
        var sawQuoted = false
        var i = 0
        while (i < header.length) {
            when (val c = header[i]) {
                '"' -> {
                    i = skipQuoted(header, i) ?: return null
                    sawQuoted = true
                    outside.append(' ')
                    continue
                }
                '(' -> {
                    i = skipComment(header, i) ?: return null
                    outside.append(' ')
                    continue
                }
                '<' -> {
                    if (angle != null) return null
                    val close = header.indexOf('>', i + 1)
                    if (close < 0) return null
                    angle = header.substring(i + 1, close).trim()
                    i = close + 1
                    continue
                }
                '>', ',', ';', ':', '\\', '[', ']' -> return null
                else -> {
                    if (angle != null && !c.isWhitespace()) return null
                    outside.append(c)
                }
            }
            i++
        }
        val address = if (angle != null) {
            if ('@' in outside) return null
            angle
        } else {
            if (sawQuoted) return null
            outside.toString().trim()
        }
        return address.takeIf(::isAddrSpec)
    }

    private fun skipQuoted(s: String, start: Int): Int? {
        var i = start + 1
        while (i < s.length) {
            when (s[i]) {
                '\\' -> i += 2
                '"' -> return i + 1
                else -> i++
            }
        }
        return null
    }

    private fun skipComment(s: String, start: Int): Int? {
        var depth = 0
        var i = start
        while (i < s.length) {
            when (s[i]) {
                '\\' -> i++
                '(' -> depth++
                ')' -> if (--depth == 0) return i + 1
            }
            i++
        }
        return null
    }

    private fun isAddrSpec(value: String): Boolean {
        val at = value.indexOf('@')
        if (at <= 0 || at != value.lastIndexOf('@')) return false
        val local = value.substring(0, at)
        val domain = value.substring(at + 1)
        val localOk = local.split('.').all { atom -> atom.isNotEmpty() && atom.all(::isAtext) }
        val labels = domain.split('.')
        val domainOk = labels.size >= 2 && labels.all { label ->
            label.isNotEmpty() && label.length <= 63 &&
                label.first() != '-' && label.last() != '-' &&
                label.all { it == '-' || it.isLetterOrDigit() }
        }
        return localOk && domainOk
    }

    private fun isAtext(c: Char): Boolean =
        c.isLetterOrDigit() || c in "!#$%&'*+/=?^_`{|}~-"
}
