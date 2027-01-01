package com.voicetodocs.cos.ui.draft

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.voicetodocs.cos.data.MailThread
import com.voicetodocs.cos.ui.theme.CosTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w480dp-h1200dp")
class ConfirmSendDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val pending = PendingReply(
        thread = MailThread(
            id = "thread-1",
            from = "Ana <ana@example.com>",
            subject = "Lunch",
            snippet = "",
            plainLanguage = "Lunch on Tuesday?",
            messageIdHeader = "<m-1@example.com>",
            toAddress = "ana@example.com"
        ),
        recipient = "ana@example.com",
        body = "Tuesday works.\n\nI will bring the photos from the trip. See you at noon."
    )

    @Test
    fun confirmDialogShowsTheRecipientAndFullReplyBeforeSending() {
        var confirmed = false
        composeRule.setContent {
            CosTheme {
                ConfirmSendDialog(pending = pending, onConfirm = { confirmed = true }, onDismiss = {})
            }
        }

        composeRule.onNodeWithText("To: ana@example.com").assertExists()
        composeRule.onNodeWithText(pending.body).assertExists()
        composeRule.onNodeWithText("Yes, send it").performClick()
        assertTrue(confirmed)
    }
}
