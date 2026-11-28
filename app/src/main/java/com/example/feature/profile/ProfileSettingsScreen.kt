package com.example.feature.profile

import android.app.Activity
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalAppLanguage
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.tr
import com.example.core.model.AiProviderMode
import com.example.core.model.AtmosphereConfig
import com.example.core.model.FocusSettings
import com.example.core.model.NotificationSettings
import com.example.core.model.UserProfile
import com.example.data.local.BadHabitEntity
import com.example.data.local.BadHabitLogEntity
import com.example.data.local.DailyActivityEntity
import com.example.data.local.DailySleepEntity
import com.example.data.local.WeightEntryEntity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ProfileSettingsScreen(
    initialTab: Int = 0, // 0 = Профиль, 1 = Данные, 2 = Настройки
    profile: UserProfile,
    weightEntries: List<WeightEntryEntity>,
    badHabits: List<BadHabitEntity> = emptyList(),
    badHabitLogs: List<BadHabitLogEntity> = emptyList(),
    dailyActivities: List<DailyActivityEntity> = emptyList(),
    dailySleeps: List<DailySleepEntity> = emptyList(),
    atmosphere: AtmosphereConfig,
    focusSettings: FocusSettings,
    notificationSettings: NotificationSettings,
    aiProvider: AiProviderMode,
    geminiApiKey: String,
    geminiModel: String,
    openAiApiKey: String,
    openAiModel: String,
    telegramBotToken: String,
    telegramChatId: String,
    appUpdateUrl: String,
    onSaveAppUpdateUrl: (String) -> Unit,
    onUpdateProfile: (UserProfile) -> Unit,
    onUpsertWeightEntry: (WeightEntryEntity) -> Unit,
    onDeleteWeightEntry: (WeightEntryEntity) -> Unit,
    onUpsertBadHabit: (BadHabitEntity) -> Unit = {},
    onDeleteBadHabit: (BadHabitEntity) -> Unit = {},
    onSetBadHabitDayStatus: (Long, Long, Boolean, String) -> Unit = { _, _, _, _ -> },
    onClearBadHabitDayLog: (Long, Long) -> Unit = { _, _ -> },
    onUpsertDailyActivity: (DailyActivityEntity) -> Unit = {},
    onDeleteDailyActivity: (DailyActivityEntity) -> Unit = {},
    onUpsertDailySleep: (DailySleepEntity) -> Unit = {},
    onDeleteDailySleep: (DailySleepEntity) -> Unit = {},
    onUpdateAtmosphere: (AtmosphereConfig) -> Unit,
    onUpdateFocusSettings: (FocusSettings) -> Unit,
    onUpdateNotifications: (NotificationSettings) -> Unit,
    onSetAiProvider: (AiProviderMode) -> Unit,
    onSaveGeminiConfig: (String, String) -> Unit,
    onSaveOpenAiConfig: (String, String) -> Unit,
    onSaveTelegramBotConfig: (String, String) -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = LocalMcTheme.current
    val lang = LocalAppLanguage.current
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    var selectedSettingsCategory by remember { mutableStateOf(SettingsCategory.ALL) }
    var expandedAppearance by remember { mutableStateOf(false) }
    var expandedModes by remember { mutableStateOf(false) }
    var expandedIntegrations by remember { mutableStateOf(false) }
    var expandedSystem by remember { mutableStateOf(false) }

    var name by remember(profile.name) { mutableStateOf(profile.name) }
    var weight by remember(profile.weightKg) { mutableStateOf(profile.weightKg) }
    var targetWeight by remember(profile.targetWeightKg) { mutableStateOf(profile.targetWeightKg) }
    var height by remember(profile.heightCm) { mutableStateOf(profile.heightCm) }
    var age by remember(profile.age) { mutableStateOf(profile.age) }
    var gender by remember(profile.gender) { mutableStateOf(profile.gender) }
    var telegramChannel by remember(profile.telegramChannel) { mutableStateOf(profile.telegramChannel) }

    var newWeightInput by remember { mutableStateOf("") }
    var newWeightNote by remember { mutableStateOf("") }

    val ringtonePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri = res.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            onUpdateNotifications(notificationSettings.copy(soundUri = uri?.toString()))
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onUpdateNotifications(notificationSettings.copy(enabled = granted))
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        uri?.let(onExportBackup)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let(onImportBackup)
    }

    val latestWeightKg = weightEntries.firstOrNull()?.weightKg
        ?: profile.weightKg.replace(',', '.').toDoubleOrNull()
    val targetWeightVal = profile.targetWeightKg.replace(',', '.').toDoubleOrNull()
    val weightDateFormatter = remember { DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm") }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 1120.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "prof_header") {
            SectionHeader(
                title = when (activeTab) {
                    0 -> tr("Профиль", "Profile")
                    1 -> tr("Данные", "Data")
                    else -> tr("Настройки", "Settings")
                },
                subtitle = when (activeTab) {
                    0 -> tr("Личные параметры и канал Telegram", "Personal profile & Telegram channel")
                    1 -> tr("ИМТ, вес, вредные привычки, активность и сон", "BMI, weight, bad habits, activity & sleep")
                    else -> tr("Категории: оформление, режимы, ИИ, Telegram и бэкап", "Categories: appearance, modes, AI, Telegram & backup")
                }
            )
        }

        item(key = "prof_tabs") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(label = tr("Профиль", "Profile"), selected = activeTab == 0, onClick = { activeTab = 0 })
                GlassChip(label = tr("Данные", "Data"), selected = activeTab == 1, onClick = { activeTab = 1 })
                GlassChip(label = tr("Настройки", "Settings"), selected = activeTab == 2, onClick = { activeTab = 2 })
            }
        }

        when (activeTab) {
            // TAB 0: ПРОФИЛЬ
            0 -> {
                item(key = "prof_card") {
                    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(tr("Данные профиля", "Profile details"), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text(tr("Имя", "Name")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = weight,
                                    onValueChange = { weight = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                    label = { Text(tr("Вес (кг)", "Weight (kg)")) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = height,
                                    onValueChange = { height = it.filter { ch -> ch.isDigit() } },
                                    label = { Text(tr("Рост (см)", "Height (cm)")) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = age,
                                    onValueChange = { age = it.filter { ch -> ch.isDigit() } },
                                    label = { Text(tr("Возраст", "Age")) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = gender,
                                    onValueChange = { gender = it },
                                    label = { Text(tr("Пол", "Gender")) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = telegramChannel,
                                onValueChange = { telegramChannel = it },
                                label = { Text(tr("Telegram-канал для идей (@username или ссылка)", "Telegram channel (@username or link)")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            GlassButton(
                                text = tr("Сохранить профиль", "Save profile"),
                                onClick = {
                                    onUpdateProfile(
                                        profile.copy(
                                            name = name.trim(),
                                            weightKg = weight.trim(),
                                            heightCm = height.trim(),
                                            age = age.trim(),
                                            gender = gender.trim(),
                                            telegramChannel = telegramChannel.trim()
                                        )
                                    )
                                    onShowMessage(tr(lang, "Профиль обновлён", "Profile updated"))
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // TAB 1: ДАННЫЕ
            1 -> {
                item(key = "data_bmi_card") {
                    DataBmiCard(
                        latestWeightKg = latestWeightKg,
                        heightCmStr = profile.heightCm,
                        onUpdateHeight = { newH ->
                            height = newH
                            onUpdateProfile(profile.copy(heightCm = newH))
                        },
                        onShowMessage = onShowMessage
                    )
                }

                item(key = "data_bad_habits_card") {
                    BadHabitsTrackerCard(
                        badHabits = badHabits,
                        badHabitLogs = badHabitLogs,
                        onUpsertBadHabit = onUpsertBadHabit,
                        onDeleteBadHabit = onDeleteBadHabit,
                        onSetDayStatus = onSetBadHabitDayStatus,
                        onClearDayLog = onClearBadHabitDayLog,
                        onShowMessage = onShowMessage
                    )
                }

                item(key = "data_activity_card") {
                    DailyActivityCard(
                        entries = dailyActivities,
                        onUpsertActivity = onUpsertDailyActivity,
                        onDeleteActivity = onDeleteDailyActivity,
                        onShowMessage = onShowMessage
                    )
                }

                item(key = "data_sleep_card") {
                    DailySleepCard(
                        entries = dailySleeps,
                        onUpsertSleep = onUpsertDailySleep,
                        onDeleteSleep = onDeleteDailySleep,
                        onShowMessage = onShowMessage
                    )
                }

                item(key = "health_weight_hero") {
                    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(tr("Текущий вес", "Current weight"), style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                                    Text(
                                        text = if (latestWeightKg != null) "${"%.1f".format(latestWeightKg)} ${tr("кг", "kg")}" else tr("Не задан", "Not set"),
                                        style = MaterialTheme.typography.displayMedium.copy(
                                            fontFamily = MonoTabularFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = tokens.textPrimary
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = tokens.accent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.4f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(tr("Цель", "Goal"), style = MaterialTheme.typography.labelSmall, color = tokens.accent)
                                        Text(
                                            text = if (targetWeightVal != null) "${"%.1f".format(targetWeightVal)} ${tr("кг", "kg")}" else "—",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = MonoTabularFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = tokens.accent
                                        )
                                    }
                                }
                            }
                            if (latestWeightKg != null && targetWeightVal != null) {
                                val diff = latestWeightKg - targetWeightVal
                                val unitKg = tr(lang, "кг", "kg")
                                val diffText = when {
                                    kotlin.math.abs(diff) < 0.1 -> tr("Целевой вес достигнут", "Target weight reached")
                                    diff > 0 -> tr("До цели: -${"%.1f".format(diff)} $unitKg", "To goal: -${"%.1f".format(diff)} $unitKg")
                                    else -> tr("До цели: +${"%.1f".format(-diff)} $unitKg", "To goal: +${"%.1f".format(-diff)} $unitKg")
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = tokens.cardSurface,
                                    border = BorderStroke(1.dp, tokens.cardBorder)
                                ) {
                                    Text(
                                        text = diffText,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tokens.accent,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = targetWeight,
                                    onValueChange = { targetWeight = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                    label = { Text(tr("Целевой вес (кг)", "Target weight (kg)")) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                GlassButton(
                                    text = tr("Задать", "Set"),
                                    onClick = {
                                        onUpdateProfile(profile.copy(targetWeightKg = targetWeight.trim()))
                                        onShowMessage(tr(lang, "Целевой вес обновлён", "Target weight updated"))
                                    }
                                )
                            }
                        }
                    }
                }

                item(key = "health_log_weight") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(tr("Записать измерение веса", "Log weight measurement"), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = newWeightInput,
                                    onValueChange = { newWeightInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                    label = { Text(tr("Вес (кг)", "Weight (kg)")) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = newWeightNote,
                                    onValueChange = { newWeightNote = it },
                                    label = { Text(tr("Заметка", "Note")) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.2f)
                                )
                            }
                            GlassButton(
                                text = tr("Добавить измерение", "Add entry"),
                                icon = Icons.Rounded.Add,
                                onClick = {
                                    val wVal = newWeightInput.replace(',', '.').toDoubleOrNull()
                                    if (wVal != null && wVal > 20.0 && wVal < 350.0) {
                                        onUpsertWeightEntry(WeightEntryEntity(weightKg = wVal, note = newWeightNote.trim()))
                                        onUpdateProfile(profile.copy(weightKg = "%.1f".format(wVal).replace(',', '.')))
                                        weight = "%.1f".format(wVal).replace(',', '.')
                                        newWeightInput = ""
                                        newWeightNote = ""
                                        onShowMessage(tr(lang, "Вес записан", "Weight recorded"))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                if (weightEntries.size >= 2) {
                    item(key = "health_weight_chart") {
                        val chronological = remember(weightEntries) { weightEntries.take(14).reversed() }
                        GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(tr("Динамика веса", "Weight trend"), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                val minW = (chronological.minOf { it.weightKg } - 1.5)
                                val maxW = (chronological.maxOf { it.weightKg } + 1.5)
                                val range = (maxW - minW).coerceAtLeast(1.0)
                                val lineColor = tokens.accent
                                val gridColor = tokens.cardBorder.copy(alpha = 0.6f)
                                Canvas(modifier = Modifier.fillMaxWidth().height(130.dp)) {
                                    val pts = chronological.mapIndexed { idx, e ->
                                        val x = if (chronological.size == 1) size.width / 2f
                                        else (idx.toFloat() / (chronological.size - 1)) * (size.width - 24f) + 12f
                                        val normY = ((e.weightKg - minW) / range).toFloat().coerceIn(0f, 1f)
                                        val y = size.height - 14f - normY * (size.height - 28f)
                                        Offset(x, y)
                                    }
                                    if (targetWeightVal != null && targetWeightVal in minW..maxW) {
                                        val tNorm = ((targetWeightVal - minW) / range).toFloat()
                                        val ty = size.height - 14f - tNorm * (size.height - 28f)
                                        drawLine(
                                            color = tokens.success.copy(alpha = 0.6f),
                                            start = Offset(0f, ty),
                                            end = Offset(size.width, ty),
                                            strokeWidth = 2f
                                        )
                                    }
                                    drawLine(color = gridColor, start = Offset(0f, size.height * 0.5f), end = Offset(size.width, size.height * 0.5f), strokeWidth = 1f)
                                    val path = Path().apply {
                                        pts.forEachIndexed { idx, p -> if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
                                    }
                                    drawPath(path = path, color = lineColor, style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                    pts.forEach { p -> drawCircle(color = lineColor, radius = 7f, center = p) }
                                }
                            }
                        }
                    }
                }

                item(key = "health_history_title") {
                    Text(tr("История измерений (${weightEntries.size})", "Weight log (${weightEntries.size})"), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                }

                if (weightEntries.isEmpty()) {
                    item(key = "health_empty") {
                        EmptyStateCard(
                            icon = Icons.Rounded.MonitorWeight,
                            title = tr("Записей веса пока нет", "No weight entries yet"),
                            description = tr(
                                "Добавьте текущий вес выше, чтобы рассчитывать ИМТ и видеть динамику.",
                                "Add your current weight above to calculate BMI and track trends."
                            )
                        )
                    }
                } else {
                    items(weightEntries, key = { it.id }) { entry ->
                        val dateStr = remember(entry.recordedAtMillis) {
                            Instant.ofEpochMilli(entry.recordedAtMillis)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDateTime()
                                .format(weightDateFormatter)
                        }
                        GlassCard(contentPadding = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${"%.1f".format(entry.weightKg)} ${tr("кг", "kg")}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoTabularFontFamily, fontWeight = FontWeight.Bold),
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = if (entry.note.isNotBlank()) "$dateStr · ${entry.note}" else dateStr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                }
                                IconButton(onClick = { onDeleteWeightEntry(entry) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = tr("Удалить", "Delete"), tint = tokens.textMuted)
                                }
                            }
                        }
                    }
                }
            }

            // TAB 2: НАСТРОЙКИ (категоризованная система)
            else -> {
                settingsCategorizedItems(
                    context = context,
                    selectedCategory = selectedSettingsCategory,
                    onSelectCategory = { selectedSettingsCategory = it },
                    expandedAppearance = expandedAppearance,
                    onToggleAppearance = { expandedAppearance = !expandedAppearance },
                    expandedModes = expandedModes,
                    onToggleModes = { expandedModes = !expandedModes },
                    expandedIntegrations = expandedIntegrations,
                    onToggleIntegrations = { expandedIntegrations = !expandedIntegrations },
                    expandedSystem = expandedSystem,
                    onToggleSystem = { expandedSystem = !expandedSystem },
                    atmosphere = atmosphere,
                    focusSettings = focusSettings,
                    notificationSettings = notificationSettings,
                    aiProvider = aiProvider,
                    geminiApiKey = geminiApiKey,
                    geminiModel = geminiModel,
                    openAiApiKey = openAiApiKey,
                    openAiModel = openAiModel,
                    telegramBotToken = telegramBotToken,
                    telegramChatId = telegramChatId,
                    profileTelegramChannel = profile.telegramChannel,
                    appUpdateUrl = appUpdateUrl,
                    onUpdateAtmosphere = onUpdateAtmosphere,
                    onUpdateFocusSettings = onUpdateFocusSettings,
                    onUpdateNotifications = onUpdateNotifications,
                    onSetAiProvider = onSetAiProvider,
                    onSaveGeminiConfig = onSaveGeminiConfig,
                    onSaveOpenAiConfig = onSaveOpenAiConfig,
                    onSaveTelegramBotConfig = onSaveTelegramBotConfig,
                    onSaveAppUpdateUrl = onSaveAppUpdateUrl,
                    onLaunchNotifPermission = {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onLaunchRingtonePicker = { intent -> ringtonePicker.launch(intent) },
                    onLaunchExport = { exportLauncher.launch("main_character_backup.zip") },
                    onLaunchImport = { importLauncher.launch(arrayOf("application/zip", "application/json", "*/*")) },
                    onShowMessage = onShowMessage
                )
            }
        }
    }
    }
}
