package com.voicetodocs.cos.data.google

import android.util.Base64
import com.voicetodocs.cos.data.MailThread
import com.voicetodocs.cos.testing.fakeHttpClient
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GmailCalendarClientTest {

    private val sent = mutableListOf<String>()

    private val gmail = GmailCalendarClient(
        GoogleHttp(
            tokenProvider = { "test-token" },
            missingNetworkMessage = "offline",
            httpErrorTemplate = "http %s",
            client = fakeHttpClient { _, body ->
                sent += body
                "{}"
            }
        )
    )

    private val thread = MailThread(
        id = "thread-1",
        from = "Ana <ana@example.com>",
        subject = "Lunch",
        snippet = "",
        plainLanguage = "Lunch on Tuesday?",
        messageIdHeader = "<m-1@example.com>",
        toAddress = "ana@example.com"
    )

    @Test
    fun sendReplyMailsTheRecipientAndBodyShownForConfirmation() {
        val body = "Tuesday works.\nSee you then."
        runBlocking { gmail.sendReply("me@example.com", thread, body) }

        val (headers, mailedBody) = decodeSent()
        assertEquals("ana@example.com", GmailCalendarClient.replyRecipient(thread))
        assertTrue(headers.contains("To: ${GmailCalendarClient.replyRecipient(thread)}"))
        assertTrue(headers.contains("From: me@example.com"))
        assertEquals(body, mailedBody)
    }

    @Test
    fun sendReplyKeepsHeaderValuesOnOneLine() {
        val crafted = thread.copy(
            toAddress = "ana@example.com\r\nBcc: other@example.com",
            subject = "Lunch\r\nBcc: other@example.com"
        )
        runBlocking { gmail.sendReply("me@example.com", crafted, "Sounds good.") }

        val (headers, _) = decodeSent()
        assertTrue(headers.none { it.startsWith("Bcc:", ignoreCase = true) })
        assertTrue(headers.contains("To: ${GmailCalendarClient.replyRecipient(crafted)}"))
    }

    private fun decodeSent(): Pair<List<String>, String> {
        val raw = JSONObject(sent.single()).getString("raw")
        val mime = String(Base64.decode(raw, Base64.URL_SAFE), StandardCharsets.UTF_8)
        val (head, body) = mime.split("\r\n\r\n", limit = 2)
        return head.split("\r\n") to body
    }
}
