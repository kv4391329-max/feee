package com.example.feature.archive

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalAppLanguage
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.tr
import com.example.core.model.ArchiveItemType
import com.example.core.model.ArchiveTimelineItem
import com.example.data.repository.FocusProgressStats
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ArchiveProgressScreen(
    initialTab: Int = 0, // 0 = Progress, 1 = Archive
    stats: FocusProgressStats,
    timeline: List<ArchiveTimelineItem>,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val lang = LocalAppLanguage.current
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var selectedType by remember { mutableStateOf<ArchiveItemType?>(null) }

    val filteredTimeline = remember(timeline, selectedType) {
        if (selectedType == null) timeline
        else timeline.filter { it.type == selectedType }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 820.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1280.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        item(key = "ap_header") {
            SectionHeader(
                title = if (activeTab == 0) tr("Прогресс", "Progress") else tr("Архив", "Archive"),
                subtitle = if (activeTab == 0) {
                    tr("Статистика фокуса и динамика по дням", "Focus statistics & daily trend")
                } else {
                    tr("Хронологическая лента событий", "Chronological event feed")
                }
            )
        }

        item(key = "ap_tabs") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(label = tr("Прогресс", "Progress"), selected = activeTab == 0, onClick = { activeTab = 0 })
                GlassChip(label = tr("Архив (${timeline.size})", "Archive (${timeline.size})"), selected = activeTab == 1, onClick = { activeTab = 1 })
            }
        }

        if (activeTab == 0) {
            // Samsung Health hero summary card
            item(key = "prog_summary_hero") {
                GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Всего в фокусе",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textSecondary
                            )
                            Text(
                                text = formatDurationMin(stats.totalSeconds),
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = MonoTabularFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "${stats.totalSessions} сессий · рекорд ${formatDurationMin(stats.bestSessionSeconds)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textSecondary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = tokens.accent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${stats.currentStreakDays}",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = MonoTabularFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = tokens.accent
                                )
                                Text(
                                    text = "дн. серия",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.accent
                                )
                            }
                        }
                    }
                }
            }

            item(key = "prog_grid") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile("Сегодня", formatDurationMin(stats.todaySeconds), Modifier.weight(1f))
                    StatTile("Неделя", formatDurationMin(stats.weekSeconds), Modifier.weight(1f))
                    StatTile("Месяц", formatDurationMin(stats.monthSeconds), Modifier.weight(1f))
                }
            }

            val chart7dCard: @Composable (Modifier) -> Unit = { cardMod ->
                GlassCard(elevated = true, modifier = cardMod) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val bars = stats.last7DaysMinutes
                        val weekAvg = (bars.sumOf { it.second } / 7L)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Активность за 7 дней",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = tokens.cardSurface,
                                border = BorderStroke(1.dp, tokens.cardBorder)
                            ) {
                                Text(
                                    text = "Среднее: $weekAvg мин",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.accent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        val maxVal = (bars.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(15L)
                        val barTrackColor = tokens.cardBorder.copy(alpha = 0.55f)
                        val gridColor = tokens.cardBorder.copy(alpha = 0.55f)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(144.dp)
                        ) {
                            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                                val lineY = size.height * frac
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, lineY),
                                    end = Offset(size.width, lineY),
                                    strokeWidth = 1.5f
                                )
                            }

                            val count = bars.size.coerceAtLeast(1)
                            val slotW = size.width / count
                            val barW = slotW * 0.48f
                            bars.forEachIndexed { idx, (_, mins) ->
                                val ratio = (mins.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                                val barH = (size.height * 0.88f * ratio).coerceAtLeast(8f)
                                val x = idx * slotW + (slotW - barW) / 2f
                                val y = size.height - barH
                                val isToday = idx == bars.lastIndex
                                if (mins > 0) {
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(
                                            colors = if (isToday) {
                                                listOf(tokens.accent, tokens.accent.copy(alpha = 0.65f))
                                            } else {
                                                listOf(tokens.accent.copy(alpha = 0.8f), tokens.accent.copy(alpha = 0.38f))
                                            }
                                        ),
                                        topLeft = Offset(x, y),
                                        size = Size(barW, barH),
                                        cornerRadius = CornerRadius(18f, 18f)
                                    )
                                } else {
                                    drawRoundRect(
                                        color = barTrackColor,
                                        topLeft = Offset(x, size.height - 8f),
                                        size = Size(barW, 8f),
                                        cornerRadius = CornerRadius(8f, 8f)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val dayFmt = DateTimeFormatter.ofPattern("dd.MM")
                            bars.forEachIndexed { idx, (date, mins) ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = date.format(dayFmt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (idx == bars.lastIndex) tokens.accent else tokens.textMuted
                                    )
                                    Text(
                                        text = "${mins}м",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                                        color = tokens.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val heatmapCard: @Composable (Modifier) -> Unit = { cardMod ->
                GlassCard(modifier = cardMod) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Календарь за 12 недель",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Мин", style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
                                listOf(0.12f, 0.35f, 0.65f, 1f).forEach { alpha ->
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(tokens.accent.copy(alpha = alpha))
                                    )
                                }
                                Text("Макс", style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
                            }
                        }
                        val today = LocalDate.now()
                        val map = stats.last84DaysMinutes
                        val maxMin = (map.values.maxOrNull() ?: 0L).coerceAtLeast(30L)
                        val emptyCell = tokens.cardBorder.copy(alpha = 0.45f)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isWide) 144.dp else 114.dp)
                        ) {
                            val cols = 12
                            val rows = 7
                            val gap = 7f
                            val cellW = (size.width - gap * (cols - 1)) / cols
                            val cellH = (size.height - gap * (rows - 1)) / rows
                            for (c in 0 until cols) {
                                for (r in 0 until rows) {
                                    val dayOffset = (cols - 1 - c) * 7 + (rows - 1 - r)
                                    val date = today.minusDays(dayOffset.toLong())
                                    val mins = map[date] ?: 0L
                                    val intensity = if (mins <= 0L) 0f else (0.28f + 0.72f * (mins.toFloat() / maxMin)).coerceIn(0.28f, 1f)
                                    val cellColor = if (intensity == 0f) emptyCell else tokens.accent.copy(alpha = intensity)
                                    drawRoundRect(
                                        color = cellColor,
                                        topLeft = Offset(c * (cellW + gap), r * (cellH + gap)),
                                        size = Size(cellW, cellH),
                                        cornerRadius = CornerRadius(8f, 8f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isWide) {
                item(key = "prog_wide_charts") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        chart7dCard(Modifier.weight(1f))
                        heatmapCard(Modifier.weight(1f))
                    }
                }
            } else {
                item(key = "prog_7d_chart") {
                    chart7dCard(Modifier.fillMaxWidth())
                }
                item(key = "prog_heatmap") {
                    heatmapCard(Modifier.fillMaxWidth())
                }
            }
        } else {
            item(key = "arch_filters") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "arch_all") {
                        GlassChip(
                            label = tr("Все", "All"),
                            selected = selectedType == null,
                            onClick = { selectedType = null }
                        )
                    }
                    items(ArchiveItemType.entries, key = { it.name }) { t ->
                        GlassChip(
                            label = t.displayLabel(lang),
                            selected = selectedType == t,
                            onClick = { selectedType = t }
                        )
                    }
                }
            }

            if (filteredTimeline.isEmpty()) {
                item(key = "arch_empty") {
                    EmptyStateCard(
                        icon = McIcons.Archive,
                        title = tr("Архив пока пуст", "Archive is empty"),
                        description = tr(
                            "Здесь в реальном времени появляются завершённые фокус-сессии, проекты, идеи, заметки, вызовы, книги и достижения.",
                            "Completed focus sessions, projects, events, notes, challenges, books and milestones appear here."
                        )
                    )
                }
            } else if (isWide) {
                val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                val chunked = filteredTimeline.chunked(2)
                items(chunked, key = { row -> "arch_row_${row.first().id}" }) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        rowItems.forEach { item ->
                            val dt = Instant.ofEpochMilli(item.timestampMillis)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDateTime()
                                .format(fmt)
                            GlassCard(modifier = Modifier.weight(1f)) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(item.type.displayLabel(lang), style = MaterialTheme.typography.labelSmall, color = tokens.accent)
                                        Text(dt, style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
                                    }
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                    if (item.subtitle.isNotBlank()) {
                                        Text(item.subtitle, style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                                    }
                                }
                            }
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                items(filteredTimeline, key = { it.id }) { item ->
                    val dt = Instant.ofEpochMilli(item.timestampMillis)
                        .atZone(ZoneId.systemDefault())
                        .toLocalDateTime()
                        .format(fmt)
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(item.type.displayLabel(lang), style = MaterialTheme.typography.labelSmall, color = tokens.accent)
                                Text(dt, style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
                            }
                            Text(item.title, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            if (item.subtitle.isNotBlank()) {
                                Text(item.subtitle, style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val tokens = LocalMcTheme.current
    GlassCard(contentPadding = PaddingValues(14.dp), modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = MonoTabularFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = tokens.textPrimary
            )
        }
    }
}

private fun formatDurationMin(seconds: Long): String {
    val h = seconds / 3600L
    val m = (seconds % 3600L) / 60L
    return if (h > 0L) "${h}ч ${m}м" else "${m} мин"
}
