package com.example.feature.home

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import com.example.core.designsystem.FocusProgressRing
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.LocalAppLanguage
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.tr
import com.example.core.model.FocusSettings
import com.example.core.model.UserProfile
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.IdeaEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ReminderEntity
import com.example.data.repository.DailyThoughtsProvider
import com.example.data.repository.FocusProgressStats
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class QuickHubTile(
    val route: String,
    val title: String,
    val liveStatus: String,
    val icon: ImageVector
)

@Composable
fun HomeScreen(
    profile: UserProfile,
    focusSettings: FocusSettings,
    focusStats: FocusProgressStats,
    projects: List<ProjectEntity>,
    reminders: List<ReminderEntity>,
    transactions: List<FinanceTransactionEntity>,
    ideas: List<IdeaEntity> = emptyList(),
    hideBalance: Boolean,
    hasAiApiKey: Boolean,
    telegramBotConfigured: Boolean,
    telegramChannelDisplay: String,
    isWideScreen: Boolean,
    onEnterFocus: () -> Unit,
    onNavigate: (String) -> Unit,
    onToggleReminderDone: (ReminderEntity) -> Unit,
    onToggleHideBalance: () -> Unit,
    onPublishMindTelegram: (
        description: String,
        eventEpochDay: Long,
        location: String,
        mediaUris: List<Uri>,
        sendToTelegram: Boolean,
        onComplete: (Result<String>) -> Unit
    ) -> Unit,
    daysRemainingText: (Long?) -> String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val lang = LocalAppLanguage.current
    val locale = remember(lang) { if (lang == "en") Locale.ENGLISH else Locale("ru") }
    val scope = rememberCoroutineScope()
    val nowTime = remember { LocalTime.now() }
    val today = remember { LocalDate.now() }
    val todayEpoch = today.toEpochDay()

    val greeting = remember(nowTime.hour, lang) {
        if (lang == "en") {
            when (nowTime.hour) {
                in 5..11 -> "Good morning"
                in 12..17 -> "Good afternoon"
                in 18..22 -> "Good evening"
                else -> "Good night"
            }
        } else {
            DailyThoughtsProvider.greetingForHour(nowTime.hour)
        }
    }

    val todayMinutes = (focusStats.todaySeconds / 60L).toInt()
    val goalMinutes = focusSettings.dailyGoalMinutes.coerceAtLeast(1)
    val goalProgress = (todayMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)

    val activeProjects = remember(projects) { projects.filter { !it.isArchived } }
    val upcomingDeadlines = remember(activeProjects) {
        activeProjects.filter { it.targetEpochDay != null }
            .sortedBy { it.targetEpochDay }
            .take(3)
    }

    val latestEvent = remember(ideas) {
        ideas.maxWithOrNull(
            compareBy<IdeaEntity> { maxOf(it.updatedAtMillis, it.createdAtMillis) }
                .thenBy { it.eventEpochDay ?: Long.MIN_VALUE }
        )
    }

    var showMindTelegramDialog by remember { mutableStateOf(false) }
    val completingReminderIds = remember { mutableStateListOf<Long>() }
    val activeRemindersSorted = remember(reminders) {
        reminders.filter { !it.isDone }
            .sortedWith(
                compareByDescending<ReminderEntity> { it.priority }
                    .thenBy { it.dueEpochDay ?: Long.MAX_VALUE }
                    .thenByDescending { it.createdAtMillis }
            )
    }
    val visiblePendingReminders = remember(reminders, completingReminderIds.toList()) {
        reminders.filter { r ->
            (!r.isDone) || (r.id in completingReminderIds)
        }.sortedWith(
            compareByDescending<ReminderEntity> { it.priority }
                .thenBy { it.dueEpochDay ?: Long.MAX_VALUE }
                .thenByDescending { it.createdAtMillis }
        ).take(4)
    }

    val rubBalance = remember(transactions) {
        transactions.filter { it.currency == "RUB" }.sumOf { if (it.isIncome) it.amount else -it.amount }
    }
    val usdBalance = remember(transactions) {
        transactions.filter { it.currency == "USD" }.sumOf { if (it.isIncome) it.amount else -it.amount }
    }

    val quickTiles = remember(activeProjects.size, focusStats.currentStreakDays, lang) {
        listOf(
            QuickHubTile(
                route = "projects",
                title = tr(lang, "Проекты", "Projects"),
                liveStatus = tr(lang, "${activeProjects.size} активных", "${activeProjects.size} active"),
                icon = McIcons.Projects
            ),
            QuickHubTile(
                route = "progress",
                title = tr(lang, "Прогресс", "Progress"),
                liveStatus = tr(lang, "Серия ${focusStats.currentStreakDays} дн.", "Streak ${focusStats.currentStreakDays}d"),
                icon = McIcons.Progress
            )
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wideLayout = isWideScreen || maxWidth >= 780.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Greeting & Large Date/Weekday
            item(key = "greeting") {
                val weekday = remember(today, locale) {
                    today.format(DateTimeFormatter.ofPattern("EEEE", locale))
                        .replaceFirstChar { it.uppercase() }
                }
                val dateNum = remember(today, locale) {
                    today.format(DateTimeFormatter.ofPattern("d MMMM", locale))
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = tokens.accent.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = weekday,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = tokens.accent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = dateNum,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = tokens.textSecondary
                            )
                        }
                    }

                    val greetingText = if (profile.name.isBlank()) greeting else "$greeting, ${profile.name}"
                    Text(
                        text = greetingText,
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary,
                        modifier = Modifier.testTag("home_greeting_text")
                    )
                }
            }

            // 2. Focus Hero Card + Mind Telegram button (+ Progress on wide DeX)
            item(key = "hero_focus") {
                if (wideLayout) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1.3f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FocusHeroCard(
                                todayMinutes = todayMinutes,
                                goalMinutes = goalMinutes,
                                goalProgress = goalProgress,
                                onEnterFocus = onEnterFocus,
                                modifier = Modifier.fillMaxWidth()
                            )
                            MindTelegramButton(
                                channel = telegramChannelDisplay.ifBlank { profile.telegramChannel },
                                botConfigured = telegramBotConfigured,
                                onClick = { showMindTelegramDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        HomeProgressCard(
                            todayMinutes = todayMinutes,
                            goalMinutes = goalMinutes,
                            focusStats = focusStats,
                            onOpenProgress = { onNavigate("progress") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FocusHeroCard(
                            todayMinutes = todayMinutes,
                            goalMinutes = goalMinutes,
                            goalProgress = goalProgress,
                            onEnterFocus = onEnterFocus,
                            modifier = Modifier.fillMaxWidth()
                        )
                        MindTelegramButton(
                            channel = telegramChannelDisplay.ifBlank { profile.telegramChannel },
                            botConfigured = telegramBotConfigured,
                            onClick = { showMindTelegramDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 3. Finance Balance & Last Event Card (hide Last Event when empty)
            item(key = "home_finance_and_last_event") {
                if (latestEvent == null) {
                    HomeFinanceCard(
                        rubBalance = rubBalance,
                        usdBalance = usdBalance,
                        hideBalance = hideBalance,
                        onOpenFinance = { onNavigate("finance") },
                        onToggleHideBalance = onToggleHideBalance,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (wideLayout) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        HomeFinanceCard(
                            rubBalance = rubBalance,
                            usdBalance = usdBalance,
                            hideBalance = hideBalance,
                            onOpenFinance = { onNavigate("finance") },
                            onToggleHideBalance = onToggleHideBalance,
                            modifier = Modifier.weight(1f)
                        )
                        LastEventCompactCard(
                            event = latestEvent,
                            onOpenTimeline = { onNavigate("ideas") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        HomeFinanceCard(
                            rubBalance = rubBalance,
                            usdBalance = usdBalance,
                            hideBalance = hideBalance,
                            onOpenFinance = { onNavigate("finance") },
                            onToggleHideBalance = onToggleHideBalance,
                            modifier = Modifier.fillMaxWidth()
                        )
                        LastEventCompactCard(
                            event = latestEvent,
                            onOpenTimeline = { onNavigate("ideas") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 4. Reminders & Upcoming Deadlines (2 columns on wide DeX when both present)
            val hasRemindersCard = visiblePendingReminders.isNotEmpty() || completingReminderIds.isNotEmpty()
            val hasDeadlinesCard = upcomingDeadlines.isNotEmpty()
            if (hasRemindersCard || hasDeadlinesCard) {
                item(key = "home_reminders_and_deadlines") {
                    if (wideLayout && hasRemindersCard && hasDeadlinesCard) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            HomeRemindersCard(
                                visiblePendingReminders = visiblePendingReminders,
                                activeRemindersCount = activeRemindersSorted.size,
                                completingReminderIds = completingReminderIds,
                                todayEpoch = todayEpoch,
                                onNavigateReminders = { onNavigate("reminders") },
                                onToggleReminderDone = onToggleReminderDone,
                                modifier = Modifier.weight(1.2f)
                            )
                            HomeDeadlinesCard(
                                upcomingDeadlines = upcomingDeadlines,
                                daysRemainingText = daysRemainingText,
                                onNavigateProjects = { onNavigate("projects") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            if (hasRemindersCard) {
                                HomeRemindersCard(
                                    visiblePendingReminders = visiblePendingReminders,
                                    activeRemindersCount = activeRemindersSorted.size,
                                    completingReminderIds = completingReminderIds,
                                    todayEpoch = todayEpoch,
                                    onNavigateReminders = { onNavigate("reminders") },
                                    onToggleReminderDone = onToggleReminderDone,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (hasDeadlinesCard) {
                                HomeDeadlinesCard(
                                    upcomingDeadlines = upcomingDeadlines,
                                    daysRemainingText = daysRemainingText,
                                    onNavigateProjects = { onNavigate("projects") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            // 5. AI Assistant Quick Entry Card (shown ONLY when API key is configured)
            if (hasAiApiKey) {
                item(key = "home_ai_assistant") {
                    GlassCard(
                        onClick = { onNavigate("assistant") },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_ai_assistant_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tokens.accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = McIcons.Assistant,
                                    contentDescription = tr("ИИ-помощник", "AI Assistant"),
                                    tint = tokens.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr("ИИ-помощник", "AI Assistant"),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = tr("Анализ целей, баланса, фокуса и плана действий", "Analysis of goals, balance, focus, and action plan"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 6. Compact Quick Navigation (Projects & Progress)
            item(key = "quick_hub_grid") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    quickTiles.forEach { tile ->
                        GlassCard(
                            onClick = { onNavigate(tile.route) },
                            contentPadding = PaddingValues(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_card_${tile.route}")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    imageVector = tile.icon,
                                    contentDescription = tile.title,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = tile.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = tile.liveStatus,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (!wideLayout) {
                item(key = "home_progress") {
                    HomeProgressCard(
                        todayMinutes = todayMinutes,
                        goalMinutes = goalMinutes,
                        focusStats = focusStats,
                        onOpenProgress = { onNavigate("progress") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showMindTelegramDialog) {
        MindTelegramDialog(
            channelDisplay = telegramChannelDisplay.ifBlank { profile.telegramChannel },
            botConfigured = telegramBotConfigured,
            onDismiss = { showMindTelegramDialog = false },
            onOpenSettings = { onNavigate("profile") },
            onPublish = onPublishMindTelegram
        )
    }
}

@Composable
private fun HomeFinanceCard(
    rubBalance: Double,
    usdBalance: Double,
    hideBalance: Boolean,
    onOpenFinance: () -> Unit,
    onToggleHideBalance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    GlassCard(
        onClick = onOpenFinance,
        modifier = modifier.testTag("home_finance_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(tokens.accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = tr("Финансы", "Finances"),
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.textSecondary
                    )
                    Text(
                        text = if (hideBalance) "•••• ₽" else "${"%.0f".format(rubBalance)} ₽",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = MonoTabularFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = tokens.textPrimary
                    )
                    if (usdBalance != 0.0) {
                        Text(
                            text = if (hideBalance) "•••• $" else "${"%.0f".format(usdBalance)} $",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MonoTabularFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = tokens.accent
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleHideBalance,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_balance_visibility_button")
            ) {
                Icon(
                    imageVector = if (hideBalance) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (hideBalance) tr("Показать баланс", "Show balance") else tr("Скрыть баланс", "Hide balance"),
                    tint = tokens.textSecondary
                )
            }
        }
    }
}

@Composable
private fun LastEventCompactCard(
    event: IdeaEntity,
    onOpenTimeline: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val lang = LocalAppLanguage.current
    val locale = remember(lang) { if (lang == "en") Locale.ENGLISH else Locale("ru") }
    val dateFormatter = remember(locale) { DateTimeFormatter.ofPattern("d MMM yyyy", locale) }

    GlassCard(
        onClick = onOpenTimeline,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        modifier = modifier.testTag("home_last_event_card")
    ) {
        val dummyGuard = false
        if (dummyGuard) {
            Spacer(modifier = Modifier.height(0.dp))
        } else {
            val eventDateText = remember(event.eventEpochDay, event.createdAtMillis) {
                val date = if (event.eventEpochDay != null) {
                    LocalDate.ofEpochDay(event.eventEpochDay)
                } else {
                    Instant.ofEpochMilli(event.createdAtMillis)
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate()
                }
                date.format(dateFormatter)
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = McIcons.Idea,
                            contentDescription = tr("Последнее событие", "Latest event"),
                            tint = tokens.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tr("Последнее событие", "Latest event"),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.accent
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tokens.accent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = event.category.ifBlank { tr("Событие", "Event") },
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = eventDateText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                            color = tokens.textMuted
                        )
                    }
                }

                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (event.location.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Place,
                            contentDescription = "Место",
                            tint = tokens.textMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = event.location,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (event.body.isNotBlank()) {
                    Text(
                        text = event.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeRemindersCard(
    visiblePendingReminders: List<ReminderEntity>,
    activeRemindersCount: Int,
    completingReminderIds: MutableList<Long>,
    todayEpoch: Long,
    onNavigateReminders: () -> Unit,
    onToggleReminderDone: (ReminderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val scope = rememberCoroutineScope()
    GlassCard(
        modifier = modifier.animateContentSize(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onNavigateReminders),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = McIcons.Reminders,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = tr("Напоминания", "Reminders"),
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                }
                Text(
                    text = tr("$activeRemindersCount активн.", "$activeRemindersCount active"),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                    color = tokens.accent
                )
            }

            visiblePendingReminders.forEach { reminder ->
                val isAnimatingComplete = reminder.id in completingReminderIds
                val checked = reminder.isDone || isAnimatingComplete

                AnimatedVisibility(
                    visible = !reminder.isDone || isAnimatingComplete,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(220)) +
                        slideOutHorizontally(tween(260)) { it / 2 } +
                        shrinkVertically(tween(240))
                ) {
                    AnimatedReminderHomeRow(
                        reminder = reminder,
                        todayEpoch = todayEpoch,
                        checked = checked,
                        onComplete = {
                            if (!checked) {
                                completingReminderIds.add(reminder.id)
                                scope.launch {
                                    delay(380L)
                                    onToggleReminderDone(reminder)
                                    delay(60L)
                                    completingReminderIds.remove(reminder.id)
                                }
                            }
                        }
                    )
                }
            }

            if (activeRemindersCount > 4) {
                Text(
                    text = tr("Показать все ($activeRemindersCount)", "Show all ($activeRemindersCount)"),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accent,
                    modifier = Modifier
                        .clickable(onClick = onNavigateReminders)
                        .padding(top = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeDeadlinesCard(
    upcomingDeadlines: List<ProjectEntity>,
    daysRemainingText: (Long?) -> String,
    onNavigateProjects: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    GlassCard(
        onClick = onNavigateProjects,
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = tr("Ближайшие сроки проектов", "Upcoming project deadlines"),
                style = MaterialTheme.typography.titleMedium,
                color = tokens.textPrimary
            )
            upcomingDeadlines.forEach { proj ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = proj.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = daysRemainingText(proj.targetEpochDay),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.accent
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedReminderHomeRow(
    reminder: ReminderEntity,
    todayEpoch: Long,
    checked: Boolean,
    onComplete: () -> Unit
) {
    val tokens = LocalMcTheme.current
    val lang = LocalAppLanguage.current
    val locale = remember(lang) { if (lang == "en") Locale.ENGLISH else Locale("ru") }
    val bgColor by animateColorAsState(
        targetValue = if (checked) tokens.success.copy(alpha = 0.18f) else tokens.cardSurfaceElevated,
        animationSpec = tween(240),
        label = "rem_home_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) tokens.success else tokens.cardBorder,
        animationSpec = tween(240),
        label = "rem_home_border"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (checked) 1.18f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "rem_home_scale"
    )
    val prioColor = when (reminder.priority) {
        2 -> tokens.danger
        0 -> tokens.textMuted
        else -> tokens.accent
    }
    val subText = when (val due = reminder.dueEpochDay) {
        null -> tr("Без срока", "No due date")
        todayEpoch -> tr("Сегодня", "Today")
        todayEpoch + 1 -> tr("Завтра", "Tomorrow")
        else -> LocalDate.ofEpochDay(due).format(DateTimeFormatter.ofPattern("d MMM", locale))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onComplete)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = "Выполнить напоминание",
                tint = if (checked) tokens.success else prioColor,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        scaleX = checkScale
                        scaleY = checkScale
                    }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = reminder.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (checked) tokens.success else tokens.textPrimary,
                    textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (!checked && reminder.dueEpochDay != null && reminder.dueEpochDay < todayEpoch) tokens.danger else tokens.textMuted,
                    maxLines = 1
                )
            }
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = tokens.success,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MindTelegramButton(
    channel: String,
    botConfigured: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val telegramAccent = Color(0xFF38A5E8)
    GlassCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier.testTag("home_telegram_button")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(telegramAccent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Mind Telegram",
                    tint = telegramAccent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Mind Telegram",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary
                )
                Text(
                    text = when {
                        botConfigured && channel.isNotBlank() -> tr("$channel · Бот готов к посту", "$channel · Bot ready")
                        channel.isNotBlank() -> tr("$channel · Нажмите для записи", "$channel · Tap to write")
                        else -> tr("Опубликовать пост с фото/видео в канал", "Publish photo/video post to channel")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (botConfigured || channel.isNotBlank()) telegramAccent else tokens.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FocusHeroCard(
    todayMinutes: Int,
    goalMinutes: Int,
    goalProgress: Float,
    onEnterFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    GlassCard(
        elevated = true,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FocusProgressRing(
                progress = goalProgress,
                strokeWidth = 7.dp,
                modifier = Modifier.size(62.dp)
            ) {
                Text(
                    text = "${(goalProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = MonoTabularFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = tokens.textPrimary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("Фокус сегодня", "Focus today"),
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.accent
                )
                Text(
                    text = tr("$todayMinutes / $goalMinutes мин", "$todayMinutes / $goalMinutes min"),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = MonoTabularFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = tokens.textPrimary
                )
            }

            GlassButton(
                text = tr("Старт", "Start"),
                icon = McIcons.Focus,
                onClick = onEnterFocus,
                primary = true,
                modifier = Modifier.testTag("home_enter_focus_button")
            )
        }
    }
}

@Composable
private fun HomeProgressCard(
    todayMinutes: Int,
    goalMinutes: Int,
    focusStats: FocusProgressStats,
    onOpenProgress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val lang = LocalAppLanguage.current
    val totalHours = focusStats.totalSeconds / 3600L
    val totalMins = (focusStats.totalSeconds % 3600L) / 60L
    val totalStr = if (totalHours > 0L) {
        tr("${totalHours}ч ${totalMins}м", "${totalHours}h ${totalMins}m")
    } else {
        tr("${totalMins} мин", "$totalMins min")
    }
    val bars = remember(focusStats.last7DaysMinutes) {
        val src = focusStats.last7DaysMinutes.takeLast(7).map { it.second.toInt() }
        if (src.isEmpty()) List(7) { 0 } else src
    }
    val maxBar = remember(bars, goalMinutes) {
        maxOf(goalMinutes, bars.maxOrNull() ?: 0, 1)
    }

    GlassCard(
        onClick = onOpenProgress,
        modifier = modifier.testTag("home_progress_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = McIcons.Progress,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = tr("Прогресс", "Progress"),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.textPrimary
                    )
                }
                Text(
                    text = tr("Серия ${focusStats.currentStreakDays} дн.", "Streak ${focusStats.currentStreakDays}d"),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = MonoTabularFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = tokens.accent
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = tr("Сегодня", "Today"),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted
                    )
                    Text(
                        text = tr("$todayMinutes / $goalMinutes мин", "$todayMinutes / $goalMinutes min"),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MonoTabularFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = tokens.textPrimary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = tr("Всего фокуса", "Total focus"),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted
                    )
                    Text(
                        text = "$totalStr · ${focusStats.totalSessions} ${tr(lang, "сесс.", "sess.")}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = MonoTabularFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = tokens.textSecondary
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                bars.forEachIndexed { idx, mins ->
                    val frac = (mins.toFloat() / maxBar.toFloat()).coerceIn(0.08f, 1f)
                    val isToday = idx == bars.lastIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height((frac * 32f).dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (isToday) tokens.accent
                                else tokens.accent.copy(alpha = if (mins > 0) 0.45f else 0.14f)
                            )
                    )
                }
            }
        }
    }
}
