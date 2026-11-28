package com.example.feature.home

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.tr
import com.example.data.local.LocalMediaStorage
import com.example.data.local.MediaKind
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MindTelegramDialog(
    channelDisplay: String,
    botConfigured: Boolean,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onPublish: (
        description: String,
        eventEpochDay: Long,
        location: String,
        mediaUris: List<Uri>,
        sendToTelegram: Boolean,
        onComplete: (Result<String>) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalMcTheme.current
    val today = remember { LocalDate.now() }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru")) }

    var description by remember { mutableStateOf("") }
    var eventEpochDay by remember { mutableLongStateOf(today.toEpochDay()) }
    var location by remember { mutableStateOf("") }
    var selectedMedia by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var sendToTelegram by remember(botConfigured) { mutableStateOf(botConfigured) }
    var showDatePicker by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var inlineError by remember { mutableStateOf<String?>(null) }

    val formattedDate = remember(eventEpochDay) {
        LocalDate.ofEpochDay(eventEpochDay).format(dateFormatter)
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedMedia = (selectedMedia + uris).distinct().take(10)
            inlineError = null
        }
    }

    val fallbackContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedMedia = (selectedMedia + uris).distinct().take(10)
            inlineError = null
        }
    }

    fun launchMediaPicker() {
        runCatching {
            mediaPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
            )
        }.onFailure {
            runCatching {
                fallbackContentLauncher.launch("*/*")
            }.onFailure {
                Toast.makeText(context, "Не удалось открыть галерею", Toast.LENGTH_SHORT).show()
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = null,
                    tint = Color(0xFF38A5E8)
                )
                Text("Mind Telegram", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (botConfigured) Color(0xFF38A5E8).copy(alpha = 0.12f) else tokens.cardSurface,
                    border = BorderStroke(
                        1.dp,
                        if (botConfigured) Color(0xFF38A5E8).copy(alpha = 0.45f) else tokens.cardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (botConfigured) {
                                    "Канал: $channelDisplay"
                                } else {
                                    "Telegram-бот не настроен"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (botConfigured) Color(0xFF38A5E8) else tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (botConfigured) {
                                    tr("Пост отправится в канал и сохранится в Хронологию", "Post will be sent to channel & saved to My Timeline")
                                } else {
                                    tr("Запись сохранится локально. Для автопоста укажите Token бота.", "Entry will be saved locally. Add bot token for channel auto-post.")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                        }
                        TextButton(onClick = {
                            onDismiss()
                            onOpenSettings()
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Настроить бота",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        description = it
                        inlineError = null
                    },
                    label = { Text("Описание") },
                    minLines = 3,
                    maxLines = 6,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mind_tg_description_input")
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.cardSurfaceElevated,
                    border = BorderStroke(1.dp, tokens.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !isSubmitting) { showDatePicker = true }
                        .testTag("mind_tg_date_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Дата",
                                tint = tokens.accent
                            )
                            Column {
                                Text("Дата", style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                Text(
                                    text = formattedDate,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = MonoTabularFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = tokens.textPrimary
                                )
                            }
                        }
                        Text("Изменить", style = MaterialTheme.typography.labelMedium, color = tokens.accent)
                    }
                }

                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Место (необязательно)") },
                    leadingIcon = { Icon(Icons.Rounded.Place, contentDescription = null) },
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mind_tg_location_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Медиа и файлы (${selectedMedia.size}/10)",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlassChip(
                            label = if (selectedMedia.isEmpty()) "+ Медиа" else "+ Ещё",
                            selected = true,
                            onClick = { if (!isSubmitting) launchMediaPicker() },
                            modifier = Modifier.testTag("mind_tg_pick_media_button")
                        )
                        GlassChip(
                            label = "Аудио",
                            selected = false,
                            onClick = {
                                if (!isSubmitting) {
                                    runCatching { fallbackContentLauncher.launch("audio/*") }
                                }
                            },
                            modifier = Modifier.testTag("mind_tg_pick_audio_button")
                        )
                        GlassChip(
                            label = "Файл",
                            selected = false,
                            onClick = {
                                if (!isSubmitting) {
                                    runCatching { fallbackContentLauncher.launch("*/*") }
                                }
                            },
                            modifier = Modifier.testTag("mind_tg_pick_file_button")
                        )
                    }
                }

                if (selectedMedia.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.cardSurface,
                        border = BorderStroke(1.dp, tokens.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !isSubmitting) { launchMediaPicker() }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                tint = tokens.accent
                            )
                            Text(
                                text = "Выберите фото, видео, музыку или файлы — бот опубликует пост и сохранит копию локально",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        itemsIndexed(selectedMedia, key = { idx, uri -> "${idx}_$uri" }) { idx, uri ->
                            val mediaKind = remember(uri) { LocalMediaStorage.detectUriMediaKind(context, uri) }
                            val fileName = remember(uri) {
                                LocalMediaStorage.queryUriDisplayName(context, uri)
                                    ?: uri.lastPathSegment
                                    ?: "Файл ${idx + 1}"
                            }
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tokens.cardSurfaceElevated)
                            ) {
                                when (mediaKind) {
                                    MediaKind.AUDIO -> {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(tokens.accent.copy(alpha = 0.14f))
                                                .padding(8.dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = McIcons.Music,
                                                contentDescription = "Аудио $fileName",
                                                tint = tokens.accent,
                                                modifier = Modifier.size(28.dp)
                                            )
                                            Spacer(modifier = Modifier.size(4.dp))
                                            Text(
                                                text = fileName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.textPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    MediaKind.DOCUMENT -> {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(tokens.cardSurface)
                                                .padding(8.dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Description,
                                                contentDescription = "Файл $fileName",
                                                tint = tokens.textSecondary,
                                                modifier = Modifier.size(26.dp)
                                            )
                                            Spacer(modifier = Modifier.size(4.dp))
                                            Text(
                                                text = fileName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.textPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    MediaKind.VIDEO, MediaKind.IMAGE -> {
                                        AsyncImage(
                                            model = uri,
                                            contentDescription = if (mediaKind == MediaKind.VIDEO) "Видео ${idx + 1}" else "Фото ${idx + 1}",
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
                                                    contentDescription = "Видео",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(32.dp)
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color.Black.copy(alpha = 0.7f),
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Videocam,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier
                                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                                        .size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (!isSubmitting) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.68f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                selectedMedia = selectedMedia.filterIndexed { i, _ -> i != idx }
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Убрать",
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (botConfigured) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Отправить в Telegram-канал",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textPrimary
                        )
                        Switch(
                            checked = sendToTelegram,
                            onCheckedChange = { if (!isSubmitting) sendToTelegram = it }
                        )
                    }
                }

                if (isSubmitting) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                inlineError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.danger
                    )
                }
            }
        },
        confirmButton = {
            val canSubmit = (description.isNotBlank() || selectedMedia.isNotEmpty()) && !isSubmitting
            TextButton(
                enabled = canSubmit,
                onClick = {
                    isSubmitting = true
                    inlineError = null
                    onPublish(
                        description,
                        eventEpochDay,
                        location,
                        selectedMedia,
                        botConfigured && sendToTelegram
                    ) { result ->
                        isSubmitting = false
                        result.onSuccess {
                            onDismiss()
                        }.onFailure { err ->
                            inlineError = err.message ?: "Ошибка публикации"
                        }
                    }
                },
                modifier = Modifier.testTag("mind_tg_publish_button")
            ) {
                Text(
                    text = when {
                        isSubmitting -> "Отправка..."
                        botConfigured && sendToTelegram -> "Опубликовать"
                        else -> "Сохранить локально"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSubmitting,
                onClick = onDismiss
            ) {
                Text("Отмена")
            }
        }
    )

    if (showDatePicker) {
        val initialMillis = remember(eventEpochDay) {
            LocalDate.ofEpochDay(eventEpochDay)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            eventEpochDay = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toEpochDay()
                        }
                        showDatePicker = false
                    }
                ) { Text("Выбрать") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Отмена") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
