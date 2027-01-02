package com.voicetodocs.cos.data.google

import com.voicetodocs.cos.data.MailThread
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class GmailCalendarClientTest {

    private val posts = mutableListOf<String>()

    @Test
    fun replyGoesToTheSingleSenderAddress() {
        listOf(
            "daughter@family.example",
            "Daughter <daughter@family.example>",
            "\"Daughter <someone@other.example>\" <daughter@family.example>"
        ).forEach { from ->
            val thread = fetch(from = from)
            assertEquals(from, thread.from)
            assertEquals("daughter@family.example", thread.toAddress)
            assertEquals(listOf("To: daughter@family.example"), recipientHeaders(send(thread)))
        }
    }

    @Test
    fun ambiguousSenderIsListedButNeverReplied() {
        val from = "daughter@family.example, other@other.example"
        val inbox = runBlocking { GmailCalendarClient(gmail(from = from)).importantThreads() }
        assertEquals(listOf(from), inbox.map { it.from })
        assertEquals("", inbox.single().toAddress)

        listOf(
            from,
            "Other <other@other.example>, Daughter <daughter@family.example>",
            "daughter@family.example\r\nBcc: other@other.example"
        ).forEach { assertEquals(it, null, send(fetch(from = it))) }
    }

    @Test
    fun lineBreaksInRepliedHeadersBlockTheSend() {
        listOf(
            fetch(subject = "Hello\r\nBcc: other@other.example"),
            fetch(subject = "Re: Hello\nBcc: other@other.example"),
            fetch(messageId = "<msg-1@family.example>\r\nBcc: other@other.example")
        ).forEach { assertEquals(null, send(it)) }
    }

    private fun fetch(
        from: String = "Daughter <daughter@family.example>",
        subject: String = "Saturday lunch",
        messageId: String = "<msg-1@family.example>"
    ) = checkNotNull(runBlocking {
        GmailCalendarClient(gmail(from, subject, messageId)).fetchThread("thread-1")
    })

    /** Returns the raw RFC 822 message posted to Gmail, or null when nothing was sent. */
    private fun send(thread: MailThread): String? {
        posts.clear()
        runCatching {
            runBlocking { GmailCalendarClient(gmail()).sendReply("owner@example.com", thread, "See you then.") }
        }
        assertTrue(posts.size <= 1)
        return posts.firstOrNull()?.let { body ->
            val raw = Json.parseToJsonElement(body).jsonObject.getValue("raw").jsonPrimitive.content
            String(Base64.getUrlDecoder().decode(raw), Charsets.UTF_8)
        }
    }

    private fun recipientHeaders(rfc822: String?): List<String> =
        checkNotNull(rfc822).substringBefore("\r\n\r\n").split(Regex("\r\n|\r|\n")).filter { line ->
            listOf("To:", "Cc:", "Bcc:").any { line.startsWith(it, ignoreCase = true) }
        }

    private fun gmail(
        from: String = "Daughter <daughter@family.example>",
        subject: String = "Saturday lunch",
        messageId: String = "<msg-1@family.example>"
    ): GoogleHttp {
        val thread = buildJsonObject {
            put("id", "thread-1")
            put("snippet", "Are we still on for lunch?")
            putJsonArray("messages") {
                add(buildJsonObject {
                    putJsonObject("payload") {
                        put("mimeType", "text/plain")
                        putJsonArray("headers") {
                            mapOf("From" to from, "Subject" to subject, "Message-ID" to messageId)
                                .forEach { (name, value) ->
                                    add(buildJsonObject { put("name", name); put("value", value) })
                                }
                        }
                    }
                })
            }
        }
        val list = buildJsonObject { putJsonArray("threads") { add(buildJsonObject { put("id", "thread-1") }) } }
        val http = mockk<GoogleHttp>()
        coEvery { http.get(any()) } coAnswers { if (firstArg<String>().contains("/threads/")) thread else list }
        coEvery { http.post(any(), any()) } coAnswers {
            if (firstArg<String>().endsWith("/messages/send")) posts += secondArg<String>()
            JsonObject(emptyMap())
        }
        return http
    }
}
