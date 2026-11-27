package com.example.feature.profile

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.ModernSlider
import com.example.core.model.AiProviderMode
import com.example.core.model.AtmosphereConfig
import com.example.core.model.AtmospherePresets
import com.example.core.model.FocusSettings
import com.example.core.model.NotificationSettings
import org.json.JSONObject
import java.security.MessageDigest

enum class SettingsCategory(val id: String, val label: String) {
    ALL("all", "Все"),
    APPEARANCE("appearance", "Оформление"),
    MODES("modes", "Focus и Музыка"),
    INTEGRATIONS("integrations", "ИИ и Telegram"),
    SYSTEM("system", "Бэкап и система")
}

fun LazyListScope.settingsCategorizedItems(
    context: Context,
    selectedCategory: SettingsCategory,
    onSelectCategory: (SettingsCategory) -> Unit,
    expandedAppearance: Boolean,
    onToggleAppearance: () -> Unit,
    expandedModes: Boolean,
    onToggleModes: () -> Unit,
    expandedIntegrations: Boolean,
    onToggleIntegrations: () -> Unit,
    expandedSystem: Boolean,
    onToggleSystem: () -> Unit,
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
    profileTelegramChannel: String,
    appUpdateUrl: String,
    onUpdateAtmosphere: (AtmosphereConfig) -> Unit,
    onUpdateFocusSettings: (FocusSettings) -> Unit,
    onUpdateNotifications: (NotificationSettings) -> Unit,
    onSetAiProvider: (AiProviderMode) -> Unit,
    onSaveGeminiConfig: (String, String) -> Unit,
    onSaveOpenAiConfig: (String, String) -> Unit,
    onSaveTelegramBotConfig: (String, String) -> Unit,
    onSaveAppUpdateUrl: (String) -> Unit,
    onPickBackgroundPhoto: (target: String, useDocumentPicker: Boolean) -> Unit,
    onLaunchNotifPermission: () -> Unit,
    onLaunchRingtonePicker: (Intent) -> Unit,
    onLaunchExport: () -> Unit,
    onLaunchImport: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    item(key = "settings_category_filter_row") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SettingsCategory.entries, key = { it.id }) { cat ->
                GlassChip(
                    label = cat.label,
                    selected = selectedCategory == cat,
                    onClick = { onSelectCategory(cat) },
                    modifier = Modifier.testTag("settings_cat_${cat.id}")
                )
            }
        }
    }

    val showAll = selectedCategory == SettingsCategory.ALL
    val showAppearance = showAll || selectedCategory == SettingsCategory.APPEARANCE
    val showModes = showAll || selectedCategory == SettingsCategory.MODES
    val showIntegrations = showAll || selectedCategory == SettingsCategory.INTEGRATIONS
    val showSystem = showAll || selectedCategory == SettingsCategory.SYSTEM

    if (showAppearance) {
        item(key = "cat_header_appearance") {
            SettingsCategoryHeader(
                icon = Icons.Rounded.Palette,
                title = "Оформление и интерфейс",
                subtitle = "${atmosphere.preset.name} · ${if (atmosphere.amoledBlackEnabled) "AMOLED" else "Живой фон"}",
                expanded = !showAll || expandedAppearance,
                showChevron = showAll,
                onClick = { if (showAll) onToggleAppearance() },
                modifier = Modifier.testTag("settings_section_appearance")
            )
        }
        if (!showAll || expandedAppearance) {
            item(key = "atmosphere_card") {
                AppearancePresetsCard(
                    context = context,
                    atmosphere = atmosphere,
                    focusSettings = focusSettings,
                    onUpdateAtmosphere = onUpdateAtmosphere
                )
            }
            item(key = "card_appearance_card") {
                CardAppearanceCard(atmosphere = atmosphere, onUpdateAtmosphere = onUpdateAtmosphere)
            }
            item(key = "visual_settings_card") {
                GlobalVisualCard(
                    atmosphere = atmosphere,
                    onUpdateAtmosphere = onUpdateAtmosphere,
                    onPickBackground = { useFile -> onPickBackgroundPhoto("global", useFile) }
                )
            }
        }
    }

    if (showModes) {
        item(key = "cat_header_modes") {
            SettingsCategoryHeader(
                icon = Icons.Rounded.Tune,
                title = "Режимы: Музыка, Focus и Граф",
                subtitle = "Цель ${focusSettings.dailyGoalMinutes} мин · мягкое свечение",
                expanded = !showAll || expandedModes,
                showChevron = showAll,
                onClick = { if (showAll) onToggleModes() },
                modifier = Modifier.testTag("settings_section_modes")
            )
        }
        if (!showAll || expandedModes) {
            item(key = "music_bg_settings_card") {
                MusicVisualCard(
                    atmosphere = atmosphere,
                    onUpdateAtmosphere = onUpdateAtmosphere,
                    onPickBackground = { useFile -> onPickBackgroundPhoto("music", useFile) }
                )
            }
            item(key = "focus_settings_card") {
                FocusModeSettingsCard(
                    atmosphere = atmosphere,
                    focusSettings = focusSettings,
                    onUpdateAtmosphere = onUpdateAtmosphere,
                    onUpdateFocusSettings = onUpdateFocusSettings,
                    onPickBackground = { useFile -> onPickBackgroundPhoto("focus", useFile) }
                )
            }
            item(key = "experimental_features_card") {
                ExperimentalFeaturesCard(atmosphere = atmosphere, onUpdateAtmosphere = onUpdateAtmosphere)
            }
        }
    }

    if (showIntegrations) {
        val aiUnlocked = geminiApiKey.isNotBlank() || openAiApiKey.isNotBlank()
        val tgConnected = telegramBotToken.isNotBlank() &&
            (telegramChatId.isNotBlank() || profileTelegramChannel.isNotBlank())
        item(key = "cat_header_integrations") {
            SettingsCategoryHeader(
                icon = Icons.Rounded.AutoAwesome,
                title = "Интеграции: ИИ и Telegram",
                subtitle = "${if (aiUnlocked) "ИИ включён" else "ИИ скрыт"} · ${if (tgConnected) "Telegram подключён" else "Бот не настроен"}",
                expanded = !showAll || expandedIntegrations,
                showChevron = showAll,
                onClick = { if (showAll) onToggleIntegrations() },
                modifier = Modifier.testTag("settings_section_integrations")
            )
        }
        if (!showAll || expandedIntegrations) {
            item(key = "ai_assistant_settings_card") {
                AiIntegrationCard(
                    aiProvider = aiProvider,
                    geminiApiKey = geminiApiKey,
                    geminiModel = geminiModel,
                    openAiApiKey = openAiApiKey,
                    openAiModel = openAiModel,
                    onSetAiProvider = onSetAiProvider,
                    onSaveGeminiConfig = onSaveGeminiConfig,
                    onSaveOpenAiConfig = onSaveOpenAiConfig,
                    onShowMessage = onShowMessage
                )
            }
            item(key = "telegram_bot_settings_card") {
                TelegramBotIntegrationCard(
                    telegramBotToken = telegramBotToken,
                    telegramChatId = telegramChatId,
                    profileTelegramChannel = profileTelegramChannel,
                    onSaveTelegramBotConfig = onSaveTelegramBotConfig,
                    onShowMessage = onShowMessage
                )
            }
        }
    }

    if (showSystem) {
        item(key = "cat_header_system") {
            SettingsCategoryHeader(
                icon = Icons.Rounded.SettingsApplications,
                title = "Уведомления, бэкап и система",
                subtitle = "v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})",
                expanded = !showAll || expandedSystem,
                showChevron = showAll,
                onClick = { if (showAll) onToggleSystem() },
                modifier = Modifier.testTag("settings_section_system")
            )
        }
        if (!showAll || expandedSystem) {
            item(key = "notifications_card") {
                NotificationsSettingsCard(
                    notificationSettings = notificationSettings,
                    onUpdateNotifications = onUpdateNotifications,
                    onLaunchNotifPermission = onLaunchNotifPermission,
                    onLaunchRingtonePicker = onLaunchRingtonePicker
                )
            }
            item(key = "backup_card") {
                BackupSettingsCard(
                    onLaunchExport = onLaunchExport,
                    onLaunchImport = onLaunchImport
                )
            }
            item(key = "app_update_card") {
                AppUpdateSettingsCard(
                    context = context,
                    appUpdateUrl = appUpdateUrl,
                    onSaveAppUpdateUrl = onSaveAppUpdateUrl,
                    onShowMessage = onShowMessage
                )
            }
        }
    }
}

@Composable
private fun SettingsCategoryHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    showChevron: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = tokens.accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.34f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = showChevron, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary
                )
            }
            if (showChevron) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Свернуть раздел" else "Развернуть раздел",
                    tint = tokens.accent
                )
            }
        }
    }
}

@Composable
private fun AppearancePresetsCard(
    context: Context,
    atmosphere: AtmosphereConfig,
    focusSettings: FocusSettings,
    onUpdateAtmosphere: (AtmosphereConfig) -> Unit
) {
    val tokens = LocalMcTheme.current
    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Цветовые пресеты (${AtmospherePresets.all.size})", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                TextButton(
                    onClick = {
                        val exportJson = JSONObject().apply {
                            put("presetId", atmosphere.presetId)
                            put("presetName", atmosphere.preset.name)
                            put("accentArgb", atmosphere.effectiveAccent.toArgb())
                            put("amoled", atmosphere.amoledBlackEnabled)
                            put("animations", atmosphere.animationsEnabled)
                            put("cardCornerRadiusDp", atmosphere.cardCornerRadiusDp)
                            put("cardBrightness", atmosphere.cardBrightness)
                            put("focusGradientBrightness", focusSettings.gradientBrightness)
                        }.toString(2)
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, exportJson)
                        }
                        context.startActivity(Intent.createChooser(share, "Экспорт темы"))
                    }
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Экспорт", color = tokens.accent)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(AtmospherePresets.all, key = { it.id }) { p ->
                    val selected = atmosphere.presetId == p.id
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) p.accent else tokens.cardBorder),
                        modifier = Modifier
                            .size(width = 132.dp, height = 74.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onUpdateAtmosphere(atmosphere.copy(presetId = p.id, customAccentArgb = null))
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(listOf(p.baseBg, p.liquid1, p.liquid3.copy(alpha = 0.65f)))
                                )
                                .padding(10.dp),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Text(text = p.name, style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                }
            }

            Text("Акцентный цвет", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
            val accentSwatches = listOf(
                null,
                Color(0xFFB8A9FF),
                Color(0xFF72F2CE),
                Color(0xFFFF9B73),
                Color(0xFF7CC6FF),
                Color(0xFFF7CE77),
                Color(0xFFF5B5CE)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(accentSwatches) { swatch ->
                    val isSelected = (swatch == null && atmosphere.customAccentArgb == null) ||
                        (swatch != null && atmosphere.customAccentArgb == swatch.toArgb().toLong())
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(swatch ?: atmosphere.preset.accent)
                            .clickable {
                                onUpdateAtmosphere(atmosphere.copy(customAccentArgb = swatch?.toArgb()?.toLong()))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color.Black))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardAppearanceCard(
    atmosphere: AtmosphereConfig,
    onUpdateAtmosphere: (AtmosphereConfig) -> Unit
) {
    val tokens = LocalMcTheme.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Карточки и поверхности", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            Text("Цвет карточек", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
            val cardSwatches = listOf(
                null to "Пресет",
                Color(0xFF000000) to "Чёрный",
                Color(0xFF131620) to "Графит",
                Color(0xFF16202C) to "Сталь",
                Color(0xFF1C172E) to "Индиго",
                Color(0xFF13221B) to "Хвоя",
                Color(0xFF241614) to "Янтарь",
                Color(0xFF24141E) to "Рубин"
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(cardSwatches) { (swatch, label) ->
                    val selected = (swatch == null && atmosphere.cardColorArgb == null) ||
                        (swatch != null && atmosphere.cardColorArgb == swatch.toArgb().toLong())
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = swatch ?: atmosphere.preset.surfaceBg,
                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) tokens.accent else tokens.cardBorder),
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { onUpdateAtmosphere(atmosphere.copy(cardColorArgb = swatch?.toArgb()?.toLong())) }
                        ) {
                            if (selected) {
                                Box(contentAlignment = Alignment.Center) {
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(tokens.accent))
                                }
                            }
                        }
                        Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) tokens.accent else tokens.textMuted)
                    }
                }
            }

            Text("Яркость карточек: ${(atmosphere.cardBrightness.coerceIn(0f, 1f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
            ModernSlider(
                value = atmosphere.cardBrightness.coerceIn(0f, 1f),
                onValueChange = { onUpdateAtmosphere(atmosphere.copy(cardBrightness = it.coerceIn(0f, 1f))) },
                valueRange = 0f..1f
            )
            Text("Контраст рамок карточек: ${(atmosphere.cardBorderIntensity.coerceIn(0f, 1f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
            ModernSlider(
                value = atmosphere.cardBorderIntensity.coerceIn(0f, 1f),
                onValueChange = { onUpdateAtmosphere(atmosphere.copy(cardBorderIntensity = it.coerceIn(0f, 1f))) },
                valueRange = 0f..1f
            )
            Text("Скругление карточек: ${atmosphere.cardCornerRadiusDp} dp", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
            ModernSlider(
                value = atmosphere.cardCornerRadiusDp.toFloat(),
                onValueChange = { onUpdateAtmosphere(atmosphere.copy(cardCornerRadiusDp = it.toInt())) },
                valueRange = 12f..32f
            )
            SettingSwitchRow("Повышенный контраст карточек", atmosphere.highContrastCards) {
                onUpdateAtmosphere(atmosphere.copy(highContrastCards = it))
            }
            SettingSwitchRow("Мягкие тени карточек", atmosphere.softShadowsEnabled) {
                onUpdateAtmosphere(atmosphere.copy(softShadowsEnabled = it))
            }
        }
    }
}

@Composable
private fun GlobalVisualCard(
    atmosphere: AtmosphereConfig,
    onUpdateAtmosphere: (AtmosphereConfig) -> Unit,
    onPickBackground: (useDocumentPicker: Boolean) -> Unit
) {
    val tokens = LocalMcTheme.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Визуализация и общий фон", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            SettingSwitchRow("AMOLED-режим (чистый чёрный фон)", atmosphere.amoledBlackEnabled) {
                onUpdateAtmosphere(atmosphere.copy(amoledBlackEnabled = it))
            }
            SettingSwitchRow("Плавная анимация фона", atmosphere.animationsEnabled) {
                onUpdateAtmosphere(atmosphere.copy(animationsEnabled = it))
            }
            SettingSwitchRow("Вспышки и волны при касании", atmosphere.touchReactionEnabled) {
                onUpdateAtmosphere(atmosphere.copy(touchReactionEnabled = it))
            }
            if (atmosphere.touchReactionEnabled) {
                Text("Яркость вспышек при касании: ${(atmosphere.touchFlashIntensity.coerceIn(0.05f, 1.0f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                ModernSlider(
                    value = atmosphere.touchFlashIntensity.coerceIn(0.05f, 1.0f),
                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(touchFlashIntensity = it.coerceIn(0.05f, 1.0f))) },
                    valueRange = 0.05f..1.0f
                )
                SettingSwitchRow("Вспышки в графе связей", atmosphere.graphTouchFlashesEnabled) {
                    onUpdateAtmosphere(atmosphere.copy(graphTouchFlashesEnabled = it))
                }
            }
            SettingSwitchRow("Параллакс по гироскопу", atmosphere.gyroParallaxEnabled) {
                onUpdateAtmosphere(atmosphere.copy(gyroParallaxEnabled = it))
            }
            Text("Интенсивность подсветки: ${(atmosphere.fluidIntensity.coerceIn(0.05f, 1.0f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
            ModernSlider(
                value = atmosphere.fluidIntensity.coerceIn(0.05f, 1.0f),
                onValueChange = { onUpdateAtmosphere(atmosphere.copy(fluidIntensity = it.coerceIn(0.05f, 1.0f))) },
                valueRange = 0.05f..1.0f
            )
            Text("Скорость переливания градиента: ${"%.1f".format(atmosphere.fluidSpeed)}x", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
            ModernSlider(
                value = atmosphere.fluidSpeed.coerceIn(0.1f, 2.5f),
                onValueChange = { onUpdateAtmosphere(atmosphere.copy(fluidSpeed = it.coerceIn(0.1f, 2.5f))) },
                valueRange = 0.1f..2.5f
            )
            BackgroundImagePickerRow(
                label = "Фоновая картинка",
                hasImage = !atmosphere.backgroundImageUri.isNullOrBlank(),
                onPickGallery = { onPickBackground(false) },
                onPickFile = { onPickBackground(true) },
                onClear = { onUpdateAtmosphere(atmosphere.copy(backgroundImageUri = null)) }
            )
        }
    }
}

@Composable
private fun MusicVisualCard(
    atmosphere: AtmosphereConfig,
    onUpdateAtmosphere: (AtmosphereConfig) -> Unit,
    onPickBackground: (useDocumentPicker: Boolean) -> Unit
) {
    val tokens = LocalMcTheme.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Фон и свет в Музыке", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            SettingSwitchRow("Мягкий свет из центра в Музыке", atmosphere.musicGradientEnabled) {
                onUpdateAtmosphere(atmosphere.copy(musicGradientEnabled = it))
            }
            SettingSwitchRow("Чистый чёрный AMOLED в Музыке", atmosphere.musicAmoledBlack) {
                onUpdateAtmosphere(atmosphere.copy(musicAmoledBlack = it))
            }

            Text("Палитра фона Музыки", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "music_preset_follow") {
                    GlassChip(label = "Как в теме", selected = atmosphere.musicBgPresetId == null, onClick = {
                        onUpdateAtmosphere(atmosphere.copy(musicBgPresetId = null))
                    })
                }
                items(AtmospherePresets.all, key = { "music_${it.id}" }) { p ->
                    GlassChip(label = p.name, selected = atmosphere.musicBgPresetId == p.id, onClick = {
                        onUpdateAtmosphere(atmosphere.copy(musicBgPresetId = p.id))
                    })
                }
            }

            Text("Цвет центрального свечения", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
            val musicAccentSwatches = listOf(null, Color(0xFFB8A9FF), Color(0xFF72F2CE), Color(0xFFFF9B73), Color(0xFF7CC6FF), Color(0xFFF7CE77), Color(0xFFF5B5CE))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(musicAccentSwatches) { swatch ->
                    val selected = (swatch == null && atmosphere.musicCustomAccentArgb == null) ||
                        (swatch != null && atmosphere.musicCustomAccentArgb == swatch.toArgb().toLong())
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(swatch ?: atmosphere.musicPreset.accent)
                            .clickable { onUpdateAtmosphere(atmosphere.copy(musicCustomAccentArgb = swatch?.toArgb()?.toLong())) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(Color.Black))
                    }
                }
            }

            if (atmosphere.musicGradientEnabled) {
                Text("Яркость свечения Музыки: ${(atmosphere.musicGradientIntensity.coerceIn(0.05f, 1.0f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                ModernSlider(
                    value = atmosphere.musicGradientIntensity.coerceIn(0.05f, 1.0f),
                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(musicGradientIntensity = it.coerceIn(0.05f, 1.0f))) },
                    valueRange = 0.05f..1.0f
                )
                Text("Плавная скорость дрейфа: ${"%.1f".format(atmosphere.musicGradientSpeed)}x", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                ModernSlider(
                    value = atmosphere.musicGradientSpeed.coerceIn(0.1f, 2.5f),
                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(musicGradientSpeed = it.coerceIn(0.1f, 2.5f))) },
                    valueRange = 0.1f..2.5f
                )
                Text("Концентрация света в центре: ${(atmosphere.musicGradientSharpness.coerceIn(0.1f, 1.0f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                ModernSlider(
                    value = atmosphere.musicGradientSharpness.coerceIn(0.1f, 1.0f),
                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(musicGradientSharpness = it.coerceIn(0.1f, 1.0f))) },
                    valueRange = 0.1f..1.0f
                )
                Text("Отклик на громкость: ${(atmosphere.musicAudioReactivity.coerceIn(0.0f, 1.5f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                ModernSlider(
                    value = atmosphere.musicAudioReactivity.coerceIn(0.0f, 1.5f),
                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(musicAudioReactivity = it.coerceIn(0.0f, 1.5f))) },
                    valueRange = 0.0f..1.5f
                )
            }

            BackgroundImagePickerRow(
                label = "Картинка фона Музыки",
                hasImage = !atmosphere.musicBgImageUri.isNullOrBlank(),
                onPickGallery = { onPickBackground(false) },
                onPickFile = { onPickBackground(true) },
                onClear = { onUpdateAtmosphere(atmosphere.copy(musicBgImageUri = null)) }
            )
        }
    }
}

@Composable
private fun FocusModeSettingsCard(
    atmosphere: AtmosphereConfig,
    focusSettings: FocusSettings,
    onUpdateAtmosphere: (AtmosphereConfig) -> Unit,
    onUpdateFocusSettings: (FocusSettings) -> Unit,
    onPickBackground: (useDocumentPicker: Boolean) -> Unit
) {
    val tokens = LocalMcTheme.current
    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Настройки Focus", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            SettingSwitchRow("AMOLED чёрный фон в Focus", atmosphere.focusAmoledBlack) {
                onUpdateAtmosphere(atmosphere.copy(focusAmoledBlack = it))
            }
            SettingSwitchRow("Переливающийся градиент в Focus", atmosphere.focusGradientEnabled) {
                onUpdateAtmosphere(atmosphere.copy(focusGradientEnabled = it))
            }
            Text("Палитра градиента Focus", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "focus_preset_follow") {
                    GlassChip(label = "Как в теме", selected = atmosphere.focusBgPresetId == null, onClick = {
                        onUpdateAtmosphere(atmosphere.copy(focusBgPresetId = null))
                    })
                }
                items(AtmospherePresets.all, key = { "focus_${it.id}" }) { p ->
                    GlassChip(label = p.name, selected = atmosphere.focusBgPresetId == p.id, onClick = {
                        onUpdateAtmosphere(atmosphere.copy(focusBgPresetId = p.id))
                    })
                }
            }

            if (atmosphere.focusGradientEnabled) {
                Text(
                    text = "Яркость градиента Focus: ${(focusSettings.gradientBrightness.coerceIn(0.05f, 1.0f) * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.accent
                )
                Text(
                    text = "Смягчённая палитра (-50% яркости от прошлой версии) для спокойной концентрации без нагрузки на глаза.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                ModernSlider(
                    value = focusSettings.gradientBrightness.coerceIn(0.05f, 1.0f),
                    onValueChange = { onUpdateFocusSettings(focusSettings.copy(gradientBrightness = it.coerceIn(0.05f, 1.0f))) },
                    valueRange = 0.05f..1.0f
                )

                Text(
                    text = "Усиление вспышек под музыку: +${focusSettings.focusFlashBoostPercent.coerceIn(0, 200)}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.accent
                )
                ModernSlider(
                    value = focusSettings.focusFlashBoostPercent.coerceIn(0, 200).toFloat(),
                    onValueChange = { onUpdateFocusSettings(focusSettings.copy(focusFlashBoostPercent = it.toInt().coerceIn(0, 200))) },
                    valueRange = 0f..200f,
                    modifier = Modifier.testTag("focus_flash_boost_slider")
                )

                Text("Скорость переливания в Focus: ${"%.1f".format(atmosphere.focusGradientSpeed)}x", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                ModernSlider(
                    value = atmosphere.focusGradientSpeed.coerceIn(0.1f, 2.5f),
                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(focusGradientSpeed = it.coerceIn(0.1f, 2.5f))) },
                    valueRange = 0.1f..2.5f
                )
            }

            BackgroundImagePickerRow(
                label = "Картинка фона Focus",
                hasImage = !atmosphere.focusBgImageUri.isNullOrBlank(),
                onPickGallery = { onPickBackground(false) },
                onPickFile = { onPickBackground(true) },
                onClear = { onUpdateAtmosphere(atmosphere.copy(focusBgImageUri = null)) }
            )

            SettingSwitchRow("Завершать фокус при сворачивании (для DeX можно выкл.)", focusSettings.stopOnMinimize) {
                onUpdateFocusSettings(focusSettings.copy(stopOnMinimize = it))
            }
            Text("Дневная цель: ${focusSettings.dailyGoalMinutes} мин", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
            ModernSlider(
                value = focusSettings.dailyGoalMinutes.toFloat(),
                onValueChange = { onUpdateFocusSettings(focusSettings.copy(dailyGoalMinutes = it.toInt())) },
                valueRange = 15f..360f
            )
        }
    }
}

@Composable
private fun ExperimentalFeaturesCard(
    atmosphere: AtmosphereConfig,
    onUpdateAtmosphere: (AtmosphereConfig) -> Unit
) {
    val tokens = LocalMcTheme.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = tokens.accent)
                Text("Граф знаний и симулятор", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            }
            SettingSwitchRow(
                title = "Космическая физика графа связей",
                checked = atmosphere.graphSpacePhysicsEnabled,
                switchModifier = Modifier.testTag("graph_space_physics_switch")
            ) {
                onUpdateAtmosphere(atmosphere.copy(graphSpacePhysicsEnabled = it))
            }
            SettingSwitchRow(
                title = "What If (Вкладка)",
                checked = atmosphere.whatIfEnabled,
                switchModifier = Modifier.testTag("what_if_enabled_switch")
            ) {
                onUpdateAtmosphere(atmosphere.copy(whatIfEnabled = it))
            }
            Text(
                text = "Офлайн-симулятор сценариев (в разделе «Все разделы» и Ctrl+9 в DeX).",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
        }
    }
}

@Composable
private fun AiIntegrationCard(
    aiProvider: AiProviderMode,
    geminiApiKey: String,
    geminiModel: String,
    openAiApiKey: String,
    openAiModel: String,
    onSetAiProvider: (AiProviderMode) -> Unit,
    onSaveGeminiConfig: (String, String) -> Unit,
    onSaveOpenAiConfig: (String, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val tokens = LocalMcTheme.current
    var geminiKeyDraft by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
    var geminiModelDraft by remember(geminiModel) { mutableStateOf(geminiModel) }
    var openAiKeyDraft by remember(openAiApiKey) { mutableStateOf(openAiApiKey) }
    var openAiModelDraft by remember(openAiModel) { mutableStateOf(openAiModel) }
    val aiUnlocked = geminiApiKey.isNotBlank() || openAiApiKey.isNotBlank()

    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = tokens.accent)
                Text("ИИ-помощник (Gemini / ChatGPT)", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (aiUnlocked) tokens.success.copy(alpha = 0.14f) else tokens.cardSurface,
                border = BorderStroke(1.dp, if (aiUnlocked) tokens.success.copy(alpha = 0.45f) else tokens.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (aiUnlocked) {
                        "ИИ-помощник активен и отображается на главном экране и в меню."
                    } else {
                        "Раздел «ИИ-помощник» скрыт. Введите Gemini API-ключ или OpenAI API-ключ и сохраните, чтобы включить ассистента."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (aiUnlocked) tokens.success else tokens.textSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            Text("Активный провайдер", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(label = "Gemini", selected = aiProvider == AiProviderMode.GEMINI, onClick = { onSetAiProvider(AiProviderMode.GEMINI) })
                GlassChip(label = "ChatGPT", selected = aiProvider == AiProviderMode.CHATGPT, onClick = { onSetAiProvider(AiProviderMode.CHATGPT) })
            }

            OutlinedTextField(
                value = geminiKeyDraft,
                onValueChange = { geminiKeyDraft = it },
                label = { Text("Gemini API Key (AIza... из Google AI Studio)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_gemini_key_input")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-3.5-flash-lite")) { m ->
                    GlassChip(label = m, selected = geminiModelDraft == m, onClick = { geminiModelDraft = m })
                }
            }

            OutlinedTextField(
                value = openAiKeyDraft,
                onValueChange = { openAiKeyDraft = it },
                label = { Text("OpenAI API Key (sk-... для ChatGPT)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_openai_key_input")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("gpt-4o-mini", "gpt-4o", "o4-mini")) { m ->
                    GlassChip(label = m, selected = openAiModelDraft == m, onClick = { openAiModelDraft = m })
                }
            }

            GlassButton(
                text = "Сохранить настройки ИИ",
                primary = true,
                onClick = {
                    val cleanGemini = geminiKeyDraft.trim()
                    val cleanOpenAi = openAiKeyDraft.trim()
                    onSaveGeminiConfig(cleanGemini, geminiModelDraft.trim())
                    onSaveOpenAiConfig(cleanOpenAi, openAiModelDraft.trim())
                    if (cleanGemini.isNotBlank() && cleanOpenAi.isBlank()) {
                        onSetAiProvider(AiProviderMode.GEMINI)
                    } else if (cleanOpenAi.isNotBlank() && cleanGemini.isBlank()) {
                        onSetAiProvider(AiProviderMode.CHATGPT)
                    }
                    onShowMessage(
                        if (cleanGemini.isNotBlank() || cleanOpenAi.isNotBlank()) "ИИ-помощник включён и сохранён"
                        else "Ключи очищены, ИИ-помощник скрыт"
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_save_ai_button")
            )
        }
    }
}

@Composable
private fun TelegramBotIntegrationCard(
    telegramBotToken: String,
    telegramChatId: String,
    profileTelegramChannel: String,
    onSaveTelegramBotConfig: (String, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val tokens = LocalMcTheme.current
    var botTokenDraft by remember(telegramBotToken) { mutableStateOf(telegramBotToken) }
    var chatIdDraft by remember(telegramChatId) { mutableStateOf(telegramChatId) }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, tint = tokens.accent)
                Text("Telegram-бот для Mind Telegram", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            }
            Text(
                text = "Добавьте бота из @BotFather администратором вашего Telegram-канала. При публикации через «Mind Telegram» фото, видео, дата и описание сразу отправятся в канал и сохранятся локально в приложении.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
            OutlinedTextField(
                value = botTokenDraft,
                onValueChange = { botTokenDraft = it },
                label = { Text("Token Telegram-бота (123456:ABC...)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_tg_bot_token_input")
            )
            OutlinedTextField(
                value = chatIdDraft,
                onValueChange = { chatIdDraft = it },
                label = { Text("@канал или Chat ID (например -100...)") },
                placeholder = { Text(profileTelegramChannel.ifBlank { "@my_channel или -1001234567890" }) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_tg_chat_id_input")
            )
            GlassButton(
                text = "Сохранить Telegram-бота",
                primary = false,
                onClick = {
                    onSaveTelegramBotConfig(botTokenDraft.trim(), chatIdDraft.trim())
                    onShowMessage("Настройки Telegram-бота сохранены")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_save_tg_button")
            )
        }
    }
}

@Composable
private fun NotificationsSettingsCard(
    notificationSettings: NotificationSettings,
    onUpdateNotifications: (NotificationSettings) -> Unit,
    onLaunchNotifPermission: () -> Unit,
    onLaunchRingtonePicker: (Intent) -> Unit
) {
    val tokens = LocalMcTheme.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Уведомления и тихие часы", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            SettingSwitchRow("Ежедневное напоминание", notificationSettings.enabled) { wantEnable ->
                if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    onLaunchNotifPermission()
                } else {
                    onUpdateNotifications(notificationSettings.copy(enabled = wantEnable))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Время: %02d:%02d".format(notificationSettings.reminderHour, notificationSettings.reminderMinute),
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.textPrimary
                )
                Row {
                    TextButton(onClick = {
                        onUpdateNotifications(notificationSettings.copy(reminderHour = (notificationSettings.reminderHour + 1) % 24))
                    }) { Text("+1 час", color = tokens.accent) }
                    TextButton(onClick = {
                        onUpdateNotifications(notificationSettings.copy(reminderMinute = (notificationSettings.reminderMinute + 15) % 60))
                    }) { Text("+15 мин", color = tokens.accent) }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Тихие часы: %02d:00 – %02d:00".format(notificationSettings.quietStartHour, notificationSettings.quietEndHour),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary
                )
                TextButton(onClick = {
                    onUpdateNotifications(notificationSettings.copy(quietStartHour = (notificationSettings.quietStartHour + 1) % 24))
                }) { Text("Сдвинуть", color = tokens.accent) }
            }
            GlassButton(
                text = if (notificationSettings.soundUri == null) "Выбрать звук уведомления" else "Звук выбран · Изменить",
                primary = false,
                onClick = {
                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    }
                    onLaunchRingtonePicker(intent)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun BackupSettingsCard(
    onLaunchExport: () -> Unit,
    onLaunchImport: () -> Unit
) {
    val tokens = LocalMcTheme.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Резервное копирование", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            Text(
                text = "Экспортируйте или восстановите все данные, фото, видео и настройки одним ZIP/JSON-файлом.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    text = "Экспорт ZIP",
                    onClick = onLaunchExport,
                    primary = true,
                    modifier = Modifier.weight(1f).testTag("export_backup_button")
                )
                GlassButton(
                    text = "Импорт ZIP/JSON",
                    onClick = onLaunchImport,
                    primary = false,
                    modifier = Modifier.weight(1f).testTag("import_backup_button")
                )
            }
        }
    }
}

@Composable
private fun AppUpdateSettingsCard(
    context: Context,
    appUpdateUrl: String,
    onSaveAppUpdateUrl: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val tokens = LocalMcTheme.current
    var updateLinkDraft by remember(appUpdateUrl) { mutableStateOf(appUpdateUrl) }
    val signingFingerprint = remember(context) { readAppSigningSha256Prefix(context) }

    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = tokens.accent)
                Text("Обновление приложения", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            }
            Text(
                text = "Версия: ${BuildConfig.VERSION_NAME} (код сборки ${BuildConfig.VERSION_CODE}). Пакет: ${BuildConfig.APPLICATION_ID}. Подпись (SHA-256): $signingFingerprint. Если Android пишет «Приложение не установлено», проверьте совпадение ключа подписи или сделайте Экспорт ZIP перед переустановкой.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
            OutlinedTextField(
                value = updateLinkDraft,
                onValueChange = { updateLinkDraft = it },
                label = { Text("Ссылка на GitHub-репозиторий / Releases / APK") },
                placeholder = { Text("https://github.com/user/repo") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton(
                    text = "Сохранить ссылку",
                    primary = false,
                    onClick = {
                        onSaveAppUpdateUrl(updateLinkDraft.trim())
                        onShowMessage("Ссылка обновлений сохранена")
                    },
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = "Скачать APK",
                    primary = true,
                    onClick = {
                        val raw = updateLinkDraft.trim()
                        if (raw.isEmpty()) {
                            onShowMessage("Укажите ссылку на GitHub-репозиторий, Releases или APK")
                        } else {
                            val withScheme = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
                            val normalized = resolveDirectApkOrReleaseUrl(withScheme)
                            onSaveAppUpdateUrl(raw)
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
                            }.onFailure {
                                onShowMessage("Не удалось открыть ссылку")
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BackgroundImagePickerRow(
    label: String,
    hasImage: Boolean,
    onPickGallery: () -> Unit,
    onPickFile: () -> Unit,
    onClear: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassButton(
            text = label,
            onClick = onPickGallery,
            primary = false,
            modifier = Modifier.weight(1f)
        )
        GlassButton(
            text = "Файл",
            onClick = onPickFile,
            primary = false
        )
        if (hasImage) {
            TextButton(onClick = onClear) {
                Text("Сброс", color = LocalMcTheme.current.danger)
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    switchModifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalMcTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.textPrimary,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = switchModifier)
    }
}

internal fun resolveDirectApkOrReleaseUrl(url: String): String {
    val clean = url.trim().trimEnd('/').removeSuffix(".git")
    val repoOnlyRegex = Regex("^https?://github\\.com/([^/]+)/([^/]+)$", RegexOption.IGNORE_CASE)
    val releasesPageRegex = Regex("^https?://github\\.com/([^/]+)/([^/]+)/releases(?:/latest)?$", RegexOption.IGNORE_CASE)
    return when {
        repoOnlyRegex.matches(clean) -> "$clean/releases/latest/download/MainCharacter-latest.apk"
        releasesPageRegex.matches(clean) -> clean.substringBefore("/releases") + "/releases/latest/download/MainCharacter-latest.apk"
        else -> url.trim()
    }
}

@Suppress("DEPRECATION")
private fun readAppSigningSha256Prefix(context: Context): String {
    return runCatching {
        val pm = context.packageManager
        val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            info.signatures?.firstOrNull()?.toByteArray()
        } ?: return "недоступен"
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        digest.take(6).joinToString(":") { "%02X".format(it) }
    }.getOrDefault("недоступен")
}
