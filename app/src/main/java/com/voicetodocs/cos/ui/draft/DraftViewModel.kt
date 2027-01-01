package com.voicetodocs.cos.ui.draft

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.voicetodocs.cos.AppContainer
import com.voicetodocs.cos.data.CosException
import com.voicetodocs.cos.data.MailThread
import com.voicetodocs.cos.data.google.GmailCalendarClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the confirm dialog shows; exactly this is sent when the user says yes. */
data class PendingReply(
    val thread: MailThread,
    val recipient: String,
    val body: String
)

data class DraftUiState(
    val loading: Boolean = true,
    val sending: Boolean = false,
    val thread: MailThread? = null,
    val draft: String = "",
    val pendingSend: PendingReply? = null,
    val error: String? = null,
    val sent: Boolean = false
)

class DraftViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(DraftUiState())
    val state: StateFlow<DraftUiState> = _state

    fun load(block: suspend () -> Pair<MailThread, String>) {
        viewModelScope.launch {
            _state.update {
                it.copy(loading = true, error = null, sent = false, draft = "", pendingSend = null)
            }
            try {
                val (thread, draft) = block()
                _state.update { it.copy(loading = false, thread = thread, draft = draft) }
            } catch (e: CosException) {
                _state.update { it.copy(loading = false, error = e.userMessage) }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: e.toString()) }
            }
        }
    }

    fun updateDraft(text: String) {
        _state.update { it.copy(draft = text) }
    }

    fun requestSend() {
        _state.update { s ->
            val thread = s.thread
            if (thread == null || s.draft.isBlank() || s.sending || s.loading) {
                s
            } else {
                s.copy(
                    pendingSend = PendingReply(
                        thread = thread,
                        recipient = GmailCalendarClient.replyRecipient(thread),
                        body = s.draft
                    )
                )
            }
        }
    }

    fun cancelSend() {
        _state.update { it.copy(pendingSend = null) }
    }

    fun send(block: suspend (MailThread, String) -> Unit) {
        val pending = _state.value.pendingSend ?: return
        _state.update { it.copy(pendingSend = null, sending = true, error = null) }
        viewModelScope.launch {
            try {
                block(pending.thread, pending.body)
                _state.update { it.copy(sending = false, sent = true) }
            } catch (e: CosException) {
                _state.update { it.copy(sending = false, error = e.userMessage) }
            } catch (e: Exception) {
                _state.update { it.copy(sending = false, error = e.message ?: e.toString()) }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = DraftViewModel(container) as T
        }
    }
}
