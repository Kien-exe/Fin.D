package com.haitech.find.features.aichat.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.aichat.domain.contract.AiChatRepository
import com.haitech.find.features.aichat.domain.contract.AiReplyPayload
import com.haitech.find.features.aichat.domain.contract.ChatMessage
import javax.inject.Inject

/** Validate tin nhắn trước khi gọi AI: không rỗng, tối đa [MAX_MESSAGE_LENGTH] ký tự. */
class SendChatMessageUseCase
    @Inject
    constructor(
        private val repository: AiChatRepository,
    ) {
        suspend operator fun invoke(
            message: String,
            history: List<ChatMessage>,
        ): FinDResult<AiReplyPayload> {
            val trimmed = message.trim()
            if (trimmed.isEmpty()) {
                return FinDResult.Failure(FinDError.Unknown("Tin nhắn không được để trống"))
            }
            if (trimmed.length > MAX_MESSAGE_LENGTH) {
                return FinDResult.Failure(
                    FinDError.Unknown("Tin nhắn quá dài (tối đa $MAX_MESSAGE_LENGTH ký tự)"),
                )
            }
            return repository.sendMessage(trimmed, history)
        }

        private companion object {
            const val MAX_MESSAGE_LENGTH = 500
        }
    }
