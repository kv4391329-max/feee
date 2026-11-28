package com.example

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.ai.AiAssistantService
import com.example.core.ai.AiChatMessage
import com.example.core.ai.AiContextBuilder
import com.example.core.ai.AiContextSnapshot
import com.example.core.ai.AiGenerationState
import com.example.core.network.TelegramBotClient
import com.example.core.network.TelegramMediaType
import com.example.core.network.TelegramMediaUpload
import com.example.core.model.AiProviderMode
import com.example.core.model.ArchiveTimelineItem
import com.example.core.model.AtmosphereConfig
import com.example.core.model.FocusSettings
import com.example.core.model.NotificationSettings
import com.example.core.model.UserProfile
import com.example.data.local.AssetItemEntity
import com.example.data.local.AudioTrackEntity
import com.example.data.local.BadHabitEntity
import com.example.data.local.BadHabitLogEntity
import com.example.data.local.BookEntity
import com.example.data.local.ChallengeDayEntity
import com.example.data.local.ChallengeEntity
import com.example.data.local.DailyActivityEntity
import com.example.data.local.DailySleepEntity
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.HabitEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.IdeaCategoryEntity
import com.example.data.local.IdeaEntity
import com.example.data.local.KnowledgeNoteEntity
import com.example.data.local.LocalMediaStorage
import com.example.data.local.MediaKind
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.ProjectActionEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectExpenseEntity
import com.example.data.local.ProjectMilestoneEntity
import com.example.data.local.ProjectNoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.VideoTelegramDraftEntity
import com.example.data.local.WeightEntryEntity
import com.example.data.local.WhatIfBranchEntity
import com.example.data.local.WhatIfScenarioEntity
import com.example.data.local.WishlistItemEntity
import com.example.data.local.WorkInfoEntity
import com.example.data.music.MusicScanStatus
import com.example.data.repository.FocusProgressStats
import com.example.data.repository.KnowledgeLinkGraph
import com.example.notifications.ReminderScheduler
import com.example.widgets.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Immutable
data class MusicLibraryUiState(
    val tracks: List<AudioTrackEntity> = emptyList(),
    val hiddenTracks: List<AudioTrackEntity> = emptyList(),
    val playlists: List<PlaylistEntity> = emptyList(),
    val playlistTracks: List<PlaylistTrackEntity> = emptyList(),
    val activePlaylistId: Long = -1L,
    val scanStatus: MusicScanStatus = MusicScanStatus(false, 0, 0),
    val isScanning: Boolean = false
)

class MainViewModel(
    private val appContext: Context,
    private val container: AppContainer
) : ViewModel() {

    private val repo = container.repository
    private val prefs = container.preferences
    val musicController = container.musicController
    val focusManager = container.focusSessionManager

    val profile: StateFlow<UserProfile> = prefs.profileFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserProfile())

    val atmosphere: StateFlow<AtmosphereConfig> = prefs.atmosphereFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AtmosphereConfig())

    val focusSettings: StateFlow<FocusSettings> = prefs.focusSettingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, FocusSettings())

    val notificationSettings: StateFlow<NotificationSettings> = prefs.notificationSettingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, NotificationSettings())

    val customExpenseCategories: StateFlow<Set<String>> = prefs.customExpenseCategoriesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val hideHomeBalance: StateFlow<Boolean> = prefs.hideHomeBalanceFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val appUpdateUrl: StateFlow<String> = prefs.appUpdateUrlFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val focusSessions: StateFlow<List<FocusSessionEntity>> = repo.focusSessions
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val focusStats: StateFlow<FocusProgressStats> = focusSessions
        .map { repo.computeFocusStats(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, FocusProgressStats())

    val projects: StateFlow<List<ProjectEntity>> = repo.projects
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val milestones: StateFlow<List<ProjectMilestoneEntity>> = repo.projectMilestones
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val actions: StateFlow<List<ProjectActionEntity>> = repo.projectActions
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val projectNotes: StateFlow<List<ProjectNoteEntity>> = repo.projectNotes
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val projectExpenses: StateFlow<List<ProjectExpenseEntity>> = repo.projectExpenses
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val ideas: StateFlow<List<IdeaEntity>> = repo.ideas
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val ideaCategories: StateFlow<List<IdeaCategoryEntity>> = repo.ideaCategories
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val weightEntries: StateFlow<List<WeightEntryEntity>> = repo.weightEntries
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val badHabits: StateFlow<List<BadHabitEntity>> = repo.badHabits
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val badHabitLogs: StateFlow<List<BadHabitLogEntity>> = repo.badHabitLogs
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val dailyActivities: StateFlow<List<DailyActivityEntity>> = repo.dailyActivities
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val dailySleeps: StateFlow<List<DailySleepEntity>> = repo.dailySleeps
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val knowledgeNotes: StateFlow<List<KnowledgeNoteEntity>> = repo.knowledgeNotes
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val knowledgeGraph: StateFlow<KnowledgeLinkGraph> = knowledgeNotes
        .map { repo.buildKnowledgeGraph(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            KnowledgeLinkGraph(emptyList(), emptyMap(), emptyMap())
        )

    val books: StateFlow<List<BookEntity>> = repo.books
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val wishlist: StateFlow<List<WishlistItemEntity>> = repo.wishlist
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val challenges: StateFlow<List<ChallengeEntity>> = repo.challenges
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val challengeDays: StateFlow<List<ChallengeDayEntity>> = repo.challengeDays
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val habits: StateFlow<List<HabitEntity>> = repo.habits
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val habitLogs: StateFlow<List<HabitLogEntity>> = repo.habitLogs
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val transactions: StateFlow<List<FinanceTransactionEntity>> = repo.transactions
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val assets: StateFlow<List<AssetItemEntity>> = repo.assets
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val workInfo: StateFlow<List<WorkInfoEntity>> = repo.workInfo
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val videoDrafts: StateFlow<List<VideoTelegramDraftEntity>> = repo.videoDrafts
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val whatIfScenarios: StateFlow<List<WhatIfScenarioEntity>> = repo.whatIfScenarios
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val whatIfBranches: StateFlow<List<WhatIfBranchEntity>> = repo.whatIfBranches
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = repo.reminders
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val archiveTimeline: StateFlow<List<ArchiveTimelineItem>> = repo.observeArchiveTimeline()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val aiProvider: StateFlow<AiProviderMode> = prefs.aiProviderFlow
        .map { id -> AiProviderMode.entries.find { it.id == id } ?: AiProviderMode.GEMINI }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AiProviderMode.GEMINI)

    val geminiApiKey: StateFlow<String> = prefs.geminiApiKeyFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val geminiModel: StateFlow<String> = prefs.geminiModelFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "gemini-2.5-flash")

    val openAiApiKey: StateFlow<String> = prefs.openAiApiKeyFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val openAiModel: StateFlow<String> = prefs.openAiModelFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "gpt-4o-mini")

    val hasAiApiKey: StateFlow<Boolean> = combine(geminiApiKey, openAiApiKey) { gem, oai ->
        gem.isNotBlank() || oai.isNotBlank()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val telegramBotToken: StateFlow<String> = prefs.telegramBotTokenFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val telegramChatId: StateFlow<String> = prefs.telegramChatIdFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val isInitialLoaded: StateFlow<Boolean> = combine(
        combine(prefs.atmosphereFlow, prefs.focusSettingsFlow, prefs.profileFlow) { _, _, _ -> Unit },
        combine(repo.focusSessions, repo.reminders, repo.ideas) { _, _, _ -> Unit }
    ) { _, _ -> true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _aiGenerationState = MutableStateFlow<AiGenerationState>(AiGenerationState.Idle)
    val aiGenerationState: StateFlow<AiGenerationState> = _aiGenerationState.asStateFlow()

    private var aiJob: Job? = null

    fun buildAiContextSnapshot(): AiContextSnapshot {
        return AiContextBuilder.build(
            profile = profile.value,
            focusSettings = focusSettings.value,
            focusStats = focusStats.value,
            projects = projects.value,
            milestones = milestones.value,
            actions = actions.value,
            reminders = reminders.value,
            transactions = transactions.value,
            challenges = challenges.value,
            challengeDays = challengeDays.value,
            weightEntries = weightEntries.value,
            ideas = ideas.value,
            knowledgeNotes = knowledgeNotes.value,
            books = books.value,
            wishlist = wishlist.value,
            whatIfScenarios = whatIfScenarios.value,
            badHabits = badHabits.value,
            dailyActivities = dailyActivities.value,
            dailySleeps = dailySleeps.value
        )
    }

    private val _scanStatus = MutableStateFlow(MusicScanStatus(false, 0, 0))
    private val _isScanningMusic = MutableStateFlow(false)

    private val musicBaseCombine = combine(
        repo.audioTracks,
        prefs.hiddenTrackUrisFlow,
        repo.playlists,
        repo.playlistTracks,
        prefs.activePlaylistIdFlow
    ) { allTracks, hiddenUris, playlists, plTracks, activeId ->
        val visible = allTracks.filter { it.uri !in hiddenUris }
        val hidden = allTracks.filter { it.uri in hiddenUris }
        MusicLibraryUiState(
            tracks = visible,
            hiddenTracks = hidden,
            playlists = playlists,
            playlistTracks = plTracks,
            activePlaylistId = activeId
        )
    }

    val musicLibraryState: StateFlow<MusicLibraryUiState> = combine(
        musicBaseCombine,
        _scanStatus,
        _isScanningMusic
    ) { base, status, scanning ->
        base.copy(scanStatus = status, isScanning = scanning)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, MusicLibraryUiState())

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        refreshMusicScanStatus()
        viewModelScope.launch {
            repo.audioTracks.collect { tracks ->
                musicController.updateKnownTracks(tracks)
            }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun refreshMusicScanStatus(forceRescan: Boolean = false) {
        viewModelScope.launch {
            val uris = prefs.musicTreeUrisFlow.first()
            val hasPerm = container.musicScanner.hasAudioPermission()
            val currentCount = repo.audioTracks.first().size
            _scanStatus.value = MusicScanStatus(hasPerm, uris.size, currentCount)
            if ((hasPerm || uris.isNotEmpty()) && (currentCount == 0 || forceRescan)) {
                scanMusicLibrary()
            }
        }
    }

    fun addSafMusicFolder(uri: Uri) {
        viewModelScope.launch {
            prefs.addMusicTreeUri(uri.toString())
            scanMusicLibrary()
        }
    }

    fun scanMusicLibrary() {
        if (_isScanningMusic.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isScanningMusic.value = true
            try {
                val uris = prefs.musicTreeUrisFlow.first()
                val existingByUri = repo.getAudioTracksOnce().associateBy { it.uri }
                val (tracks, status) = container.musicScanner.scanAllSources(uris, existingByUri)
                repo.saveScannedTracks(tracks)
                _scanStatus.value = status
            } finally {
                _isScanningMusic.value = false
            }
        }
    }

    fun hideAudioTrack(uri: String) = viewModelScope.launch {
        prefs.hideTrackUri(uri)
        _statusBanner.value = "Трек скрыт из библиотеки"
    }

    fun unhideAudioTrack(uri: String) = viewModelScope.launch {
        prefs.unhideTrackUri(uri)
        _statusBanner.value = "Трек возвращён в библиотеку"
    }

    fun unhideAllAudioTracks() = viewModelScope.launch {
        prefs.clearHiddenTracks()
        _statusBanner.value = "Все скрытые треки возвращены"
    }

    fun playAllTracks(startIndex: Int = 0) {
        viewModelScope.launch { prefs.setActivePlaylistId(-1L) }
        val tracks = musicLibraryState.value.tracks
        musicController.playTracks(tracks, startIndex)
    }

    fun playPlaylist(playlistId: Long, startTrackUri: String? = null) {
        val state = musicLibraryState.value
        val byUri = state.tracks.associateBy { it.uri }
        val ordered = state.playlistTracks
            .filter { it.playlistId == playlistId }
            .sortedBy { it.orderIndex }
            .mapNotNull { byUri[it.trackUri] }
        if (ordered.isNotEmpty()) {
            viewModelScope.launch { prefs.setActivePlaylistId(playlistId) }
            val idx = if (startTrackUri != null) {
                ordered.indexOfFirst { it.uri == startTrackUri }.coerceAtLeast(0)
            } else 0
            musicController.playTracks(ordered, idx)
        }
    }

    fun createPlaylist(name: String) = viewModelScope.launch {
        val trimmed = name.trim()
        if (trimmed.isNotBlank()) {
            repo.createPlaylist(trimmed)
            _statusBanner.value = "Плейлист «$trimmed» сохранён"
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) = viewModelScope.launch {
        repo.deletePlaylist(playlist)
        if (musicLibraryState.value.activePlaylistId == playlist.id) {
            prefs.setActivePlaylistId(-1L)
        }
    }

    fun addTrackToPlaylist(playlistId: Long, trackUri: String) = viewModelScope.launch {
        repo.addTrackToPlaylist(playlistId, trackUri)
    }

    fun removeTrackFromPlaylist(playlistTrackId: Long) = viewModelScope.launch {
        repo.removePlaylistTrack(playlistTrackId)
    }

    fun movePlaylistTrack(playlistId: Long, fromIndex: Int, toIndex: Int) = viewModelScope.launch {
        val items = musicLibraryState.value.playlistTracks
            .filter { it.playlistId == playlistId }
            .sortedBy { it.orderIndex }
            .toMutableList()
        if (fromIndex !in items.indices || toIndex !in items.indices) return@launch
        val moved = items.removeAt(fromIndex)
        items.add(toIndex, moved)
        repo.reorderPlaylistTracks(playlistId, items.map { it.id })
    }

    // Focus
    fun enterFocusMode() {
        focusManager.startFocus(atmosphere.value.presetId)
    }

    // Profile & Settings
    fun updateProfile(profile: UserProfile) = viewModelScope.launch {
        prefs.updateProfile(profile)
        WidgetUpdater.updateAllNow(appContext)
    }

    fun updateFocusSettings(settings: FocusSettings) = viewModelScope.launch {
        prefs.updateFocusSettings(settings)
        WidgetUpdater.updateAllNow(appContext)
    }

    fun updateAtmosphere(config: AtmosphereConfig) = viewModelScope.launch {
        prefs.updateAtmosphere(config)
        WidgetUpdater.updateAllNow(appContext)
    }

    fun updateNotifications(settings: NotificationSettings) = viewModelScope.launch {
        prefs.updateNotifications(settings)
        ReminderScheduler.scheduleDailyReminder(
            context = appContext,
            enabled = settings.enabled,
            hour = settings.reminderHour,
            minute = settings.reminderMinute
        )
    }

    fun sendTestNotification() {
        val sent = ReminderScheduler.sendTestNotification(appContext, notificationSettings.value)
        _statusBanner.value = if (sent) {
            "Тестовое уведомление отправлено"
        } else {
            "Разрешите уведомления в настройках системы"
        }
    }

    fun toggleHideHomeBalance() = viewModelScope.launch {
        prefs.setHideHomeBalance(!hideHomeBalance.value)
    }

    fun setAppUpdateUrl(url: String) = viewModelScope.launch {
        prefs.setAppUpdateUrl(url)
    }

    // Projects CRUD
    fun upsertProject(project: ProjectEntity) = viewModelScope.launch {
        repo.upsertProject(project)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun deleteProject(project: ProjectEntity) = viewModelScope.launch {
        repo.deleteProject(project)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun upsertMilestone(item: ProjectMilestoneEntity) = viewModelScope.launch {
        repo.upsertMilestone(item)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun deleteMilestone(item: ProjectMilestoneEntity) = viewModelScope.launch {
        repo.deleteMilestone(item)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun upsertAction(item: ProjectActionEntity) = viewModelScope.launch { repo.upsertAction(item) }
    fun deleteAction(item: ProjectActionEntity) = viewModelScope.launch { repo.deleteAction(item) }
    fun upsertProjectNote(item: ProjectNoteEntity) = viewModelScope.launch { repo.upsertProjectNote(item) }
    fun deleteProjectNote(item: ProjectNoteEntity) = viewModelScope.launch { repo.deleteProjectNote(item) }
    fun upsertProjectExpense(item: ProjectExpenseEntity) = viewModelScope.launch { repo.upsertProjectExpense(item) }
    fun deleteProjectExpense(item: ProjectExpenseEntity) = viewModelScope.launch { repo.deleteProjectExpense(item) }

    // Timeline (My Timeline) & Custom Categories
    fun upsertIdea(idea: IdeaEntity) = viewModelScope.launch {
        repo.upsertIdea(idea)
        val allIdeas = repo.getIdeasOnce()
        launch(Dispatchers.IO) {
            LocalMediaStorage.cleanupOrphanedTimelinePhotos(appContext, allIdeas)
        }
        WidgetUpdater.updateAllNow(appContext)
    }

    fun deleteIdea(idea: IdeaEntity) = viewModelScope.launch {
        repo.deleteIdea(idea)
        val allIdeas = repo.getIdeasOnce()
        launch(Dispatchers.IO) {
            LocalMediaStorage.cleanupOrphanedTimelinePhotos(appContext, allIdeas)
        }
        WidgetUpdater.updateAllNow(appContext)
    }

    fun upsertIdeaCategory(category: IdeaCategoryEntity) = viewModelScope.launch {
        repo.upsertIdeaCategory(category)
    }
    fun renameIdeaCategory(category: IdeaCategoryEntity, newName: String) = viewModelScope.launch {
        repo.renameIdeaCategory(category, newName)
    }
    fun deleteIdeaCategory(category: IdeaCategoryEntity) = viewModelScope.launch {
        repo.deleteIdeaCategory(category)
    }

    // What If Simulator CRUD
    fun upsertWhatIfScenario(scenario: WhatIfScenarioEntity, onCreated: ((Long) -> Unit)? = null) = viewModelScope.launch {
        val id = repo.upsertWhatIfScenario(scenario.copy(updatedAtMillis = System.currentTimeMillis()))
        onCreated?.invoke(id)
    }

    fun deleteWhatIfScenario(scenario: WhatIfScenarioEntity) = viewModelScope.launch {
        repo.deleteWhatIfScenario(scenario)
    }

    fun upsertWhatIfBranch(branch: WhatIfBranchEntity) = viewModelScope.launch {
        repo.upsertWhatIfBranch(branch)
    }

    fun deleteWhatIfBranch(branch: WhatIfBranchEntity) = viewModelScope.launch {
        repo.deleteWhatIfBranch(branch)
    }

    fun toggleWhatIfBranch(branch: WhatIfBranchEntity) = viewModelScope.launch {
        repo.upsertWhatIfBranch(branch.copy(isEnabled = !branch.isEnabled))
    }

    // Data (Weight, Bad Habits, Physical Activity, Sleep)
    fun upsertWeightEntry(entry: WeightEntryEntity) = viewModelScope.launch {
        repo.upsertWeightEntry(entry)
    }
    fun deleteWeightEntry(entry: WeightEntryEntity) = viewModelScope.launch {
        repo.deleteWeightEntry(entry)
    }
    fun upsertBadHabit(habit: BadHabitEntity) = viewModelScope.launch {
        repo.upsertBadHabit(habit)
    }
    fun deleteBadHabit(habit: BadHabitEntity) = viewModelScope.launch {
        repo.deleteBadHabit(habit)
    }
    fun setBadHabitDayStatus(habitId: Long, epochDay: Long, relapsed: Boolean, note: String = "") = viewModelScope.launch {
        repo.setBadHabitDayStatus(habitId, epochDay, relapsed, note)
    }
    fun clearBadHabitDayLog(habitId: Long, epochDay: Long) = viewModelScope.launch {
        repo.clearBadHabitDayLog(habitId, epochDay)
    }
    fun upsertDailyActivity(entry: DailyActivityEntity) = viewModelScope.launch {
        repo.upsertDailyActivity(entry)
    }
    fun deleteDailyActivity(entry: DailyActivityEntity) = viewModelScope.launch {
        repo.deleteDailyActivity(entry)
    }
    fun upsertDailySleep(entry: DailySleepEntity) = viewModelScope.launch {
        repo.upsertDailySleep(entry)
    }
    fun deleteDailySleep(entry: DailySleepEntity) = viewModelScope.launch {
        repo.deleteDailySleep(entry)
    }

    // Knowledge Base
    fun upsertKnowledgeNote(note: KnowledgeNoteEntity) = viewModelScope.launch { repo.upsertKnowledgeNote(note) }
    fun deleteKnowledgeNote(note: KnowledgeNoteEntity) = viewModelScope.launch { repo.deleteKnowledgeNote(note) }
    fun mergeKnowledgeNotes(
        firstId: Long,
        secondId: Long,
        onComplete: ((KnowledgeNoteEntity?) -> Unit)? = null
    ) = viewModelScope.launch {
        val merged = repo.mergeKnowledgeNotes(firstId, secondId)
        _statusBanner.value = if (merged != null) {
            "Заметки объединены в «${merged.title}»"
        } else {
            "Не удалось объединить выбранные заметки"
        }
        onComplete?.invoke(merged)
    }

    // Library & Wishlist
    fun upsertBook(book: BookEntity) = viewModelScope.launch { repo.upsertBook(book) }
    fun deleteBook(book: BookEntity) = viewModelScope.launch { repo.deleteBook(book) }
    fun upsertWishlist(item: WishlistItemEntity) = viewModelScope.launch { repo.upsertWishlist(item) }
    fun deleteWishlist(item: WishlistItemEntity) = viewModelScope.launch { repo.deleteWishlist(item) }

    // Challenges
    fun upsertChallenge(challenge: ChallengeEntity) = viewModelScope.launch {
        repo.upsertChallenge(challenge)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun deleteChallenge(challenge: ChallengeEntity) = viewModelScope.launch {
        repo.deleteChallenge(challenge)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun toggleChallengeDay(challengeId: Long, epochDay: Long, isCompleted: Boolean) = viewModelScope.launch {
        repo.toggleChallengeDay(challengeId, epochDay, isCompleted)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun challengeStreak(challengeId: Long): Int =
        repo.calculateChallengeStreak(challengeDays.value, challengeId)

    // Life Ops
    fun upsertHabit(habit: HabitEntity) = viewModelScope.launch {
        repo.upsertHabit(habit)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun deleteHabit(habit: HabitEntity) = viewModelScope.launch {
        repo.deleteHabit(habit)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun toggleHabitDay(habitId: Long, epochDay: Long, isCompleted: Boolean) = viewModelScope.launch {
        repo.toggleHabitDay(habitId, epochDay, isCompleted)
        WidgetUpdater.updateAllNow(appContext)
    }

    fun upsertTransaction(tx: FinanceTransactionEntity) = viewModelScope.launch {
        repo.upsertTransaction(tx)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun deleteTransaction(tx: FinanceTransactionEntity) = viewModelScope.launch {
        repo.deleteTransaction(tx)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun addCustomExpenseCategory(cat: String) = viewModelScope.launch {
        prefs.addCustomExpenseCategory(cat)
    }

    fun upsertAsset(asset: AssetItemEntity) = viewModelScope.launch { repo.upsertAsset(asset) }
    fun deleteAsset(asset: AssetItemEntity) = viewModelScope.launch { repo.deleteAsset(asset) }
    fun upsertWorkInfo(work: WorkInfoEntity) = viewModelScope.launch { repo.upsertWorkInfo(work) }
    fun deleteWorkInfo(work: WorkInfoEntity) = viewModelScope.launch { repo.deleteWorkInfo(work) }
    fun upsertVideoDraft(draft: VideoTelegramDraftEntity) = viewModelScope.launch { repo.upsertVideoDraft(draft) }
    fun deleteVideoDraft(draft: VideoTelegramDraftEntity) = viewModelScope.launch { repo.deleteVideoDraft(draft) }

    // Reminders / To-Do
    fun upsertReminder(reminder: ReminderEntity) = viewModelScope.launch {
        val insertedId = repo.upsertReminder(reminder)
        val persisted = reminder.copy(id = if (reminder.id > 0L) reminder.id else insertedId)
        ReminderScheduler.scheduleTaskReminder(appContext, persisted)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun toggleReminderDone(reminder: ReminderEntity) = viewModelScope.launch {
        val updated = repo.toggleReminderDone(reminder)
        ReminderScheduler.scheduleTaskReminder(appContext, updated)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun deleteReminder(reminder: ReminderEntity) = viewModelScope.launch {
        ReminderScheduler.cancelTaskReminder(appContext, reminder.id)
        repo.deleteReminder(reminder)
        WidgetUpdater.updateAllNow(appContext)
    }

    // AI Assistant
    fun setAiProvider(mode: AiProviderMode) = viewModelScope.launch {
        prefs.setAiProvider(mode.id)
        if (_aiGenerationState.value is AiGenerationState.Error) {
            _aiGenerationState.value = AiGenerationState.Idle
        }
    }

    fun setGeminiConfig(apiKey: String, model: String) = viewModelScope.launch {
        prefs.setGeminiApiKey(apiKey)
        prefs.setGeminiModel(model)
    }

    fun setOpenAiConfig(apiKey: String, model: String) = viewModelScope.launch {
        prefs.setOpenAiApiKey(apiKey)
        prefs.setOpenAiModel(model)
    }

    fun setTelegramBotConfig(botToken: String, chatId: String) = viewModelScope.launch {
        prefs.setTelegramBotToken(botToken)
        prefs.setTelegramChatId(chatId)
    }

    fun publishMindTelegramEntry(
        description: String,
        eventEpochDay: Long,
        location: String,
        mediaUris: List<Uri>,
        sendToTelegram: Boolean,
        onComplete: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            val cleanDesc = description.trim()
            val cleanLoc = location.trim()
            if (cleanDesc.isEmpty() && mediaUris.isEmpty()) {
                val err = IllegalArgumentException("Добавьте описание или прикрепите фото, видео, аудио или файл")
                onComplete(Result.failure(err))
                return@launch
            }

            val savedPairs = withContext(Dispatchers.IO) {
                mediaUris.mapNotNull { uri ->
                    val saved = LocalMediaStorage.saveTimelineMedia(appContext, uri)
                    if (saved != null) {
                        val (rel, kind) = saved
                        val file = LocalMediaStorage.resolveStoredFile(appContext, rel)
                        if (file != null) {
                            val tgType = when (kind) {
                                MediaKind.IMAGE -> TelegramMediaType.PHOTO
                                MediaKind.VIDEO -> TelegramMediaType.VIDEO
                                MediaKind.AUDIO -> TelegramMediaType.AUDIO
                                MediaKind.DOCUMENT -> TelegramMediaType.DOCUMENT
                            }
                            rel to TelegramMediaUpload(file = file, mediaType = tgType)
                        } else null
                    } else null
                }
            }

            if (mediaUris.isNotEmpty() && savedPairs.isEmpty()) {
                val err = IllegalStateException("Не удалось импортировать выбранный медиафайл")
                _statusBanner.value = err.message
                onComplete(Result.failure(err))
                return@launch
            }

            val savedRefs = savedPairs.map { it.first }
            val now = System.currentTimeMillis()
            val title = cleanDesc.lineSequence().firstOrNull { it.isNotBlank() }?.take(64)
                ?: if (cleanLoc.isNotBlank()) "Mind Telegram · $cleanLoc" else "Mind Telegram"

            repo.upsertIdea(
                IdeaEntity(
                    title = title,
                    body = cleanDesc,
                    category = "Mind Telegram",
                    imageUri = savedRefs.firstOrNull(),
                    photoPathsJson = LocalMediaStorage.encodePhotoRefs(savedRefs),
                    location = cleanLoc,
                    eventEpochDay = eventEpochDay,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
            WidgetUpdater.updateAllNow(appContext)

            if (!sendToTelegram) {
                val msg = "Сохранено локально в хронологию"
                _statusBanner.value = msg
                onComplete(Result.success(msg))
                return@launch
            }

            val botToken = telegramBotToken.value.trim()
            val chatId = TelegramBotClient.resolveChatId(
                rawChatId = telegramChatId.value,
                fallbackChannel = profile.value.telegramChannel
            )
            if (botToken.isBlank() || chatId.isBlank()) {
                val msg = "Сохранено локально. Для отправки в канал укажите Token бота и @канал в Настройках."
                _statusBanner.value = msg
                onComplete(Result.success(msg))
                return@launch
            }

            val dateText = LocalDate.ofEpochDay(eventEpochDay)
                .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale("ru")))
            val postText = TelegramBotClient.formatChannelPostText(
                dateText = dateText,
                location = cleanLoc,
                description = cleanDesc
            )
            val tgResult = TelegramBotClient.sendChannelPost(
                botToken = botToken,
                chatId = chatId,
                text = postText,
                mediaItems = savedPairs.map { it.second }
            )
            tgResult.onSuccess { successMsg ->
                _statusBanner.value = successMsg
                onComplete(Result.success(successMsg))
            }.onFailure { err ->
                val msg = "Сохранено локально, но ошибка Telegram: ${err.message ?: "сбой сети"}"
                _statusBanner.value = msg
                onComplete(Result.failure(IllegalStateException(msg, err)))
            }
        }
    }

    fun uploadTrackToTelegram(
        track: AudioTrackEntity,
        caption: String = "",
        onComplete: ((Result<String>) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val botToken = telegramBotToken.value.trim()
            val chatId = TelegramBotClient.resolveChatId(
                rawChatId = telegramChatId.value,
                fallbackChannel = profile.value.telegramChannel
            )
            if (botToken.isBlank() || chatId.isBlank()) {
                val err = IllegalStateException("Укажите Token бота и @канал в Настройках.")
                _statusBanner.value = err.message
                onComplete?.invoke(Result.failure(err))
                return@launch
            }

            _statusBanner.value = "Отправка «${track.title}» в Telegram…"
            val uri = runCatching { Uri.parse(track.uri) }.getOrNull()
            if (uri == null) {
                val err = IllegalStateException("Некорректный адрес аудиофайла")
                _statusBanner.value = err.message
                onComplete?.invoke(Result.failure(err))
                return@launch
            }

            val supportedExts = setOf("mp3", "m4a", "aac", "ogg", "opus", "flac", "wav")
            val displayName = runCatching {
                appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull()
            val ext = displayName?.substringAfterLast('.', "")?.lowercase()?.takeIf { it in supportedExts }
                ?: track.uri.substringBefore('?').substringAfterLast('.', "").lowercase().takeIf { it in supportedExts }
                ?: runCatching {
                    appContext.contentResolver.getType(uri)?.let { mime ->
                        android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.lowercase()
                    }
                }.getOrNull()?.takeIf { it in supportedExts }
                ?: "mp3"
            val maxBytes = 48_000_000L

            val result = withContext(Dispatchers.IO) {
                val tempFile = File(appContext.cacheDir, "tg_audio_${System.currentTimeMillis()}.$ext")
                try {
                    val input = if (uri.scheme == "file") {
                        uri.path?.let { File(it).takeIf { f -> f.exists() }?.inputStream() }
                    } else {
                        appContext.contentResolver.openInputStream(uri)
                    } ?: return@withContext Result.failure(
                        IllegalStateException("Нет доступа к файлу трека")
                    )

                    var total = 0L
                    input.use { src ->
                        FileOutputStream(tempFile).use { dst ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val read = src.read(buf)
                                if (read <= 0) break
                                total += read
                                if (total > maxBytes) {
                                    return@withContext Result.failure(
                                        IllegalStateException("Трек больше 48 МБ (ограничение Telegram Bot API)")
                                    )
                                }
                                dst.write(buf, 0, read)
                            }
                        }
                    }

                    val cleanArtist = track.artist.trim()
                        .takeUnless { it.isEmpty() || it == "<unknown>" || it.equals("unknown", ignoreCase = true) }
                        .orEmpty()
                    val finalCaption = caption.trim().ifBlank {
                        buildString {
                            append(track.title)
                            if (cleanArtist.isNotEmpty()) {
                                append(" — ").append(cleanArtist)
                            }
                        }
                    }
                    TelegramBotClient.sendAudioFile(
                        botToken = botToken,
                        chatId = chatId,
                        audioFile = tempFile,
                        title = track.title,
                        performer = cleanArtist,
                        caption = finalCaption
                    )
                } catch (e: Exception) {
                    Result.failure(e)
                } finally {
                    runCatching { if (tempFile.exists()) tempFile.delete() }
                }
            }

            result.onSuccess { msg ->
                _statusBanner.value = msg
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Ошибка отправки аудио в Telegram"
            }
            onComplete?.invoke(result)
        }
    }

    fun clearAiChat() {
        aiJob?.cancel()
        _aiMessages.value = emptyList()
        _aiGenerationState.value = AiGenerationState.Idle
    }

    fun sendAiMessage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return

        aiJob?.cancel()
        val now = System.currentTimeMillis()
        val provider = aiProvider.value
        val previousHistory = _aiMessages.value
        val userMsg = AiChatMessage(
            id = now,
            isUser = true,
            text = clean,
            providerLabel = "Вы",
            timestampMillis = now
        )
        _aiMessages.value = previousHistory + userMsg
        _aiGenerationState.value = AiGenerationState.Streaming("")

        val contextSnapshot = buildAiContextSnapshot()
        val gKey = geminiApiKey.value
        val gModel = geminiModel.value
        val oKey = openAiApiKey.value
        val oModel = openAiModel.value

        aiJob = viewModelScope.launch {
            try {
                val replyText = AiAssistantService.streamReply(
                    provider = provider,
                    geminiApiKey = gKey,
                    geminiModel = gModel,
                    openAiApiKey = oKey,
                    openAiModel = oModel,
                    contextSummary = contextSnapshot.promptContext,
                    history = previousHistory,
                    userQuery = clean,
                    onPartialUpdate = { partial ->
                        _aiGenerationState.value = AiGenerationState.Streaming(partial)
                    }
                )
                val replyMsg = AiChatMessage(
                    id = System.currentTimeMillis() + 1L,
                    isUser = false,
                    text = replyText,
                    providerLabel = provider.label
                )
                _aiMessages.value = _aiMessages.value + replyMsg
                _aiGenerationState.value = AiGenerationState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiGenerationState.value = AiGenerationState.Error(
                    e.message ?: "Не удалось получить ответ от ИИ"
                )
            }
        }
    }

    // Backup Export/Import
    fun exportBackup(uri: Uri) = viewModelScope.launch {
        val res = container.backupManager.exportToZipUri(uri)
        _statusBanner.value = res.getOrElse { it.message ?: "Ошибка экспорта" }
    }

    fun importBackup(uri: Uri) = viewModelScope.launch {
        val res = container.backupManager.importFromUri(uri)
        _statusBanner.value = res.getOrElse { it.message ?: "Ошибка импорта" }
        WidgetUpdater.updateAllNow(appContext)
    }

    fun daysRemainingText(targetEpochDay: Long?): String = repo.daysRemainingText(targetEpochDay)

    class Factory(private val app: MainCharacterApp) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(app.applicationContext, app.container) as T
        }
    }
}
