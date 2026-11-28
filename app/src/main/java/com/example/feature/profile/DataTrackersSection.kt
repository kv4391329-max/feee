package com.example.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalAppLanguage
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.ModernSlider
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.tr
import com.example.data.local.BadHabitEntity
import com.example.data.local.BadHabitLogEntity
import com.example.data.local.DailyActivityEntity
import com.example.data.local.DailySleepEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DataBmiCard(
    latestWeightKg: Double?,
    heightCmStr: String,
    onUpdateHeight: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val tokens = LocalMcTheme.current
    val lang = LocalAppLanguage.current
    var heightDraft by remember(heightCmStr) { mutableStateOf(heightCmStr) }
    val heightCm = heightCmStr.replace(',', '.').toDoubleOrNull()
        ?.takeIf { it in 90.0..250.0 }

    val bmi = remember(latestWeightKg, heightCm) {
        if (latestWeightKg != null && latestWeightKg > 20.0 && heightCm != null) {
            val hMeters = heightCm / 100.0
            latestWeightKg / (hMeters * hMeters)
        } else null
    }

    val (categoryText, badgeColor) = when {
        bmi == null -> tr("Не рассчитан", "Not calculated") to tokens.textMuted
        bmi < 18.5 -> tr("Недостаточный вес", "Underweight") to tokens.accent
        bmi < 25.0 -> tr("Норма", "Normal weight") to tokens.success
        bmi < 30.0 -> tr("Избыточный вес", "Overweight") to tokens.warning
        else -> tr("Ожирение", "Obesity") to tokens.danger
    }

    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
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
                    Icon(Icons.Rounded.MonitorHeart, contentDescription = null, tint = tokens.accent)
                    Text(
                        text = tr("ИМТ (Индекс массы тела)", "BMI (Body Mass Index)"),
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = categoryText,
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (bmi != null) {
                Text(
                    text = "%.1f".format(Locale.US, bmi),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = MonoTabularFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = tokens.textPrimary
                )
                val normPos = ((bmi.toFloat() - 15f) / 25f).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { normPos },
                    color = badgeColor,
                    trackColor = tokens.cardBorder.copy(alpha = 0.4f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                )
                Text(
                    text = tr(
                        "Шкала ВОЗ: <18.5 дефицит · 18.5–24.9 норма · 25–29.9 избыток · ≥30 ожирение",
                        "WHO scale: <18.5 underweight · 18.5–24.9 normal · 25–29.9 overweight · ≥30 obesity"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary
                )
            } else {
                Text(
                    text = tr(
                        "Укажите рост ниже и запишите вес — ИМТ рассчитается автоматически.",
                        "Enter your height below and log your weight to calculate BMI automatically."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = heightDraft,
                    onValueChange = { heightDraft = it.filter { ch -> ch.isDigit() } },
                    label = { Text(tr("Рост (см)", "Height (cm)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("data_bmi_height_input")
                )
                GlassButton(
                    text = tr("Сохранить", "Save"),
                    onClick = {
                        val clean = heightDraft.trim()
                        val parsed = clean.toIntOrNull()
                        if (clean.isEmpty() || (parsed != null && parsed in 90..250)) {
                            onUpdateHeight(clean)
                            onShowMessage(tr(lang, "Рост обновлён", "Height updated"))
                        } else {
                            onShowMessage(tr(lang, "Укажите рост от 90 до 250 см", "Enter height between 90 and 250 cm"))
                        }
                    },
                    modifier = Modifier.testTag("data_bmi_save_height_button")
                )
            }
        }
    }
}

@Composable
fun BadHabitsTrackerCard(
    badHabits: List<BadHabitEntity>,
    badHabitLogs: List<BadHabitLogEntity>,
    onUpsertBadHabit: (BadHabitEntity) -> Unit,
    onDeleteBadHabit: (BadHabitEntity) -> Unit,
    onSetDayStatus: (habitId: Long, epochDay: Long, relapsed: Boolean, note: String) -> Unit,
    onClearDayLog: (habitId: Long, epochDay: Long) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val tokens = LocalMcTheme.current
    val lang = LocalAppLanguage.current
    val todayEpoch = remember { LocalDate.now().toEpochDay() }
    var showAddDialog by remember { mutableStateOf(false) }

    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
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
                    Icon(Icons.Rounded.Block, contentDescription = null, tint = tokens.accent)
                    Text(
                        text = tr("Вредные привычки (${badHabits.size})", "Bad habits (${badHabits.size})"),
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                }
                GlassButton(
                    text = tr("Добавить", "Add"),
                    icon = Icons.Rounded.Add,
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("data_add_bad_habit_button")
                )
            }

            if (badHabits.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.Block,
                    title = tr("Список привычек пуст", "No bad habits tracked"),
                    description = tr(
                        "Добавьте привычку, от которой хотите отказаться, чтобы вести серию чистых дней.",
                        "Add a habit you want to quit to track your clean-day streak."
                    )
                )
            } else {
                badHabits.forEach { habit ->
                    val habitLogs = remember(badHabitLogs, habit.id) {
                        badHabitLogs.filter { it.habitId == habit.id }
                    }
                    val lastRelapseDay = habitLogs
                        .filter { it.relapsed }
                        .maxOfOrNull { it.epochDay }
                    val baseDay = maxOf(habit.quitEpochDay, lastRelapseDay ?: habit.quitEpochDay)
                    val cleanDays = (todayEpoch - baseDay).coerceAtLeast(0L)
                    val todayLog = habitLogs.find { it.epochDay == todayEpoch }
                    val relapsesCount = habitLogs.count { it.relapsed }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = tokens.cardSurface,
                        border = BorderStroke(1.dp, tokens.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = habit.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = tr(
                                            "Чистых дней: $cleanDays · Срывов: $relapsesCount",
                                            "Clean days: $cleanDays · Relapses: $relapsesCount"
                                        ),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoTabularFontFamily),
                                        color = if (todayLog?.relapsed == true) tokens.danger else tokens.success
                                    )
                                    if (habit.note.isNotBlank()) {
                                        Text(
                                            text = habit.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        onDeleteBadHabit(habit)
                                        onShowMessage(tr(lang, "Привычка удалена", "Habit deleted"))
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = tr("Удалить привычку", "Delete habit"),
                                        tint = tokens.textMuted
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val cleanSelected = todayLog != null && !todayLog.relapsed
                                val relapseSelected = todayLog?.relapsed == true
                                GlassChip(
                                    label = tr("Чистый день", "Clean today"),
                                    selected = cleanSelected,
                                    onClick = {
                                        if (cleanSelected) {
                                            onClearDayLog(habit.id, todayEpoch)
                                        } else {
                                            onSetDayStatus(habit.id, todayEpoch, false, "")
                                        }
                                    }
                                )
                                GlassChip(
                                    label = tr("Был срыв", "Relapse"),
                                    selected = relapseSelected,
                                    onClick = {
                                        if (relapseSelected) {
                                            onClearDayLog(habit.id, todayEpoch)
                                        } else {
                                            onSetDayStatus(habit.id, todayEpoch, true, "")
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var daysAgoOffset by remember { mutableIntStateOf(0) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(tr("Новая вредная привычка", "New bad habit")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(tr("Название (например: Сахар, Курение)", "Name (e.g. Sugar, Smoking)")) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("data_bad_habit_title_input")
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(tr("Триггер или заметка", "Trigger or note")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = tr("Начало отсчёта:", "Start tracking from:"),
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip(
                            label = tr("Сегодня", "Today"),
                            selected = daysAgoOffset == 0,
                            onClick = { daysAgoOffset = 0 }
                        )
                        GlassChip(
                            label = tr("Вчера", "Yesterday"),
                            selected = daysAgoOffset == 1,
                            onClick = { daysAgoOffset = 1 }
                        )
                        GlassChip(
                            label = tr("7 дн. назад", "7d ago"),
                            selected = daysAgoOffset == 7,
                            onClick = { daysAgoOffset = 7 }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = title.trim()
                        if (clean.isNotEmpty()) {
                            onUpsertBadHabit(
                                BadHabitEntity(
                                    title = clean,
                                    quitEpochDay = todayEpoch - daysAgoOffset,
                                    note = note.trim()
                                )
                            )
                            showAddDialog = false
                            onShowMessage(tr(lang, "Привычка добавлена", "Habit added"))
                        }
                    },
                    modifier = Modifier.testTag("data_bad_habit_save_button")
                ) {
                    Text(tr("Добавить", "Add"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(tr("Отмена", "Cancel"))
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyActivityCard(
    entries: List<DailyActivityEntity>,
    onUpsertActivity: (DailyActivityEntity) -> Unit,
    onDeleteActivity: (DailyActivityEntity) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val tokens = LocalMcTheme.current
    val lang = LocalAppLanguage.current
    val todayEpoch = remember { LocalDate.now().toEpochDay() }
    var selectedEpochDay by remember { mutableLongStateOf(todayEpoch) }

    val existingForDay = remember(entries, selectedEpochDay) {
        entries.find { it.epochDay == selectedEpochDay }
    }

    var activityType by remember(selectedEpochDay, existingForDay) {
        mutableStateOf(existingForDay?.activityType.orEmpty())
    }
    var durationDraft by remember(selectedEpochDay, existingForDay) {
        mutableStateOf(existingForDay?.durationMinutes?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var stepsDraft by remember(selectedEpochDay, existingForDay) {
        mutableStateOf(existingForDay?.steps?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var intensity by remember(selectedEpochDay, existingForDay) {
        mutableIntStateOf(existingForDay?.intensity ?: 3)
    }
    var noteDraft by remember(selectedEpochDay, existingForDay) {
        mutableStateOf(existingForDay?.note.orEmpty())
    }

    val presetActivities = remember(lang) {
        listOf(
            tr(lang, "Ходьба", "Walking"),
            tr(lang, "Бег", "Running"),
            tr(lang, "Силовая", "Strength"),
            tr(lang, "Велосипед", "Cycling"),
            tr(lang, "Растяжка", "Stretching")
        )
    }

    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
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
                    Icon(Icons.Rounded.DirectionsRun, contentDescription = null, tint = tokens.accent)
                    Text(
                        text = tr("Физическая активность", "Physical activity"),
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                }
                if (existingForDay != null) {
                    IconButton(
                        onClick = {
                            onDeleteActivity(existingForDay)
                            onShowMessage(tr(lang, "Запись активности удалена", "Activity entry deleted"))
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = tr("Удалить запись за день", "Delete day entry"),
                            tint = tokens.textMuted
                        )
                    }
                }
            }

            DataDayNavigator(
                selectedEpochDay = selectedEpochDay,
                todayEpoch = todayEpoch,
                hasEntry = existingForDay != null,
                onChangeDay = { selectedEpochDay = it }
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presetActivities.forEach { preset ->
                    GlassChip(
                        label = preset,
                        selected = activityType.equals(preset, ignoreCase = true),
                        onClick = { activityType = preset }
                    )
                }
            }

            OutlinedTextField(
                value = activityType,
                onValueChange = { activityType = it },
                label = { Text(tr("Вид активности", "Activity type")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = durationDraft,
                    onValueChange = { durationDraft = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text(tr("Длительность (мин)", "Duration (min)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = stepsDraft,
                    onValueChange = { stepsDraft = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text(tr("Шаги", "Steps")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = tr("Интенсивность: $intensity / 5", "Intensity: $intensity / 5"),
                style = MaterialTheme.typography.labelLarge,
                color = tokens.textSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..5).forEach { level ->
                    GlassChip(
                        label = level.toString(),
                        selected = intensity == level,
                        onClick = { intensity = level }
                    )
                }
            }

            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it },
                label = { Text(tr("Комментарий", "Note")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            GlassButton(
                text = if (existingForDay == null) tr("Сохранить активность", "Save activity") else tr("Обновить запись", "Update entry"),
                icon = Icons.Rounded.CheckCircle,
                primary = true,
                onClick = {
                    val duration = durationDraft.toIntOrNull() ?: 0
                    val steps = stepsDraft.toIntOrNull() ?: 0
                    val cleanType = activityType.trim()
                    if (cleanType.isEmpty() && duration == 0 && steps == 0) {
                        onShowMessage(tr(lang, "Укажите вид активности, минуты или шаги", "Enter activity type, minutes or steps"))
                        return@GlassButton
                    }
                    onUpsertActivity(
                        DailyActivityEntity(
                            epochDay = selectedEpochDay,
                            activityType = cleanType.ifEmpty { tr(lang, "Тренировка", "Workout") },
                            durationMinutes = duration,
                            steps = steps,
                            intensity = intensity,
                            note = noteDraft.trim(),
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    )
                    onShowMessage(tr(lang, "Активность сохранена", "Activity saved"))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("data_save_activity_button")
            )

            val recent = remember(entries) { entries.take(5) }
            if (recent.isEmpty()) {
                Text(
                    text = tr("Ежедневных записей активности пока нет.", "No daily activity entries yet."),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted
                )
            } else {
                Text(
                    text = tr("Недавние дни:", "Recent days:"),
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.textSecondary
                )
                recent.forEach { item ->
                    val labelDate = formatDataEpochDay(item.epochDay, todayEpoch, lang)
                    val details = buildString {
                        if (item.activityType.isNotBlank()) append(item.activityType)
                        if (item.durationMinutes > 0) append(" · ${item.durationMinutes} ${tr(lang, "мин", "min")}")
                        if (item.steps > 0) append(" · ${item.steps} ${tr(lang, "шаг.", "steps")}")
                        append(" · ${item.intensity}/5")
                    }
                    Text(
                        text = "$labelDate — $details",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun DailySleepCard(
    entries: List<DailySleepEntity>,
    onUpsertSleep: (DailySleepEntity) -> Unit,
    onDeleteSleep: (DailySleepEntity) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val tokens = LocalMcTheme.current
    val lang = LocalAppLanguage.current
    val todayEpoch = remember { LocalDate.now().toEpochDay() }
    var selectedEpochDay by remember { mutableLongStateOf(todayEpoch) }

    val existingForDay = remember(entries, selectedEpochDay) {
        entries.find { it.epochDay == selectedEpochDay }
    }

    var sleepHours by remember(selectedEpochDay, existingForDay) {
        mutableStateOf((existingForDay?.sleepHours ?: 7.5).toFloat().coerceIn(2f, 14f))
    }
    var qualityRating by remember(selectedEpochDay, existingForDay) {
        mutableIntStateOf(existingForDay?.qualityRating ?: 4)
    }
    var noteDraft by remember(selectedEpochDay, existingForDay) {
        mutableStateOf(existingForDay?.note.orEmpty())
    }

    val qualityLabels = remember(lang) {
        mapOf(
            1 to tr(lang, "1 · Тяжело", "1 · Poor"),
            2 to tr(lang, "2 · Слабо", "2 · Fair"),
            3 to tr(lang, "3 · Средне", "3 · Okay"),
            4 to tr(lang, "4 · Хорошо", "4 · Good"),
            5 to tr(lang, "5 · Отлично", "5 · Great")
        )
    }

    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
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
                    Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = tokens.accent)
                    Text(
                        text = tr("Качество сна", "Sleep quality"),
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary
                    )
                }
                if (existingForDay != null) {
                    IconButton(
                        onClick = {
                            onDeleteSleep(existingForDay)
                            onShowMessage(tr(lang, "Запись сна удалена", "Sleep entry deleted"))
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = tr("Удалить запись сна", "Delete sleep entry"),
                            tint = tokens.textMuted
                        )
                    }
                }
            }

            DataDayNavigator(
                selectedEpochDay = selectedEpochDay,
                todayEpoch = todayEpoch,
                hasEntry = existingForDay != null,
                onChangeDay = { selectedEpochDay = it }
            )

            Text(
                text = tr(
                    "Продолжительность сна: %.1f ч",
                    "Sleep duration: %.1f h"
                ).format(Locale.US, sleepHours),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoTabularFontFamily),
                color = tokens.textPrimary
            )
            ModernSlider(
                value = sleepHours,
                onValueChange = { raw ->
                    sleepHours = (kotlin.math.round(raw * 2f) / 2f).coerceIn(2f, 14f)
                },
                valueRange = 2f..14f
            )

            Text(
                text = tr("Оценка качества: ${qualityLabels[qualityRating]}", "Quality score: ${qualityLabels[qualityRating]}"),
                style = MaterialTheme.typography.labelLarge,
                color = tokens.textSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..5).forEach { q ->
                    GlassChip(
                        label = q.toString(),
                        selected = qualityRating == q,
                        onClick = { qualityRating = q }
                    )
                }
            }

            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it },
                label = { Text(tr("Самочувствие утром", "Morning note")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            GlassButton(
                text = if (existingForDay == null) tr("Сохранить сон", "Save sleep") else tr("Обновить сон", "Update sleep"),
                icon = Icons.Rounded.CheckCircle,
                primary = true,
                onClick = {
                    onUpsertSleep(
                        DailySleepEntity(
                            epochDay = selectedEpochDay,
                            sleepHours = sleepHours.toDouble(),
                            qualityRating = qualityRating,
                            note = noteDraft.trim(),
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    )
                    onShowMessage(tr(lang, "Запись сна сохранена", "Sleep entry saved"))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("data_save_sleep_button")
            )

            val recent = remember(entries) { entries.take(5) }
            if (recent.isEmpty()) {
                Text(
                    text = tr("Записей сна пока нет.", "No sleep entries yet."),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted
                )
            } else {
                Text(
                    text = tr("Недавний сон:", "Recent sleep:"),
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.textSecondary
                )
                recent.forEach { item ->
                    val labelDate = formatDataEpochDay(item.epochDay, todayEpoch, lang)
                    Text(
                        text = "$labelDate — ${"%.1f".format(Locale.US, item.sleepHours)} ${tr(lang, "ч", "h")} · ${item.qualityRating}/5${if (item.note.isNotBlank()) " · ${item.note}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun DataDayNavigator(
    selectedEpochDay: Long,
    todayEpoch: Long,
    hasEntry: Boolean,
    onChangeDay: (Long) -> Unit
) {
    val tokens = LocalMcTheme.current
    val lang = LocalAppLanguage.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onChangeDay(selectedEpochDay - 1L) },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = tr("Предыдущий день", "Previous day"),
                    tint = tokens.textPrimary
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatDataEpochDay(selectedEpochDay, todayEpoch, lang),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = tokens.textPrimary
                )
                Text(
                    text = if (hasEntry) tr("Заполнено", "Logged") else tr("Не заполнено", "Not logged"),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasEntry) tokens.success else tokens.textMuted
                )
            }
            IconButton(
                onClick = { if (selectedEpochDay < todayEpoch) onChangeDay(selectedEpochDay + 1L) },
                enabled = selectedEpochDay < todayEpoch,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = tr("Следующий день", "Next day"),
                    tint = if (selectedEpochDay < todayEpoch) tokens.textPrimary else tokens.textMuted
                )
            }
        }
    }
}

private fun formatDataEpochDay(epochDay: Long, todayEpoch: Long, lang: String): String {
    return when (epochDay) {
        todayEpoch -> tr(lang, "Сегодня", "Today")
        todayEpoch - 1L -> tr(lang, "Вчера", "Yesterday")
        else -> LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    }
}
