package com.example.feature.profile

import android.app.Activity
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.SectionHeader
import com.example.core.model.AiProviderMode
import com.example.core.model.AtmosphereConfig
import com.example.core.model.FocusSettings
import com.example.core.model.NotificationSettings
import com.example.core.model.UserProfile
import com.example.data.local.LocalMediaStorage
import com.example.data.local.WeightEntryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ProfileSettingsScreen(
    initialTab: Int = 0, // 0 = Профиль, 1 = Здоровье, 2 = Настройки
    profile: UserProfile,
    weightEntries: List<WeightEntryEntity>,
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
    val scope = rememberCoroutineScope()
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    var selectedSettingsCategory by remember { mutableStateOf(SettingsCategory.ALL) }
    var expandedAppearance by remember { mutableStateOf(true) }
    var expandedModes by remember { mutableStateOf(true) }
    var expandedIntegrations by remember { mutableStateOf(true) }
    var expandedSystem by remember { mutableStateOf(true) }

    var name by remember(profile.name) { mutableStateOf(profile.name) }
    var weight by remember(profile.weightKg) { mutableStateOf(profile.weightKg) }
    var targetWeight by remember(profile.targetWeightKg) { mutableStateOf(profile.targetWeightKg) }
    var height by remember(profile.heightCm) { mutableStateOf(profile.heightCm) }
    var age by remember(profile.age) { mutableStateOf(profile.age) }
    var gender by remember(profile.gender) { mutableStateOf(profile.gender) }
    var telegramChannel by remember(profile.telegramChannel) { mutableStateOf(profile.telegramChannel) }

    var newWeightInput by remember { mutableStateOf("") }
    var newWeightNote by remember { mutableStateOf("") }

    var pendingBgTarget by remember { mutableStateOf("global") }
    fun handleBackgroundImport(target: String, uri: Uri?) {
        if (uri == null) return
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                LocalMediaStorage.saveBackgroundPhoto(context, uri, target)
            }
            if (saved == null) {
                onShowMessage("Не удалось загрузить фото. Попробуйте кнопку «Файл».")
                return@launch
            }
            val updated = when (target) {
                "music" -> atmosphere.copy(musicBgImageUri = saved)
                "focus" -> atmosphere.copy(focusBgImageUri = saved)
                else -> atmosphere.copy(backgroundImageUri = saved)
            }
            onUpdateAtmosphere(updated)
            onShowMessage("Фоновое изображение сохранено")
        }
    }

    val bgVisualMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> handleBackgroundImport(pendingBgTarget, uri) }

    val bgDocumentFallbackPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> handleBackgroundImport(pendingBgTarget, uri) }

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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "prof_header") {
            SectionHeader(
                title = when (activeTab) {
                    0 -> "Профиль"
                    1 -> "Здоровье"
                    else -> "Настройки"
                },
                subtitle = when (activeTab) {
                    0 -> "Личные параметры и канал Telegram"
                    1 -> "Вес, цель и динамика измерений"
                    else -> "Категории: оформление, режимы, ИИ, Telegram и бэкап"
                }
            )
        }

        item(key = "prof_tabs") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(label = "Профиль", selected = activeTab == 0, onClick = { activeTab = 0 })
                GlassChip(label = "Здоровье", selected = activeTab == 1, onClick = { activeTab = 1 })
                GlassChip(label = "Настройки", selected = activeTab == 2, onClick = { activeTab = 2 })
            }
        }

        when (activeTab) {
            // TAB 0: ПРОФИЛЬ
            0 -> {
                item(key = "prof_card") {
                    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Данные профиля", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Имя") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = weight,
                                    onValueChange = { weight = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                    label = { Text("Вес (кг)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = height,
                                    onValueChange = { height = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Рост (см)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = age,
                                    onValueChange = { age = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Возраст") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = gender,
                                    onValueChange = { gender = it },
                                    label = { Text("Пол") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = telegramChannel,
                                onValueChange = { telegramChannel = it },
                                label = { Text("Telegram-канал для идей (@username или ссылка)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            GlassButton(
                                text = "Сохранить профиль",
                                onClick = {
                                    onUpdateProfile(
                                        profile.copy(
                                            name = name.trim().ifBlank { "Вова" },
                                            weightKg = weight.trim(),
                                            heightCm = height.trim(),
                                            age = age.trim(),
                                            gender = gender.trim(),
                                            telegramChannel = telegramChannel.trim()
                                        )
                                    )
                                    onShowMessage("Профиль обновлён")
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // TAB 1: ЗДОРОВЬЕ
            1 -> {
                item(key = "health_weight_hero") {
                    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Текущий вес", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
                                    Text(
                                        text = if (latestWeightKg != null) "${"%.1f".format(latestWeightKg)} кг" else "Не задан",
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
                                        Text("Цель", style = MaterialTheme.typography.labelSmall, color = tokens.accent)
                                        Text(
                                            text = if (targetWeightVal != null) "${"%.1f".format(targetWeightVal)} кг" else "—",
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
                                val diffText = when {
                                    kotlin.math.abs(diff) < 0.1 -> "Целевой вес достигнут"
                                    diff > 0 -> "До цели: -${"%.1f".format(diff)} кг"
                                    else -> "До цели: +${"%.1f".format(-diff)} кг"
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
                                    label = { Text("Целевой вес (кг)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                GlassButton(
                                    text = "Задать",
                                    onClick = {
                                        onUpdateProfile(profile.copy(targetWeightKg = targetWeight.trim()))
                                        onShowMessage("Целевой вес обновлён")
                                    }
                                )
                            }
                        }
                    }
                }

                item(key = "health_log_weight") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Записать измерение веса", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = newWeightInput,
                                    onValueChange = { newWeightInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                    label = { Text("Вес (кг)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = newWeightNote,
                                    onValueChange = { newWeightNote = it },
                                    label = { Text("Заметка") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.2f)
                                )
                            }
                            GlassButton(
                                text = "Добавить измерение",
                                icon = Icons.Rounded.Add,
                                onClick = {
                                    val wVal = newWeightInput.replace(',', '.').toDoubleOrNull()
                                    if (wVal != null && wVal > 20.0 && wVal < 350.0) {
                                        onUpsertWeightEntry(WeightEntryEntity(weightKg = wVal, note = newWeightNote.trim()))
                                        onUpdateProfile(profile.copy(weightKg = "%.1f".format(wVal).replace(',', '.')))
                                        weight = "%.1f".format(wVal).replace(',', '.')
                                        newWeightInput = ""
                                        newWeightNote = ""
                                        onShowMessage("Вес записан")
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
                                Text("Динамика веса", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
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
                    Text("История измерений (${weightEntries.size})", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                }

                if (weightEntries.isEmpty()) {
                    item(key = "health_empty") {
                        EmptyStateCard(
                            icon = Icons.Rounded.MonitorWeight,
                            title = "Записей веса пока нет",
                            description = "Регулярно добавляйте текущий вес выше, чтобы отслеживать динамику к цели."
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
                                        text = "${"%.1f".format(entry.weightKg)} кг",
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
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = tokens.textMuted)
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
                    onPickBackgroundPhoto = { target, useDocumentPicker ->
                        pendingBgTarget = target
                        if (useDocumentPicker) {
                            bgDocumentFallbackPicker.launch("image/*")
                        } else {
                            bgVisualMediaPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    },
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
