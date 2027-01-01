package com.voicetodocs.cos.ui.draft

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.voicetodocs.cos.CosApplication
import com.voicetodocs.cos.data.MailThread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DraftViewModelTest {

    private val viewModel = DraftViewModel(
        ApplicationProvider.getApplicationContext<CosApplication>().container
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
    fun sendMailsTheReplyAndRecipientCapturedWhenSendWasTapped() {
        loadDraft("Tuesday works.")
        viewModel.requestSend()
        viewModel.updateDraft("Something else")

        val pending = viewModel.state.value.pendingSend!!
        assertEquals("ana@example.com", pending.recipient)
        assertEquals("Tuesday works.", pending.body)

        val mailed = mutableListOf<Pair<MailThread, String>>()
        viewModel.send { t, body -> mailed += t to body }
        idle()

        assertEquals(listOf(thread to "Tuesday works."), mailed)
        assertNull(viewModel.state.value.pendingSend)
        assertTrue(viewModel.state.value.sent)
    }

    @Test
    fun sendDoesNothingUntilTheUserHasSeenTheConfirmation() {
        loadDraft("Tuesday works.")
        var calls = 0
        viewModel.send { _, _ -> calls++ }
        viewModel.requestSend()
        viewModel.cancelSend()
        viewModel.send { _, _ -> calls++ }
        idle()
        assertEquals(0, calls)
    }

    @Test
    fun emptyDraftCannotBeConfirmed() {
        loadDraft("")
        viewModel.requestSend()
        assertNull(viewModel.state.value.pendingSend)
    }

    private fun loadDraft(draft: String) {
        viewModel.load { thread to draft }
        idle()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
}
