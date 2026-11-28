package com.example.feature.profile

import android.content.Context
import android.content.Intent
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalAppLanguage
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.ModernSlider
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.tr
import com.example.core.model.AiProviderMode
import com.example.core.model.AtmosphereConfig
import com.example.core.model.AtmospherePresets
import com.example.core.model.FocusSettings
import com.example.core.model.NotificationSettings
import com.example.notifications.ReminderScheduler
import org.json.JSONObject

enum class SettingsCategory(val id: String, val labelRu: String, val labelEn: String) {
    ALL("all", "Все", "All"),
    APPEARANCE("appearance", "Оформление", "Appearance"),
    MODES("modes", "Фокус и Музыка", "Focus & Music"),
    INTEGRATIONS("integrations", "ИИ и Telegram", "AI & Telegram"),
    SYSTEM("system", "Бэкап и система", "Backup & System");

    fun displayLabel(lang: String): String = tr(lang, labelRu, labelEn)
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
    onLaunchNotifPermission: () -> Unit,
    onLaunchRingtonePicker: (Intent) -> Unit,
    onLaunchExport: () -> Unit,
    onLaunchImport: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val lang = atmosphere.appLanguage
    item(key = "settings_category_filter_row") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SettingsCategory.entries, key = { it.id }) { cat ->
                GlassChip(
                    label = cat.displayLabel(lang),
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
                title = tr(lang, "Оформление и интерфейс", "Appearance & Interface"),
                subtitle = "${atmosphere.preset.name} · ${tr(lang, "Живой фон", "Live canvas")}",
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
                    onUpdateAtmosphere = onUpdateAtmosphere
                )
            }
        }
    }

    if (showModes) {
        item(key = "cat_header_modes") {
            SettingsCategoryHeader(
                icon = Icons.Rounded.Tune,
                title = tr(lang, "Режимы: Музыка, Фокус и Граф", "Modes: Music, Focus & Graph"),
                subtitle = tr(
                    lang,
                    "Цель ${focusSettings.dailyGoalMinutes} мин · мягкое свечение",
                    "Goal ${focusSettings.dailyGoalMinutes} min · soft glow"
                ),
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
                    onUpdateAtmosphere = onUpdateAtmosphere
                )
            }
            item(key = "focus_settings_card") {
                FocusModeSettingsCard(
                    atmosphere = atmosphere,
                    focusSettings = focusSettings,
                    onUpdateAtmosphere = onUpdateAtmosphere,
                    onUpdateFocusSettings = onUpdateFocusSettings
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
                title = tr(lang, "Интеграции: ИИ и Telegram", "Integrations: AI & Telegram"),
                subtitle = "${if (aiUnlocked) tr(lang, "ИИ включён", "AI enabled") else tr(lang, "ИИ скрыт", "AI hidden")} · ${if (tgConnected) tr(lang, "Telegram подключён", "Telegram connected") else tr(lang, "Бот не настроен", "Bot not configured")}",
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
                title = tr(lang, "Уведомления, бэкап и система", "Notifications, Backup & System"),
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
                    context = context,
                    notificationSettings = notificationSettings,
                    onUpdateNotifications = onUpdateNotifications,
                    onLaunchNotifPermission = onLaunchNotifPermission,
                    onLaunchRingtonePicker = onLaunchRingtonePicker,
                    onShowMessage = onShowMessage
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
                    contentDescription = if (expanded) tr("Свернуть раздел", "Collapse section") else tr("Развернуть раздел", "Expand section"),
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
            Text(
                text = tr("Язык интерфейса", "App Language"),
                style = MaterialTheme.typography.titleMedium,
                color = tokens.textPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(
                    label = "Русский",
                    selected = atmosphere.appLanguage != "en",
                    onClick = { onUpdateAtmosphere(atmosphere.copy(appLanguage = "ru")) },
                    modifier = Modifier.testTag("settings_lang_ru")
                )
                GlassChip(
                    label = "English",
                    selected = atmosphere.appLanguage == "en",
                    onClick = { onUpdateAtmosphere(atmosphere.copy(appLanguage = "en")) },
                    modifier = Modifier.testTag("settings_lang_en")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(tr("Цветовые пресеты (${AtmospherePresets.all.size})", "Color presets (${AtmospherePresets.all.size})"), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                TextButton(
                    onClick = {
                        val exportJson = JSONObject().apply {
                            put("presetId", atmosphere.presetId)
                            put("presetName", atmosphere.preset.name)
                            put("accentArgb", atmosphere.effectiveAccent.toArgb())
                            put("cardCornerRadiusDp", atmosphere.cardCornerRadiusDp)
                            put("cardBrightness", atmosphere.cardBrightness)
                            put("cardShadowIntensity", atmosphere.cardShadowIntensity)
                            put("focusGradientBrightness", focusSettings.gradientBrightness)
                        }.toString(2)
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, exportJson)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(share, "Export theme"))
                        }
                    }
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" ${tr("Экспорт", "Export")}", color = tokens.accent)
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

            Text(tr("Акцентный цвет", "Accent color"), style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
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
    val lang = LocalAppLanguage.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("Карточки и поверхности", "Cards & Surfaces"), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            Text(tr("Цвет карточек", "Card color"), style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
            val cardSwatches = listOf(
                null to tr(lang, "Пресет", "Preset"),
                Color(0xFF000000) to tr(lang, "Чёрный", "Black"),
                Color(0xFF131620) to tr(lang, "Графит", "Graphite"),
                Color(0xFF16202C) to tr(lang, "Сталь", "Steel"),
                Color(0xFF1C172E) to tr(lang, "Индиго", "Indigo"),
                Color(0xFF13221B) to tr(lang, "Хвоя", "Pine"),
                Color(0xFF241614) to tr(lang, "Янтарь", "Amber"),
                Color(0xFF24141E) to tr(lang, "Рубин", "Ruby")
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

            Text("${tr("Яркость карточек", "Card brightness")}: ${(atmosphere.cardBrightness.coerceIn(0f, 1f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
            ModernSlider(
                value = atmosphere.cardBrightness.coerceIn(0f, 1f),
                onValueChange = { onUpdateAtmosphere(atmosphere.copy(cardBrightness = it.coerceIn(0f, 1f))) },
                valueRange = 0f..1f
            )
            Text("${tr("Контраст рамок карточек", "Card border contrast")}: ${(atmosphere.cardBorderIntensity.coerceIn(0f, 1f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
            ModernSlider(
                value = atmosphere.cardBorderIntensity.coerceIn(0f, 1f),
                onValueChange = { onUpdateAtmosphere(atmosphere.copy(cardBorderIntensity = it.coerceIn(0f, 1f))) },
                valueRange = 0f..1f
            )
            Text("${tr("Скругление карточек", "Corner radius")}: ${atmosphere.cardCornerRadiusDp} dp", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
            ModernSlider(
                value = atmosphere.cardCornerRadiusDp.toFloat(),
                onValueChange = { onUpdateAtmosphere(atmosphere.copy(cardCornerRadiusDp = it.toInt())) },
                valueRange = 12f..32f
            )
            SettingSwitchRow(tr("Повышенный контраст карточек", "High-contrast cards"), atmosphere.highContrastCards) {
                onUpdateAtmosphere(atmosphere.copy(highContrastCards = it))
            }
            Text("${tr("Тени карточек", "Card shadows")}: ${(atmosphere.cardShadowIntensity.coerceIn(0f, 1f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
            ModernSlider(
                value = atmosphere.cardShadowIntensity.coerceIn(0f, 1f),
                onValueChange = {
                    val v = it.coerceIn(0f, 1f)
                    onUpdateAtmosphere(atmosphere.copy(cardShadowIntensity = v, softShadowsEnabled = v > 0.02f))
                },
                valueRange = 0f..1f,
                modifier = Modifier.testTag("card_shadow_intensity_slider")
            )
        }
    }
}

@Composable
private fun GlobalVisualCard(
    atmosphere: AtmosphereConfig,
    onUpdateAtmosphere: (AtmosphereConfig) -> Unit
) {
    val tokens = LocalMcTheme.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("Визуализация и общий фон", "Visuals & Background"), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            SettingSwitchRow(tr("Вспышки и волны при касании", "Touch flashes & ripples"), atmosphere.touchReactionEnabled) {
                onUpdateAtmosphere(atmosphere.copy(touchReactionEnabled = it))
            }
            if (atmosphere.touchReactionEnabled) {
                Text("${tr("Яркость вспышек при касании", "Touch flash intensity")}: ${(atmosphere.touchFlashIntensity.coerceIn(0.05f, 1.0f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                ModernSlider(
                    value = atmosphere.touchFlashIntensity.coerceIn(0.05f, 1.0f),
                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(touchFlashIntensity = it.coerceIn(0.05f, 1.0f))) },
                    valueRange = 0.05f..1.0f
                )
            }
            SettingSwitchRow(tr("Параллакс по гироскопу", "Gyroscope parallax"), atmosphere.gyroParallaxEnabled) {
                onUpdateAtmosphere(atmosphere.copy(gyroParallaxEnabled = it))
            }
            Text("${tr("Интенсивность подсветки", "Glow intensity")}: ${(atmosphere.fluidIntensity.coerceIn(0.05f, 1.0f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
            ModernSlider(
                value = atmosphere.fluidIntensity.coerceIn(0.05f, 1.0f),
                onValueChange = { onUpdateAtmosphere(atmosphere.copy(fluidIntensity = it.coerceIn(0.05f, 1.0f))) },
                valueRange = 0.05f..1.0f
            )
            Text("${tr("Скорость переливания градиента", "Gradient speed")}: ${"%.1f".format(atmosphere.fluidSpeed)}x", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
            ModernSlider(
                value = atmosphere.fluidSpeed.coerceIn(0.1f, 2.5f),
                onValueChange = { onUpdateAtmosphere(atmosphere.copy(fluidSpeed = it.coerceIn(0.1f, 2.5f))) },
                valueRange = 0.1f..2.5f
            )
        }
    }
}

@Composable
private fun MusicVisualCard(
    atmosphere: AtmosphereConfig,
    onUpdateAtmosphere: (AtmosphereConfig) -> Unit
) {
    val tokens = LocalMcTheme.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("Фон и свет в Музыке", "Music Glow & Background"), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            SettingSwitchRow(tr("Мягкий свет за обложкой в Музыке", "Soft glow behind Music artwork"), atmosphere.musicGradientEnabled) {
                onUpdateAtmosphere(atmosphere.copy(musicGradientEnabled = it))
            }
            SettingSwitchRow(tr("Чистый чёрный AMOLED в Музыке", "Pure black AMOLED in Music"), atmosphere.musicAmoledBlack) {
                onUpdateAtmosphere(atmosphere.copy(musicAmoledBlack = it))
            }

            Text(tr("Палитра фона Музыки", "Music background preset"), style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "music_preset_follow") {
                    GlassChip(label = tr("Как в теме", "Follow theme"), selected = atmosphere.musicBgPresetId == null, onClick = {
                        onUpdateAtmosphere(atmosphere.copy(musicBgPresetId = null))
                    })
                }
                items(AtmospherePresets.all, key = { "music_${it.id}" }) { p ->
                    GlassChip(label = p.name, selected = atmosphere.musicBgPresetId == p.id, onClick = {
                        onUpdateAtmosphere(atmosphere.copy(musicBgPresetId = p.id))
                    })
                }
            }

            Text(tr("Цвет свечения", "Glow color"), style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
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
                Text("${tr("Яркость свечения Музыки", "Music glow intensity")}: ${(atmosphere.musicGradientIntensity.coerceIn(0.05f, 1.0f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                ModernSlider(
                    value = atmosphere.musicGradientIntensity.coerceIn(0.05f, 1.0f),
                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(musicGradientIntensity = it.coerceIn(0.05f, 1.0f))) },
                    valueRange = 0.05f..1.0f
                )
                Text("${tr("Плавная скорость дрейфа", "Drift speed")}: ${"%.1f".format(atmosphere.musicGradientSpeed)}x", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                ModernSlider(
                    value = atmosphere.musicGradientSpeed.coerceIn(0.1f, 2.5f),
                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(musicGradientSpeed = it.coerceIn(0.1f, 2.5f))) },
                    valueRange = 0.1f..2.5f
                )
                Text("${tr("Концентрация света в центре", "Center focus")}: ${(atmosphere.musicGradientSharpness.coerceIn(0.1f, 1.0f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                ModernSlider(
                    value = atmosphere.musicGradientSharpness.coerceIn(0.1f, 1.0f),
                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(musicGradientSharpness = it.coerceIn(0.1f, 1.0f))) },
                    valueRange = 0.1f..1.0f
                )
                Text("${tr("Отклик на громкость", "Audio reactivity")}: ${(atmosphere.musicAudioReactivity.coerceIn(0.0f, 1.5f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                ModernSlider(
                    value = atmosphere.musicAudioReactivity.coerceIn(0.0f, 1.5f),
                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(musicAudioReactivity = it.coerceIn(0.0f, 1.5f))) },
                    valueRange = 0.0f..1.5f
                )
            }
        }
    }
}

@Composable
private fun FocusModeSettingsCard(
    atmosphere: AtmosphereConfig,
    focusSettings: FocusSettings,
    onUpdateAtmosphere: (AtmosphereConfig) -> Unit,
    onUpdateFocusSettings: (FocusSettings) -> Unit
) {
    val tokens = LocalMcTheme.current
    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("Настройки Фокус", "Focus Settings"), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            SettingSwitchRow(tr("AMOLED чёрный фон в Фокусе", "AMOLED black background in Focus"), atmosphere.focusAmoledBlack) {
                onUpdateAtmosphere(atmosphere.copy(focusAmoledBlack = it))
            }
            SettingSwitchRow(tr("Переливающийся градиент в Фокусе", "Gradient glow in Focus"), atmosphere.focusGradientEnabled) {
                onUpdateAtmosphere(atmosphere.copy(focusGradientEnabled = it))
            }
            Text(tr("Палитра градиента Фокуса", "Focus gradient preset"), style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "focus_preset_follow") {
                    GlassChip(label = tr("Как в теме", "Follow theme"), selected = atmosphere.focusBgPresetId == null, onClick = {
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
                    text = "${tr("Яркость градиента Фокуса", "Focus gradient brightness")}: ${(focusSettings.gradientBrightness.coerceIn(0.05f, 1.0f) * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.accent
                )
                Text(
                    text = tr(
                        "Смягчённая палитра (-50% яркости от прошлой версии) для спокойной концентрации без нагрузки на глаза.",
                        "Softened palette (-50% brightness) for calm concentration without eye strain."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
                ModernSlider(
                    value = focusSettings.gradientBrightness.coerceIn(0.05f, 1.0f),
                    onValueChange = { onUpdateFocusSettings(focusSettings.copy(gradientBrightness = it.coerceIn(0.05f, 1.0f))) },
                    valueRange = 0.05f..1.0f
                )

                Text(
                    text = "${tr("Усиление вспышек под музыку", "Music flash boost")}: +${focusSettings.focusFlashBoostPercent.coerceIn(0, 200)}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.accent
                )
                ModernSlider(
                    value = focusSettings.focusFlashBoostPercent.coerceIn(0, 200).toFloat(),
                    onValueChange = { onUpdateFocusSettings(focusSettings.copy(focusFlashBoostPercent = it.toInt().coerceIn(0, 200))) },
                    valueRange = 0f..200f,
                    modifier = Modifier.testTag("focus_flash_boost_slider")
                )

                Text("${tr("Скорость переливания в Фокусе", "Focus gradient speed")}: ${"%.1f".format(atmosphere.focusGradientSpeed)}x", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                ModernSlider(
                    value = atmosphere.focusGradientSpeed.coerceIn(0.1f, 2.5f),
                    onValueChange = { onUpdateAtmosphere(atmosphere.copy(focusGradientSpeed = it.coerceIn(0.1f, 2.5f))) },
                    valueRange = 0.1f..2.5f
                )
            }

            SettingSwitchRow(tr("Завершать фокус при сворачивании (для DeX можно выкл.)", "Stop Focus on minimize (disable for DeX)"), focusSettings.stopOnMinimize) {
                onUpdateFocusSettings(focusSettings.copy(stopOnMinimize = it))
            }
            SettingSwitchRow(
                title = tr("Не беспокоить во время Фокуса", "Do Not Disturb during Focus"),
                checked = focusSettings.doNotDisturbInFocus,
                switchModifier = Modifier.testTag("focus_dnd_switch")
            ) {
                onUpdateFocusSettings(focusSettings.copy(doNotDisturbInFocus = it))
            }
            Text(
                text = tr(
                    "Заглушает напоминания и звуки уведомлений, пока активна сессия Фокуса.",
                    "Silences reminders and notification alerts while a Focus session is active."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
            var dailyGoalDraft by remember(focusSettings.dailyGoalMinutes) {
                mutableStateOf(focusSettings.dailyGoalMinutes.toString())
            }
            OutlinedTextField(
                value = dailyGoalDraft,
                onValueChange = { raw ->
                    val digits = raw.filter { ch -> ch.isDigit() }.take(3)
                    dailyGoalDraft = digits
                    digits.toIntOrNull()?.takeIf { it in 5..720 }?.let { mins ->
                        onUpdateFocusSettings(focusSettings.copy(dailyGoalMinutes = mins))
                    }
                },
                label = { Text(tr("Дневная цель фокуса (мин, 5–720)", "Daily focus goal (min, 5–720)")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("focus_daily_goal_input")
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
                Text(tr("Граф знаний и симулятор", "Knowledge Graph & Simulator"), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            }
            SettingSwitchRow(
                title = tr("Физика графа", "Graph physics"),
                checked = atmosphere.graphSpacePhysicsEnabled,
                switchModifier = Modifier.testTag("graph_space_physics_switch")
            ) {
                onUpdateAtmosphere(atmosphere.copy(graphSpacePhysicsEnabled = it))
            }
            SettingSwitchRow(
                title = tr("What If (Вкладка)", "What If (Tab)"),
                checked = atmosphere.whatIfEnabled,
                switchModifier = Modifier.testTag("what_if_enabled_switch")
            ) {
                onUpdateAtmosphere(atmosphere.copy(whatIfEnabled = it))
            }
            Text(
                text = tr(
                    "Офлайн-симулятор сценариев (в разделе «Все разделы» и Ctrl+9 в DeX).",
                    "Offline scenario simulator (in All Sections and Ctrl+9 in DeX)."
                ),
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
    val lang = LocalAppLanguage.current
    var geminiKeyDraft by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
    var geminiModelDraft by remember(geminiModel) {
        mutableStateOf(
            if (geminiModel == "gemini-3.5-flash-lite") "gemini-2.5-flash" else geminiModel
        )
    }
    var openAiKeyDraft by remember(openAiApiKey) { mutableStateOf(openAiApiKey) }
    var openAiModelDraft by remember(openAiModel) { mutableStateOf(openAiModel) }
    val aiUnlocked = geminiApiKey.isNotBlank() || openAiApiKey.isNotBlank()

    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = tokens.accent)
                Text(tr("ИИ-помощник (Gemini / ChatGPT)", "AI Assistant (Gemini / ChatGPT)"), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (aiUnlocked) tokens.success.copy(alpha = 0.14f) else tokens.cardSurface,
                border = BorderStroke(1.dp, if (aiUnlocked) tokens.success.copy(alpha = 0.45f) else tokens.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (aiUnlocked) {
                        tr("ИИ-помощник активен и отображается на главном экране и в меню.", "AI Assistant is active on Home and in the menu.")
                    } else {
                        tr(
                            "Раздел «ИИ-помощник» скрыт. Введите Gemini API-ключ или OpenAI API-ключ и сохраните, чтобы включить ассистента.",
                            "AI Assistant is hidden. Enter a Gemini or OpenAI API key and save to enable it."
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (aiUnlocked) tokens.success else tokens.textSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            Text(tr("Активный провайдер", "Active provider"), style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(label = "Gemini", selected = aiProvider == AiProviderMode.GEMINI, onClick = { onSetAiProvider(AiProviderMode.GEMINI) })
                GlassChip(label = "ChatGPT", selected = aiProvider == AiProviderMode.CHATGPT, onClick = { onSetAiProvider(AiProviderMode.CHATGPT) })
            }

            OutlinedTextField(
                value = geminiKeyDraft,
                onValueChange = { geminiKeyDraft = it },
                label = { Text(tr("Ключ Gemini API (AIza...)", "Gemini API Key (AIza...)")) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_gemini_key_input")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.0-flash")) { m ->
                    GlassChip(label = m, selected = geminiModelDraft == m, onClick = { geminiModelDraft = m })
                }
            }

            OutlinedTextField(
                value = openAiKeyDraft,
                onValueChange = { openAiKeyDraft = it },
                label = { Text(tr("Ключ OpenAI API (sk-... для ChatGPT)", "OpenAI API Key (sk-...)")) },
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
                text = tr("Сохранить настройки ИИ", "Save AI settings"),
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
                        if (cleanGemini.isNotBlank() || cleanOpenAi.isNotBlank()) {
                            tr(lang, "ИИ-помощник включён и сохранён", "AI Assistant enabled and saved")
                        } else {
                            tr(lang, "Ключи очищены, ИИ-помощник скрыт", "Keys cleared, AI Assistant hidden")
                        }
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
    val lang = LocalAppLanguage.current
    var botTokenDraft by remember(telegramBotToken) { mutableStateOf(telegramBotToken) }
    var chatIdDraft by remember(telegramChatId) { mutableStateOf(telegramChatId) }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, tint = tokens.accent)
                Text(tr("Telegram-бот для Mind Telegram", "Telegram Bot for Mind Telegram"), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            }
            Text(
                text = tr(
                    "Добавьте бота из @BotFather администратором вашего Telegram-канала. При публикации через «Mind Telegram» фото, видео, дата и описание сразу отправятся в канал и сохранятся локально в приложении.",
                    "Add your @BotFather bot as an admin of your Telegram channel. Posts created via Mind Telegram are published to the channel and saved locally."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
            OutlinedTextField(
                value = botTokenDraft,
                onValueChange = { botTokenDraft = it },
                label = { Text(tr("Токен Telegram-бота (123456:ABC...)", "Telegram Bot Token (123456:ABC...)")) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_tg_bot_token_input")
            )
            OutlinedTextField(
                value = chatIdDraft,
                onValueChange = { chatIdDraft = it },
                label = { Text(tr("@канал или Chat ID (например -100...)", "@channel or Chat ID (e.g. -100...)")) },
                placeholder = { Text(profileTelegramChannel.ifBlank { "@my_channel / -1001234567890" }) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_tg_chat_id_input")
            )
            GlassButton(
                text = tr("Сохранить Telegram-бота", "Save Telegram bot"),
                primary = false,
                onClick = {
                    onSaveTelegramBotConfig(botTokenDraft.trim(), chatIdDraft.trim())
                    onShowMessage(tr(lang, "Настройки Telegram-бота сохранены", "Telegram bot settings saved"))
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
    context: Context,
    notificationSettings: NotificationSettings,
    onUpdateNotifications: (NotificationSettings) -> Unit,
    onLaunchNotifPermission: () -> Unit,
    onLaunchRingtonePicker: (Intent) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val tokens = LocalMcTheme.current
    val lang = LocalAppLanguage.current

    var remHourDraft by remember { mutableStateOf("%02d".format(notificationSettings.reminderHour)) }
    var remMinuteDraft by remember { mutableStateOf("%02d".format(notificationSettings.reminderMinute)) }
    LaunchedEffect(notificationSettings.reminderHour) {
        if (remHourDraft.toIntOrNull() != notificationSettings.reminderHour) {
            remHourDraft = "%02d".format(notificationSettings.reminderHour)
        }
    }
    LaunchedEffect(notificationSettings.reminderMinute) {
        if (remMinuteDraft.toIntOrNull() != notificationSettings.reminderMinute) {
            remMinuteDraft = "%02d".format(notificationSettings.reminderMinute)
        }
    }

    var qStartH by remember { mutableStateOf("%02d".format(notificationSettings.quietStartHour)) }
    var qStartM by remember { mutableStateOf("%02d".format(notificationSettings.quietStartMinute)) }
    var qEndH by remember { mutableStateOf("%02d".format(notificationSettings.quietEndHour)) }
    var qEndM by remember { mutableStateOf("%02d".format(notificationSettings.quietEndMinute)) }
    LaunchedEffect(notificationSettings.quietStartHour) {
        if (qStartH.toIntOrNull() != notificationSettings.quietStartHour) {
            qStartH = "%02d".format(notificationSettings.quietStartHour)
        }
    }
    LaunchedEffect(notificationSettings.quietStartMinute) {
        if (qStartM.toIntOrNull() != notificationSettings.quietStartMinute) {
            qStartM = "%02d".format(notificationSettings.quietStartMinute)
        }
    }
    LaunchedEffect(notificationSettings.quietEndHour) {
        if (qEndH.toIntOrNull() != notificationSettings.quietEndHour) {
            qEndH = "%02d".format(notificationSettings.quietEndHour)
        }
    }
    LaunchedEffect(notificationSettings.quietEndMinute) {
        if (qEndM.toIntOrNull() != notificationSettings.quietEndMinute) {
            qEndM = "%02d".format(notificationSettings.quietEndMinute)
        }
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("Уведомления и расписание", "Notifications & Schedule"), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)

            SettingSwitchRow(
                title = tr("Ежедневное напоминание", "Daily reminder"),
                checked = notificationSettings.enabled,
                switchModifier = Modifier.testTag("settings_notif_daily_switch")
            ) { wantEnable ->
                if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    onLaunchNotifPermission()
                } else {
                    onUpdateNotifications(notificationSettings.copy(enabled = wantEnable))
                }
            }

            Text(
                text = tr("Время ежедневного напоминания", "Daily reminder time"),
                style = MaterialTheme.typography.labelLarge,
                color = tokens.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = remHourDraft,
                    onValueChange = { raw ->
                        val digits = raw.filter { ch -> ch.isDigit() }.take(2)
                        remHourDraft = digits
                        digits.toIntOrNull()?.takeIf { it in 0..23 }?.let { h ->
                            onUpdateNotifications(notificationSettings.copy(reminderHour = h))
                        }
                    },
                    label = { Text(tr("Часы", "Hours")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = MonoTabularFontFamily,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_notif_hour_input")
                )
                Text(":", style = MaterialTheme.typography.titleLarge, color = tokens.textSecondary)
                OutlinedTextField(
                    value = remMinuteDraft,
                    onValueChange = { raw ->
                        val digits = raw.filter { ch -> ch.isDigit() }.take(2)
                        remMinuteDraft = digits
                        digits.toIntOrNull()?.takeIf { it in 0..59 }?.let { m ->
                            onUpdateNotifications(notificationSettings.copy(reminderMinute = m))
                        }
                    },
                    label = { Text(tr("Минуты", "Minutes")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = MonoTabularFontFamily,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_notif_minute_input")
                )
            }

            SettingSwitchRow(
                title = tr("Уведомления о задачах и дедлайнах", "Task & deadline alerts"),
                checked = notificationSettings.taskRemindersEnabled,
                switchModifier = Modifier.testTag("settings_notif_tasks_switch")
            ) {
                onUpdateNotifications(notificationSettings.copy(taskRemindersEnabled = it))
            }

            SettingSwitchRow(
                title = tr("Тихие часы (ночной режим)", "Quiet hours"),
                checked = notificationSettings.quietHoursEnabled,
                switchModifier = Modifier.testTag("settings_notif_quiet_switch")
            ) {
                onUpdateNotifications(notificationSettings.copy(quietHoursEnabled = it))
            }

            if (notificationSettings.quietHoursEnabled) {
                Text(
                    text = tr("Начало и конец тихих часов", "Quiet hours start & end"),
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = qStartH,
                        onValueChange = { raw ->
                            val digits = raw.filter { ch -> ch.isDigit() }.take(2)
                            qStartH = digits
                            digits.toIntOrNull()?.takeIf { it in 0..23 }?.let { h ->
                                onUpdateNotifications(notificationSettings.copy(quietStartHour = h))
                            }
                        },
                        label = { Text(tr("С ч", "From h")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = MonoTabularFontFamily,
                            textAlign = TextAlign.Center
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_quiet_start_hour_input")
                    )
                    OutlinedTextField(
                        value = qStartM,
                        onValueChange = { raw ->
                            val digits = raw.filter { ch -> ch.isDigit() }.take(2)
                            qStartM = digits
                            digits.toIntOrNull()?.takeIf { it in 0..59 }?.let { m ->
                                onUpdateNotifications(notificationSettings.copy(quietStartMinute = m))
                            }
                        },
                        label = { Text(tr("м", "m")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = MonoTabularFontFamily,
                            textAlign = TextAlign.Center
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_quiet_start_minute_input")
                    )
                    Text("—", color = tokens.textMuted)
                    OutlinedTextField(
                        value = qEndH,
                        onValueChange = { raw ->
                            val digits = raw.filter { ch -> ch.isDigit() }.take(2)
                            qEndH = digits
                            digits.toIntOrNull()?.takeIf { it in 0..23 }?.let { h ->
                                onUpdateNotifications(notificationSettings.copy(quietEndHour = h))
                            }
                        },
                        label = { Text(tr("До ч", "To h")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = MonoTabularFontFamily,
                            textAlign = TextAlign.Center
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_quiet_end_hour_input")
                    )
                    OutlinedTextField(
                        value = qEndM,
                        onValueChange = { raw ->
                            val digits = raw.filter { ch -> ch.isDigit() }.take(2)
                            qEndM = digits
                            digits.toIntOrNull()?.takeIf { it in 0..59 }?.let { m ->
                                onUpdateNotifications(notificationSettings.copy(quietEndMinute = m))
                            }
                        },
                        label = { Text(tr("м", "m")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = MonoTabularFontFamily,
                            textAlign = TextAlign.Center
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_quiet_end_minute_input")
                    )
                }
            }

            SettingSwitchRow(
                title = tr("Вибрация уведомлений", "Notification vibration"),
                checked = notificationSettings.vibrateEnabled,
                switchModifier = Modifier.testTag("settings_notif_vibrate_switch")
            ) {
                onUpdateNotifications(notificationSettings.copy(vibrateEnabled = it))
            }

            SettingSwitchRow(
                title = tr("Высокий приоритет (баннеры)", "High priority banners"),
                checked = notificationSettings.highPriorityEnabled,
                switchModifier = Modifier.testTag("settings_notif_priority_switch")
            ) {
                onUpdateNotifications(notificationSettings.copy(highPriorityEnabled = it))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassButton(
                    text = if (notificationSettings.soundUri == null) tr("Выбрать звук", "Pick sound") else tr("Звук · Изменить", "Sound · Change"),
                    primary = false,
                    onClick = {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        }
                        onLaunchRingtonePicker(intent)
                    },
                    modifier = Modifier.weight(1f)
                )
                if (notificationSettings.soundUri != null) {
                    GlassButton(
                        text = tr("Сбросить", "Reset"),
                        primary = false,
                        onClick = {
                            onUpdateNotifications(notificationSettings.copy(soundUri = null))
                        }
                    )
                }
            }

            GlassButton(
                text = tr("Проверить уведомление", "Send test notification"),
                primary = true,
                onClick = {
                    val ok = ReminderScheduler.sendTestNotification(context, notificationSettings)
                    onShowMessage(
                        if (ok) {
                            tr(lang, "Тестовое уведомление отправлено", "Test notification sent")
                        } else {
                            tr(lang, "Разрешите уведомления в настройках системы", "Allow notifications in system settings")
                        }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_notif_test_button")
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
            Text(tr("Резервное копирование", "Backup & Restore"), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            Text(
                text = tr(
                    "Экспортируйте или восстановите все данные, фото, видео и настройки одним ZIP/JSON-файлом.",
                    "Export or restore all data, photos, videos and settings in a single ZIP/JSON archive."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    text = tr("Экспорт ZIP", "Export ZIP"),
                    onClick = onLaunchExport,
                    primary = true,
                    modifier = Modifier.weight(1f).testTag("export_backup_button")
                )
                GlassButton(
                    text = tr("Импорт ZIP/JSON", "Import ZIP/JSON"),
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
    val lang = LocalAppLanguage.current
    var updateLinkDraft by remember(appUpdateUrl) { mutableStateOf(appUpdateUrl) }

    GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = tokens.accent)
                Text(tr("Обновление приложения", "App Update"), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            }
            Text(
                text = "${tr("Версия", "Version")}: ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
            OutlinedTextField(
                value = updateLinkDraft,
                onValueChange = { updateLinkDraft = it },
                label = { Text(tr("Ссылка на GitHub-репозиторий / Releases / APK", "GitHub repo / Releases / APK URL")) },
                placeholder = { Text("https://github.com/user/repo") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton(
                    text = tr("Сохранить ссылку", "Save URL"),
                    primary = false,
                    onClick = {
                        onSaveAppUpdateUrl(updateLinkDraft.trim())
                        onShowMessage(tr(lang, "Ссылка обновлений сохранена", "Update URL saved"))
                    },
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = tr("Скачать APK", "Download APK"),
                    primary = true,
                    onClick = {
                        val raw = updateLinkDraft.trim()
                        if (raw.isEmpty()) {
                            onShowMessage(tr(lang, "Укажите ссылку на GitHub-репозиторий, Releases или APK", "Enter a GitHub, Releases, or APK link"))
                        } else {
                            val withScheme = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
                            val normalized = resolveDirectApkOrReleaseUrl(withScheme)
                            onSaveAppUpdateUrl(raw)
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
                            }.onFailure {
                                onShowMessage(tr(lang, "Не удалось открыть ссылку", "Could not open link"))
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
