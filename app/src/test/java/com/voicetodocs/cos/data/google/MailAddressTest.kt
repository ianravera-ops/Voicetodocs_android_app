package com.voicetodocs.cos.data.google

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MailAddressTest {

    @Test
    fun acceptsOneMailboxInCommonForms() {
        val expected = "daughter@family.example"
        listOf(
            "daughter@family.example",
            "  daughter@family.example  ",
            "Daughter <daughter@family.example>",
            "\"Daughter, Ana\" <daughter@family.example>",
            "\"Daughter <someone@other.example>\" <daughter@family.example>",
            "\"Say \\\"hi\\\"\" <daughter@family.example>",
            "Ana Q. Daughter <daughter@family.example>",
            "=?UTF-8?Q?Ana_Mar=C3=ADa?= <daughter@family.example>",
            "daughter@family.example (Daughter)",
            "(someone@other.example) Daughter <daughter@family.example>",
            "<daughter@family.example>"
        ).forEach { assertEquals(it, expected, MailAddress.singleMailbox(it)) }
    }

    @Test
    fun rejectsHeadersThatDoNotNameExactlyOneMailbox() {
        listOf(
            "",
            "Daughter",
            "daughter@family.example, other@other.example",
            "other@other.example, daughter@family.example",
            "Other <other@other.example>, Daughter <daughter@family.example>",
            "<other@other.example> <daughter@family.example>",
            "<daughter@family.example> other@other.example",
            "daughter@family.example <other@other.example>",
            "daughter@family.example other@other.example",
            "Family: daughter@family.example, other@other.example;",
            "Family: daughter@family.example;",
            "<daughter@family.example,other@other.example>",
            "<@other.example:daughter@family.example>",
            "\"Daughter\" daughter@family.example",
            "\"daughter\"@family.example",
            "\"Daughter <daughter@family.example>",
            "Daughter <daughter@family.example",
            "Daughter <daughter@family.example>>",
            "Dau\\<ghter <daughter@family.example>",
            "daughter@[192.0.2.1]",
            "daughter@localhost"
        ).forEach { assertNull(it, MailAddress.singleMailbox(it)) }
    }

    @Test
    fun rejectsLineBreaksAndControlCharacters() {
        listOf(
            "daughter@family.example\r\nBcc: other@other.example",
            "daughter@family.example\nBcc: other@other.example",
            "daughter@family.example\rBcc: other@other.example",
            "Daughter <daughter@family.example>\r\nBcc: other@other.example",
            "\"Daughter\r\nBcc: other@other.example\" <daughter@family.example>",
            "daughter@family.example\u0000",
            "daughter@family.example\u2028Bcc: other@other.example"
        ).forEach { assertNull(it, MailAddress.singleMailbox(it)) }
    }
}
