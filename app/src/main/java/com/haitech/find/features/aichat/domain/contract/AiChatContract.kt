package com.haitech.find.features.aichat.domain.contract

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.utilities.domain.contract.UtilityCategory

enum class ChatSender { USER, ASSISTANT }

/** Actionable Deep Link do AI gợi ý — UI chỉ điều hướng qua sealed type, không parse URL thô. */
sealed interface ChatAction {
    val label: String

    data class OpenUtility(
        override val label: String,
        val category: UtilityCategory,
    ) : ChatAction

    data class OpenTransactionHistory(
        override val label: String,
        val filterCurrentMonth: Boolean = true,
    ) : ChatAction

    data class OpenTransfer(
        override val label: String,
    ) : ChatAction

    data class OpenBranchMap(
        override val label: String,
    ) : ChatAction

    data class OpenEkyc(
        override val label: String,
    ) : ChatAction
}

data class ChatMessage(
    val id: String,
    val sender: ChatSender,
    val text: String,
    val timestampMs: Long,
    val actions: List<ChatAction> = emptyList(),
    val isFailed: Boolean = false,
)

data class AiReplyPayload(
    val text: String,
    val actions: List<ChatAction> = emptyList(),
    val suggestedQuickReplies: List<String> = emptyList(),
)

interface AiChatRepository {
    suspend fun sendMessage(
        message: String,
        history: List<ChatMessage>,
    ): FinDResult<AiReplyPayload>
}
