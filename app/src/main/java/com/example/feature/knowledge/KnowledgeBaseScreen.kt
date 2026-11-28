package com.example.feature.knowledge

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CallMerge
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EmptyStateCard
import com.example.core.designsystem.GlassButton
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassChip
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.tr
import com.example.data.local.KnowledgeNoteEntity
import com.example.data.music.MusicPlayerState
import com.example.data.repository.KnowledgeLinkGraph
import com.example.feature.music.MiniPlayerBar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private enum class KnowledgePanelState {
    COLLAPSED,
    HALF,
    FULL
}

@Composable
fun KnowledgeBaseScreen(
    graph: KnowledgeLinkGraph,
    onUpsertNote: (KnowledgeNoteEntity) -> Unit,
    onDeleteNote: (KnowledgeNoteEntity) -> Unit,
    onMergeNotes: (Long, Long, (KnowledgeNoteEntity?) -> Unit) -> Unit = { _, _, onMerged -> onMerged(null) },
    isDeXMode: Boolean = false,
    isWideScreen: Boolean = false,
    showMiniPlayerInGraph: Boolean = false,
    playerState: MusicPlayerState = MusicPlayerState(),
    onTogglePlayPause: () -> Unit = {},
    onNextTrack: () -> Unit = {},
    onOpenMusic: () -> Unit = {},
    onDismissMiniPlayer: () -> Unit = {},
    graphSpacePhysicsEnabled: Boolean = false,
    onToggleGraphSpacePhysics: (Boolean) -> Unit = {},
    onGraphVisibilityChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedNoteId by remember { mutableStateOf<Long?>(null) }
    var showGraphScreen by remember { mutableStateOf(true) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var prefillTitle by remember { mutableStateOf("") }
    var pendingMergePair by remember { mutableStateOf<Pair<KnowledgeNoteEntity, KnowledgeNoteEntity>?>(null) }

    val selectedNote = remember(graph.notes, selectedNoteId) {
        graph.notes.find { it.id == selectedNoteId }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (showGraphScreen) {
            DisposableEffect(Unit) {
                onGraphVisibilityChanged(true)
                onDispose { onGraphVisibilityChanged(false) }
            }
            KnowledgeGraphScreen(
                graph = graph,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                isDeXMode = isDeXMode,
                isWideScreen = isWideScreen,
                showMiniPlayerInGraph = showMiniPlayerInGraph,
                playerState = playerState,
                onTogglePlayPause = onTogglePlayPause,
                onNextTrack = onNextTrack,
                onOpenMusic = onOpenMusic,
                onDismissMiniPlayer = onDismissMiniPlayer,
                graphSpacePhysicsEnabled = graphSpacePhysicsEnabled,
                onToggleGraphSpacePhysics = onToggleGraphSpacePhysics,
                onOpenListView = { showGraphScreen = false },
                onCreateNote = {
                    prefillTitle = ""
                    showCreateDialog = true
                },
                onSelectNote = {
                    selectedNoteId = it.id
                },
                onRequestMergePair = { first, second ->
                    pendingMergePair = first to second
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
        BackHandler { showGraphScreen = true }
        val filteredNotes = remember(graph.notes, searchQuery) {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) graph.notes
            else graph.notes.filter {
                it.title.lowercase().contains(q) ||
                    it.content.lowercase().contains(q) ||
                    it.sources.lowercase().contains(q)
            }
        }

        BoxWithConstraints(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            val twoColumns = maxWidth >= 780.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1280.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeader(
                    title = tr("База знаний", "Knowledge Base"),
                    subtitle = tr("Синтаксис [[Название]], обратные ссылки и граф", "[[Title]] links, backlinks, and graph"),
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(
                                onClick = { showGraphScreen = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("kb_open_graph_button")
                            ) {
                                Icon(Icons.Rounded.Hub, contentDescription = "Граф связей", tint = tokens.accent)
                            }
                            IconButton(
                                onClick = {
                                    prefillTitle = ""
                                    showCreateDialog = true
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("kb_add_note_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Новая заметка", tint = tokens.textPrimary)
                            }
                        }
                    }
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Поиск заметок и источников") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (filteredNotes.isEmpty()) {
                    EmptyStateCard(
                        icon = McIcons.Knowledge,
                        title = "База знаний пуста",
                        description = "Создавайте заметки и связывайте их через [[Название заметки]] как в Obsidian.",
                        actionLabel = "Создать заметку",
                        onAction = {
                            prefillTitle = ""
                            showCreateDialog = true
                        }
                    )
                } else if (twoColumns) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(filteredNotes, key = { it.id }) { note ->
                            KnowledgeNoteListCard(
                                note = note,
                                outgoing = graph.outgoingLinks[note.id].orEmpty().size,
                                incoming = graph.backlinks[note.id].orEmpty().size,
                                onClick = { selectedNoteId = note.id }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(filteredNotes, key = { it.id }) { note ->
                            KnowledgeNoteListCard(
                                note = note,
                                outgoing = graph.outgoingLinks[note.id].orEmpty().size,
                                incoming = graph.backlinks[note.id].orEmpty().size,
                                onClick = { selectedNoteId = note.id }
                            )
                        }
                    }
                }
            }
        }
    }

        if (selectedNote != null) {
            BackHandler { selectedNoteId = null }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.48f))
                    .clickable(onClick = { selectedNoteId = null })
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(
                    elevated = true,
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.95f)
                        .fillMaxHeight(0.92f)
                        .clickable(enabled = true, onClick = {})
                        .testTag("kb_note_overlay_card")
                ) {
                    KnowledgeNoteDetailScreen(
                        note = selectedNote,
                        graph = graph,
                        onBack = { selectedNoteId = null },
                        onSave = onUpsertNote,
                        onDelete = {
                            onDeleteNote(selectedNote)
                            selectedNoteId = null
                        },
                        onRequestMergeWith = { targetNote ->
                            pendingMergePair = selectedNote to targetNote
                        },
                        onNavigateOrCreateByTitle = { title ->
                            val existing = graph.notes.find { it.title.equals(title.trim(), ignoreCase = true) }
                            if (existing != null) {
                                selectedNoteId = existing.id
                            } else {
                                prefillTitle = title.trim()
                                showCreateDialog = true
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    pendingMergePair?.let { (firstNote, secondNote) ->
        MergeNotesConfirmDialog(
            first = firstNote,
            second = secondNote,
            onDismiss = { pendingMergePair = null },
            onConfirm = {
                pendingMergePair = null
                onMergeNotes(firstNote.id, secondNote.id) { merged ->
                    if (merged != null && selectedNoteId != null) {
                        selectedNoteId = merged.id
                    }
                }
            }
        )
    }

    if (showCreateDialog) {
        NoteEditorDialog(
            initialTitle = prefillTitle,
            initialContent = "",
            initialSources = "",
            onDismiss = { showCreateDialog = false },
            onSave = { title, content, sources ->
                onUpsertNote(KnowledgeNoteEntity(title = title, content = content, sources = sources))
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun KnowledgeNoteListCard(
    note: KnowledgeNoteEntity,
    outgoing: Int,
    incoming: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val charCount = note.title.length + note.content.length + note.sources.length
    GlassCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = note.title,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (note.content.isNotBlank()) {
                Text(
                    text = note.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Связи: ↑$outgoing · ↓$incoming · $charCount симв.",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accent
                )
                if (note.sources.isNotBlank()) {
                    Text(
                        text = "Источники",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun KnowledgeNoteDetailScreen(
    note: KnowledgeNoteEntity,
    graph: KnowledgeLinkGraph,
    onBack: () -> Unit,
    onSave: (KnowledgeNoteEntity) -> Unit,
    onDelete: () -> Unit,
    onRequestMergeWith: (KnowledgeNoteEntity) -> Unit,
    onNavigateOrCreateByTitle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    var title by remember(note.id) { mutableStateOf(note.title) }
    var content by remember(note.id) { mutableStateOf(note.content) }
    var sources by remember(note.id) { mutableStateOf(note.sources) }
    var showMergePickerDialog by remember(note.id) { mutableStateOf(false) }

    val otherNotes = remember(graph.notes, note.id) {
        graph.notes.filter { it.id != note.id }
    }

    val wikiTokens = remember(content) {
        Regex("\\[\\[([^\\]]+)]]").findAll(content).map { it.groupValues[1].trim() }.distinct().toList()
    }
    val backlinks = graph.backlinks[note.id].orEmpty()

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "note_top") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("Назад к графу", "Back to graph"), tint = tokens.textPrimary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (otherNotes.isNotEmpty()) {
                            IconButton(
                                onClick = { showMergePickerDialog = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("kb_note_merge_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CallMerge,
                                    contentDescription = tr("Объединить с другой заметкой", "Merge with another note"),
                                    tint = tokens.accent
                                )
                            }
                        }
                        GlassButton(
                            text = tr("Сохранить", "Save"),
                            onClick = {
                                if (title.isNotBlank()) {
                                    onSave(
                                        note.copy(
                                            title = title.trim(),
                                            content = content,
                                            sources = sources,
                                            updatedAtMillis = System.currentTimeMillis()
                                        )
                                    )
                                }
                            }
                        )
                        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = tr("Удалить", "Delete"), tint = tokens.danger)
                        }
                    }
                }
            }

            item(key = "note_editor") {
                GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text(tr("Название заметки", "Note title")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = content,
                            onValueChange = { content = it },
                            label = { Text(tr("Текст (используйте [[Название]] для связей)", "Body (use [[Title]] to link)")) },
                            minLines = 6,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = sources,
                            onValueChange = { sources = it },
                            label = { Text(tr("Источники", "Sources")) },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (wikiTokens.isNotEmpty()) {
                item(key = "note_outgoing") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = tr("Ссылки [[...]] из этой заметки", "Links [[...]] from this note"),
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(wikiTokens, key = { it }) { targetTitle ->
                                    GlassChip(
                                        label = "[[$targetTitle]]",
                                        selected = true,
                                        onClick = { onNavigateOrCreateByTitle(targetTitle) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "note_backlinks") {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = tr("Обратные ссылки (${backlinks.size})", "Backlinks (${backlinks.size})"),
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        if (backlinks.isEmpty()) {
                            Text(
                                text = tr(
                                    "Пока ни одна заметка не ссылается на эту через [[${note.title}]].",
                                    "No other note links here via [[${note.title}]] yet."
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textMuted
                            )
                        } else {
                            backlinks.forEach { src ->
                                GlassChip(
                                    label = src.title,
                                    selected = false,
                                    onClick = { onNavigateOrCreateByTitle(src.title) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMergePickerDialog) {
        val currentLen = computeNoteCharCount(note)
        AlertDialog(
            onDismissRequest = { showMergePickerDialog = false },
            title = { Text(tr("Объединить заметки", "Merge notes")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tr(
                            "Выберите заметку для объединения с «${note.title}» ($currentLen симв.):",
                            "Pick a note to merge with «${note.title}» ($currentLen chars):"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(otherNotes, key = { "merge_pick_${it.id}" }) { candidate ->
                            val candidateLen = computeNoteCharCount(candidate)
                            val keepCurrent = currentLen >= candidateLen
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = tokens.cardSurface,
                                border = BorderStroke(1.dp, tokens.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        showMergePickerDialog = false
                                        onRequestMergeWith(candidate)
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = candidate.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (keepCurrent) {
                                            tr(
                                                "${candidateLen} симв. · добавится в низ «${note.title}»",
                                                "${candidateLen} chars · appends to bottom of «${note.title}»"
                                            )
                                        } else {
                                            tr(
                                                "${candidateLen} симв. · «${note.title}» добавится вниз",
                                                "${candidateLen} chars · «${note.title}» appends to bottom"
                                            )
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.accent
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showMergePickerDialog = false }) { Text(tr("Отмена", "Cancel")) }
            }
        )
    }
}

@Composable
private fun MergeNotesConfirmDialog(
    first: KnowledgeNoteEntity,
    second: KnowledgeNoteEntity,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val tokens = LocalMcTheme.current
    val firstChars = computeNoteCharCount(first)
    val secondChars = computeNoteCharCount(second)
    val keepFirst = firstChars >= secondChars
    val recipient = if (keepFirst) first else second
    val donor = if (keepFirst) second else first
    val recipientChars = if (keepFirst) firstChars else secondChars
    val donorChars = if (keepFirst) secondChars else firstChars

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Объединить графы?", "Merge graphs?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr(
                        "Заметка с меньшим числом символов добавится с новой строки в низ большей заметки, источники объединятся, ссылки [[${donor.title}]] обновятся.",
                        "The shorter note will be appended on a new line at the bottom of the larger note, sources will merge, and [[${donor.title}]] links will update."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textPrimary
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.accent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = tr(
                                "Останется: «${recipient.title}» ($recipientChars симв.)",
                                "Keeps: «${recipient.title}» ($recipientChars chars)"
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.accent
                        )
                        Text(
                            text = tr(
                                "Добавится в низ и удалится: «${donor.title}» ($donorChars симв.)",
                                "Appends & removes: «${donor.title}» ($donorChars chars)"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textSecondary
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("kb_merge_confirm_button")
            ) {
                Text(tr("Объединить", "Merge"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Отмена", "Cancel")) }
        }
    )
}

private fun computeNoteCharCount(note: KnowledgeNoteEntity): Int =
    note.title.length + note.content.length + note.sources.length

private fun computeNodeMass(note: KnowledgeNoteEntity, degree: Int): Float {
    val infoChars = computeNoteCharCount(note)
    val charMass = (infoChars.toFloat() / 48f).pow(0.62f).coerceIn(0f, 12.0f)
    val linkMass = (degree * 0.35f).coerceIn(0f, 2.5f)
    return (1.0f + charMass + linkMass).coerceIn(1.0f, 15.5f)
}

private fun computeNodeBaseRadius(note: KnowledgeNoteEntity, degree: Int, physicsEnabled: Boolean): Float {
    if (!physicsEnabled) return 24f
    val infoChars = computeNoteCharCount(note)
    return (16f + sqrt(infoChars.toFloat()) * 1.25f + degree * 1.6f).coerceIn(16f, 66f)
}

private fun computePerspectiveFactor(raw: Offset, zoomScale: Float, canvasSize: IntSize): Float {
    val k = (zoomScale - 1f).coerceAtLeast(0f) * 0.14f
    if (k <= 0f) return 1f
    val dist = hypot(raw.x, raw.y)
    if (dist <= 1f) return 1f
    val minDim = minOf(canvasSize.width, canvasSize.height).toFloat().coerceAtLeast(400f)
    return 1f / (1f + k * (dist / minDim).pow(1.35f))
}

private fun worldToScreen(
    world: Offset,
    center: Offset,
    panOffset: Offset,
    zoomScale: Float,
    canvasSize: IntSize
): Offset {
    val raw = panOffset + world * zoomScale
    val factor = computePerspectiveFactor(raw, zoomScale, canvasSize)
    return center + raw * factor
}

@Composable
private fun KnowledgeGraphScreen(
    graph: KnowledgeLinkGraph,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isDeXMode: Boolean,
    isWideScreen: Boolean,
    showMiniPlayerInGraph: Boolean,
    playerState: MusicPlayerState,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onOpenMusic: () -> Unit,
    onDismissMiniPlayer: () -> Unit,
    graphSpacePhysicsEnabled: Boolean,
    onToggleGraphSpacePhysics: (Boolean) -> Unit,
    onOpenListView: () -> Unit,
    onCreateNote: () -> Unit,
    onSelectNote: (KnowledgeNoteEntity) -> Unit,
    onRequestMergePair: (KnowledgeNoteEntity, KnowledgeNoteEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMcTheme.current
    val density = LocalDensity.current
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    val worldNodes = remember { mutableStateMapOf<Long, Offset>() }
    val velocities = remember { mutableMapOf<Long, Offset>() }
    var draggingNodeId by remember { mutableStateOf<Long?>(null) }
    var physicsTick by remember { mutableIntStateOf(0) }

    var mergeModeEnabled by remember { mutableStateOf(false) }
    var mergeFirstNoteId by remember { mutableStateOf<Long?>(null) }

    var dexPanelState by remember { mutableStateOf(KnowledgePanelState.HALF) }
    var mobilePanelState by remember { mutableStateOf(KnowledgePanelState.HALF) }

    val useRightDrawer = isDeXMode || isWideScreen

    val degreeMap = remember(graph) {
        graph.notes.associate { note ->
            note.id to ((graph.outgoingLinks[note.id]?.size ?: 0) + (graph.backlinks[note.id]?.size ?: 0))
        }
    }

    val nodeMassMap = remember(graph, degreeMap, graphSpacePhysicsEnabled) {
        graph.notes.associate { note ->
            note.id to if (graphSpacePhysicsEnabled) {
                computeNodeMass(note, degreeMap[note.id] ?: 0)
            } else {
                1.0f
            }
        }
    }

    val neighborIdsMap = remember(graph) {
        val map = mutableMapOf<Long, MutableSet<Long>>()
        graph.outgoingLinks.forEach { (fromId, targets) ->
            val fromSet = map.getOrPut(fromId) { mutableSetOf() }
            targets.forEach { t ->
                fromSet.add(t.id)
                map.getOrPut(t.id) { mutableSetOf() }.add(fromId)
            }
        }
        map
    }

    val overlayNotes = remember(graph.notes, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) graph.notes
        else graph.notes.filter {
            it.title.lowercase().contains(q) ||
                it.content.lowercase().contains(q) ||
                it.sources.lowercase().contains(q)
        }
    }

    LaunchedEffect(graph.notes) {
        val count = graph.notes.size.coerceAtLeast(1)
        val baseRadius = 250f
        graph.notes.forEachIndexed { idx, note ->
            if (note.id !in worldNodes) {
                val angle = (2.0 * PI * idx / count) - PI / 2.0
                val ringRadius = if (count > 8 && idx % 2 == 1) baseRadius * 0.65f else baseRadius
                worldNodes[note.id] = Offset(
                    (ringRadius * cos(angle)).toFloat(),
                    (ringRadius * sin(angle)).toFloat()
                )
                velocities[note.id] = Offset.Zero
            }
        }
        val activeIds = graph.notes.map { it.id }.toSet()
        worldNodes.keys.toList().forEach { id ->
            if (id !in activeIds) {
                worldNodes.remove(id)
                velocities.remove(id)
            }
        }
        if (mergeFirstNoteId != null && mergeFirstNoteId !in activeIds) {
            mergeFirstNoteId = null
        }
    }

    // Physics runs in BOTH modes:
    // - Physics OFF: uniform node sizes + gentle repulsion/spring so nodes still move & push apart
    // - Physics ON: character-count mass scaling + time-delayed invisible orbits around bigger nodes + full pairwise repulsion
    LaunchedEffect(graph, graphSpacePhysicsEnabled) {
        var lastNanos = 0L
        var physicsElapsedSec = 0f
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) 0.016f
                else ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.032f)
                lastNanos = frameNanos
                physicsElapsedSec += dt

                val notes = graph.notes
                if (notes.size >= 2) {
                    val forces = HashMap<Long, Offset>(notes.size)
                    notes.forEach { forces[it.id] = Offset.Zero }
                    val byId = notes.associateBy { it.id }

                    // Global pairwise repulsion across ALL nodes (never ignored by orbiting satellites)
                    for (i in 0 until notes.size) {
                        val a = notes[i]
                        val posA = worldNodes[a.id] ?: Offset.Zero
                        val massA = nodeMassMap[a.id] ?: 1f
                        val radA = computeNodeBaseRadius(a, degreeMap[a.id] ?: 0, graphSpacePhysicsEnabled)
                        for (j in i + 1 until notes.size) {
                            val b = notes[j]
                            val posB = worldNodes[b.id] ?: Offset.Zero
                            val massB = nodeMassMap[b.id] ?: 1f
                            val radB = computeNodeBaseRadius(b, degreeMap[b.id] ?: 0, graphSpacePhysicsEnabled)

                            var dx = posB.x - posA.x
                            var dy = posB.y - posA.y
                            var dist = hypot(dx, dy)
                            if (dist < 1f) {
                                val angle = (i * 1.7f + j * 2.3f)
                                dx = cos(angle)
                                dy = sin(angle)
                                dist = 1f
                            }
                            val nx = dx / dist
                            val ny = dy / dist

                            val minSeparation = if (graphSpacePhysicsEnabled) {
                                (radA + radB) * 2.45f + 115f
                            } else {
                                (radA + radB) * 2.25f + 95f
                            }
                            var repel = if (graphSpacePhysicsEnabled) {
                                (46000f * (0.45f + 0.24f * (massA + massB))) / (dist * dist + 1100f)
                            } else {
                                18000f / (dist * dist + 1400f)
                            }
                            if (dist < minSeparation) {
                                val pushK = if (graphSpacePhysicsEnabled) (28f + (massA + massB) * 2.2f) else 22f
                                repel += (minSeparation - dist) * pushK
                            }

                            val fx = -nx * repel
                            val fy = -ny * repel
                            forces[a.id] = (forces[a.id] ?: Offset.Zero) + Offset(fx, fy)
                            forces[b.id] = (forces[b.id] ?: Offset.Zero) - Offset(fx, fy)
                        }
                    }

                    // Linked edge springs
                    val springK = if (graphSpacePhysicsEnabled) 2.6f else 1.85f
                    graph.outgoingLinks.forEach { (fromId, targets) ->
                        val fromNote = byId[fromId] ?: return@forEach
                        val p1 = worldNodes[fromId] ?: return@forEach
                        val m1 = nodeMassMap[fromId] ?: 1f
                        val r1 = computeNodeBaseRadius(fromNote, degreeMap[fromId] ?: 0, graphSpacePhysicsEnabled)
                        targets.forEach { t ->
                            val p2 = worldNodes[t.id] ?: return@forEach
                            val m2 = nodeMassMap[t.id] ?: 1f
                            val r2 = computeNodeBaseRadius(t, degreeMap[t.id] ?: 0, graphSpacePhysicsEnabled)
                            val idealEdgeLen = if (graphSpacePhysicsEnabled) {
                                175f + (r1 + r2) * 1.75f
                            } else {
                                195f
                            }
                            val dx = p2.x - p1.x
                            val dy = p2.y - p1.y
                            val dist = hypot(dx, dy).coerceAtLeast(1f)
                            val stretch = dist - idealEdgeLen
                            val linkForce = stretch * springK * (1f + 0.12f * min(m1, m2))
                            val fx = (dx / dist) * linkForce
                            val fy = (dy / dist) * linkForce
                            forces[fromId] = (forces[fromId] ?: Offset.Zero) + Offset(fx, fy)
                            forces[t.id] = (forces[t.id] ?: Offset.Zero) - Offset(fx, fy)
                        }
                    }

                    // Invisible orbital capture & revolution when Graph Physics is ON
                    val captureRamp = ((physicsElapsedSec - 1.0f) / 2.2f).coerceIn(0f, 1f)
                    if (graphSpacePhysicsEnabled && captureRamp > 0f) {
                        notes.forEachIndexed { idx, sat ->
                            if (sat.id == draggingNodeId) return@forEachIndexed
                            val satMass = nodeMassMap[sat.id] ?: 1f
                            val satPos = worldNodes[sat.id] ?: Offset.Zero
                            val satRad = computeNodeBaseRadius(sat, degreeMap[sat.id] ?: 0, true)
                            val linkedNeighbors = neighborIdsMap[sat.id].orEmpty()

                            var hostNote: KnowledgeNoteEntity? = null
                            var bestScore = 0f

                            // 1) Prefer linked heavier hub
                            linkedNeighbors.forEach { neighborId ->
                                val cand = byId[neighborId] ?: return@forEach
                                val candMass = nodeMassMap[cand.id] ?: 1f
                                if (candMass >= satMass * 1.32f && candMass > bestScore) {
                                    bestScore = candMass
                                    hostNote = cand
                                }
                            }
                            // 2) Otherwise attach to nearest heavy hub within capture zone
                            if (hostNote == null) {
                                notes.forEach { cand ->
                                    if (cand.id == sat.id) return@forEach
                                    val candMass = nodeMassMap[cand.id] ?: 1f
                                    if (candMass >= satMass * 1.55f && candMass >= 2.1f) {
                                        val candPos = worldNodes[cand.id] ?: Offset.Zero
                                        val d = hypot(satPos.x - candPos.x, satPos.y - candPos.y)
                                        if (d <= 820f) {
                                            val score = candMass / (d + 160f)
                                            if (score > bestScore) {
                                                bestScore = score
                                                hostNote = cand
                                            }
                                        }
                                    }
                                }
                            }

                            val hub = hostNote
                            if (hub != null) {
                                val hubPos = worldNodes[hub.id] ?: Offset.Zero
                                val hubMass = nodeMassMap[hub.id] ?: 1f
                                val hubRad = computeNodeBaseRadius(hub, degreeMap[hub.id] ?: 0, true)

                                var rx = satPos.x - hubPos.x
                                var ry = satPos.y - hubPos.y
                                var d = hypot(rx, ry)
                                if (d < 1f) {
                                    val fallbackAngle = idx * 1.31f
                                    rx = cos(fallbackAngle)
                                    ry = sin(fallbackAngle)
                                    d = 1f
                                }
                                val ux = rx / d
                                val uy = ry / d
                                val dirSign = if (hub.id % 2L == 0L) 1f else -1f
                                val tx = -uy * dirSign
                                val ty = ux * dirSign

                                val orbitTier = idx % 3
                                val targetOrbitR = (hubRad + satRad) * 2.2f + 125f + orbitTier * 46f
                                val radialF = -(d - targetOrbitR) * 2.5f * satMass * captureRamp

                                val satVel = velocities[sat.id] ?: Offset.Zero
                                val currentTanSpeed = satVel.x * tx + satVel.y * ty
                                val targetTanSpeed = (34f + 13f * sqrt(hubMass)).coerceIn(32f, 82f)
                                val tanF = (targetTanSpeed - currentTanSpeed) * 2.8f * satMass * captureRamp

                                forces[sat.id] = (forces[sat.id] ?: Offset.Zero) + Offset(
                                    ux * radialF + tx * tanF,
                                    uy * radialF + ty * tanF
                                )
                            }
                        }
                    }

                    val damping = if (graphSpacePhysicsEnabled) 0.85f else 0.78f
                    val maxSpeed = if (graphSpacePhysicsEnabled) 620f else 420f
                    var anyMoved = false
                    notes.forEach { n ->
                        val id = n.id
                        if (id == draggingNodeId) {
                            velocities[id] = Offset.Zero
                            return@forEach
                        }
                        val mass = (nodeMassMap[id] ?: 1f).coerceAtLeast(1f)
                        val pos = worldNodes[id] ?: Offset.Zero
                        val gravityK = if (graphSpacePhysicsEnabled) 0.14f else 0.08f
                        val barycenterGravity = pos * (gravityK * mass)
                        val totalF = (forces[id] ?: Offset.Zero) - barycenterGravity
                        val accel = totalF / mass
                        var vel = ((velocities[id] ?: Offset.Zero) + accel * dt) * damping
                        val speed = hypot(vel.x, vel.y)
                        if (speed > maxSpeed) {
                            vel = Offset(vel.x / speed * maxSpeed, vel.y / speed * maxSpeed)
                        }
                        if (speed > 0.12f) {
                            worldNodes[id] = pos + vel * dt
                            velocities[id] = vel
                            anyMoved = true
                        } else {
                            velocities[id] = Offset.Zero
                        }
                    }
                    if (anyMoved) {
                        physicsTick = (physicsTick + 1) % 100000
                    }
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Graph Controls Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onOpenListView,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("graph_list_view_button")
                ) {
                    Icon(Icons.Rounded.List, contentDescription = "Список заметок", tint = tokens.accent)
                }
                Column {
                    Text(
                        text = tr("Граф связей (${graph.notes.size})", "Knowledge Graph (${graph.notes.size})"),
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (useRightDrawer) {
                            tr("Колесо мыши / тап по узлу · База знаний справа", "Scroll wheel / tap node · Knowledge Base on right")
                        } else {
                            tr("Щипок — зум, свайп вниз — свернуть карточку", "Pinch to zoom, swipe down to collapse")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = tokens.accent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.40f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            panOffset = Offset.Zero
                            zoomScale = 1f
                        }
                        .testTag("graph_zoom_reset_chip")
                ) {
                    Text(
                        text = "${(zoomScale * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoTabularFontFamily),
                        color = tokens.accent,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
                if (graph.notes.size >= 2) {
                    IconButton(
                        onClick = {
                            mergeModeEnabled = !mergeModeEnabled
                            mergeFirstNoteId = null
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("graph_merge_mode_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CallMerge,
                            contentDescription = tr("Объединить графы", "Merge graphs"),
                            tint = if (mergeModeEnabled) tokens.accent else tokens.textMuted
                        )
                    }
                }
                IconButton(
                    onClick = { onToggleGraphSpacePhysics(!graphSpacePhysicsEnabled) },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("graph_physics_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = if (graphSpacePhysicsEnabled) "Отключить физику графа" else "Включить физику графа",
                        tint = if (graphSpacePhysicsEnabled) tokens.accent else tokens.textMuted
                    )
                }
                IconButton(
                    onClick = { zoomScale = (zoomScale * 0.82f).coerceIn(0.25f, 4.5f) },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Отдалить", tint = tokens.textPrimary)
                }
                IconButton(
                    onClick = { zoomScale = (zoomScale * 1.22f).coerceIn(0.25f, 4.5f) },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Приблизить", tint = tokens.textPrimary)
                }
                IconButton(
                    onClick = {
                        panOffset = Offset.Zero
                        zoomScale = 1f
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Сбросить вид", tint = tokens.accent)
                }
            }
        }

        // Main Graph Canvas + Overlay Stack
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val canvasMaxWidth = maxWidth
            val canvasMaxHeight = maxHeight
            if (graph.notes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        icon = McIcons.Knowledge,
                        title = "Граф знаний пуст",
                        description = "Добавьте заметки со ссылками [[Название]], чтобы увидеть живую сеть связей.",
                        actionLabel = "Создать заметку",
                        onAction = onCreateNote
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(canvasSize) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.type == PointerEventType.Scroll) {
                                        val scrollChange = event.changes.firstOrNull()
                                        val dy = scrollChange?.scrollDelta?.y ?: 0f
                                        if (dy != 0f) {
                                            val center = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
                                            val oldZoom = zoomScale
                                            val zoomFactor = exp(-dy * 0.14f).coerceIn(0.70f, 1.45f)
                                            val newZoom = (oldZoom * zoomFactor).coerceIn(0.25f, 4.5f)
                                            val pointerPos = scrollChange?.position ?: center
                                            val rel = pointerPos - center
                                            val ratio = newZoom / oldZoom
                                            panOffset = (panOffset - rel) * ratio + rel
                                            zoomScale = newZoom
                                            scrollChange?.consume()
                                        }
                                    }
                                }
                            }
                        }
                        .pointerInput(graph.notes, canvasSize, graphSpacePhysicsEnabled) {
                            awaitEachGesture {
                                val firstDown = awaitFirstDown(requireUnconsumed = false)
                                val center = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
                                val hitNote = graph.notes.firstOrNull { note ->
                                    val world = worldNodes[note.id] ?: Offset.Zero
                                    val screenPos = worldToScreen(world, center, panOffset, zoomScale, canvasSize)
                                    val degree = degreeMap[note.id] ?: 0
                                    val baseR = computeNodeBaseRadius(note, degree, graphSpacePhysicsEnabled)
                                    val raw = panOffset + world * zoomScale
                                    val factor = computePerspectiveFactor(raw, zoomScale, canvasSize)
                                    val hitR = (baseR * zoomScale * factor + 22f).coerceIn(36f, 130f)
                                    hypot(firstDown.position.x - screenPos.x, firstDown.position.y - screenPos.y) <= hitR
                                }

                                var localDraggedId: Long? = hitNote?.id
                                draggingNodeId = localDraggedId
                                var totalMovement = 0f

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressedChanges = event.changes.filter { it.pressed }
                                    if (pressedChanges.isEmpty()) break

                                    if (pressedChanges.size >= 2) {
                                        localDraggedId = null
                                        draggingNodeId = null
                                        val zoomDelta = event.calculateZoom()
                                        val panDelta = event.calculatePan()
                                        val centroid = event.calculateCentroid(useCurrent = false)
                                        val oldZoom = zoomScale
                                        val newZoom = (oldZoom * zoomDelta).coerceIn(0.25f, 4.5f)
                                        if (centroid != Offset.Unspecified) {
                                            val zoomRatio = newZoom / oldZoom
                                            val relCentroid = centroid - center
                                            panOffset = (panOffset - relCentroid) * zoomRatio + relCentroid + panDelta
                                        } else {
                                            panOffset += panDelta
                                        }
                                        zoomScale = newZoom
                                        totalMovement += 20f
                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    } else {
                                        val change = pressedChanges.first()
                                        val delta = change.position - change.previousPosition
                                        totalMovement += hypot(delta.x, delta.y)
                                        if (delta != Offset.Zero) {
                                            if (localDraggedId != null) {
                                                val cur = worldNodes[localDraggedId] ?: Offset.Zero
                                                val raw = panOffset + cur * zoomScale
                                                val pFactor = computePerspectiveFactor(raw, zoomScale, canvasSize).coerceAtLeast(0.45f)
                                                worldNodes[localDraggedId] = cur + (delta / (zoomScale * pFactor))
                                            } else {
                                                panOffset += delta
                                            }
                                            change.consume()
                                        }
                                    }
                                }
                                draggingNodeId = null

                                if (totalMovement < 14f && hitNote != null) {
                                    if (mergeModeEnabled) {
                                        val firstId = mergeFirstNoteId
                                        if (firstId == null) {
                                            mergeFirstNoteId = hitNote.id
                                        } else if (firstId == hitNote.id) {
                                            mergeFirstNoteId = null
                                        } else {
                                            val firstNote = graph.notes.find { it.id == firstId }
                                            mergeFirstNoteId = null
                                            mergeModeEnabled = false
                                            if (firstNote != null) {
                                                onRequestMergePair(firstNote, hitNote)
                                            }
                                        }
                                    } else {
                                        onSelectNote(hitNote)
                                    }
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        @Suppress("UNUSED_VARIABLE")
                        val tickRead = physicsTick
                        val cSize = IntSize(size.width.toInt(), size.height.toInt())
                        val center = Offset(size.width / 2f, size.height / 2f)

                        // Subtle coordinate grid dots (ultra-subtle in DeX mode)
                        val gridStep = (110f * zoomScale).coerceIn(32f, 220f)
                        val gridAlpha = if (useRightDrawer) 0.12f else 0.26f
                        val gridRadius = if (useRightDrawer) 1.2f else 1.7f
                        val gridColor = tokens.cardBorder.copy(alpha = gridAlpha)
                        val offsetX = ((panOffset.x % gridStep) + gridStep) % gridStep
                        val offsetY = ((panOffset.y % gridStep) + gridStep) % gridStep
                        var gx = offsetX
                        while (gx < size.width) {
                            var gy = offsetY
                            while (gy < size.height) {
                                drawCircle(color = gridColor, radius = gridRadius, center = Offset(gx, gy))
                                gy += gridStep
                            }
                            gx += gridStep
                        }

                        // Expressive edges
                        graph.outgoingLinks.forEach { (fromId, targets) ->
                            val fromWorld = worldNodes[fromId] ?: return@forEach
                            val fromPos = worldToScreen(fromWorld, center, panOffset, zoomScale, cSize)
                            val m1 = nodeMassMap[fromId] ?: 1f
                            targets.forEach { target ->
                                val toWorld = worldNodes[target.id] ?: return@forEach
                                val toPos = worldToScreen(toWorld, center, panOffset, zoomScale, cSize)
                                val m2 = nodeMassMap[target.id] ?: 1f
                                val weightBoost = ((m1 + m2) * 0.18f).coerceIn(0f, 1.8f)
                                val lineWidth = ((2.4f + weightBoost) * zoomScale).coerceIn(1.4f, 6.2f)
                                drawLine(
                                    color = tokens.accent.copy(alpha = 0.20f),
                                    start = fromPos,
                                    end = toPos,
                                    strokeWidth = lineWidth * 2.4f
                                )
                                drawLine(
                                    color = tokens.accent.copy(alpha = 0.72f),
                                    start = fromPos,
                                    end = toPos,
                                    strokeWidth = lineWidth
                                )
                            }
                        }

                        // Expressive nodes scaled cleanly by character count
                        val labelPaint = android.graphics.Paint().apply {
                            color = tokens.textPrimary.toArgb()
                            textAlign = android.graphics.Paint.Align.CENTER
                            isAntiAlias = true
                        }
                        val shadowPaint = android.graphics.Paint().apply {
                            color = Color(0xAA07080D).toArgb()
                            textAlign = android.graphics.Paint.Align.CENTER
                            isAntiAlias = true
                        }

                        graph.notes.forEach { note ->
                            val world = worldNodes[note.id] ?: Offset.Zero
                            val raw = panOffset + world * zoomScale
                            val pFactor = computePerspectiveFactor(raw, zoomScale, cSize)
                            val pos = center + raw * pFactor

                            val mass = nodeMassMap[note.id] ?: 1f
                            val degree = degreeMap[note.id] ?: 0
                            val baseR = computeNodeBaseRadius(note, degree, graphSpacePhysicsEnabled)
                            val nodeR = (baseR * zoomScale * pFactor.coerceAtLeast(0.65f)).coerceIn(8f, 108f)

                            // Outer expressive aura scaled with text size
                            val haloScale = zoomScale.coerceIn(0.45f, 1.6f)
                            if (mass > 1.6f) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        0.0f to tokens.accent.copy(alpha = 0.24f),
                                        0.65f to tokens.accent.copy(alpha = 0.08f),
                                        1.0f to Color.Transparent,
                                        center = pos,
                                        radius = nodeR + (24f + (mass - 1.6f) * 4.5f) * haloScale
                                    ),
                                    radius = nodeR + (24f + (mass - 1.6f) * 4.5f) * haloScale,
                                    center = pos
                                )
                            }
                            if (mergeModeEnabled && mergeFirstNoteId == note.id) {
                                drawCircle(
                                    color = Color(0xFFFFD166),
                                    radius = nodeR + 13f * haloScale,
                                    center = pos,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.5f)
                                )
                            }
                            drawCircle(
                                color = tokens.accent.copy(alpha = 0.26f),
                                radius = nodeR + 8f * haloScale,
                                center = pos
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.0f to Color.White.copy(alpha = 0.90f),
                                    0.38f to tokens.accent,
                                    1.0f to tokens.accent.copy(alpha = 0.78f),
                                    center = Offset(pos.x - nodeR * 0.24f, pos.y - nodeR * 0.24f),
                                    radius = (nodeR * 1.25f).coerceAtLeast(2f)
                                ),
                                radius = nodeR,
                                center = pos
                            )

                            val textSz = ((24f + (mass - 1f) * 1.5f) * zoomScale).coerceIn(16f, 44f)
                            labelPaint.textSize = textSz
                            labelPaint.isFakeBoldText = mass >= 2.6f
                            shadowPaint.textSize = textSz
                            shadowPaint.isFakeBoldText = mass >= 2.6f

                            val labelY = pos.y + nodeR + 26f * zoomScale.coerceIn(0.65f, 1.35f)
                            val labelStr = note.title.take(24)
                            drawContext.canvas.nativeCanvas.drawText(labelStr, pos.x, labelY + 2f, shadowPaint)
                            drawContext.canvas.nativeCanvas.drawText(labelStr, pos.x, labelY, labelPaint)
                        }
                    }
                }
            }

            if (mergeModeEnabled) {
                val firstTitle = graph.notes.find { it.id == mergeFirstNoteId }?.title
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = tokens.glassSurfaceElevated.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.6f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp, start = 14.dp, end = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.CallMerge, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (firstTitle == null) {
                                tr("Выберите 1-й узел для объединения", "Tap 1st node to merge")
                            } else {
                                tr("«$firstTitle» + выберите 2-й узел", "«$firstTitle» + tap 2nd node")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tr("Отмена", "Cancel"),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = tokens.danger,
                            modifier = Modifier
                                .clickable {
                                    mergeModeEnabled = false
                                    mergeFirstNoteId = null
                                }
                                .testTag("graph_merge_cancel")
                        )
                    }
                }
            }

            // DeX / Wide screen right-side smoothly resizable/stretchable "База знаний" drawer
            if (useRightDrawer) {
                val fullDrawerWidth = (canvasMaxWidth - 24.dp).coerceAtLeast(360.dp)
                val halfDrawerWidth = (if (isDeXMode) 442.dp else 340.dp).coerceAtMost(fullDrawerWidth)
                val collapsedTabWidth = 56.dp
                var dexDragWidthDeltaPx by remember { mutableFloatStateOf(0f) }
                var dexIsDragging by remember { mutableStateOf(false) }

                val dexBaseTargetWidth = when (dexPanelState) {
                    KnowledgePanelState.COLLAPSED -> collapsedTabWidth
                    KnowledgePanelState.HALF -> halfDrawerWidth
                    KnowledgePanelState.FULL -> fullDrawerWidth
                }
                val animatedDexWidth by animateDpAsState(
                    targetValue = dexBaseTargetWidth,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "kb_dex_drawer_width"
                )
                val dexDragDeltaDp = with(density) { dexDragWidthDeltaPx.toDp() }
                val currentDexWidth = (animatedDexWidth + dexDragDeltaDp).coerceIn(collapsedTabWidth, fullDrawerWidth)
                val showDexContent = currentDexWidth >= 145.dp

                GlassCard(
                    elevated = true,
                    cornerRadius = 22.dp,
                    contentPadding = if (showDexContent) PaddingValues(14.dp) else PaddingValues(0.dp),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(12.dp)
                        .width(currentDexWidth)
                        .fillMaxHeight()
                        .clipToBounds()
                        .pointerInput(dexPanelState, fullDrawerWidth, halfDrawerWidth) {
                            detectHorizontalDragGestures(
                                onDragStart = { dexIsDragging = true },
                                onDragEnd = {
                                    dexIsDragging = false
                                    val finalDp = currentDexWidth
                                    dexDragWidthDeltaPx = 0f
                                    dexPanelState = when {
                                        finalDp < (collapsedTabWidth + halfDrawerWidth) * 0.45f -> KnowledgePanelState.COLLAPSED
                                        finalDp > (halfDrawerWidth + fullDrawerWidth) * 0.56f -> KnowledgePanelState.FULL
                                        else -> KnowledgePanelState.HALF
                                    }
                                },
                                onDragCancel = {
                                    dexIsDragging = false
                                    dexDragWidthDeltaPx = 0f
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    // Dragging left (-dragAmount) expands width; dragging right (+dragAmount) shrinks
                                    dexDragWidthDeltaPx = (dexDragWidthDeltaPx - dragAmount)
                                }
                            )
                        }
                        .testTag("kb_dex_drawer_panel")
                ) {
                    if (!showDexContent) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { dexPanelState = KnowledgePanelState.HALF }
                                .padding(horizontal = 6.dp, vertical = 14.dp)
                                .testTag("kb_dex_drawer_expand_tab"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = tr("Развернуть Базу знаний", "Expand Knowledge Base"), tint = tokens.accent)
                            Icon(McIcons.Knowledge, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(20.dp))
                            Text(
                                text = "${graph.notes.size}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoTabularFontFamily, fontWeight = FontWeight.Bold),
                                color = tokens.textPrimary
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    Icon(McIcons.Knowledge, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(20.dp))
                                    Text(
                                        text = tr("База знаний (${graph.notes.size})", "Knowledge Base (${graph.notes.size})"),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            dexPanelState = if (dexPanelState == KnowledgePanelState.FULL) {
                                                KnowledgePanelState.HALF
                                            } else {
                                                KnowledgePanelState.FULL
                                            }
                                        },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("kb_dex_stretch_button")
                                    ) {
                                        Icon(
                                            imageVector = if (dexPanelState == KnowledgePanelState.FULL) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                                            contentDescription = tr("Растянуть на весь экран", "Stretch full workspace"),
                                            tint = tokens.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = onCreateNote, modifier = Modifier.size(40.dp)) {
                                        Icon(Icons.Rounded.Add, contentDescription = tr("Новая заметка", "New note"), tint = tokens.accent)
                                    }
                                    IconButton(
                                        onClick = { dexPanelState = KnowledgePanelState.COLLAPSED },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("kb_dex_drawer_collapse_button")
                                    ) {
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = tr("Свернуть вправо", "Collapse right"), tint = tokens.textSecondary)
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                label = { Text(tr("Поиск заметок", "Search notes")) },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (overlayNotes.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tr("Заметки не найдены", "No notes found"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.textMuted
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(overlayNotes, key = { "dex_${it.id}" }) { note ->
                                        KnowledgeOverlayNoteRow(
                                            note = note,
                                            outgoing = graph.outgoingLinks[note.id].orEmpty().size,
                                            incoming = graph.backlinks[note.id].orEmpty().size,
                                            onClick = { onSelectNote(note) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Mobile Bottom "База знаний" — ONE persistent smooth container (no AnimatedVisibility layout swap jerks)
                val collapsedHeight = 56.dp
                val fullHeight = (canvasMaxHeight - 16.dp).coerceAtLeast(260.dp)
                val halfHeight = (canvasMaxHeight * 0.44f).coerceIn(220.dp, (fullHeight - 40.dp).coerceAtLeast(220.dp))
                var mobileDragDeltaPx by remember { mutableFloatStateOf(0f) }

                val mobileBaseTargetHeight = when (mobilePanelState) {
                    KnowledgePanelState.COLLAPSED -> collapsedHeight
                    KnowledgePanelState.HALF -> halfHeight
                    KnowledgePanelState.FULL -> fullHeight
                }
                val animatedMobileHeight by animateDpAsState(
                    targetValue = mobileBaseTargetHeight,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "kb_mobile_plaque_height"
                )
                val dragDeltaDp = with(density) { mobileDragDeltaPx.toDp() }
                val currentMobileHeight = (animatedMobileHeight + dragDeltaDp).coerceIn(collapsedHeight, fullHeight)
                val showExpandedBody = currentMobileHeight > 92.dp

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimatedVisibility(
                        visible = showMiniPlayerInGraph && mobilePanelState != KnowledgePanelState.FULL,
                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MiniPlayerBar(
                            playerState = playerState,
                            onTogglePlayPause = onTogglePlayPause,
                            onNext = onNextTrack,
                            onOpenMusic = onOpenMusic,
                            onDismiss = onDismissMiniPlayer
                        )
                    }

                    GlassCard(
                        elevated = true,
                        cornerRadius = if (currentMobileHeight <= 72.dp) 15.dp else 22.dp,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(currentMobileHeight)
                            .clipToBounds()
                            .pointerInput(mobilePanelState, halfHeight, fullHeight) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        val finalDp = currentMobileHeight
                                        mobileDragDeltaPx = 0f
                                        mobilePanelState = when {
                                            finalDp < (collapsedHeight + halfHeight) * 0.45f -> KnowledgePanelState.COLLAPSED
                                            finalDp > (halfHeight + fullHeight) * 0.56f -> KnowledgePanelState.FULL
                                            else -> KnowledgePanelState.HALF
                                        }
                                    },
                                    onDragCancel = { mobileDragDeltaPx = 0f },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        // Dragging up (-dragAmount) expands height; dragging down (+dragAmount) collapses
                                        mobileDragDeltaPx = (mobileDragDeltaPx - dragAmount)
                                    }
                                )
                            }
                            .testTag(if (mobilePanelState == KnowledgePanelState.COLLAPSED) "kb_mobile_compact_pill" else "kb_mobile_bottom_plaque")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Persistent 56dp header bar (always same position & height, zero jump on collapse!)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .clickable {
                                        mobilePanelState = when (mobilePanelState) {
                                            KnowledgePanelState.COLLAPSED -> KnowledgePanelState.HALF
                                            KnowledgePanelState.HALF -> KnowledgePanelState.COLLAPSED
                                            KnowledgePanelState.FULL -> KnowledgePanelState.HALF
                                        }
                                    }
                                    .padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(McIcons.Knowledge, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                                    Column(verticalArrangement = Arrangement.Center) {
                                        Text(
                                            text = tr("База знаний (${graph.notes.size})", "Knowledge Base (${graph.notes.size})"),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (mobilePanelState == KnowledgePanelState.COLLAPSED) {
                                            Text(
                                                text = tr("Потяните вверх или нажмите", "Swipe up or tap to expand"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            mobilePanelState = if (mobilePanelState == KnowledgePanelState.FULL) {
                                                KnowledgePanelState.HALF
                                            } else {
                                                KnowledgePanelState.FULL
                                            }
                                        },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("kb_stretch_full_button")
                                    ) {
                                        Icon(
                                            imageVector = if (mobilePanelState == KnowledgePanelState.FULL) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                                            contentDescription = tr("На всю высоту", "Full workspace"),
                                            tint = tokens.accent,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    IconButton(onClick = onCreateNote, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Rounded.Add, contentDescription = tr("Новая заметка", "New note"), tint = tokens.accent, modifier = Modifier.size(19.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            mobilePanelState = when (mobilePanelState) {
                                                KnowledgePanelState.COLLAPSED -> KnowledgePanelState.HALF
                                                KnowledgePanelState.HALF -> KnowledgePanelState.COLLAPSED
                                                KnowledgePanelState.FULL -> KnowledgePanelState.COLLAPSED
                                            }
                                        },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("kb_mobile_collapse_button")
                                    ) {
                                        Icon(
                                            imageVector = if (mobilePanelState == KnowledgePanelState.COLLAPSED) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = if (mobilePanelState == KnowledgePanelState.COLLAPSED) tr("Развернуть", "Expand") else tr("Свернуть", "Collapse"),
                                            tint = tokens.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            if (showExpandedBody) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = onSearchQueryChange,
                                        label = { Text(tr("Поиск заметок", "Search notes")) },
                                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    if (overlayNotes.isNotEmpty()) {
                                        LazyColumn(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            items(overlayNotes, key = { "mob_${it.id}" }) { note ->
                                                KnowledgeOverlayNoteRow(
                                                    note = note,
                                                    outgoing = graph.outgoingLinks[note.id].orEmpty().size,
                                                    incoming = graph.backlinks[note.id].orEmpty().size,
                                                    onClick = { onSelectNote(note) }
                                                )
                                            }
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = tr("Заметки не найдены", "No notes found"),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tokens.textMuted
                                            )
                                        }
                                    }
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
private fun KnowledgeOverlayNoteRow(
    note: KnowledgeNoteEntity,
    outgoing: Int,
    incoming: Int,
    onClick: () -> Unit
) {
    val tokens = LocalMcTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = note.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "↑$outgoing ↓$incoming · ${computeNoteCharCount(note)} симв.${if (note.content.isNotBlank()) " · ${note.content.replace("\n", " ")}" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NoteEditorDialog(
    initialTitle: String,
    initialContent: String,
    initialSources: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var content by remember { mutableStateOf(initialContent) }
    var sources by remember { mutableStateOf(initialSources) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Новая заметка", "New note")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(tr("Название", "Title")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text(tr("Текст ([[ссылка]])", "Body ([[link]])")) }, minLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = sources, onValueChange = { sources = it }, label = { Text(tr("Источники", "Sources")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isNotBlank()) onSave(title.trim(), content, sources.trim())
            }) { Text(tr("Создать", "Create")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Отмена", "Cancel")) } }
    )
}
