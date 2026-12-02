package com.haitech.find.features.aichat.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.toUiMessage
import com.haitech.find.features.aichat.domain.contract.AiReplyPayload
import com.haitech.find.features.aichat.domain.contract.ChatMessage
import com.haitech.find.features.aichat.domain.contract.ChatSender
import com.haitech.find.features.aichat.domain.usecase.SendChatMessageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** State màn AI Chat: lịch sử tin nhắn + input + typing + quick replies + offline. */
data class AiChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val inputText: String = "",
    val isTyping: Boolean = false,
    val isOffline: Boolean = false,
    val quickReplies: List<String> = DEFAULT_QUICK_REPLIES,
    val errorMessage: String? = null,
)

private val DEFAULT_QUICK_REPLIES =
    listOf(
        "Nạp điện thoại 100k",
        "Thanh toán hóa đơn điện tháng này",
        "Xem lịch sử giao dịch tháng này",
        "Tìm chi nhánh gần nhất",
    )

/**
 * Quản lý hội thoại AI Chatbot: chống double-send khi `isTyping`,
 * đánh dấu `isFailed` + retry cho tin nhắn lỗi mạng.
 */
@HiltViewModel
class AiChatViewModel
    @Inject
    constructor(
        private val sendChatMessageUseCase: SendChatMessageUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(AiChatUiState())
        val uiState: StateFlow<AiChatUiState> = _uiState.asStateFlow()

        fun onInputChange(value: String) {
            _uiState.update { it.copy(inputText = value) }
        }

        /** Gửi nội dung đang nhập — bỏ qua khi đang typing hoặc input rỗng. */
        fun sendCurrentInput() {
            val text = _uiState.value.inputText.trim()
            if (text.isEmpty()) return
            _uiState.update { it.copy(inputText = "") }
            dispatch(text)
        }

        /** Gửi nhanh từ Quick-Reply Chip — đi cùng pipeline với tin nhắn thường. */
        fun sendQuickReply(prompt: String) {
            dispatch(prompt)
        }

        /** Retry 1 tin nhắn user bị lỗi — không append trùng, chỉ gửi lại text cũ. */
        fun retryMessage(messageId: String) {
            val failed = _uiState.value.messages.firstOrNull { it.id == messageId } ?: return
            if (failed.sender != ChatSender.USER || !failed.isFailed) return
            dispatch(failed.text, existingUserMessageId = messageId)
        }

        /** Nút "Thử lại" trên OfflineBanner — retry tin nhắn user lỗi gần nhất. */
        fun retryLastFailedMessage() {
            val lastFailed =
                _uiState.value.messages.lastOrNull { it.sender == ChatSender.USER && it.isFailed }
                    ?: return
            retryMessage(lastFailed.id)
        }

        fun clearError() {
            _uiState.update { it.copy(errorMessage = null) }
        }

        private fun dispatch(
            text: String,
            existingUserMessageId: String? = null,
        ) {
            val state = _uiState.value
            if (state.isTyping) return

            val userMessage =
                if (existingUserMessageId != null) {
                    state.messages.firstOrNull { it.id == existingUserMessageId }
                        ?: ChatMessage(
                            id = existingUserMessageId,
                            sender = ChatSender.USER,
                            text = text,
                            timestampMs = System.currentTimeMillis(),
                        )
                } else {
                    ChatMessage(
                        id = UUID.randomUUID().toString(),
                        sender = ChatSender.USER,
                        text = text,
                        timestampMs = System.currentTimeMillis(),
                    )
                }

            _uiState.update { current ->
                val updatedMessages =
                    if (existingUserMessageId != null) {
                        current.messages.map {
                            if (it.id == existingUserMessageId) it.copy(isFailed = false) else it
                        }
                    } else {
                        current.messages + userMessage
                    }
                current.copy(messages = updatedMessages, isTyping = true, errorMessage = null)
            }

            viewModelScope.launch {
                when (val result = sendChatMessageUseCase(text, _uiState.value.messages)) {
                    is FinDResult.Success ->
                        _uiState.update {
                            it.copy(
                                isTyping = false,
                                messages = it.messages + assistantMessage(result.data),
                                quickReplies =
                                    result.data.suggestedQuickReplies.ifEmpty { it.quickReplies },
                                isOffline = false,
                            )
                        }
                    is FinDResult.Failure ->
                        _uiState.update {
                            it.copy(
                                isTyping = false,
                                isOffline = result.error is FinDError.NetworkUnavailable,
                                errorMessage = result.error.toUiMessage(),
                                messages =
                                    it.messages.map { msg ->
                                        if (msg.id == userMessage.id) msg.copy(isFailed = true) else msg
                                    },
                            )
                        }
                }
            }
        }

        private fun assistantMessage(payload: AiReplyPayload): ChatMessage =
            ChatMessage(
                id = UUID.randomUUID().toString(),
                sender = ChatSender.ASSISTANT,
                text = payload.text,
                timestampMs = System.currentTimeMillis(),
                actions = payload.actions,
            )
    }
