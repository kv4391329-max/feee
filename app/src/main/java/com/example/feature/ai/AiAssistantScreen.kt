package com.example.feature.ai

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ai.AiChatMessage
import com.example.core.ai.AiContextSnapshot
import com.example.core.ai.AiGenerationState
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalAppLanguage
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.tr
import com.example.core.model.AiProviderMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun AiAssistantScreen(
    provider: AiProviderMode,
    geminiApiKey: String,
    geminiModel: String,
    openAiApiKey: String,
    openAiModel: String,
    contextSnapshot: AiContextSnapshot,
    messages: List<AiChatMessage>,
    generationState: AiGenerationState,
    onSendPrompt: (String) -> Unit,
    onSelectProvider: (AiProviderMode) -> Unit,
    onSaveGeminiConfig: (apiKey: String, model: String) -> Unit,
    onSaveOpenAiConfig: (apiKey: String, model: String) -> Unit,
    onClearChat: () -> Unit,
    onCreateReminderFromText: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val lang = LocalAppLanguage.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var showContextPreview by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val quickPrompts = remember(lang) {
        if (lang == "en") {
            listOf(
                "Review my current goals and what to do today",
                "Analyze my finances and expenses for this month",
                "Which reminders and projects are urgent right now?",
                "How can I improve my focus and reach my target faster?"
            )
        } else {
            listOf(
                "Разбери мои текущие цели и что делать сегодня",
                "Проанализируй мои финансы и расходы за месяц",
                "Какие напоминания и проекты сейчас горят?",
                "Как улучшить фокус и дойти до цели быстрее?"
            )
        }
    }

    LaunchedEffect(messages.size, generationState) {
        val targetIndex = (messages.size + if (generationState is AiGenerationState.Streaming) 1 else 0)
            .coerceAtLeast(0)
        if (targetIndex > 0) {
            runCatching { listState.animateScrollToItem(targetIndex) }
        }
    }

    val isStreaming = generationState is AiGenerationState.Streaming

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 780.dp
        val maxBubbleWidth = if (isWide) 640.dp else (maxWidth * 0.84f).coerceAtLeast(240.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header + actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = tr("ИИ-помощник", "AI Assistant"),
                    subtitle = tr("Знает ваши цели, финансы, фокус и задачи", "Knows your goals, finances, focus, and tasks"),
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onClearChat,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ai_clear_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = tr("Очистить чат", "Clear chat"),
                            tint = tokens.textSecondary
                        )
                    }
                    IconButton(
                        onClick = { showSettingsDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ai_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = tr("Настройки ИИ", "AI Settings"),
                            tint = tokens.accent
                        )
                    }
                }
            }

            // Provider Switcher + Live Context Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassChip(
                    label = if (geminiApiKey.isBlank()) tr("Gemini (нужен ключ)", "Gemini (key needed)") else "Gemini",
                    selected = provider == AiProviderMode.GEMINI,
                    onClick = {
                        onSelectProvider(AiProviderMode.GEMINI)
                        if (geminiApiKey.isBlank()) showSettingsDialog = true
                    },
                    modifier = Modifier.testTag("ai_provider_gemini")
                )
                GlassChip(
                    label = if (openAiApiKey.isBlank()) tr("ChatGPT (нужен ключ)", "ChatGPT (key needed)") else "ChatGPT",
                    selected = provider == AiProviderMode.CHATGPT,
                    onClick = {
                        onSelectProvider(AiProviderMode.CHATGPT)
                        if (openAiApiKey.isBlank()) showSettingsDialog = true
                    },
                    modifier = Modifier.testTag("ai_provider_chatgpt")
                )
                Spacer(modifier = Modifier.weight(1f))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = tokens.cardSurface,
                    border = BorderStroke(1.dp, tokens.cardBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { showContextPreview = !showContextPreview }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = tr("Контекст", "Context"),
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.accent
                        )
                        Icon(
                            imageVector = if (showContextPreview) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Показать данные контекста",
                            tint = tokens.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showContextPreview) {
                GlassCard(
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Актуальная сводка передаётся ассистенту локально при запросе:",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.accent
                        )
                        Text(
                            text = "Проектов: ${contextSnapshot.activeProjectsCount} · Напоминаний: ${contextSnapshot.pendingRemindersCount} · Фокус: ${contextSnapshot.focusMinutesToday}/${contextSnapshot.focusGoalMinutes} мин · Баланс: ${"%.0f".format(contextSnapshot.rubBalance)} ₽",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = contextSnapshot.promptContext.lineSequence().take(8).joinToString("\n"),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary,
                            maxLines = 8,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (generationState is AiGenerationState.Error) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.danger.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, tokens.danger.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = generationState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.danger,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            // Conversation List
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                if (messages.isEmpty() && !isStreaming) {
                    item(key = "ai_welcome") {
                        GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(tokens.accent.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = tokens.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = "Персональный стратег",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.textPrimary
                                    )
                                }
                                Text(
                                    text = "Спросите про бюджет, приоритеты по проектам, прогресс в фокусе или попросите составить план действий на сегодня — ассистент уже видит все ваши актуальные записи.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    AiMessageBubble(
                        message = msg,
                        maxBubbleWidth = maxBubbleWidth,
                        onCopy = {
                            clipboard.setText(AnnotatedString(msg.text))
                            onShowMessage("Текст скопирован")
                        },
                        onSaveAsReminder = {
                            val line = msg.text.lineSequence()
                                .map { it.trim().trimStart('-', '*', '•', '1', '2', '3', '.', ' ') }
                                .firstOrNull { it.length >= 4 }
                                ?.take(120)
                                ?: msg.text.take(120)
                            onCreateReminderFromText(line)
                            onShowMessage("Добавлено в «Напоминания»")
                        }
                    )
                }

                if (generationState is AiGenerationState.Streaming) {
                    item(key = "ai_streaming") {
                        AiStreamingBubble(
                            providerLabel = provider.label,
                            partialText = generationState.partialText,
                            maxBubbleWidth = maxBubbleWidth
                        )
                    }
                }
            }

            // Quick prompts
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickPrompts) { qp ->
                    GlassChip(
                        label = qp,
                        selected = false,
                        onClick = {
                            if (!isStreaming) onSendPrompt(qp)
                        }
                    )
                }
            }

            // Input Composer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text(tr("Спросить про цели, финансы, план...", "Ask about goals, finances, plan...")) },
                    maxLines = 4,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_prompt_input")
                )
                Surface(
                    shape = CircleShape,
                    color = if (inputText.isNotBlank() && !isStreaming) tokens.accent else tokens.cardSurfaceElevated,
                    border = BorderStroke(1.dp, tokens.cardBorder),
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .clickable(enabled = inputText.isNotBlank() && !isStreaming) {
                            val trimmed = inputText.trim()
                            if (trimmed.isNotEmpty()) {
                                inputText = ""
                                onSendPrompt(trimmed)
                            }
                        }
                        .testTag("ai_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = tr("Отправить запрос", "Send prompt"),
                            tint = if (inputText.isNotBlank() && !isStreaming) Color(0xFF0A0B10) else tokens.textMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    if (showSettingsDialog) {
        var geminiKeyDraft by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
        var geminiModelDraft by remember(geminiModel) {
            mutableStateOf(if (geminiModel == "gemini-3.5-flash-lite") "gemini-2.5-flash" else geminiModel)
        }
        var openAiKeyDraft by remember(openAiApiKey) { mutableStateOf(openAiApiKey) }
        var openAiModelDraft by remember(openAiModel) { mutableStateOf(openAiModel) }
        val geminiModels = listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.0-flash")
        val openAiModels = listOf("gpt-4o-mini", "gpt-4o", "o4-mini")

        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text(tr("Подключение ИИ", "AI Connection")) },
            text = {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = tr(
                            "Укажите API-ключ для Gemini (Google AI Studio) или ChatGPT (OpenAI). Пока оба ключа пусты, раздел ИИ скрыт.",
                            "Provide an API key for Gemini (Google AI Studio) or ChatGPT (OpenAI). When both keys are empty, AI Assistant is hidden."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip(
                            label = "Gemini",
                            selected = provider == AiProviderMode.GEMINI,
                            onClick = { onSelectProvider(AiProviderMode.GEMINI) }
                        )
                        GlassChip(
                            label = "ChatGPT",
                            selected = provider == AiProviderMode.CHATGPT,
                            onClick = { onSelectProvider(AiProviderMode.CHATGPT) }
                        )
                    }
                    OutlinedTextField(
                        value = geminiKeyDraft,
                        onValueChange = { geminiKeyDraft = it },
                        label = { Text("Gemini API Key (AIza...)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_dialog_gemini_key_input")
                    )
                    Text(tr("Модель Gemini", "Gemini Model"), style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(geminiModels) { m ->
                            GlassChip(
                                label = m,
                                selected = geminiModelDraft == m,
                                onClick = { geminiModelDraft = m }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = openAiKeyDraft,
                        onValueChange = { openAiKeyDraft = it },
                        label = { Text("OpenAI API Key (sk-...)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_dialog_openai_key_input")
                    )
                    Text(tr("Модель ChatGPT", "ChatGPT Model"), style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(openAiModels) { m ->
                            GlassChip(
                                label = m,
                                selected = openAiModelDraft == m,
                                onClick = { openAiModelDraft = m }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveGeminiConfig(geminiKeyDraft.trim(), geminiModelDraft.trim())
                        onSaveOpenAiConfig(openAiKeyDraft.trim(), openAiModelDraft.trim())
                        showSettingsDialog = false
                        onShowMessage(tr(lang, "Настройки ИИ сохранены", "AI settings saved"))
                    }
                ) { Text(tr("Сохранить", "Save")) }
            },
            dismissButton = {
                TextButton(onClick = { showSettingsDialog = false }) { Text(tr("Закрыть", "Close")) }
            }
        )
    }
}

@Composable
private fun AiMessageBubble(
    message: AiChatMessage,
    maxBubbleWidth: androidx.compose.ui.unit.Dp,
    onCopy: () -> Unit,
    onSaveAsReminder: () -> Unit
) {
    val tokens = LocalMcTheme.current
    val timeText = remember(message.timestampMillis) {
        Instant.ofEpochMilli(message.timestampMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(DateTimeFormatter.ofPattern("HH:mm"))
    }

    val bubbleShape = if (message.isUser) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
    } else {
        RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(if (message.isUser) "ai_user_bubble_${message.id}" else "ai_assistant_bubble_${message.id}"),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!message.isUser) {
            Surface(
                shape = CircleShape,
                color = tokens.accent.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.48f)),
                modifier = Modifier
                    .padding(top = 2.dp, end = 8.dp)
                    .size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = message.providerLabel,
                        tint = tokens.accent,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        Surface(
            shape = bubbleShape,
            color = if (message.isUser) tokens.accent.copy(alpha = 0.22f) else tokens.cardSurfaceElevated,
            border = BorderStroke(
                1.dp,
                if (message.isUser) tokens.accent.copy(alpha = 0.50f) else tokens.cardBorder
            ),
            shadowElevation = if (tokens.atmosphere.cardShadowIntensity > 0.05f) 4.dp else 0.dp,
            modifier = Modifier.widthIn(min = 120.dp, max = maxBubbleWidth)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (message.isUser) "Вы" else message.providerLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (message.isUser) tokens.accent else tokens.textSecondary
                    )
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                        color = tokens.textMuted
                    )
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textPrimary
                )

                if (!message.isUser) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tokens.cardSurface,
                            border = BorderStroke(1.dp, tokens.cardBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onCopy)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Копировать",
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text("Копия", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tokens.accent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onSaveAsReminder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddTask,
                                    contentDescription = "Создать напоминание",
                                    tint = tokens.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text("В напоминания", style = MaterialTheme.typography.labelSmall, color = tokens.accent)
                            }
                        }
                    }
                }
            }
        }

        if (message.isUser) {
            Surface(
                shape = CircleShape,
                color = tokens.accent.copy(alpha = 0.24f),
                border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.52f)),
                modifier = Modifier
                    .padding(top = 2.dp, start = 8.dp)
                    .size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "Вы",
                        tint = tokens.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiStreamingBubble(
    providerLabel: String,
    partialText: String,
    maxBubbleWidth: androidx.compose.ui.unit.Dp
) {
    val tokens = LocalMcTheme.current
    val bubbleShape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = CircleShape,
            color = tokens.accent.copy(alpha = 0.18f),
            border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.48f)),
            modifier = Modifier
                .padding(top = 2.dp, end = 8.dp)
                .size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = providerLabel,
                    tint = tokens.accent,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        Surface(
            shape = bubbleShape,
            color = tokens.cardSurfaceElevated,
            border = BorderStroke(1.dp, tokens.cardBorder),
            modifier = Modifier.widthIn(min = 160.dp, max = maxBubbleWidth)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = tokens.accent
                    )
                    Text(
                        text = "$providerLabel печатает...",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.accent
                    )
                }
                if (partialText.isNotEmpty()) {
                    Text(
                        text = partialText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textPrimary
                    )
                }
            }
        }
    }
}
