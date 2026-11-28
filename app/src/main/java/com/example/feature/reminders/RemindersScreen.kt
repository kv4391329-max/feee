package com.example.feature.reminders

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.SectionHeader
import com.example.data.local.ReminderEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun RemindersScreen(
    reminders: List<ReminderEntity>,
    onUpsertReminder: (ReminderEntity) -> Unit,
    onToggleReminderDone: (ReminderEntity) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalMcTheme.current
    val todayEpoch = remember { LocalDate.now().toEpochDay() }

    var quickTitle by remember { mutableStateOf("") }
    var quickNotes by remember { mutableStateOf("") }
    var quickPriority by remember { mutableIntStateOf(1) }
    var quickDueOffset by remember { mutableStateOf<Long?>(0L) } // 0 = Сегодня, 1 = Завтра, null = Без срока
    var quickNotifyEnabled by remember { mutableStateOf(false) }
    var quickNotifyHour by remember { mutableIntStateOf(9) }
    var quickNotifyMinute by remember { mutableIntStateOf(0) }

    var filterMode by remember { mutableIntStateOf(0) } // 0 = Активные, 1 = Выполненные, 2 = Все
    var editingReminder by remember { mutableStateOf<ReminderEntity?>(null) }

    var pendingPermCallback by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        pendingPermCallback?.invoke(granted)
        pendingPermCallback = null
    }

    fun requestNotificationToggle(wantEnable: Boolean, onResult: (Boolean) -> Unit) {
        if (!wantEnable) {
            onResult(false)
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            onResult(true)
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            onResult(true)
        } else {
            pendingPermCallback = onResult
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val activeCount = remember(reminders) { reminders.count { !it.isDone } }
    val doneCount = remember(reminders) { reminders.count { it.isDone } }

    val filtered = remember(reminders, filterMode) {
        val base = when (filterMode) {
            0 -> reminders.filter { !it.isDone }
            1 -> reminders.filter { it.isDone }
            else -> reminders
        }
        base.sortedWith(
            compareBy<ReminderEntity> { it.isDone }
                .thenByDescending { it.priority }
                .thenBy { it.dueEpochDay ?: Long.MAX_VALUE }
                .thenByDescending { it.createdAtMillis }
        )
    }

    @Composable
    fun ComposerCard(cardModifier: Modifier = Modifier) {
        GlassCard(elevated = true, modifier = cardModifier) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Новая задача",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary
                )
                OutlinedTextField(
                    value = quickTitle,
                    onValueChange = { quickTitle = it },
                    label = { Text("Что нужно сделать?") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_input")
                )
                OutlinedTextField(
                    value = quickNotes,
                    onValueChange = { quickNotes = it },
                    label = { Text("Детали (необязательно)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassChip(
                        label = "Сегодня",
                        selected = quickDueOffset == 0L,
                        onClick = { quickDueOffset = 0L }
                    )
                    GlassChip(
                        label = "Завтра",
                        selected = quickDueOffset == 1L,
                        onClick = { quickDueOffset = 1L }
                    )
                    GlassChip(
                        label = "Без срока",
                        selected = quickDueOffset == null,
                        onClick = { quickDueOffset = null }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassChip(
                        label = "Низкий",
                        selected = quickPriority == 0,
                        onClick = { quickPriority = 0 }
                    )
                    GlassChip(
                        label = "Обычный",
                        selected = quickPriority == 1,
                        onClick = { quickPriority = 1 }
                    )
                    GlassChip(
                        label = "Высокий",
                        selected = quickPriority == 2,
                        onClick = { quickPriority = 2 }
                    )
                }

                ReminderNotificationConfigBlock(
                    notifyEnabled = quickNotifyEnabled,
                    notifyHour = quickNotifyHour,
                    notifyMinute = quickNotifyMinute,
                    onToggleNotify = { wantEnable ->
                        requestNotificationToggle(wantEnable) { granted ->
                            quickNotifyEnabled = granted
                        }
                    },
                    onChangeTime = { h, m ->
                        quickNotifyHour = h
                        quickNotifyMinute = m
                    },
                    testTagPrefix = "reminder_composer"
                )

                GlassButton(
                    text = if (quickNotifyEnabled) {
                        "Добавить · уведомление %02d:%02d".format(quickNotifyHour, quickNotifyMinute)
                    } else {
                        "Добавить напоминание"
                    },
                    icon = Icons.Rounded.Add,
                    primary = true,
                    onClick = {
                        val clean = quickTitle.trim()
                        if (clean.isNotEmpty()) {
                            onUpsertReminder(
                                ReminderEntity(
                                    title = clean,
                                    notes = quickNotes.trim(),
                                    dueEpochDay = quickDueOffset?.let { todayEpoch + it },
                                    priority = quickPriority,
                                    notifyEnabled = quickNotifyEnabled,
                                    notifyHour = quickNotifyHour,
                                    notifyMinute = quickNotifyMinute
                                )
                            )
                            quickTitle = ""
                            quickNotes = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_add_button")
                )
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 780.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeader(
                        title = "Напоминания",
                        subtitle = "To-Do список дел, приоритеты и точные пуш-уведомления"
                    )
                    ComposerCard(cardModifier = Modifier.fillMaxWidth())
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    item(key = "rem_filters") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                GlassChip(
                                    label = "Активные ($activeCount)",
                                    selected = filterMode == 0,
                                    onClick = { filterMode = 0 }
                                )
                            }
                            item {
                                GlassChip(
                                    label = "Выполненные ($doneCount)",
                                    selected = filterMode == 1,
                                    onClick = { filterMode = 1 }
                                )
                            }
                            item {
                                GlassChip(
                                    label = "Все (${reminders.size})",
                                    selected = filterMode == 2,
                                    onClick = { filterMode = 2 }
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item(key = "rem_empty") {
                            EmptyStateCard(
                                icon = McIcons.Reminders,
                                title = if (filterMode == 1) "Выполненных задач пока нет" else "Список напоминаний пуст",
                                description = "Добавьте задачу слева и при необходимости включите точное время уведомления."
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { item ->
                            ReminderRowCard(
                                item = item,
                                todayEpoch = todayEpoch,
                                onToggle = { onToggleReminderDone(item) },
                                onEdit = { editingReminder = item },
                                onDelete = { onDeleteReminder(item) }
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "rem_header") {
                    SectionHeader(
                        title = "Напоминания",
                        subtitle = "Быстрый To-Do список дел и уведомления"
                    )
                }

                item(key = "rem_composer") {
                    ComposerCard(cardModifier = Modifier.fillMaxWidth())
                }

                item(key = "rem_filters") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            GlassChip(
                                label = "Активные ($activeCount)",
                                selected = filterMode == 0,
                                onClick = { filterMode = 0 }
                            )
                        }
                        item {
                            GlassChip(
                                label = "Выполненные ($doneCount)",
                                selected = filterMode == 1,
                                onClick = { filterMode = 1 }
                            )
                        }
                        item {
                            GlassChip(
                                label = "Все (${reminders.size})",
                                selected = filterMode == 2,
                                onClick = { filterMode = 2 }
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "rem_empty") {
                        EmptyStateCard(
                            icon = McIcons.Reminders,
                            title = if (filterMode == 1) "Выполненных задач пока нет" else "Список напоминаний пуст",
                            description = "Добавьте дело выше — важные задачи появятся и на главном экране."
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { item ->
                        ReminderRowCard(
                            item = item,
                            todayEpoch = todayEpoch,
                            onToggle = { onToggleReminderDone(item) },
                            onEdit = { editingReminder = item },
                            onDelete = { onDeleteReminder(item) }
                        )
                    }
                }
            }
        }
    }

    editingReminder?.let { current ->
        var titleDraft by remember(current.id) { mutableStateOf(current.title) }
        var notesDraft by remember(current.id) { mutableStateOf(current.notes) }
        var prioDraft by remember(current.id) { mutableIntStateOf(current.priority) }
        var dueDraft by remember(current.id) { mutableStateOf(current.dueEpochDay) }
        var notifyDraft by remember(current.id) { mutableStateOf(current.notifyEnabled) }
        var notifyHourDraft by remember(current.id) { mutableIntStateOf(current.notifyHour) }
        var notifyMinuteDraft by remember(current.id) { mutableIntStateOf(current.notifyMinute) }

        AlertDialog(
            onDismissRequest = { editingReminder = null },
            title = { Text("Редактировать задачу") },
            text = {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        label = { Text("Название") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notesDraft,
                        onValueChange = { notesDraft = it },
                        label = { Text("Заметка") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlassChip(label = "Сегодня", selected = dueDraft == todayEpoch, onClick = { dueDraft = todayEpoch })
                        GlassChip(label = "Завтра", selected = dueDraft == todayEpoch + 1, onClick = { dueDraft = todayEpoch + 1 })
                        GlassChip(label = "Без срока", selected = dueDraft == null, onClick = { dueDraft = null })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlassChip(label = "Низкий", selected = prioDraft == 0, onClick = { prioDraft = 0 })
                        GlassChip(label = "Обычный", selected = prioDraft == 1, onClick = { prioDraft = 1 })
                        GlassChip(label = "Высокий", selected = prioDraft == 2, onClick = { prioDraft = 2 })
                    }
                    ReminderNotificationConfigBlock(
                        notifyEnabled = notifyDraft,
                        notifyHour = notifyHourDraft,
                        notifyMinute = notifyMinuteDraft,
                        onToggleNotify = { wantEnable ->
                            requestNotificationToggle(wantEnable) { granted ->
                                notifyDraft = granted
                            }
                        },
                        onChangeTime = { h, m ->
                            notifyHourDraft = h
                            notifyMinuteDraft = m
                        },
                        testTagPrefix = "reminder_edit"
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = titleDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            onUpsertReminder(
                                current.copy(
                                    title = trimmed,
                                    notes = notesDraft.trim(),
                                    priority = prioDraft,
                                    dueEpochDay = dueDraft,
                                    notifyEnabled = notifyDraft,
                                    notifyHour = notifyHourDraft,
                                    notifyMinute = notifyMinuteDraft
                                )
                            )
                            editingReminder = null
                        }
                    }
                ) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { editingReminder = null }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun ReminderNotificationConfigBlock(
    notifyEnabled: Boolean,
    notifyHour: Int,
    notifyMinute: Int,
    onToggleNotify: (Boolean) -> Unit,
    onChangeTime: (Int, Int) -> Unit,
    testTagPrefix: String
) {
    val tokens = LocalMcTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (notifyEnabled) tokens.accent.copy(alpha = 0.12f) else tokens.cardSurface,
        border = BorderStroke(
            1.dp,
            if (notifyEnabled) tokens.accent.copy(alpha = 0.45f) else tokens.cardBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (notifyEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                        contentDescription = null,
                        tint = if (notifyEnabled) tokens.accent else tokens.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Отправить уведомление",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = if (notifyEnabled) "В %02d:%02d по расписанию".format(notifyHour, notifyMinute) else "Без пуш-уведомления",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (notifyEnabled) tokens.accent else tokens.textMuted
                        )
                    }
                }
                Switch(
                    checked = notifyEnabled,
                    onCheckedChange = onToggleNotify,
                    modifier = Modifier.testTag("${testTagPrefix}_notify_switch")
                )
            }

            AnimatedVisibility(visible = notifyEnabled) {
                var hourDraft by remember { mutableStateOf("%02d".format(notifyHour)) }
                var minuteDraft by remember { mutableStateOf("%02d".format(notifyMinute)) }

                LaunchedEffect(notifyHour) {
                    if (hourDraft.toIntOrNull() != notifyHour) {
                        hourDraft = "%02d".format(notifyHour)
                    }
                }
                LaunchedEffect(notifyMinute) {
                    if (minuteDraft.toIntOrNull() != notifyMinute) {
                        minuteDraft = "%02d".format(notifyMinute)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val presets = listOf(9 to 0, 12 to 0, 15 to 0, 18 to 0, 21 to 0)
                        items(presets) { (h, m) ->
                            val selected = notifyHour == h && notifyMinute == m
                            GlassChip(
                                label = "%02d:%02d".format(h, m),
                                selected = selected,
                                onClick = { onChangeTime(h, m) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = hourDraft,
                            onValueChange = { raw ->
                                val digits = raw.filter { ch -> ch.isDigit() }.take(2)
                                hourDraft = digits
                                digits.toIntOrNull()?.takeIf { it in 0..23 }?.let { h ->
                                    onChangeTime(h, notifyMinute)
                                }
                            },
                            label = { Text("Часы (0–23)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MonoTabularFontFamily,
                                textAlign = TextAlign.Center
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("${testTagPrefix}_hour_input")
                        )
                        Text(
                            text = ":",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = MonoTabularFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = tokens.textSecondary
                        )
                        OutlinedTextField(
                            value = minuteDraft,
                            onValueChange = { raw ->
                                val digits = raw.filter { ch -> ch.isDigit() }.take(2)
                                minuteDraft = digits
                                digits.toIntOrNull()?.takeIf { it in 0..59 }?.let { m ->
                                    onChangeTime(notifyHour, m)
                                }
                            },
                            label = { Text("Минуты (0–59)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MonoTabularFontFamily,
                                textAlign = TextAlign.Center
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("${testTagPrefix}_minute_input")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderRowCard(
    item: ReminderEntity,
    todayEpoch: Long,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = LocalMcTheme.current
    val bgColor by animateColorAsState(
        targetValue = if (item.isDone) tokens.success.copy(alpha = 0.12f) else tokens.cardSurfaceElevated,
        animationSpec = tween(220),
        label = "rem_row_bg"
    )
    val prioColor = when (item.priority) {
        2 -> tokens.danger
        0 -> tokens.textMuted
        else -> tokens.accent
    }
    val prioLabel = when (item.priority) {
        2 -> "Высокий"
        0 -> "Низкий"
        else -> "Обычный"
    }
    val dueLabel = remember(item.dueEpochDay, todayEpoch) {
        when (val d = item.dueEpochDay) {
            null -> "Без срока"
            todayEpoch -> "Сегодня"
            todayEpoch + 1 -> "Завтра"
            else -> {
                val date = LocalDate.ofEpochDay(d)
                val formatted = date.format(DateTimeFormatter.ofPattern("d MMM", Locale("ru")))
                if (d < todayEpoch) "Просрочено ($formatted)" else formatted
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(1.dp, if (item.isDone) tokens.success.copy(alpha = 0.45f) else tokens.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onEdit)
            .testTag("reminder_item_${item.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onToggle,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("reminder_toggle_${item.id}")
            ) {
                Icon(
                    imageVector = if (item.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (item.isDone) "Отменить выполнение" else "Отметить выполненным",
                    tint = if (item.isDone) tokens.success else prioColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (item.isDone) tokens.textMuted else tokens.textPrimary,
                    textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.notes.isNotBlank()) {
                    Text(
                        text = item.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(prioColor.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = prioLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = prioColor
                        )
                    }
                    Text(
                        text = dueLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                        color = if (!item.isDone && item.dueEpochDay != null && item.dueEpochDay < todayEpoch) tokens.danger else tokens.textSecondary
                    )
                    if (item.notifyEnabled && !item.isDone) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(tokens.accent.copy(alpha = 0.14f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = "Уведомление включено",
                                tint = tokens.accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "%02d:%02d".format(item.notifyHour, item.notifyMinute),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoTabularFontFamily),
                                color = tokens.accent
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Удалить задачу",
                    tint = tokens.textMuted
                )
            }
        }
    }
}
