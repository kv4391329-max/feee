package com.example.feature.ideas

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.tr
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.SectionHeader
import com.example.core.model.DefaultTimelineCategories
import com.example.data.local.IdeaCategoryEntity
import com.example.data.local.IdeaEntity
import com.example.data.local.LocalMediaStorage
import com.example.data.local.MediaKind
import java.time.LocalDate
import java.time.YearMonth

private enum class TimelineDateRangeFilter(val label: String) {
    ALL("Все даты"),
    THIS_YEAR("Этот год"),
    THIS_MONTH("Этот месяц"),
    WITH_PHOTOS("С медиа")
}

private data class LightboxState(
    val title: String,
    val dateText: String,
    val photos: List<String>,
    val index: Int
)

@Composable
fun IdeaVaultScreen(
    ideas: List<IdeaEntity>,
    customCategories: List<IdeaCategoryEntity>,
    telegramChannel: String,
    onUpsertIdea: (IdeaEntity) -> Unit,
    onDeleteIdea: (IdeaEntity) -> Unit,
    onUpsertCategory: (IdeaCategoryEntity) -> Unit,
    onRenameCategory: (IdeaCategoryEntity, String) -> Unit,
    onDeleteCategory: (IdeaCategoryEntity) -> Unit,
    onUpdateTelegramChannel: (String) -> Unit,
    isDeXMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalMcTheme.current
    val today = remember { LocalDate.now() }
    val todayEpoch = remember(today) { today.toEpochDay() }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Все") }
    var dateRangeFilter by remember { mutableStateOf(TimelineDateRangeFilter.ALL) }
    var newestFirst by remember { mutableStateOf(true) }
    var dexCinematicMode by remember(isDeXMode) { mutableStateOf(isDeXMode) }

    var showCalendar by remember { mutableStateOf(false) }
    var currentMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedEpochDay by remember { mutableStateOf<Long?>(null) }

    var showEditorDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<IdeaEntity?>(null) }
    var editorDefaultEpochDay by remember { mutableStateOf(todayEpoch) }
    var pendingDeleteEntry by remember { mutableStateOf<IdeaEntity?>(null) }
    var lightboxState by remember { mutableStateOf<LightboxState?>(null) }

    var showCategoriesDialog by remember { mutableStateOf(false) }
    var showTelegramDialog by remember { mutableStateOf(false) }

    val eventCountByDay = remember(ideas) {
        ideas.groupingBy { resolveIdeaEpochDay(it) }.eachCount()
    }

    val filterCategories = remember(customCategories, ideas) {
        val names = (DefaultTimelineCategories.builtIn +
            customCategories.map { it.name } +
            ideas.map { it.category })
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        listOf("Все") + names
    }

    val filtered = remember(
        ideas,
        searchQuery,
        selectedCategory,
        dateRangeFilter,
        selectedEpochDay,
        newestFirst,
        today
    ) {
        val q = searchQuery.trim().lowercase()
        val yearStart = LocalDate.of(today.year, 1, 1).toEpochDay()
        val yearEnd = LocalDate.of(today.year, 12, 31).toEpochDay()
        val monthYm = YearMonth.from(today)
        val monthStart = monthYm.atDay(1).toEpochDay()
        val monthEnd = monthYm.atEndOfMonth().toEpochDay()

        val list = ideas.filter { item ->
            val catOk = selectedCategory == "Все" || item.category == selectedCategory
            val qOk = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.body.lowercase().contains(q) ||
                item.location.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.linkUrl.lowercase().contains(q)

            val epoch = resolveIdeaEpochDay(item)
            val calendarOk = selectedEpochDay == null || epoch == selectedEpochDay
            val photos = LocalMediaStorage.parsePhotoRefs(item.photoPathsJson, item.imageUri)
            val rangeOk = when (dateRangeFilter) {
                TimelineDateRangeFilter.ALL -> true
                TimelineDateRangeFilter.THIS_YEAR -> epoch in yearStart..yearEnd
                TimelineDateRangeFilter.THIS_MONTH -> epoch in monthStart..monthEnd
                TimelineDateRangeFilter.WITH_PHOTOS -> photos.isNotEmpty()
            }
            catOk && qOk && calendarOk && rangeOk
        }

        if (newestFirst) {
            list.sortedWith(
                compareByDescending<IdeaEntity> { resolveIdeaEpochDay(it) }
                    .thenByDescending { it.createdAtMillis }
            )
        } else {
            list.sortedWith(
                compareBy<IdeaEntity> { resolveIdeaEpochDay(it) }
                    .thenBy { it.createdAtMillis }
            )
        }
    }

    val totalPhotosCount = remember(ideas) {
        ideas.sumOf { LocalMediaStorage.parsePhotoRefs(it.photoPathsJson, it.imageUri).size }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 820.dp
        val useDexCinematic = isDeXMode && dexCinematicMode && filtered.isNotEmpty() && !showCalendar

        if (useDexCinematic) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1480.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = tr("Хронология", "My Timeline"),
                    subtitle = tr(
                        "События: ${ideas.size} · Вложения: $totalPhotosCount · Кинематографическая шкала DeX",
                        "Events: ${ideas.size} · Media: $totalPhotosCount · DeX Cinematic Timeline"
                    ),
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(
                                onClick = { dexCinematicMode = false },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("timeline_view_mode_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ViewList,
                                    contentDescription = tr("Переключить в список", "Switch to list"),
                                    tint = tokens.accent
                                )
                            }
                            IconButton(
                                onClick = { showCalendar = !showCalendar },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("timeline_calendar_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = "Календарь",
                                    tint = if (showCalendar || selectedEpochDay != null) tokens.accent else tokens.textPrimary
                                )
                            }
                            IconButton(
                                onClick = { showCategoriesDialog = true },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Category, contentDescription = "Категории", tint = tokens.textPrimary)
                            }
                            IconButton(
                                onClick = { showTelegramDialog = true },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Канал Telegram", tint = tokens.textSecondary)
                            }
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassButton(
                        text = if (selectedEpochDay != null) {
                            "Событие на ${formatEpochDayFull(selectedEpochDay!!)}"
                        } else {
                            "Добавить событие"
                        },
                        icon = Icons.Rounded.Add,
                        onClick = {
                            editingEntry = null
                            editorDefaultEpochDay = selectedEpochDay ?: todayEpoch
                            showEditorDialog = true
                        },
                        modifier = Modifier.testTag("timeline_add_event_button")
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Поиск по событиям, местам, заметкам") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("timeline_search_input")
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (selectedEpochDay != null) {
                        item(key = "dex_selected_day_chip") {
                            GlassChip(
                                label = "${formatEpochDayFull(selectedEpochDay!!)} ×",
                                selected = true,
                                onClick = { selectedEpochDay = null }
                            )
                        }
                    }
                    items(TimelineDateRangeFilter.entries, key = { "dex_r_${it.name}" }) { range ->
                        GlassChip(
                            label = range.label,
                            selected = dateRangeFilter == range,
                            onClick = { dateRangeFilter = range }
                        )
                    }
                    items(filterCategories, key = { "dex_c_$it" }) { cat ->
                        GlassChip(
                            label = cat,
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat }
                        )
                    }
                }

                DexCinematicTimeline(
                    entries = filtered,
                    onEdit = { entry ->
                        editingEntry = entry
                        editorDefaultEpochDay = resolveIdeaEpochDay(entry)
                        showEditorDialog = true
                    },
                    onDeleteRequest = { entry -> pendingDeleteEntry = entry },
                    onShareTelegram = { entry -> shareTimelineEntryToTelegram(context, entry, telegramChannel) },
                    onPhotoClick = { photos, photoIdx ->
                        val titleEntry = filtered.firstOrNull {
                            LocalMediaStorage.parsePhotoRefs(it.photoPathsJson, it.imageUri).any { p -> p in photos }
                        }
                        lightboxState = LightboxState(
                            title = titleEntry?.title ?: "Предпросмотр",
                            dateText = titleEntry?.let { formatEpochDayFull(resolveIdeaEpochDay(it)) } ?: "",
                            photos = photos,
                            index = photoIdx
                        )
                    },
                    onOpenAttachment = { ref -> openLocalAttachment(context, ref) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1280.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        item(key = "timeline_header") {
            SectionHeader(
                title = tr("Хронология", "My Timeline"),
                subtitle = tr(
                    "События: ${ideas.size} · Вложения: $totalPhotosCount · Локальный архив жизни",
                    "Events: ${ideas.size} · Media: $totalPhotosCount · Local life archive"
                ),
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (isDeXMode) {
                            IconButton(
                                onClick = {
                                    dexCinematicMode = true
                                    showCalendar = false
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("timeline_view_mode_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timeline,
                                    contentDescription = tr("Кинематографичная шкала", "Cinematic timeline"),
                                    tint = if (dexCinematicMode) tokens.accent else tokens.textPrimary
                                )
                            }
                        }
                        IconButton(
                            onClick = { showCalendar = !showCalendar },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("timeline_calendar_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Календарь",
                                tint = if (showCalendar || selectedEpochDay != null) tokens.accent else tokens.textPrimary
                            )
                        }
                        IconButton(
                            onClick = { showCategoriesDialog = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Category, contentDescription = "Категории", tint = tokens.textPrimary)
                        }
                        IconButton(
                            onClick = { showTelegramDialog = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Канал Telegram", tint = tokens.textSecondary)
                        }
                    }
                }
            )
        }

        item(key = "timeline_primary_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassButton(
                    text = if (selectedEpochDay != null) {
                        "Событие на ${formatEpochDayFull(selectedEpochDay!!)}"
                    } else {
                        "Добавить событие"
                    },
                    icon = Icons.Rounded.Add,
                    onClick = {
                        editingEntry = null
                        editorDefaultEpochDay = selectedEpochDay ?: todayEpoch
                        showEditorDialog = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timeline_add_event_button")
                )
                GlassChip(
                    label = if (newestFirst) "Сначала новые" else "Сначала старые",
                    selected = !newestFirst,
                    onClick = { newestFirst = !newestFirst },
                    modifier = Modifier.testTag("timeline_sort_chip")
                )
            }
        }

        item(key = "timeline_calendar") {
            AnimatedVisibility(visible = showCalendar) {
                TimelineCalendarPanel(
                    currentMonth = currentMonth,
                    selectedEpochDay = selectedEpochDay,
                    eventCountByDay = eventCountByDay,
                    onMonthChange = { currentMonth = it },
                    onSelectDay = { selectedEpochDay = it },
                    onCreateOnSelectedDay = { day ->
                        editingEntry = null
                        editorDefaultEpochDay = day
                        showEditorDialog = true
                    }
                )
            }
        }

        item(key = "timeline_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Поиск по событиям, местам, заметкам") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("timeline_search_input")
            )
        }

        item(key = "timeline_date_filters") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (selectedEpochDay != null) {
                    item(key = "selected_day_chip") {
                        GlassChip(
                            label = "${formatEpochDayFull(selectedEpochDay!!)} ×",
                            selected = true,
                            onClick = { selectedEpochDay = null }
                        )
                    }
                }
                items(TimelineDateRangeFilter.entries, key = { it.name }) { range ->
                    GlassChip(
                        label = range.label,
                        selected = dateRangeFilter == range,
                        onClick = { dateRangeFilter = range }
                    )
                }
            }
        }

        item(key = "timeline_categories") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filterCategories, key = { it }) { cat ->
                    GlassChip(
                        label = cat,
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "timeline_empty") {
                EmptyStateCard(
                    icon = McIcons.Idea,
                    title = if (ideas.isEmpty()) "Хронология жизни пуста" else "Записи по фильтру не найдены",
                    description = if (ideas.isEmpty()) {
                        "Сохраняйте важные события, знакомства, переезды, достижения и личные заметки с фотографиями и точными датами."
                    } else {
                        "Измените поисковый запрос, категорию или выбранную дату в календаре."
                    },
                    actionLabel = if (ideas.isEmpty()) "Создать первую запись" else "Сбросить фильтры",
                    onAction = {
                        if (ideas.isEmpty()) {
                            editingEntry = null
                            editorDefaultEpochDay = todayEpoch
                            showEditorDialog = true
                        } else {
                            searchQuery = ""
                            selectedCategory = "Все"
                            dateRangeFilter = TimelineDateRangeFilter.ALL
                            selectedEpochDay = null
                        }
                    }
                )
            }
        } else if (isWide) {
            val chunked = filtered.chunked(2)
            items(chunked, key = { row -> "tl_row_${row.first().id}" }) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    rowItems.forEach { entry ->
                        Box(modifier = Modifier.weight(1f)) {
                            TimelineEventRow(
                                entry = entry,
                                isLast = true,
                                onEdit = {
                                    editingEntry = entry
                                    editorDefaultEpochDay = resolveIdeaEpochDay(entry)
                                    showEditorDialog = true
                                },
                                onDeleteRequest = { pendingDeleteEntry = entry },
                                onShareTelegram = { shareTimelineEntryToTelegram(context, entry, telegramChannel) },
                                onPhotoClick = { photos, photoIdx ->
                                    lightboxState = LightboxState(
                                        title = entry.title,
                                        dateText = formatEpochDayFull(resolveIdeaEpochDay(entry)),
                                        photos = photos,
                                        index = photoIdx
                                    )
                                }
                            )
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        } else {
            itemsIndexed(filtered, key = { _, entry -> entry.id }) { index, entry ->
                val isLast = index == filtered.lastIndex
                TimelineEventRow(
                    entry = entry,
                    isLast = isLast,
                    onEdit = {
                        editingEntry = entry
                        editorDefaultEpochDay = resolveIdeaEpochDay(entry)
                        showEditorDialog = true
                    },
                    onDeleteRequest = { pendingDeleteEntry = entry },
                    onShareTelegram = { shareTimelineEntryToTelegram(context, entry, telegramChannel) },
                    onPhotoClick = { photos, photoIdx ->
                        lightboxState = LightboxState(
                            title = entry.title,
                            dateText = formatEpochDayFull(resolveIdeaEpochDay(entry)),
                            photos = photos,
                            index = photoIdx
                        )
                    }
                )
            }
        }
        }
        }
    }

    if (showEditorDialog) {
        TimelineEditorDialog(
            initialEntry = editingEntry,
            initialEpochDay = editorDefaultEpochDay,
            customCategories = customCategories,
            onDismiss = { showEditorDialog = false },
            onSave = { saved ->
                onUpsertIdea(saved)
                showEditorDialog = false
                editingEntry = null
            },
            onOpenCategories = { showCategoriesDialog = true }
        )
    }

    pendingDeleteEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDeleteEntry = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp),
            title = { Text(tr("Удалить событие?", "Delete event?")) },
            text = {
                Text(tr(
                    "Запись «${entry.title}» (${formatEpochDayFull(resolveIdeaEpochDay(entry))}) будет удалена из Хронологии.",
                    "Entry \"${entry.title}\" (${formatEpochDayFull(resolveIdeaEpochDay(entry))}) will be removed from My Timeline."
                ))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteIdea(entry)
                        pendingDeleteEntry = null
                    }
                ) { Text("Удалить", color = tokens.danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteEntry = null }) { Text("Отмена") }
            }
        )
    }

    lightboxState?.let { viewer ->
        TimelinePhotoViewerDialog(
            title = viewer.title,
            dateText = viewer.dateText,
            photoRefs = viewer.photos,
            initialIndex = viewer.index,
            onDismiss = { lightboxState = null }
        )
    }

    if (showCategoriesDialog) {
        TimelineCategoriesDialog(
            customCategories = customCategories,
            onDismiss = { showCategoriesDialog = false },
            onUpsertCategory = onUpsertCategory,
            onRenameCategory = onRenameCategory,
            onDeleteCategory = onDeleteCategory,
            onCategoryDeleted = { deletedName ->
                if (selectedCategory == deletedName) selectedCategory = "Все"
            }
        )
    }

    if (showTelegramDialog) {
        TimelineTelegramDialog(
            telegramChannel = telegramChannel,
            onDismiss = { showTelegramDialog = false },
            onSave = { newChannel ->
                onUpdateTelegramChannel(newChannel)
                showTelegramDialog = false
            }
        )
    }
}

@Composable
private fun TimelineEventRow(
    entry: IdeaEntity,
    isLast: Boolean,
    onEdit: () -> Unit,
    onDeleteRequest: () -> Unit,
    onShareTelegram: () -> Unit,
    onPhotoClick: (List<String>, Int) -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalMcTheme.current
    val epochDay = remember(entry.eventEpochDay, entry.createdAtMillis) { resolveIdeaEpochDay(entry) }
    val (dayMonth, yearStr) = remember(epochDay) { formatEpochDaySpine(epochDay) }
    val photos = remember(entry.photoPathsJson, entry.imageUri) {
        LocalMediaStorage.parsePhotoRefs(entry.photoPathsJson, entry.imageUri)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Classic chronological timeline spine
        Column(
            modifier = Modifier
                .width(56.dp)
                .fillMaxHeight()
                .padding(top = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = dayMonth,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = MonoTabularFontFamily
                ),
                color = tokens.accent,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Text(
                text = yearStr,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                color = tokens.textMuted,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(tokens.accent)
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .padding(top = 4.dp)
                        .background(tokens.cardBorder.copy(alpha = 0.7f))
                )
            }
        }

        GlassCard(
            elevated = true,
            onClick = onEdit,
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 2.dp)
                .testTag("timeline_event_card_${entry.id}")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tokens.accent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = entry.category,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = tokens.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (photos.size > 1) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${photos.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Редактировать", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onShareTelegram, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Отправить в Telegram", tint = tokens.accent, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDeleteRequest, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = tokens.textMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = tokens.textPrimary
                )

                if (entry.location.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Place,
                            contentDescription = "Место",
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = entry.location,
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textSecondary
                        )
                    }
                }

                if (entry.body.isNotBlank()) {
                    Text(
                        text = entry.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary
                    )
                }

                if (photos.size == 1) {
                    val ref = photos.first()
                    val mediaKind = remember(ref) { LocalMediaStorage.detectRefMediaKind(ref) }
                    val fileName = remember(ref) { LocalMediaStorage.displayNameForRef(ref) }
                    when (mediaKind) {
                        MediaKind.AUDIO, MediaKind.DOCUMENT -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (mediaKind == MediaKind.AUDIO) {
                                    tokens.accent.copy(alpha = 0.14f)
                                } else {
                                    tokens.cardSurfaceElevated
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (mediaKind == MediaKind.AUDIO) {
                                        tokens.accent.copy(alpha = 0.42f)
                                    } else {
                                        tokens.cardBorder
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { openLocalAttachment(context, ref) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(tokens.accent.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (mediaKind == MediaKind.AUDIO) McIcons.Music else Icons.Rounded.Description,
                                            contentDescription = fileName,
                                            tint = if (mediaKind == MediaKind.AUDIO) tokens.accent else tokens.textSecondary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = fileName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (mediaKind == MediaKind.AUDIO) "Аудиофайл · Нажмите, чтобы открыть" else "Документ · Нажмите, чтобы открыть",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                        MediaKind.VIDEO, MediaKind.IMAGE -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(176.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tokens.cardSurfaceElevated)
                                    .clickable {
                                        if (mediaKind == MediaKind.VIDEO) {
                                            openLocalAttachment(context, ref)
                                        } else {
                                            onPhotoClick(photos, 0)
                                        }
                                    }
                            ) {
                                AsyncImage(
                                    model = LocalMediaStorage.toCoilModel(context, ref),
                                    contentDescription = entry.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (mediaKind == MediaKind.VIDEO) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.35f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayCircleOutline,
                                            contentDescription = "Воспроизвести видео",
                                            tint = Color.White,
                                            modifier = Modifier.size(46.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (photos.size > 1) {
                    val imageOnly = remember(photos) { photos.filter { LocalMediaStorage.isImageRef(it) } }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(photos, key = { idx, ref -> "${entry.id}_${idx}_$ref" }) { pIdx, ref ->
                            val mediaKind = remember(ref) { LocalMediaStorage.detectRefMediaKind(ref) }
                            val fileName = remember(ref) { LocalMediaStorage.displayNameForRef(ref) }
                            Box(
                                modifier = Modifier
                                    .size(width = 148.dp, height = 128.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tokens.cardSurfaceElevated)
                                    .clickable {
                                        if (mediaKind == MediaKind.IMAGE) {
                                            val imgIdx = imageOnly.indexOf(ref).coerceAtLeast(0)
                                            onPhotoClick(imageOnly.ifEmpty { photos }, imgIdx)
                                        } else {
                                            openLocalAttachment(context, ref)
                                        }
                                    }
                            ) {
                                when (mediaKind) {
                                    MediaKind.AUDIO -> {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(tokens.accent.copy(alpha = 0.14f))
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = McIcons.Music,
                                                contentDescription = fileName,
                                                tint = tokens.accent,
                                                modifier = Modifier.size(34.dp)
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = fileName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.textPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                    MediaKind.DOCUMENT -> {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(tokens.cardSurface)
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Description,
                                                contentDescription = fileName,
                                                tint = tokens.textSecondary,
                                                modifier = Modifier.size(32.dp)
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = fileName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.textPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                    MediaKind.VIDEO, MediaKind.IMAGE -> {
                                        AsyncImage(
                                            model = LocalMediaStorage.toCoilModel(context, ref),
                                            contentDescription = "${entry.title} медиа ${pIdx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (mediaKind == MediaKind.VIDEO) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Black.copy(alpha = 0.35f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayCircleOutline,
                                                    contentDescription = "Воспроизвести видео",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(36.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (entry.linkUrl.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = entry.linkUrl,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun openLocalAttachment(context: Context, ref: String) {
    val shareUri = LocalMediaStorage.toShareUri(context, ref) ?: return
    val mime = LocalMediaStorage.mimeTypeForRef(ref)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(shareUri, mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Открыть файл"))
        }
    }
}

private fun shareTimelineEntryToTelegram(context: Context, entry: IdeaEntity, channel: String) {
    val dateStr = formatEpochDayFull(resolveIdeaEpochDay(entry))
    val message = buildString {
        if (channel.isNotBlank()) append("Канал: ").append(channel.trim()).append("\n")
        append(dateStr).append(" · [").append(entry.category).append("] ").append(entry.title)
        if (entry.location.isNotBlank()) append("\nМесто: ").append(entry.location)
        if (entry.body.isNotBlank()) append("\n\n").append(entry.body)
        if (entry.linkUrl.isNotBlank()) append("\n\n").append(entry.linkUrl)
    }

    val refs = LocalMediaStorage.parsePhotoRefs(entry.photoPathsJson, entry.imageUri)
    val allPhotosOnly = refs.all { LocalMediaStorage.isImageRef(it) }
    val photoUris = ArrayList(refs.mapNotNull { LocalMediaStorage.toShareUri(context, it) })

    val intent = if (photoUris.size > 1) {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = if (allPhotosOnly) "image/*" else "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, photoUris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra(Intent.EXTRA_TEXT, message)
            `package` = "org.telegram.messenger"
        }
    } else if (photoUris.size == 1) {
        val singleMime = LocalMediaStorage.mimeTypeForRef(refs.firstOrNull())
        Intent(Intent.ACTION_SEND).apply {
            type = singleMime
            putExtra(Intent.EXTRA_STREAM, photoUris.first())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra(Intent.EXTRA_TEXT, message)
            `package` = "org.telegram.messenger"
        }
    } else {
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            `package` = "org.telegram.messenger"
        }
    }

    runCatching {
        context.startActivity(intent)
    }.onFailure {
        val fallback = Intent(intent).apply { `package` = null }
        runCatching {
            context.startActivity(Intent.createChooser(fallback, "Отправить событие в Telegram"))
        }
    }
}
