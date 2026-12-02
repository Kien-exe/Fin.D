package com.haitech.find.features.aichat.data.repository

import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.aichat.domain.contract.AiChatRepository
import com.haitech.find.features.aichat.domain.contract.AiReplyPayload
import com.haitech.find.features.aichat.domain.contract.ChatAction
import com.haitech.find.features.aichat.domain.contract.ChatMessage
import com.haitech.find.features.utilities.domain.contract.UtilityCategory
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/**
 * Gọi Cloud Function `chatWithAssistant` (Gemini + rule-based fallback server-side).
 * Map JSON actions → `ChatAction` đã whitelist; action không hợp lệ bị bỏ qua
 * (runCatching) thay vì crash ChatDeepLinkRouter.
 */
@Singleton
class FirebaseAiChatRepositoryImpl
    @Inject
    constructor(
        private val functions: FirebaseFunctions,
    ) : AiChatRepository {
        override suspend fun sendMessage(
            message: String,
            history: List<ChatMessage>,
        ): FinDResult<AiReplyPayload> {
            val historyPayload =
                history.takeLast(HISTORY_LIMIT).map {
                    mapOf("sender" to it.sender.name, "text" to it.text)
                }
            val callResult =
                runCatching {
                    functions
                        .getHttpsCallable(FUNCTION_NAME)
                        .call(mapOf("message" to message, "history" to historyPayload))
                        .await()
                }
            val result =
                callResult.getOrElse { e ->
                    return when (e) {
                        is CancellationException -> throw e
                        is FirebaseFunctionsException ->
                            if (e.code == FirebaseFunctionsException.Code.UNAVAILABLE) {
                                FinDResult.Failure(FinDError.NetworkUnavailable)
                            } else {
                                FinDResult.Failure(
                                    FinDError.Unknown(e.message ?: "Trợ lý AI tạm bận, vui lòng thử lại."),
                                )
                            }
                        else -> FinDResult.Failure(FinDError.NetworkUnavailable)
                    }
                }

            @Suppress("UNCHECKED_CAST")
            val data =
                result.getData() as? Map<String, Any?>
                    ?: return FinDResult.Failure(FinDError.Unknown("Phản hồi từ trợ lý AI không hợp lệ."))

            val text = (data["text"] as? String).orEmpty()

            @Suppress("UNCHECKED_CAST")
            val rawActions = (data["actions"] as? List<Map<String, Any?>>).orEmpty()

            @Suppress("UNCHECKED_CAST")
            val quickReplies = (data["suggestedQuickReplies"] as? List<String>).orEmpty()

            val mappedActions = rawActions.mapNotNull { mapAction(it) }
            return FinDResult.Success(
                AiReplyPayload(
                    text = text,
                    actions = mappedActions,
                    suggestedQuickReplies = quickReplies,
                ),
            )
        }

        /** Whitelist ChatAction — type/category lạ trả null (bỏ qua, không crash). */
        private fun mapAction(raw: Map<String, Any?>): ChatAction? {
            val type = raw["type"] as? String ?: return null
            val label = (raw["label"] as? String)?.takeIf { it.isNotBlank() } ?: return null
            return when (type) {
                "OPEN_UTILITY" -> {
                    val catName = raw["utilityCategory"] as? String ?: return null
                    val category = runCatching { UtilityCategory.valueOf(catName) }.getOrNull() ?: return null
                    ChatAction.OpenUtility(label = label, category = category)
                }
                "OPEN_HISTORY" ->
                    ChatAction.OpenTransactionHistory(
                        label = label,
                        filterCurrentMonth = raw["filterCurrentMonth"] as? Boolean ?: true,
                    )
                "OPEN_TRANSFER" -> ChatAction.OpenTransfer(label = label)
                "OPEN_BRANCH_MAP" -> ChatAction.OpenBranchMap(label = label)
                "OPEN_EKYC" -> ChatAction.OpenEkyc(label = label)
                else -> null
            }
        }

        private companion object {
            const val FUNCTION_NAME = "chatWithAssistant"
            const val HISTORY_LIMIT = 6
        }
    }
