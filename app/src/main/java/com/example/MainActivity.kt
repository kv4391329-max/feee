package com.example

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.ai.configureAppCheck
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.LiquidLightBackground
import com.example.core.designsystem.LocalAppLanguage
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.MainCharacterTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.designsystem.tr
import com.example.core.system.DeXModeDetector
import com.example.data.local.ReminderEntity
import com.example.feature.ai.AiAssistantScreen
import com.example.feature.archive.ArchiveProgressScreen
import com.example.feature.challenges.ChallengesScreen
import com.example.feature.finance.FinanceScreen
import com.example.feature.focus.FocusScreen
import com.example.feature.focus.StopReason
import com.example.feature.home.HomeScreen
import com.example.feature.ideas.IdeaVaultScreen
import com.example.feature.knowledge.KnowledgeBaseScreen
import com.example.feature.library.LibraryWishlistScreen
import com.example.feature.music.MiniPlayerBar
import com.example.feature.music.MusicScreen
import com.example.feature.profile.ProfileSettingsScreen
import com.example.feature.projects.ProjectsScreen
import com.example.feature.reminders.RemindersScreen
import com.example.feature.whatif.WhatIfScreen
import java.time.LocalDate

private data class NavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory(application as MainCharacterApp)
    }

    private var pendingDeepRoute by mutableStateOf<String?>(null)
    private var dexOverrideFromConfig by mutableStateOf(false)
    private var dexKeyHandler: ((KeyEvent) -> Boolean)? = null

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        handleDeepLinkIntent(intent)
        dexOverrideFromConfig = DeXModeDetector.isSamsungDeXActive(this)

        setContent {
            val isInitialLoaded by viewModel.isInitialLoaded.collectAsStateWithLifecycle()
            if (!isInitialLoaded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0E1016))
                )
                return@setContent
            }

            val windowSizeClass = calculateWindowSizeClass(this)
            val isWideScreen = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
            val context = LocalContext.current
            val configuration = LocalConfiguration.current
            val isAutoDeXDetected = remember(configuration, dexOverrideFromConfig) {
                dexOverrideFromConfig || DeXModeDetector.isDeXConfiguration(configuration, context)
            }

            val atmosphere by viewModel.atmosphere.collectAsStateWithLifecycle()
            val isDeXMode = isAutoDeXDetected || atmosphere.forceDeXMode
            val focusSettings by viewModel.focusSettings.collectAsStateWithLifecycle()
            val focusState by viewModel.focusManager.state.collectAsStateWithLifecycle()
            val playerState by viewModel.musicController.state.collectAsStateWithLifecycle()

            var isMusicPopupOpen by remember { mutableStateOf(false) }
            var isGraphOpen by remember { mutableStateOf(false) }
            var musicArtworkCenter by remember { mutableStateOf(Offset(0.5f, 0.43f)) }

            val effectiveAtmosphere = if (focusState.isActive) {
                atmosphere.copy(amoledBlackEnabled = atmosphere.focusAmoledBlack)
            } else {
                atmosphere.copy(amoledBlackEnabled = false)
            }

            MainCharacterTheme(atmosphere = effectiveAtmosphere) {
                LiquidLightBackground(
                    atmosphere = effectiveAtmosphere,
                    isFocusMode = focusState.isActive,
                    focusGradientBrightness = focusSettings.gradientBrightness,
                    focusFlashBoostPercent = focusSettings.focusFlashBoostPercent,
                    isMusicMode = isMusicPopupOpen && !focusState.isActive,
                    isGraphScreen = isGraphOpen,
                    isPlayingMusic = playerState.isPlaying,
                    musicVolume = playerState.volume,
                    musicGlowCenter = if (isMusicPopupOpen && !focusState.isActive) musicArtworkCenter else Offset(0.5f, 0.43f)
                ) {
                    MainCommandCenterHost(
                        viewModel = viewModel,
                        isWideScreen = isWideScreen,
                        isDeXMode = isDeXMode,
                        isAutoDeXDetected = isAutoDeXDetected,
                        isFocusActive = focusState.isActive,
                        isGraphOpen = isGraphOpen,
                        pendingDeepRoute = pendingDeepRoute,
                        onConsumeDeepRoute = { pendingDeepRoute = null },
                        onMusicPopupChanged = { open ->
                            isMusicPopupOpen = open
                            if (!open) {
                                musicArtworkCenter = Offset(0.5f, 0.43f)
                            }
                        },
                        onGraphVisibilityChanged = { isGraphOpen = it },
                        onMusicArtworkCenterChanged = { musicArtworkCenter = it },
                        onRegisterKeyHandler = { handler -> dexKeyHandler = handler },
                        playerState = playerState
                    )
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (dexKeyHandler?.invoke(event) == true) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() {
        super.onResume()
        dexOverrideFromConfig = DeXModeDetector.isSamsungDeXActive(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            dexOverrideFromConfig = DeXModeDetector.isSamsungDeXActive(this)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        dexOverrideFromConfig = DeXModeDetector.isDeXConfiguration(newConfig, this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")) {
            configureAppCheck(this, intent)
        }
        handleDeepLinkIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        viewModel.focusManager.onHostLeavingForeground()
    }

    override fun onStop() {
        super.onStop()
        viewModel.focusManager.onHostLeavingForeground()
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val route = intent?.getStringExtra(EXTRA_ROUTE) ?: return
        pendingDeepRoute = route
    }

    companion object {
        const val EXTRA_ROUTE = "extra_route"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainCommandCenterHost(
    viewModel: MainViewModel,
    isWideScreen: Boolean,
    isDeXMode: Boolean,
    isAutoDeXDetected: Boolean,
    isFocusActive: Boolean,
    isGraphOpen: Boolean,
    pendingDeepRoute: String?,
    onConsumeDeepRoute: () -> Unit,
    onMusicPopupChanged: (Boolean) -> Unit,
    onGraphVisibilityChanged: (Boolean) -> Unit,
    onMusicArtworkCenterChanged: (Offset) -> Unit,
    onRegisterKeyHandler: (((KeyEvent) -> Boolean)?) -> Unit,
    playerState: com.example.data.music.MusicPlayerState
) {
    val tokens = LocalMcTheme.current
    val lang = LocalAppLanguage.current
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "home"
    val snackbarHostState = remember { SnackbarHostState() }
    var showMusicPopup by remember { mutableStateOf(false) }

    LaunchedEffect(currentRoute) {
        if (currentRoute != "knowledge") {
            onGraphVisibilityChanged(false)
        }
    }

    LaunchedEffect(showMusicPopup) {
        onMusicPopupChanged(showMusicPopup)
    }

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val atmosphere by viewModel.atmosphere.collectAsStateWithLifecycle()
    val focusSettings by viewModel.focusSettings.collectAsStateWithLifecycle()
    val notificationSettings by viewModel.notificationSettings.collectAsStateWithLifecycle()
    val focusStats by viewModel.focusStats.collectAsStateWithLifecycle()
    val focusState by viewModel.focusManager.state.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val milestones by viewModel.milestones.collectAsStateWithLifecycle()
    val actions by viewModel.actions.collectAsStateWithLifecycle()
    val projectNotes by viewModel.projectNotes.collectAsStateWithLifecycle()
    val projectExpenses by viewModel.projectExpenses.collectAsStateWithLifecycle()
    val ideas by viewModel.ideas.collectAsStateWithLifecycle()
    val ideaCategories by viewModel.ideaCategories.collectAsStateWithLifecycle()
    val weightEntries by viewModel.weightEntries.collectAsStateWithLifecycle()
    val badHabits by viewModel.badHabits.collectAsStateWithLifecycle()
    val badHabitLogs by viewModel.badHabitLogs.collectAsStateWithLifecycle()
    val dailyActivities by viewModel.dailyActivities.collectAsStateWithLifecycle()
    val dailySleeps by viewModel.dailySleeps.collectAsStateWithLifecycle()
    val knowledgeGraph by viewModel.knowledgeGraph.collectAsStateWithLifecycle()
    val books by viewModel.books.collectAsStateWithLifecycle()
    val wishlist by viewModel.wishlist.collectAsStateWithLifecycle()
    val challenges by viewModel.challenges.collectAsStateWithLifecycle()
    val challengeDays by viewModel.challengeDays.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val customExpenseCats by viewModel.customExpenseCategories.collectAsStateWithLifecycle()
    val whatIfScenarios by viewModel.whatIfScenarios.collectAsStateWithLifecycle()
    val whatIfBranches by viewModel.whatIfBranches.collectAsStateWithLifecycle()
    val archiveTimeline by viewModel.archiveTimeline.collectAsStateWithLifecycle()
    val musicLibrary by viewModel.musicLibraryState.collectAsStateWithLifecycle()
    val hideHomeBalance by viewModel.hideHomeBalance.collectAsStateWithLifecycle()
    val aiProvider by viewModel.aiProvider.collectAsStateWithLifecycle()
    val geminiApiKey by viewModel.geminiApiKey.collectAsStateWithLifecycle()
    val geminiModel by viewModel.geminiModel.collectAsStateWithLifecycle()
    val openAiApiKey by viewModel.openAiApiKey.collectAsStateWithLifecycle()
    val openAiModel by viewModel.openAiModel.collectAsStateWithLifecycle()
    val hasAiApiKey by viewModel.hasAiApiKey.collectAsStateWithLifecycle()
    val telegramBotToken by viewModel.telegramBotToken.collectAsStateWithLifecycle()
    val telegramChatId by viewModel.telegramChatId.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiGenerationState by viewModel.aiGenerationState.collectAsStateWithLifecycle()
    val appUpdateUrl by viewModel.appUpdateUrl.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var showMoreSheet by remember { mutableStateOf(false) }
    var showFocusConfirmDialog by remember { mutableStateOf(false) }
    var showDeXHotkeysDialog by remember { mutableStateOf(false) }
    var notifiedDeXActive by remember { mutableStateOf(false) }
    var miniPlayerDismissed by remember { mutableStateOf(false) }
    var wasPlaying by remember { mutableStateOf(false) }
    var lastTrackUri by remember { mutableStateOf<String?>(null) }

    val hostContext = LocalContext.current

    LaunchedEffect(isDeXMode) {
        if (isDeXMode && !notifiedDeXActive) {
            notifiedDeXActive = true
            snackbarHostState.showSnackbar(tr(lang, "Режим DeX активен · Горячие клавиши (F1)", "DeX mode active · Shortcuts (F1)"))
        } else if (!isDeXMode) {
            notifiedDeXActive = false
        }
    }

    LaunchedEffect(playerState.isPlaying, playerState.currentUri) {
        if ((playerState.isPlaying && !wasPlaying) ||
            (playerState.currentUri != null && playerState.currentUri != lastTrackUri)
        ) {
            miniPlayerDismissed = false
        }
        wasPlaying = playerState.isPlaying
        lastTrackUri = playerState.currentUri
    }

    LaunchedEffect(Unit) {
        viewModel.focusManager.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusBanner()
        }
    }

    LaunchedEffect(pendingDeepRoute, hasAiApiKey) {
        when (pendingDeepRoute) {
            null -> Unit
            "enter_focus" -> {
                showFocusConfirmDialog = true
                onConsumeDeepRoute()
            }
            "music" -> {
                showMusicPopup = true
                onConsumeDeepRoute()
            }
            "assistant" -> {
                if (hasAiApiKey) {
                    showMusicPopup = false
                    navController.navigate("assistant") { launchSingleTop = true }
                }
                onConsumeDeepRoute()
            }
            else -> {
                showMusicPopup = false
                navController.navigate(pendingDeepRoute) {
                    launchSingleTop = true
                }
                onConsumeDeepRoute()
            }
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        when {
            route == "enter_focus" -> showFocusConfirmDialog = true
            route == "music" -> {
                showMoreSheet = false
                showMusicPopup = true
            }
            route == "what_if" && !atmosphere.whatIfEnabled -> Unit
            route == "assistant" && !hasAiApiKey -> {
                viewModel.showBanner(tr(lang, "Чтобы открыть ИИ-помощника, добавьте API-ключ в Настройках", "Add an API key in Settings to open AI Assistant"))
            }
            else -> {
                showMusicPopup = false
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    LaunchedEffect(atmosphere.whatIfEnabled, hasAiApiKey, currentRoute) {
        if ((!atmosphere.whatIfEnabled && currentRoute == "what_if") ||
            (!hasAiApiKey && currentRoute == "assistant")
        ) {
            if (!navController.popBackStack()) {
                navController.navigate("home") { launchSingleTop = true }
            }
        }
    }

    // Intercept hardware keyboard shortcuts at Activity dispatchKeyEvent level (works without Compose node focus & across RU/EN layouts)
    val latestKeyDispatcher by rememberUpdatedState<(KeyEvent) -> Boolean> { ev ->
        if (ev.action != KeyEvent.ACTION_DOWN || ev.repeatCount != 0) return@rememberUpdatedState false
        val imm = hostContext.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val isTypingInField = imm?.isAcceptingText == true
        val ctrl = ev.isCtrlPressed
        val code = ev.keyCode

        when {
            code == KeyEvent.KEYCODE_F1 || (code == KeyEvent.KEYCODE_SLASH && ctrl) -> {
                showDeXHotkeysDialog = !showDeXHotkeysDialog
                true
            }
            code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || (code == KeyEvent.KEYCODE_SPACE && ctrl) -> {
                viewModel.musicController.togglePlayPause()
                true
            }
            code == KeyEvent.KEYCODE_SPACE && !isTypingInField && !ev.isAltPressed && !ev.isMetaPressed -> {
                viewModel.musicController.togglePlayPause()
                true
            }
            code == KeyEvent.KEYCODE_MEDIA_NEXT || (code == KeyEvent.KEYCODE_DPAD_RIGHT && ctrl) -> {
                viewModel.musicController.next()
                true
            }
            code == KeyEvent.KEYCODE_MEDIA_PREVIOUS || (code == KeyEvent.KEYCODE_DPAD_LEFT && ctrl) -> {
                viewModel.musicController.previous()
                true
            }
            code == KeyEvent.KEYCODE_DPAD_UP && ctrl -> {
                viewModel.musicController.setVolume((playerState.volume + 0.1f).coerceIn(0f, 1f))
                true
            }
            code == KeyEvent.KEYCODE_DPAD_DOWN && ctrl -> {
                viewModel.musicController.setVolume((playerState.volume - 0.1f).coerceIn(0f, 1f))
                true
            }
            (code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER) && ctrl -> {
                if (isFocusActive) viewModel.focusManager.stopFocus(StopReason.USER_STOP)
                else viewModel.enterFocusMode()
                true
            }
            code == KeyEvent.KEYCODE_ESCAPE -> {
                when {
                    showDeXHotkeysDialog -> {
                        showDeXHotkeysDialog = false
                        true
                    }
                    showFocusConfirmDialog -> {
                        showFocusConfirmDialog = false
                        true
                    }
                    showMoreSheet -> {
                        showMoreSheet = false
                        true
                    }
                    isFocusActive -> {
                        viewModel.focusManager.stopFocus(StopReason.USER_STOP)
                        true
                    }
                    showMusicPopup -> {
                        showMusicPopup = false
                        true
                    }
                    backDispatcher?.hasEnabledCallbacks() == true || navController.previousBackStackEntry != null -> {
                        backDispatcher?.onBackPressed()
                        true
                    }
                    else -> false
                }
            }
            isFocusActive -> false
            (code == KeyEvent.KEYCODE_1 || code == KeyEvent.KEYCODE_NUMPAD_1) && ctrl -> { navigateTo("home"); true }
            (code == KeyEvent.KEYCODE_2 || code == KeyEvent.KEYCODE_NUMPAD_2) && ctrl -> { navigateTo("enter_focus"); true }
            (code == KeyEvent.KEYCODE_3 || code == KeyEvent.KEYCODE_NUMPAD_3) && ctrl -> { navigateTo("reminders"); true }
            (code == KeyEvent.KEYCODE_4 || code == KeyEvent.KEYCODE_NUMPAD_4) && ctrl -> { navigateTo("finance"); true }
            (code == KeyEvent.KEYCODE_5 || code == KeyEvent.KEYCODE_NUMPAD_5 || code == KeyEvent.KEYCODE_M) && ctrl -> {
                showMusicPopup = !showMusicPopup
                true
            }
            (code == KeyEvent.KEYCODE_6 || code == KeyEvent.KEYCODE_NUMPAD_6) && ctrl -> { navigateTo("ideas"); true }
            (code == KeyEvent.KEYCODE_7 || code == KeyEvent.KEYCODE_NUMPAD_7 || code == KeyEvent.KEYCODE_K || code == KeyEvent.KEYCODE_F) && ctrl -> {
                navigateTo("knowledge")
                true
            }
            (code == KeyEvent.KEYCODE_8 || code == KeyEvent.KEYCODE_NUMPAD_8) && ctrl -> { navigateTo("profile"); true }
            (code == KeyEvent.KEYCODE_9 || code == KeyEvent.KEYCODE_NUMPAD_9) && ctrl && atmosphere.whatIfEnabled -> {
                navigateTo("what_if")
                true
            }
            (code == KeyEvent.KEYCODE_0 || code == KeyEvent.KEYCODE_NUMPAD_0) && ctrl && hasAiApiKey -> {
                navigateTo("assistant")
                true
            }
            else -> false
        }
    }

    DisposableEffect(Unit) {
        val wrapper: (KeyEvent) -> Boolean = { ev -> latestKeyDispatcher(ev) }
        onRegisterKeyHandler(wrapper)
        onDispose { onRegisterKeyHandler(null) }
    }

    Crossfade(
        targetState = isFocusActive,
        animationSpec = tween(durationMillis = 750),
        label = "focus_screen_transition"
    ) { focusActive ->
        if (focusActive) {
            FocusScreen(
                focusState = focusState,
                playerState = playerState,
                musicLibrary = musicLibrary,
                musicController = viewModel.musicController,
                onStopFocus = { reason -> viewModel.focusManager.stopFocus(reason) },
                onPlayPlaylist = { plId, uri -> viewModel.playPlaylist(plId, uri) },
                onPlayAll = { idx -> viewModel.playAllTracks(idx) }
            )
        } else {

    // Bottom bar keeps: Дом, Фокус, Напоминания, Финансы, Все разделы
    val phoneTabs = remember(lang) {
        listOf(
            NavDestination("home", tr(lang, "Дом", "Home"), McIcons.Home),
            NavDestination("enter_focus", tr(lang, "Фокус", "Focus"), McIcons.Focus),
            NavDestination("reminders", tr(lang, "Напоминания", "Reminders"), McIcons.Reminders),
            NavDestination("finance", tr(lang, "Финансы", "Finance"), McIcons.Finance)
        )
    }

    val allSections = remember(atmosphere.whatIfEnabled, hasAiApiKey, lang) {
        buildList {
            add(NavDestination("home", tr(lang, "Дом", "Home"), McIcons.Home))
            if (hasAiApiKey) {
                add(NavDestination("assistant", tr(lang, "ИИ-помощник", "AI Assistant"), McIcons.Assistant))
            }
            add(NavDestination("reminders", tr(lang, "Напоминания", "Reminders"), McIcons.Reminders))
            add(NavDestination("finance", tr(lang, "Финансы", "Finance"), McIcons.Finance))
            add(NavDestination("projects", tr(lang, "Проекты", "Projects"), McIcons.Projects))
            add(NavDestination("ideas", tr(lang, "Хронология", "My Timeline"), McIcons.Idea))
            add(NavDestination("knowledge", tr(lang, "База знаний", "Knowledge Base"), McIcons.Knowledge))
            add(NavDestination("library", tr(lang, "Библиотека и желания", "Library & Wishlist"), McIcons.Library))
            add(NavDestination("challenges", tr(lang, "Вызовы", "Challenges"), McIcons.Challenges))
            if (atmosphere.whatIfEnabled) {
                add(NavDestination("what_if", "What If", McIcons.WhatIf))
            }
            add(NavDestination("music", tr(lang, "Музыка", "Music"), McIcons.Music))
            add(NavDestination("progress", tr(lang, "Прогресс", "Progress"), McIcons.Progress))
            add(NavDestination("archive", tr(lang, "Архив", "Archive"), McIcons.Archive))
            add(NavDestination("profile", tr(lang, "Профиль", "Profile"), McIcons.Profile))
        }
    }

    val showMiniPlayer = !miniPlayerDismissed && !showMusicPopup &&
        (playerState.isPlaying || playerState.queueCount > 0 || !playerState.currentUri.isNullOrBlank())

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!isWideScreen) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    val showBottomMiniPlayer = showMiniPlayer && !(currentRoute == "knowledge" && isGraphOpen)
                    AnimatedVisibility(
                        visible = showBottomMiniPlayer,
                        enter = fadeIn(tween(220)) + expandVertically(tween(260)),
                        exit = fadeOut(tween(180)) + shrinkVertically(tween(220))
                    ) {
                        MiniPlayerBar(
                            playerState = playerState,
                            onTogglePlayPause = { viewModel.musicController.togglePlayPause() },
                            onNext = { viewModel.musicController.next() },
                            onOpenMusic = { navigateTo("music") },
                            onDismiss = { miniPlayerDismissed = true },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    Surface(
                        color = tokens.glassSurfaceElevated,
                        border = BorderStroke(1.dp, tokens.glassBorder),
                        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        NavigationBar(
                            containerColor = Color.Transparent,
                            windowInsets = WindowInsets(0)
                        ) {
                            phoneTabs.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = dest.icon,
                                            contentDescription = dest.label,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = tokens.accent,
                                        selectedTextColor = tokens.accent,
                                        indicatorColor = tokens.accent.copy(alpha = 0.16f),
                                        unselectedIconColor = tokens.textSecondary,
                                        unselectedTextColor = tokens.textSecondary
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                            NavigationBarItem(
                                selected = showMoreSheet,
                                onClick = { showMoreSheet = true },
                                icon = {
                                    Icon(
                                        imageVector = McIcons.More,
                                        contentDescription = tr("Все разделы", "All sections"),
                                        modifier = Modifier.size(21.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = tr("Все разделы", "All sections"),
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = tokens.accent,
                                    selectedTextColor = tokens.accent,
                                    indicatorColor = tokens.accent.copy(alpha = 0.16f),
                                    unselectedIconColor = tokens.textSecondary,
                                    unselectedTextColor = tokens.textSecondary
                                ),
                                modifier = Modifier.testTag("nav_more")
                            )
                        }
                    }
                }
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isWideScreen) {
                Surface(
                    color = tokens.glassSurfaceElevated,
                    border = BorderStroke(1.dp, tokens.glassBorder),
                    modifier = Modifier
                        .width(88.dp)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 12.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        NavigationRailItem(
                            selected = false,
                            onClick = { showFocusConfirmDialog = true },
                            icon = { Icon(McIcons.Focus, contentDescription = tr("Войти в фокус", "Enter Focus")) },
                            label = { Text(tr("Фокус", "Focus"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = NavigationRailItemDefaults.colors(
                                unselectedIconColor = tokens.accent,
                                unselectedTextColor = tokens.accent
                            )
                        )
                        allSections.forEach { sec ->
                            val isSelected = if (sec.route == "music") showMusicPopup else (!showMusicPopup && currentRoute == sec.route)
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = {
                                    if (sec.route == "music") {
                                        showMusicPopup = !showMusicPopup
                                    } else {
                                        navigateTo(sec.route)
                                    }
                                },
                                icon = { Icon(sec.icon, contentDescription = sec.label) },
                                label = { Text(sec.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = tokens.accent,
                                    selectedTextColor = tokens.accent,
                                    indicatorColor = tokens.accent.copy(alpha = 0.16f),
                                    unselectedIconColor = tokens.textSecondary,
                                    unselectedTextColor = tokens.textSecondary
                                )
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = if (isDeXMode || isWideScreen) 1360.dp else 640.dp)
                ) {

                    if (isDeXMode) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tokens.accent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.50f)),
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { showDeXHotkeysDialog = true }
                                .testTag("dex_special_topbar_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DesktopWindows,
                                    contentDescription = tr("Режим DeX", "DeX Mode"),
                                    tint = tokens.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = tr("Режим DeX", "DeX Mode"),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.accent
                                )
                                Text(
                                    text = tr("· Клавиши (F1)", "· Keys (F1)"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Keyboard,
                                    contentDescription = null,
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = isWideScreen && showMiniPlayer,
                        enter = fadeIn(tween(220)) + expandVertically(tween(260)),
                        exit = fadeOut(tween(180)) + shrinkVertically(tween(220))
                    ) {
                        MiniPlayerBar(
                            playerState = playerState,
                            onTogglePlayPause = { viewModel.musicController.togglePlayPause() },
                            onNext = { viewModel.musicController.next() },
                            onOpenMusic = { navigateTo("music") },
                            onDismiss = { miniPlayerDismissed = true },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    NavHost(
                        navController = navController,
                        startDestination = "home",
                        modifier = Modifier.weight(1f)
                    ) {
                        composable("home") {
                            HomeScreen(
                                profile = profile,
                                focusSettings = focusSettings,
                                focusStats = focusStats,
                                projects = projects,
                                reminders = reminders,
                                transactions = transactions,
                                ideas = ideas,
                                hideBalance = hideHomeBalance,
                                hasAiApiKey = hasAiApiKey,
                                telegramBotConfigured = telegramBotToken.isNotBlank() &&
                                    (telegramChatId.isNotBlank() || profile.telegramChannel.isNotBlank()),
                                telegramChannelDisplay = telegramChatId.ifBlank { profile.telegramChannel },
                                isWideScreen = isWideScreen || isDeXMode,
                                onEnterFocus = { showFocusConfirmDialog = true },
                                onNavigate = navigateTo,
                                onToggleReminderDone = { viewModel.toggleReminderDone(it) },
                                onToggleHideBalance = { viewModel.toggleHideHomeBalance() },
                                onPublishMindTelegram = { desc, epochDay, loc, mediaUris, sendToTg, onComplete ->
                                    viewModel.publishMindTelegramEntry(
                                        description = desc,
                                        eventEpochDay = epochDay,
                                        location = loc,
                                        mediaUris = mediaUris,
                                        sendToTelegram = sendToTg,
                                        onComplete = onComplete
                                    )
                                },
                                daysRemainingText = { viewModel.daysRemainingText(it) }
                            )
                        }
                        composable("projects") {
                            ProjectsScreen(
                                projects = projects,
                                milestones = milestones,
                                actions = actions,
                                notes = projectNotes,
                                expenses = projectExpenses,
                                daysRemainingText = { viewModel.daysRemainingText(it) },
                                onUpsertProject = { viewModel.upsertProject(it) },
                                onDeleteProject = { viewModel.deleteProject(it) },
                                onUpsertMilestone = { viewModel.upsertMilestone(it) },
                                onDeleteMilestone = { viewModel.deleteMilestone(it) },
                                onUpsertAction = { viewModel.upsertAction(it) },
                                onDeleteAction = { viewModel.deleteAction(it) },
                                onUpsertNote = { viewModel.upsertProjectNote(it) },
                                onDeleteNote = { viewModel.deleteProjectNote(it) },
                                onUpsertExpense = { viewModel.upsertProjectExpense(it) },
                                onDeleteExpense = { viewModel.deleteProjectExpense(it) }
                            )
                        }
                        composable("ideas") {
                            IdeaVaultScreen(
                                ideas = ideas,
                                customCategories = ideaCategories,
                                telegramChannel = profile.telegramChannel,
                                isDeXMode = isDeXMode,
                                onUpsertIdea = { viewModel.upsertIdea(it) },
                                onDeleteIdea = { viewModel.deleteIdea(it) },
                                onUpsertCategory = { viewModel.upsertIdeaCategory(it) },
                                onRenameCategory = { cat, newName -> viewModel.renameIdeaCategory(cat, newName) },
                                onDeleteCategory = { viewModel.deleteIdeaCategory(it) },
                                onUpdateTelegramChannel = { ch -> viewModel.updateProfile(profile.copy(telegramChannel = ch)) }
                            )
                        }
                        composable("knowledge") {
                            KnowledgeBaseScreen(
                                graph = knowledgeGraph,
                                onUpsertNote = { viewModel.upsertKnowledgeNote(it) },
                                onDeleteNote = { viewModel.deleteKnowledgeNote(it) },
                                onMergeNotes = { firstId, secondId, onMerged ->
                                    viewModel.mergeKnowledgeNotes(firstId, secondId, onMerged)
                                },
                                isDeXMode = isDeXMode,
                                isWideScreen = isWideScreen || isDeXMode,
                                showMiniPlayerInGraph = !isWideScreen && showMiniPlayer,
                                playerState = playerState,
                                onTogglePlayPause = { viewModel.musicController.togglePlayPause() },
                                onNextTrack = { viewModel.musicController.next() },
                                onOpenMusic = { showMusicPopup = true },
                                onDismissMiniPlayer = { miniPlayerDismissed = true },
                                graphSpacePhysicsEnabled = atmosphere.graphSpacePhysicsEnabled,
                                onToggleGraphSpacePhysics = { enabled ->
                                    viewModel.updateAtmosphere(atmosphere.copy(graphSpacePhysicsEnabled = enabled))
                                },
                                onGraphVisibilityChanged = onGraphVisibilityChanged
                            )
                        }
                        composable("library") {
                            LibraryWishlistScreen(
                                books = books,
                                wishlist = wishlist,
                                onUpsertBook = { viewModel.upsertBook(it) },
                                onDeleteBook = { viewModel.deleteBook(it) },
                                onUpsertWishlist = { viewModel.upsertWishlist(it) },
                                onDeleteWishlist = { viewModel.deleteWishlist(it) }
                            )
                        }
                        composable("challenges") {
                            ChallengesScreen(
                                challenges = challenges,
                                challengeDays = challengeDays,
                                streakOf = { viewModel.challengeStreak(it) },
                                playerState = playerState,
                                musicLibrary = musicLibrary,
                                musicController = viewModel.musicController,
                                onPlayPlaylist = { id, uri -> viewModel.playPlaylist(id, uri) },
                                onPlayAll = { idx -> viewModel.playAllTracks(idx) },
                                onUpsertChallenge = { viewModel.upsertChallenge(it) },
                                onDeleteChallenge = { viewModel.deleteChallenge(it) },
                                onToggleDay = { chId, day, done -> viewModel.toggleChallengeDay(chId, day, done) }
                            )
                        }
                        composable("reminders") {
                            RemindersScreen(
                                reminders = reminders,
                                onUpsertReminder = { viewModel.upsertReminder(it) },
                                onToggleReminderDone = { viewModel.toggleReminderDone(it) },
                                onDeleteReminder = { viewModel.deleteReminder(it) }
                            )
                        }
                        composable("finance") {
                            FinanceScreen(
                                transactions = transactions,
                                customCategories = customExpenseCats,
                                hideBalance = hideHomeBalance,
                                onToggleHideBalance = { viewModel.toggleHideHomeBalance() },
                                onUpsertTransaction = { viewModel.upsertTransaction(it) },
                                onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                onAddCustomCategory = { viewModel.addCustomExpenseCategory(it) }
                            )
                        }
                        composable("assistant") {
                            val contextSnapshot = remember(
                                profile, focusSettings, focusStats, projects, milestones, actions,
                                reminders, transactions, challenges, challengeDays, weightEntries,
                                badHabits, badHabitLogs, dailyActivities, dailySleeps,
                                ideas, knowledgeGraph, books, wishlist, whatIfScenarios
                            ) {
                                viewModel.buildAiContextSnapshot()
                            }
                            AiAssistantScreen(
                                provider = aiProvider,
                                geminiApiKey = geminiApiKey,
                                geminiModel = geminiModel,
                                openAiApiKey = openAiApiKey,
                                openAiModel = openAiModel,
                                contextSnapshot = contextSnapshot,
                                messages = aiMessages,
                                generationState = aiGenerationState,
                                onSendPrompt = { viewModel.sendAiMessage(it) },
                                onSelectProvider = { viewModel.setAiProvider(it) },
                                onSaveGeminiConfig = { key, model -> viewModel.setGeminiConfig(key, model) },
                                onSaveOpenAiConfig = { key, model -> viewModel.setOpenAiConfig(key, model) },
                                onClearChat = { viewModel.clearAiChat() },
                                onCreateReminderFromText = { title ->
                                    viewModel.upsertReminder(
                                        ReminderEntity(
                                            title = title,
                                            dueEpochDay = LocalDate.now().toEpochDay(),
                                            priority = 1
                                        )
                                    )
                                },
                                onShowMessage = { viewModel.showBanner(it) }
                            )
                        }
                        composable("progress") {
                            ArchiveProgressScreen(
                                initialTab = 0,
                                stats = focusStats,
                                timeline = archiveTimeline
                            )
                        }
                        composable("archive") {
                            ArchiveProgressScreen(
                                initialTab = 1,
                                stats = focusStats,
                                timeline = archiveTimeline
                            )
                        }
                        composable("profile") {
                            ProfileSettingsScreen(
                                initialTab = 0,
                                profile = profile,
                                weightEntries = weightEntries,
                                badHabits = badHabits,
                                badHabitLogs = badHabitLogs,
                                dailyActivities = dailyActivities,
                                dailySleeps = dailySleeps,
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
                                appUpdateUrl = appUpdateUrl,
                                onSaveAppUpdateUrl = { viewModel.setAppUpdateUrl(it) },
                                onUpdateProfile = { viewModel.updateProfile(it) },
                                onUpsertWeightEntry = { viewModel.upsertWeightEntry(it) },
                                onDeleteWeightEntry = { viewModel.deleteWeightEntry(it) },
                                onUpsertBadHabit = { viewModel.upsertBadHabit(it) },
                                onDeleteBadHabit = { viewModel.deleteBadHabit(it) },
                                onSetBadHabitDayStatus = { hId, day, relapsed, note ->
                                    viewModel.setBadHabitDayStatus(hId, day, relapsed, note)
                                },
                                onClearBadHabitDayLog = { hId, day -> viewModel.clearBadHabitDayLog(hId, day) },
                                onUpsertDailyActivity = { viewModel.upsertDailyActivity(it) },
                                onDeleteDailyActivity = { viewModel.deleteDailyActivity(it) },
                                onUpsertDailySleep = { viewModel.upsertDailySleep(it) },
                                onDeleteDailySleep = { viewModel.deleteDailySleep(it) },
                                onUpdateAtmosphere = { viewModel.updateAtmosphere(it) },
                                onUpdateFocusSettings = { viewModel.updateFocusSettings(it) },
                                onUpdateNotifications = { viewModel.updateNotifications(it) },
                                onSetAiProvider = { viewModel.setAiProvider(it) },
                                onSaveGeminiConfig = { k, m -> viewModel.setGeminiConfig(k, m) },
                                onSaveOpenAiConfig = { k, m -> viewModel.setOpenAiConfig(k, m) },
                                onSaveTelegramBotConfig = { t, c -> viewModel.setTelegramBotConfig(t, c) },
                                onExportBackup = { viewModel.exportBackup(it) },
                                onImportBackup = { viewModel.importBackup(it) },
                                onShowMessage = { viewModel.showBanner(it) }
                            )
                        }
                        composable("what_if") {
                            val currentNetRub = remember(transactions) {
                                transactions
                                    .filter { it.currency == "RUB" }
                                    .sumOf { if (it.isIncome) it.amount else -it.amount }
                            }
                            WhatIfScreen(
                                scenarios = whatIfScenarios,
                                branches = whatIfBranches,
                                currentNetRubBalance = currentNetRub,
                                onUpsertScenario = { scenario, onCreated ->
                                    viewModel.upsertWhatIfScenario(scenario, onCreated)
                                },
                                onDeleteScenario = { viewModel.deleteWhatIfScenario(it) },
                                onUpsertBranch = { viewModel.upsertWhatIfBranch(it) },
                                onDeleteBranch = { viewModel.deleteWhatIfBranch(it) },
                                onToggleBranch = { viewModel.toggleWhatIfBranch(it) }
                            )
                        }
                    }
                }

                // Wide / DeX Music popup sits inside workspace Box so NavigationRail stays visible
                if (isWideScreen) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showMusicPopup,
                        enter = fadeIn(tween(200)) + slideInVertically(tween(260)) { it / 5 },
                        exit = fadeOut(tween(180)) + slideOutVertically(tween(240)) { it },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.42f))
                                .clickable(onClick = { showMusicPopup = false })
                        ) {
                            MusicScreen(
                                library = musicLibrary,
                                playerState = playerState,
                                musicController = viewModel.musicController,
                                onRefreshScan = { viewModel.scanMusicLibrary() },
                                onAddSafFolder = { viewModel.addSafMusicFolder(it) },
                                onPermissionResult = { viewModel.refreshMusicScanStatus(forceRescan = true) },
                                onHideTrack = { viewModel.hideAudioTrack(it) },
                                onUnhideTrack = { viewModel.unhideAudioTrack(it) },
                                onUnhideAllTracks = { viewModel.unhideAllAudioTracks() },
                                onPlayAll = { idx -> viewModel.playAllTracks(idx) },
                                onPlayPlaylist = { id, uri -> viewModel.playPlaylist(id, uri) },
                                onCreatePlaylist = { viewModel.createPlaylist(it) },
                                onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                onAddTrackToPlaylist = { plId, uri -> viewModel.addTrackToPlaylist(plId, uri) },
                                onRemovePlaylistTrack = { id -> viewModel.removeTrackFromPlaylist(id) },
                                onMovePlaylistTrack = { plId, from, to -> viewModel.movePlaylistTrack(plId, from, to) },
                                onArtworkCenterChanged = onMusicArtworkCenterChanged,
                                onClose = { showMusicPopup = false },
                                modifier = Modifier.clickable(enabled = true, onClick = {})
                            )
                        }
                    }
                }
            }
        }
    }

    // Mobile Music popup covers entire screen smoothly without ghosting
    if (!isWideScreen) {
        AnimatedVisibility(
            visible = showMusicPopup,
            enter = fadeIn(tween(200)) + slideInVertically(tween(260)) { it / 4 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(240)) { it },
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.50f))
                    .clickable(onClick = { showMusicPopup = false })
            ) {
                MusicScreen(
                    library = musicLibrary,
                    playerState = playerState,
                    musicController = viewModel.musicController,
                    onRefreshScan = { viewModel.scanMusicLibrary() },
                    onAddSafFolder = { viewModel.addSafMusicFolder(it) },
                    onPermissionResult = { viewModel.refreshMusicScanStatus(forceRescan = true) },
                    onHideTrack = { viewModel.hideAudioTrack(it) },
                    onUnhideTrack = { viewModel.unhideAudioTrack(it) },
                    onUnhideAllTracks = { viewModel.unhideAllAudioTracks() },
                    onPlayAll = { idx -> viewModel.playAllTracks(idx) },
                    onPlayPlaylist = { id, uri -> viewModel.playPlaylist(id, uri) },
                    onCreatePlaylist = { viewModel.createPlaylist(it) },
                    onDeletePlaylist = { viewModel.deletePlaylist(it) },
                    onAddTrackToPlaylist = { plId, uri -> viewModel.addTrackToPlaylist(plId, uri) },
                    onRemovePlaylistTrack = { id -> viewModel.removeTrackFromPlaylist(id) },
                    onMovePlaylistTrack = { plId, from, to -> viewModel.movePlaylistTrack(plId, from, to) },
                    onArtworkCenterChanged = onMusicArtworkCenterChanged,
                    onClose = { showMusicPopup = false },
                    modifier = Modifier.clickable(enabled = true, onClick = {})
                )
            }
        }
    }
    }
        }
    }

    if (showFocusConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showFocusConfirmDialog = false },
            title = { Text(tr("Войти в режим фокуса?", "Enter Focus mode?")) },
            text = {
                Text(
                    tr(
                        "Экран переключится в чистый AMOLED-режим с секундомером и мини-плеером. Цель на день: ${focusSettings.dailyGoalMinutes} мин.",
                        "Switches to pure AMOLED mode with stopwatch and mini-player. Daily goal: ${focusSettings.dailyGoalMinutes} min."
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showFocusConfirmDialog = false
                        viewModel.enterFocusMode()
                    }
                ) { Text(tr("Начать фокус", "Start Focus")) }
            },
            dismissButton = {
                TextButton(onClick = { showFocusConfirmDialog = false }) { Text(tr("Отмена", "Cancel")) }
            }
        )
    }

    if (showMoreSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            containerColor = tokens.glassSurfaceElevated
        ) {
            val extraRoutes = remember(atmosphere.whatIfEnabled, hasAiApiKey, lang) {
                buildList {
                    if (hasAiApiKey) {
                        add(NavDestination("assistant", tr(lang, "ИИ-помощник", "AI Assistant"), McIcons.Assistant))
                    }
                    add(NavDestination("projects", tr(lang, "Проекты", "Projects"), McIcons.Projects))
                    add(NavDestination("challenges", tr(lang, "Вызовы", "Challenges"), McIcons.Challenges))
                    add(NavDestination("reminders", tr(lang, "Напоминания", "Reminders"), McIcons.Reminders))
                    add(NavDestination("finance", tr(lang, "Финансы", "Finance"), McIcons.Finance))
                    add(NavDestination("profile", tr(lang, "Профиль и настройки", "Profile & Settings"), McIcons.Profile))
                    add(NavDestination("ideas", tr(lang, "Хронология", "My Timeline"), McIcons.Idea))
                    add(NavDestination("knowledge", tr(lang, "База знаний", "Knowledge Base"), McIcons.Knowledge))
                    add(NavDestination("library", tr(lang, "Библиотека и желания", "Library & Wishlist"), McIcons.Library))
                    if (atmosphere.whatIfEnabled) {
                        add(NavDestination("what_if", "What If", McIcons.WhatIf))
                    }
                    add(NavDestination("music", tr(lang, "Музыка", "Music"), McIcons.Music))
                    add(NavDestination("progress", tr(lang, "Прогресс", "Progress"), McIcons.Progress))
                    add(NavDestination("archive", tr(lang, "Архив", "Archive"), McIcons.Archive))
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(tr("Все разделы", "All sections"), style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                }
                items(extraRoutes, key = { it.route }) { dest ->
                    GlassCard(
                        onClick = {
                            showMoreSheet = false
                            navigateTo(dest.route)
                        },
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(dest.icon, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(22.dp))
                            Text(dest.label, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                        }
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    if (showDeXHotkeysDialog) {
        val dexShortcuts = remember(lang) { DeXModeDetector.shortcutsFor(lang) }
        AlertDialog(
            onDismissRequest = { showDeXHotkeysDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.DesktopWindows, contentDescription = null, tint = tokens.accent)
                    Text(tr("Режим DeX · Горячие клавиши", "DeX Mode · Shortcuts"))
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(dexShortcuts, key = { it.keys }) { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textPrimary,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = tokens.accent.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = item.keys,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoTabularFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = tokens.accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDeXHotkeysDialog = false }) { Text(tr("Закрыть", "Close")) }
            }
        )
    }
}
