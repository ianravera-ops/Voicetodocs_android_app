package com.voicetodocs.cos.ui.draft

import android.app.Activity
import android.content.Context
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.voicetodocs.cos.AppContainer
import com.voicetodocs.cos.R
import com.voicetodocs.cos.data.AppLanguage
import com.voicetodocs.cos.data.CosPreferences
import com.voicetodocs.cos.data.SignedInUser
import com.voicetodocs.cos.data.auth.GoogleAuthManager
import com.voicetodocs.cos.data.gemini.GeminiService
import com.voicetodocs.cos.data.google.GmailCalendarClient
import com.voicetodocs.cos.data.google.GoogleHttp
import com.voicetodocs.cos.ui.CosSession
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Base64
import kotlin.coroutines.resume

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DraftEmailScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val posts = mutableListOf<String>()

    @Test
    fun confirmDialogNamesTheAddressThatReceivesTheReply() {
        confirmAndSend(AppLanguage.ENGLISH)
    }

    @Test
    @Config(qualifiers = "es")
    fun spanishConfirmDialogNamesTheAddressThatReceivesTheReply() {
        confirmAndSend(AppLanguage.SPANISH)
    }

    @Test
    fun senderWithoutOneClearAddressCannotBeRepliedTo() {
        showReply("daughter@family.example, other@other.example", AppLanguage.ENGLISH)
        composeRule.onNodeWithText(context.getString(R.string.draft_no_recipient)).assertExists()
        sendButton().assertIsNotEnabled()
    }

    private fun confirmAndSend(language: AppLanguage) {
        showReply("\"Daughter <someone@other.example>\" <daughter@family.example>", language)
        sendButton().performClick()
        composeRule.onNodeWithText(
            context.getString(R.string.draft_confirm_body, "daughter@family.example")
        ).assertExists()

        composeRule.onNodeWithText(context.getString(R.string.draft_send_yes)).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { posts.isNotEmpty() }
        val raw = Json.parseToJsonElement(posts.single()).jsonObject.getValue("raw").jsonPrimitive.content
        val headers = String(Base64.getUrlDecoder().decode(raw), Charsets.UTF_8)
            .substringBefore("\r\n\r\n")
            .split("\r\n")
            .filter { it.startsWith("To:") || it.startsWith("Cc:") || it.startsWith("Bcc:") }
        assertEquals(listOf("To: daughter@family.example"), headers)
    }

    private fun sendButton() =
        composeRule.onNode(hasText(context.getString(R.string.draft_send)) and hasClickAction())
            .performScrollTo()

    private fun showReply(from: String, language: AppLanguage) {
        val thread = buildJsonObject {
            put("snippet", "Are we still on for lunch?")
            putJsonArray("messages") {
                add(buildJsonObject {
                    putJsonObject("payload") {
                        put("mimeType", "text/plain")
                        putJsonArray("headers") {
                            add(buildJsonObject { put("name", "From"); put("value", from) })
                            add(buildJsonObject { put("name", "Subject"); put("value", "Saturday lunch") })
                        }
                    }
                })
            }
        }
        val http = mockk<GoogleHttp>()
        coEvery { http.get(any()) } returns thread
        coEvery { http.post(any(), any()) } coAnswers {
            if (firstArg<String>().endsWith("/messages/send")) posts += secondArg<String>()
            JsonObject(emptyMap())
        }
        val prefs = mockk<CosPreferences>()
        coEvery { prefs.language() } returns language
        coEvery { prefs.user() } returns SignedInUser("owner@example.com", "Owner")
        val gemini = mockk<GeminiService>()
        coEvery { gemini.suggestReply(any(), any()) } returns "See you then."
        val auth = mockk<GoogleAuthManager>()
        coEvery { auth.tokenOrAuthorize(any()) } returns "placeholder-token"
        val container = mockk<AppContainer>()
        every { container.gmailCalendar } returns GmailCalendarClient(http)
        every { container.prefs } returns prefs
        every { container.gemini } returns gemini
        every { container.auth } returns auth

        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val session = CosSession(container, activity) { _, continuation -> continuation.resume(Unit) }
        composeRule.setContent {
            DraftEmailScreen(
                threadId = "thread-1",
                viewModel = DraftViewModel(container),
                session = session,
                onBack = {}
            )
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("See you then.").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
