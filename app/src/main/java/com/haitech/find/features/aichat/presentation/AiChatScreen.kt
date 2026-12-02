package com.haitech.find.features.aichat.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.R
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDOfflineBanner
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.component.ToastType
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.aichat.domain.contract.ChatAction
import com.haitech.find.features.aichat.domain.contract.ChatMessage
import com.haitech.find.features.aichat.domain.contract.ChatSender
import com.haitech.find.features.aichat.presentation.component.ChatTypingShimmerBubble
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Màn AI Chatbot Neo-Brutalism (SCREEN 6): header "Trợ lý Fin.D" + badge ONLINE,
 * bubble User (Cobalt) / Assistant (giấy), Deep-link action buttons 2 cột,
 * Quick-Reply chips, typing shimmer và 4-state DoD.
 */
@Composable
fun AiChatScreen(
    onActionClick: (ChatAction) -> Unit,
    viewModel: AiChatViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val finD = LocalFinDColors.current

    LaunchedEffect(uiState.messages.size, uiState.isTyping) {
        val targetIndex = (uiState.messages.size + if (uiState.isTyping) 1 else 0) - 1
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ChatHeader()
            FinDOfflineBanner(isOffline = uiState.isOffline, onRetry = viewModel::retryLastFailedMessage)

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (uiState.messages.isEmpty() && !uiState.isTyping) {
                    ChatEmptyWelcomeState(
                        quickReplies = uiState.quickReplies,
                        onSelectQuickReply = { prompt ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.sendQuickReply(prompt)
                        },
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(uiState.messages, key = { it.id }) { msg ->
                            ChatBubbleItem(
                                message = msg,
                                onActionClick = onActionClick,
                                onRetryClick = { viewModel.retryMessage(msg.id) },
                            )
                        }
                        if (uiState.isTyping) {
                            item(key = "typing_indicator") { ChatTypingShimmerBubble() }
                        }
                    }
                }
            }

            if (uiState.messages.isNotEmpty() && uiState.quickReplies.isNotEmpty() && !uiState.isTyping) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(uiState.quickReplies, key = { it }) { chip ->
                        QuickReplyChip(
                            label = chip,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.sendQuickReply(chip)
                            },
                        )
                    }
                }
            }

            ChatInputBar(
                value = uiState.inputText,
                onValueChange = viewModel::onInputChange,
                onSend = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.sendCurrentInput()
                },
                canSend = uiState.inputText.isNotBlank() && !uiState.isTyping && !uiState.isOffline,
            )
        }

        uiState.errorMessage?.let { message ->
            FinDToastHost(
                toastData = ToastData(message = message, type = ToastType.ERROR),
                onDismiss = viewModel::clearError,
            )
        }
    }
}

@Composable
private fun ChatHeader() {
    val finD = LocalFinDColors.current
    Column(modifier = Modifier.fillMaxWidth().background(finD.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(36.dp)
                        .neoBrutalistSurface(
                            backgroundColor = finD.accentBlue,
                            borderColor = finD.border,
                            shadowColor = finD.shadow,
                            cornerRadius = FinDRadii.IconBox,
                            borderWidth = FinDBrutal.BorderWidth,
                            shadowOffset = FinDBrutal.ShadowOffsetSmall,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = FinDIcons.Robot,
                    contentDescription = null,
                    tint = finD.text,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.chat_assistant_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = finD.text,
                )
                Text(
                    text = stringResource(R.string.chat_assistant_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = finD.textMuted,
                )
            }
            OnlineBadge()
        }
        Box(modifier = Modifier.fillMaxWidth().height(FinDBrutal.BorderWidth).background(finD.border))
    }
}

@Composable
private fun OnlineBadge() {
    val finD = LocalFinDColors.current
    val shape = RoundedCornerShape(FinDRadii.Badge)
    Row(
        modifier =
            Modifier
                .clip(shape)
                .background(finD.accentGreen)
                .border(FinDBrutal.BadgeBorderWidth, finD.border, shape)
                .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(finD.success))
        Text(
            text = "ONLINE",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
    }
}

@Composable
private fun ChatBubbleItem(
    message: ChatMessage,
    onActionClick: (ChatAction) -> Unit,
    onRetryClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    val isUser = message.sender == ChatSender.USER
    val senderLabel = stringResource(if (isUser) R.string.chat_sender_you else R.string.chat_sender_ai)
    val timeText =
        remember(message.timestampMs) {
            SimpleDateFormat("HH:mm", Locale("vi", "VN")).format(Date(message.timestampMs))
        }

    AnimatedVisibility(
        visible = true,
        enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 4 },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        ) {
            Column(
                modifier =
                    Modifier
                        .widthIn(max = 300.dp)
                        .neoBrutalistSurface(
                            backgroundColor = if (isUser) finD.primary else finD.surface,
                            borderColor = finD.border,
                            shadowColor = finD.shadow,
                            cornerRadius = FinDRadii.Card,
                            borderWidth = FinDBrutal.BorderWidth,
                            shadowOffset = FinDBrutal.ShadowOffsetSmall,
                        )
                        .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isUser) finD.onPrimary else finD.text,
                    modifier =
                        Modifier.semantics {
                            contentDescription = "$senderLabel: ${message.text}"
                        },
                )
                Text(
                    text = timeText,
                    style = FinDNumericStyles.MetaNumber,
                    color = if (isUser) finD.onPrimary.copy(alpha = 0.75f) else finD.textMuted,
                )
            }

            if (!isUser && message.actions.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    message.actions.chunked(2).forEachIndexed { rowIndex, rowActions ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowActions.forEachIndexed { colIndex, action ->
                                val isPrimary = ((rowIndex * 2) + colIndex) % 2 == 0
                                FinDButton(
                                    text = "${action.label} →",
                                    onClick = { onActionClick(action) },
                                    colors =
                                        if (isPrimary) {
                                            ButtonDefaults.buttonColors(
                                                containerColor = finD.primary,
                                                contentColor = finD.onPrimary,
                                            )
                                        } else {
                                            ButtonDefaults.buttonColors(
                                                containerColor = finD.surface,
                                                contentColor = finD.text,
                                            )
                                        },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (rowActions.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            if (message.isFailed) {
                TextButton(onClick = onRetryClick) {
                    Text(
                        text = stringResource(R.string.chat_send_failed_retry),
                        color = finD.error,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickReplyChip(
    label: String,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    val shape = RoundedCornerShape(FinDRadii.Button)
    Box(
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(finD.surface)
                .border(FinDBrutal.BorderWidth, finD.border, shape)
                .clickable { onClick() }
                .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = finD.text,
        )
    }
}

@Composable
private fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    canSend: Boolean,
) {
    val finD = LocalFinDColors.current
    val sendDesc = stringResource(R.string.chat_send_desc)
    Column(modifier = Modifier.fillMaxWidth().background(finD.bg)) {
        Box(modifier = Modifier.fillMaxWidth().height(FinDBrutal.BorderWidth).background(finD.border))
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .neoBrutalistSurface(
                            backgroundColor = finD.surface,
                            borderColor = finD.border,
                            shadowColor = finD.shadow,
                            cornerRadius = FinDRadii.Input,
                            borderWidth = FinDBrutal.BorderWidth,
                            shadowOffset = FinDBrutal.ShadowOffsetSmall,
                        )
                        .padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = stringResource(R.string.chat_input_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = finD.textMuted,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = finD.text),
                    cursorBrush = SolidColor(finD.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Box(
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(FinDRadii.Button))
                        .background(if (canSend) finD.primary else finD.surfaceAlt)
                        .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Button))
                        .clickable(enabled = canSend, onClick = onSend)
                        .semantics { contentDescription = sendDesc },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = FinDIcons.Send,
                    contentDescription = null,
                    tint = if (canSend) finD.onPrimary else finD.textMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ChatEmptyWelcomeState(
    quickReplies: List<String>,
    onSelectQuickReply: (String) -> Unit,
) {
    val finD = LocalFinDColors.current
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier =
                Modifier
                    .size(64.dp)
                    .neoBrutalistSurface(
                        backgroundColor = finD.accentBlue,
                        borderColor = finD.border,
                        shadowColor = finD.shadow,
                        cornerRadius = FinDRadii.IconBox,
                        borderWidth = FinDBrutal.BorderWidth,
                        shadowOffset = FinDBrutal.ShadowOffset,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = FinDIcons.Robot,
                contentDescription = stringResource(R.string.chat_avatar_desc),
                tint = finD.text,
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.chat_welcome_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.chat_welcome_message),
            style = MaterialTheme.typography.bodyMedium,
            color = finD.textMuted,
        )
        Spacer(Modifier.height(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            quickReplies.forEach { prompt ->
                FinDButton(
                    text = prompt,
                    onClick = { onSelectQuickReply(prompt) },
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = finD.surface,
                            contentColor = finD.text,
                        ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
