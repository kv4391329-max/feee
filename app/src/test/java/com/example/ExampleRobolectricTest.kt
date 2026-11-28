package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.ChallengeDayEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.IdeaCategoryEntity
import com.example.data.local.IdeaEntity
import com.example.data.local.KnowledgeNoteEntity
import com.example.data.local.WeightEntryEntity
import com.example.data.repository.CommandCenterRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @Test
    fun appNameMatchesMainCharacter() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Main Character", appName)
    }

    @Test
    fun knowledgeGraphComputesWikilinksAndBacklinks() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = CommandCenterRepository(db)

        val n1 = KnowledgeNoteEntity(id = 1L, title = "Focus", content = "Link to [[Deep Work]] and [[Habits]]")
        val n2 = KnowledgeNoteEntity(id = 2L, title = "Deep Work", content = "Core system")
        val n3 = KnowledgeNoteEntity(id = 3L, title = "Habits", content = "Daily loop referencing [[Focus]]")

        val graph = repo.buildKnowledgeGraph(listOf(n1, n2, n3))
        assertEquals(2, graph.outgoingLinks[1L]?.size)
        assertEquals(1, graph.backlinks[2L]?.size)
        assertEquals("Focus", graph.backlinks[2L]?.first()?.title)
        assertEquals(1, graph.backlinks[1L]?.size)
        db.close()
    }

    @Test
    fun focusStatsAndChallengeStreakCalculateRealData() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = CommandCenterRepository(db)
        val today = LocalDate.now().toEpochDay()

        val sessions = listOf(
            FocusSessionEntity(1L, 1000L, 160000L, 600L, today, "graphite_lavender"),
            FocusSessionEntity(2L, 2000L, 120000L, 300L, today - 1, "aurora")
        )
        val stats = repo.computeFocusStats(sessions)
        assertEquals(600L, stats.todaySeconds)
        assertEquals(900L, stats.totalSeconds)
        assertEquals(2, stats.currentStreakDays)

        val chDays = listOf(
            ChallengeDayEntity(1L, 10L, today, true),
            ChallengeDayEntity(2L, 10L, today - 1, true),
            ChallengeDayEntity(3L, 10L, today - 2, true)
        )
        assertEquals(3, repo.calculateChallengeStreak(chDays, 10L))
        assertTrue(stats.last7DaysMinutes.size == 7)
        db.close()
    }

    @Test
    fun weightEntriesAndIdeaCategoryRenamePersistCorrectly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = CommandCenterRepository(db)

        repo.upsertWeightEntry(WeightEntryEntity(weightKg = 78.4, recordedAtMillis = 1000L, note = "Утро"))
        repo.upsertWeightEntry(WeightEntryEntity(weightKg = 77.9, recordedAtMillis = 2000L, note = "После тренировки"))
        val weights = repo.weightEntries.first()
        assertEquals(2, weights.size)
        assertEquals(77.9, weights.first().weightKg, 0.01)

        val catId = repo.upsertIdeaCategory(IdeaCategoryEntity(name = "Спорт"))
        repo.upsertIdea(IdeaEntity(title = "План бега", body = "10 км", category = "Спорт"))
        val cat = repo.ideaCategories.first().first { it.id == catId }
        repo.renameIdeaCategory(cat, "Марафон")

        val updatedCats = repo.ideaCategories.first()
        val updatedIdeas = repo.ideas.first()
        assertEquals("Марафон", updatedCats.first().name)
        assertEquals("Марафон", updatedIdeas.first().category)

        repo.deleteIdeaCategory(updatedCats.first())
        assertEquals("Без категории", repo.ideas.first().first().category)
        db.close()
    }

    @Test
    fun playlistBackupRestoreAndDeXDetectionWorkCorrectly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = com.example.data.preferences.UserPreferencesRepository(context)
        val repo = CommandCenterRepository(db)
        val backup = com.example.data.backup.BackupManager(context, db, prefs)

        val plId = repo.createPlaylist("Deep Focus Mix")
        repo.addTrackToPlaylist(plId, "content://media/external/audio/media/42")
        prefs.updateFocusSettings(
            com.example.core.model.FocusSettings(
                dailyGoalMinutes = 120,
                stopOnMinimize = false,
                gradientBrightness = 0.45f
            )
        )

        val snapshot = backup.buildFullJsonSnapshot()
        assertEquals(1, snapshot.getJSONArray("playlists").length())
        assertEquals(1, snapshot.getJSONArray("playlistTracks").length())

        db.musicDao().clearAllPlaylistTracks()
        db.musicDao().clearAllPlaylists()
        assertTrue(db.musicDao().getPlaylistsOnce().isEmpty())

        backup.restoreFromJson(snapshot)
        val restoredPlaylists = db.musicDao().getPlaylistsOnce()
        val restoredTracks = db.musicDao().getAllPlaylistTracksOnce()
        assertEquals(1, restoredPlaylists.size)
        assertEquals("Deep Focus Mix", restoredPlaylists.first().name)
        assertEquals(1, restoredTracks.size)
        assertEquals("content://media/external/audio/media/42", restoredTracks.first().trackUri)

        val deskConfig = android.content.res.Configuration(context.resources.configuration).apply {
            uiMode = (uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK.inv()) or
                android.content.res.Configuration.UI_MODE_TYPE_DESK
        }
        assertTrue(com.example.core.system.DeXModeDetector.isDeXConfiguration(deskConfig, null))
        assertEquals(0.15f, com.example.core.model.FocusSettings().gradientBrightness, 0.001f)

        val wideNormalConfig = android.content.res.Configuration(context.resources.configuration).apply {
            screenWidthDp = 400
            uiMode = (uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK.inv()) or
                android.content.res.Configuration.UI_MODE_TYPE_NORMAL
        }
        assertEquals(false, com.example.core.system.DeXModeDetector.isDeXConfiguration(wideNormalConfig, null))

        prefs.updateAtmosphere(
            com.example.core.model.AtmosphereConfig(
                forceDeXMode = true,
                musicGradientSharpness = 0.92f,
                musicAudioReactivity = 1.25f,
                graphSpacePhysicsEnabled = false,
                cardShadowIntensity = 0.85f
            )
        )
        prefs.updateFocusSettings(
            com.example.core.model.FocusSettings(
                dailyGoalMinutes = 120,
                stopOnMinimize = false,
                gradientBrightness = 0.45f,
                focusFlashBoostPercent = 140
            )
        )
        val snapWithDeX = backup.buildFullJsonSnapshot()
        val prefJson = snapWithDeX.getJSONObject("preferences")
        assertTrue(prefJson.getBoolean("atm_force_dex_mode"))
        assertEquals(0.92, prefJson.getDouble("atm_music_gradient_sharpness"), 0.01)
        assertEquals(false, prefJson.getBoolean("atm_graph_space_physics"))
        assertEquals(0.85, prefJson.getDouble("atm_card_shadow_intensity"), 0.01)
        assertEquals(false, com.example.core.model.AtmosphereConfig().amoledBlackEnabled)
        assertEquals(false, com.example.core.model.AtmosphereConfig().graphSpacePhysicsEnabled)
        assertEquals(0.6f, com.example.core.model.AtmosphereConfig().cardShadowIntensity, 0.001f)
        assertEquals("", com.example.core.model.UserProfile().name)
        assertEquals("", com.example.core.model.UserProfile().weightKg)
        assertEquals("", com.example.core.model.UserProfile().heightCm)
        assertEquals(false, com.example.core.model.AtmosphereConfig().whatIfEnabled)
        assertEquals("ru", com.example.core.model.AtmosphereConfig().appLanguage)
        assertEquals(false, prefs.atmosphereFlow.first().whatIfEnabled)
        assertEquals("ru", prefs.atmosphereFlow.first().appLanguage)
        assertEquals(140, prefJson.getInt("focus_flash_boost_percent"))
        assertEquals(50, com.example.core.model.FocusSettings().focusFlashBoostPercent)
        db.close()
    }

    @Test
    fun migration3To4CreatesRemindersAndBackupRestoresReminders() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_3_4.db"
        context.deleteDatabase(dbName)

        val config = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(3) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                override fun onUpgrade(
                    db: androidx.sqlite.db.SupportSQLiteDatabase,
                    oldVersion: Int,
                    newVersion: Int
                ) = Unit
            })
            .build()

        val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(config)
        val rawDb = helper.writableDatabase
        AppDatabase.MIGRATION_3_4.migrate(rawDb)
        AppDatabase.MIGRATION_4_5.migrate(rawDb)
        rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='reminders'").use { c ->
            assertEquals(1, c.count)
        }
        rawDb.query("SELECT notifyEnabled, notifyHour, notifyMinute FROM reminders LIMIT 1").use { c ->
            assertEquals(3, c.columnCount)
        }
        rawDb.close()
        helper.close()
        context.deleteDatabase(dbName)

        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = com.example.data.preferences.UserPreferencesRepository(context)
        val repo = CommandCenterRepository(db)
        val backup = com.example.data.backup.BackupManager(context, db, prefs)

        repo.upsertReminder(
            com.example.data.local.ReminderEntity(
                title = "Сдать отчёт",
                notes = "Финальная проверка",
                dueEpochDay = LocalDate.now().toEpochDay(),
                priority = 2,
                isDone = false,
                notifyEnabled = true,
                notifyHour = 14,
                notifyMinute = 35
            )
        )
        val snapshot = backup.buildFullJsonSnapshot()
        assertEquals(1, snapshot.getJSONArray("reminders").length())
        db.reminderDao().clearAll()
        assertTrue(db.reminderDao().getAllOnce().isEmpty())

        backup.restoreFromJson(snapshot)
        val restored = db.reminderDao().getAllOnce()
        assertEquals(1, restored.size)
        assertEquals("Сдать отчёт", restored.first().title)
        assertEquals(2, restored.first().priority)
        assertEquals(true, restored.first().notifyEnabled)
        assertEquals(14, restored.first().notifyHour)
        assertEquals(35, restored.first().notifyMinute)

        val aiSnapshot = com.example.core.ai.AiContextBuilder.build(
            profile = com.example.core.model.UserProfile(name = "Вова"),
            focusSettings = com.example.core.model.FocusSettings(),
            focusStats = com.example.data.repository.FocusProgressStats(todaySeconds = 1800L),
            projects = emptyList(),
            milestones = emptyList(),
            actions = emptyList(),
            reminders = restored,
            transactions = listOf(
                com.example.data.local.FinanceTransactionEntity(
                    title = "Фриланс",
                    amount = 25000.0,
                    currency = "RUB",
                    isIncome = true,
                    category = "Проекты"
                )
            ),
            challenges = emptyList(),
            challengeDays = emptyList(),
            weightEntries = emptyList(),
            ideas = emptyList(),
            knowledgeNotes = emptyList(),
            books = emptyList(),
            wishlist = emptyList(),
            whatIfScenarios = emptyList()
        )
        assertTrue(aiSnapshot.promptContext.contains("Сдать отчёт"))
        assertTrue(aiSnapshot.promptContext.contains("25000"))
        assertEquals(1, aiSnapshot.pendingRemindersCount)
        assertEquals(30, aiSnapshot.focusMinutesToday)
        db.close()
    }

    @Test
    fun migration2To3PreservesTimelineIdeasAndCreatesWhatIfTables() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_2_3.db"
        context.deleteDatabase(dbName)

        // Create v2 SQLite database directly using SupportSQLiteOpenHelper
        val config = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `ideas` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `title` TEXT NOT NULL,
                            `body` TEXT NOT NULL,
                            `category` TEXT NOT NULL,
                            `imageUri` TEXT,
                            `linkUrl` TEXT NOT NULL,
                            `createdAtMillis` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(
                    db: androidx.sqlite.db.SupportSQLiteDatabase,
                    oldVersion: Int,
                    newVersion: Int
                ) = Unit
            })
            .build()

        val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(config)
        val rawDb = helper.writableDatabase
        val sampleMillis = 20_000L * 86_400_000L + 3600_000L
        rawDb.execSQL(
            "INSERT INTO ideas (id, title, body, category, imageUri, linkUrl, createdAtMillis) VALUES (1, 'Старт', 'Описание', 'Достижения', 'file:///data/user/0/com.example/files/idea_images/p1.jpg', 'https://example.com', ?)",
            arrayOf(sampleMillis)
        )
        AppDatabase.MIGRATION_2_3.migrate(rawDb)

        rawDb.query("SELECT title, eventEpochDay, photoPathsJson, location FROM ideas WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Старт", c.getString(0))
            assertEquals(20_000L, c.getLong(1))
            assertTrue(c.getString(2).contains("p1.jpg"))
            assertEquals("", c.getString(3))
        }
        rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('what_if_scenarios', 'what_if_branches')").use { c ->
            assertEquals(2, c.count)
        }
        rawDb.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun timelinePhotoAndWhatIfBackupRestoreIsLossless() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = com.example.data.preferences.UserPreferencesRepository(context)
        val repo = CommandCenterRepository(db)
        val backup = com.example.data.backup.BackupManager(context, db, prefs)

        // Create a real local photo file in timeline_photos/
        val photoDir = java.io.File(context.filesDir, "timeline_photos").apply { mkdirs() }
        val photoFile = java.io.File(photoDir, "tl_test_photo.jpg")
        val originalBytes = byteArrayOf(10, 20, 30, 40, 50, 60)
        photoFile.writeBytes(originalBytes)

        val relRef = "timeline_photos/tl_test_photo.jpg"
        repo.upsertIdea(
            IdeaEntity(
                title = "Переезд в новый город",
                body = "Первый вечер",
                category = "Переезды",
                imageUri = relRef,
                photoPathsJson = com.example.data.local.LocalMediaStorage.encodePhotoRefs(listOf(relRef)),
                location = "Казань",
                eventEpochDay = 20_100L
            )
        )

        val scId = repo.upsertWhatIfScenario(
            com.example.data.local.WhatIfScenarioEntity(
                title = "Запуск продукта",
                horizonMonths = 6,
                initialMoney = 100_000.0,
                baselineMonthlyMoneyDelta = 20_000.0,
                freeTimeHoursPerWeek = 25.0,
                baselineEnergyPercent = 75
            )
        )
        repo.upsertWhatIfBranch(
            com.example.data.local.WhatIfBranchEntity(
                scenarioId = scId,
                title = "Покупка техники",
                startMonth = 1,
                durationMonths = 2,
                oneTimeMoneyDelta = -50_000.0,
                monthlyMoneyDelta = 15_000.0
            )
        )

        val snapshot = backup.buildFullJsonSnapshot(includePhotoBase64 = true)
        assertTrue(snapshot.has("mediaFiles"))

        // Wipe local photo and DB tables completely
        photoFile.delete()
        assertEquals(false, photoFile.exists())
        db.ideaDao().clearAll()
        db.whatIfDao().clearAllScenarios()

        backup.restoreFromJson(snapshot)

        assertTrue(photoFile.exists())
        assertTrue(photoFile.readBytes().contentEquals(originalBytes))
        val restoredIdea = db.ideaDao().getAllOnce().first()
        assertEquals("Переезд в новый город", restoredIdea.title)
        assertEquals("Казань", restoredIdea.location)
        assertEquals(20_100L, restoredIdea.eventEpochDay)
        val restoredScenarios = db.whatIfDao().getScenariosOnce()
        val restoredBranches = db.whatIfDao().getBranchesOnce()
        assertEquals(1, restoredScenarios.size)
        assertEquals("Запуск продукта", restoredScenarios.first().title)
        assertEquals(1, restoredBranches.size)
        photoFile.delete()
        db.close()
    }

    @Test
    fun whatIfSimulatorComputesTrajectoryWarningsAndDependencies() {
        val scenario = com.example.data.local.WhatIfScenarioEntity(
            id = 1L,
            title = "Тест пути",
            horizonMonths = 6,
            initialMoney = 50_000.0,
            baselineMonthlyMoneyDelta = 10_000.0,
            freeTimeHoursPerWeek = 20.0,
            baselineEnergyPercent = 65
        )
        val branchA = com.example.data.local.WhatIfBranchEntity(
            id = 10L,
            scenarioId = 1L,
            title = "Курс обучения",
            isEnabled = true,
            startMonth = 1,
            durationMonths = 2,
            oneTimeMoneyDelta = -70_000.0,
            monthlyMoneyDelta = 0.0,
            weeklyTimeHoursDelta = -22.0,
            energyDeltaPercent = -50
        )
        val branchBBlocked = com.example.data.local.WhatIfBranchEntity(
            id = 11L,
            scenarioId = 1L,
            title = "Премиум проект",
            isEnabled = true,
            startMonth = 3,
            durationMonths = 3,
            oneTimeMoneyDelta = 0.0,
            monthlyMoneyDelta = 50_000.0,
            dependsOnBranchId = 10L,
            requiredMinMoney = 500_000.0
        )

        val result = com.example.feature.whatif.WhatIfSimulatorEngine.simulate(
            scenario = scenario,
            branches = listOf(branchA, branchBBlocked)
        )

        // Baseline final: 50_000 + 6 * 10_000 = 110_000
        assertEquals(110_000.0, result.baselineFinalMoney, 0.01)
        // Scenario final: 50_000 - 70_000 (oneTime branchA) + 6 * 10_000 = 40_000 (branchB blocked by minMoney 500k)
        assertEquals(40_000.0, result.finalMoney, 0.01)
        assertTrue(result.branchStatuses[11L]?.isBlocked == true)
        assertTrue(result.warnings.any { it.type == com.example.feature.whatif.WhatIfRiskType.CASH_DEFICIT })
        assertTrue(result.warnings.any { it.type == com.example.feature.whatif.WhatIfRiskType.TIME_OVERLOAD })
        assertTrue(result.warnings.any { it.type == com.example.feature.whatif.WhatIfRiskType.ENERGY_BURNOUT })
        assertTrue(result.warnings.any { it.type == com.example.feature.whatif.WhatIfRiskType.BLOCKED_BRANCH })

        val scenarioB = scenario.copy(id = 2L, initialMoney = 120_000.0)
        val cmp = com.example.feature.whatif.WhatIfSimulatorEngine.compareScenarios(
            scenario, emptyList(),
            scenarioB, emptyList()
        )
        assertEquals(70_000.0, cmp.finalMoneyDiffBMinusA, 0.01)
    }

    @Test
    fun roomOpenValidatesMigrationsFromV1V2V3AndV4ToV5() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        fun createLegacyDb(dbName: String, version: Int, onCreateSql: (androidx.sqlite.db.SupportSQLiteDatabase) -> Unit) {
            context.deleteDatabase(dbName)
            val cfg = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(version) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = onCreateSql(db)
                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
            val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(cfg)
            helper.writableDatabase.close()
            helper.close()
        }

        fun execV1Tables(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `focus_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `startTimeMillis` INTEGER NOT NULL, `endTimeMillis` INTEGER NOT NULL, `durationSeconds` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL, `presetId` TEXT NOT NULL, `note` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `projects` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `category` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, `targetEpochDay` INTEGER, `budgetNeeded` REAL NOT NULL, `budgetInvested` REAL NOT NULL, `currency` TEXT NOT NULL, `isArchived` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `project_milestones` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `projectId` INTEGER NOT NULL, `title` TEXT NOT NULL, `isDone` INTEGER NOT NULL, `orderIndex` INTEGER NOT NULL, FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_milestones_projectId` ON `project_milestones` (`projectId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `project_actions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `projectId` INTEGER NOT NULL, `title` TEXT NOT NULL, `dueEpochDay` INTEGER, `isDone` INTEGER NOT NULL, FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_actions_projectId` ON `project_actions` (`projectId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `project_notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `projectId` INTEGER NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `materialLink` TEXT NOT NULL, `updatedAtMillis` INTEGER NOT NULL, FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_notes_projectId` ON `project_notes` (`projectId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `project_expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `projectId` INTEGER NOT NULL, `title` TEXT NOT NULL, `amount` REAL NOT NULL, `category` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_expenses_projectId` ON `project_expenses` (`projectId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `ideas` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, `category` TEXT NOT NULL, `imageUri` TEXT, `linkUrl` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `knowledge_notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `sources` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, `updatedAtMillis` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `books` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `author` TEXT NOT NULL, `rating` INTEGER NOT NULL, `finishedEpochDay` INTEGER NOT NULL, `notes` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `wishlist_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `type` TEXT NOT NULL, `notes` TEXT NOT NULL, `isFulfilled` INTEGER NOT NULL, `fulfilledAtMillis` INTEGER, `createdAtMillis` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `challenges` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `totalDays` INTEGER NOT NULL, `dailyTarget` TEXT NOT NULL, `reminderEnabled` INTEGER NOT NULL, `reminderHour` INTEGER NOT NULL, `reminderMinute` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `challenge_days` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `challengeId` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL, `isCompleted` INTEGER NOT NULL, `note` TEXT NOT NULL, FOREIGN KEY(`challengeId`) REFERENCES `challenges`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_challenge_days_challengeId_epochDay` ON `challenge_days` (`challengeId`, `epochDay`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `habits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `category` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `habit_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `habitId` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL, `isCompleted` INTEGER NOT NULL, FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_habit_logs_habitId_epochDay` ON `habit_logs` (`habitId`, `epochDay`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `finance_transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `amount` REAL NOT NULL, `currency` TEXT NOT NULL, `isIncome` INTEGER NOT NULL, `category` TEXT NOT NULL, `note` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `assets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `estimatedValue` REAL NOT NULL, `currency` TEXT NOT NULL, `note` TEXT NOT NULL, `updatedAtMillis` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `work_info` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `workplace` TEXT NOT NULL, `roleFormat` TEXT NOT NULL, `scheduleText` TEXT NOT NULL, `note` TEXT NOT NULL, `updatedAtMillis` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `video_telegram_drafts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `recordedAtMillis` INTEGER NOT NULL, `notes` TEXT NOT NULL, `isSent` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `audio_tracks` (`uri` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `artCachePath` TEXT, `addedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`uri`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `playlist_tracks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `playlistId` INTEGER NOT NULL, `trackUri` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL, FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_tracks_playlistId` ON `playlist_tracks` (`playlistId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_tracks_trackUri` ON `playlist_tracks` (`trackUri`)")
        }

        // 1 -> 6
        val db1Name = "room_full_mig_1_6.db"
        createLegacyDb(db1Name, 1) { db ->
            execV1Tables(db)
            db.execSQL("INSERT INTO ideas (id, title, body, category, imageUri, linkUrl, createdAtMillis) VALUES (1, 'v1', 'body', 'Cat', NULL, '', 1728000000000)")
        }
        val migrated1To6 = Room.databaseBuilder(context, AppDatabase::class.java, db1Name)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()
        assertEquals(1, migrated1To6.ideaDao().getAllOnce().size)
        assertTrue(migrated1To6.reminderDao().getAllOnce().isEmpty())
        assertTrue(migrated1To6.healthDao().getWeightEntriesOnce().isEmpty())
        assertTrue(migrated1To6.healthDao().getBadHabitsOnce().isEmpty())
        migrated1To6.close()
        context.deleteDatabase(db1Name)

        // 2 -> 6
        val db2Name = "room_full_mig_2_6.db"
        createLegacyDb(db2Name, 2) { db ->
            execV1Tables(db)
            AppDatabase.MIGRATION_1_2.migrate(db)
            db.execSQL("INSERT INTO ideas (id, title, body, category, imageUri, linkUrl, createdAtMillis) VALUES (2, 'v2', 'body', 'Cat', 'p.jpg', '', 1728000000000)")
        }
        val migrated2To6 = Room.databaseBuilder(context, AppDatabase::class.java, db2Name)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()
        assertEquals(1, migrated2To6.ideaDao().getAllOnce().size)
        assertTrue(migrated2To6.whatIfDao().getScenariosOnce().isEmpty())
        assertTrue(migrated2To6.reminderDao().getAllOnce().isEmpty())
        migrated2To6.close()
        context.deleteDatabase(db2Name)

        // 3 -> 6
        val db3Name = "room_full_mig_3_6.db"
        createLegacyDb(db3Name, 3) { db ->
            execV1Tables(db)
            AppDatabase.MIGRATION_1_2.migrate(db)
            AppDatabase.MIGRATION_2_3.migrate(db)
        }
        val migrated3To6 = Room.databaseBuilder(context, AppDatabase::class.java, db3Name)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()
        assertTrue(migrated3To6.reminderDao().getAllOnce().isEmpty())
        migrated3To6.close()
        context.deleteDatabase(db3Name)

        // 4 -> 6
        val db4Name = "room_full_mig_4_6.db"
        createLegacyDb(db4Name, 4) { db ->
            execV1Tables(db)
            AppDatabase.MIGRATION_1_2.migrate(db)
            AppDatabase.MIGRATION_2_3.migrate(db)
            AppDatabase.MIGRATION_3_4.migrate(db)
        }
        val migrated4To6 = Room.databaseBuilder(context, AppDatabase::class.java, db4Name)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()
        migrated4To6.reminderDao().upsert(
            com.example.data.local.ReminderEntity(
                title = "v5 reminder",
                notifyEnabled = true,
                notifyHour = 18,
                notifyMinute = 45
            )
        )
        val r5 = migrated4To6.reminderDao().getAllOnce().first()
        assertEquals(true, r5.notifyEnabled)
        assertEquals(18, r5.notifyHour)
        assertEquals(45, r5.notifyMinute)

        val todayEpoch = LocalDate.now().toEpochDay()
        val badHabitId = migrated4To6.healthDao().upsertBadHabit(
            com.example.data.local.BadHabitEntity(title = "Сахар", quitEpochDay = todayEpoch)
        )
        migrated4To6.healthDao().upsertBadHabitLog(
            com.example.data.local.BadHabitLogEntity(habitId = badHabitId, epochDay = todayEpoch, relapsed = false)
        )
        migrated4To6.healthDao().upsertDailyActivity(
            com.example.data.local.DailyActivityEntity(epochDay = todayEpoch, activityType = "Бег", durationMinutes = 45, steps = 8200, intensity = 4)
        )
        migrated4To6.healthDao().upsertDailySleep(
            com.example.data.local.DailySleepEntity(epochDay = todayEpoch, sleepHours = 7.5, qualityRating = 4)
        )
        assertEquals(1, migrated4To6.healthDao().getBadHabitsOnce().size)
        assertEquals(1, migrated4To6.healthDao().getBadHabitLogsOnce().size)
        assertEquals(45, migrated4To6.healthDao().getDailyActivitiesOnce().first().durationMinutes)
        assertEquals(7.5, migrated4To6.healthDao().getDailySleepsOnce().first().sleepHours, 0.01)
        migrated4To6.close()
        context.deleteDatabase(db4Name)
        Unit
    }

    @Test
    fun mainActivityLaunchesWithoutCrashing() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        android.provider.Settings.Global.putFloat(
            app.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            0f
        )
        val serviceController = org.robolectric.Robolectric.buildService(
            com.example.data.music.MusicPlaybackService::class.java
        ).create()
        val binder = serviceController.get().onBind(
            android.content.Intent("androidx.media3.session.MediaSessionService")
        )
        org.robolectric.Shadows.shadowOf(app).setComponentNameAndServiceForBindService(
            android.content.ComponentName(app, com.example.data.music.MusicPlaybackService::class.java),
            binder
        )
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertTrue(!activity.isFinishing)
        controller.pause().stop().destroy()
        serviceController.destroy()
    }

    @Test
    fun configureAppCheckHandlesLaunchSafely() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.core.ai.configureAppCheck(context, null)
    }

    @Test
    fun telegramFormattingMediaStorageAndApkUrlResolverWorkCorrectly() {
        assertEquals(
            "@my_channel",
            com.example.core.network.TelegramBotClient.resolveChatId("https://t.me/my_channel/", "")
        )
        assertEquals(
            "-100987654321",
            com.example.core.network.TelegramBotClient.resolveChatId("-100987654321", "@fallback")
        )
        assertEquals(
            "@fallback",
            com.example.core.network.TelegramBotClient.resolveChatId("", "t.me/fallback")
        )
        assertEquals(
            "@my_chan",
            com.example.core.network.TelegramBotClient.resolveChatId("https://t.me/s/my_chan?single", "")
        )
        assertEquals(
            "-1001234567",
            com.example.core.network.TelegramBotClient.resolveChatId("https://t.me/c/1234567/8", "")
        )
        val post = com.example.core.network.TelegramBotClient.formatChannelPostText(
            dateText = "27 нояб. 2026",
            location = "Москва",
            description = "Тестовая заметка"
        )
        assertTrue(post.contains("27 нояб. 2026 · Москва"))
        assertTrue(post.contains("Тестовая заметка"))

        assertTrue(com.example.data.local.LocalMediaStorage.isVideoRef("timeline_photos/vid_123.mp4"))
        assertEquals(false, com.example.data.local.LocalMediaStorage.isVideoRef("timeline_photos/tl_123.jpg"))
        assertEquals(
            "timeline_photos/a.mp4",
            com.example.data.local.LocalMediaStorage.sanitizeBackupRelativePath("timeline_photos/a.mp4")
        )
        assertEquals(
            null,
            com.example.data.local.LocalMediaStorage.sanitizeBackupRelativePath("../secret.txt")
        )

        assertEquals(
            "https://github.com/user/main/releases/latest/download/MainCharacter-latest.apk",
            com.example.feature.profile.resolveDirectApkOrReleaseUrl("https://github.com/user/main.git")
        )
        assertEquals(
            "https://github.com/user/main/releases/latest/download/MainCharacter-latest.apk",
            com.example.feature.profile.resolveDirectApkOrReleaseUrl("https://github.com/user/main/releases")
        )
    }

    @Test
    fun mergeKnowledgeNotesAppendsSmallerTextOnNewLineAndUpdatesWikilinks() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = CommandCenterRepository(db)

        val longId = repo.upsertKnowledgeNote(
            KnowledgeNoteEntity(
                title = "Архитектура систем",
                content = "Большая базовая заметка с подробным описанием принципов проектирования.",
                sources = "Book A"
            )
        )
        val shortId = repo.upsertKnowledgeNote(
            KnowledgeNoteEntity(
                title = "Паттерны",
                content = "Краткий конспект",
                sources = "Book B"
            )
        )
        val refId = repo.upsertKnowledgeNote(
            KnowledgeNoteEntity(
                title = "Связанная заметка",
                content = "Смотри также [[Паттерны]] для деталей."
            )
        )

        val merged = repo.mergeKnowledgeNotes(shortId, longId)
        assertTrue(merged != null)
        assertEquals(longId, merged?.id)
        assertEquals(
            "Большая базовая заметка с подробным описанием принципов проектирования.\nКраткий конспект",
            merged?.content
        )
        assertTrue(merged?.sources?.contains("Book A") == true)
        assertTrue(merged?.sources?.contains("Book B") == true)

        val allNotes = db.knowledgeDao().getAllOnce()
        assertEquals(2, allNotes.size)
        assertEquals(null, allNotes.find { it.id == shortId })
        val updatedRef = allNotes.find { it.id == refId }
        assertTrue(updatedRef?.content?.contains("[[Архитектура систем]]") == true)
        db.close()
    }

    @Test
    fun mediaKindDetectionTelegramDemotionAndDndPreferencesBackupWork() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        assertEquals(
            com.example.data.local.MediaKind.AUDIO,
            com.example.data.local.LocalMediaStorage.detectRefMediaKind("timeline_media/tl_aud_1.mp3")
        )
        assertEquals(
            com.example.data.local.MediaKind.DOCUMENT,
            com.example.data.local.LocalMediaStorage.detectRefMediaKind("timeline_media/tl_doc_report.pdf")
        )
        assertEquals(
            com.example.data.local.MediaKind.VIDEO,
            com.example.data.local.LocalMediaStorage.detectRefMediaKind("timeline_photos/vid_clip.mp4")
        )
        assertEquals(
            com.example.data.local.MediaKind.IMAGE,
            com.example.data.local.LocalMediaStorage.detectRefMediaKind("timeline_photos/tl_pic.jpg")
        )

        val fakeAudioFile = java.io.File(context.cacheDir, "fake_photo_not_image.mp3").apply {
            writeBytes(byteArrayOf(0x49, 0x44, 0x33, 0x03))
        }
        val audioType = com.example.core.network.TelegramBotClient.resolveEffectiveMediaType(
            com.example.core.network.TelegramMediaUpload(
                file = fakeAudioFile,
                mediaType = com.example.core.network.TelegramMediaType.PHOTO
            )
        )
        assertEquals(com.example.core.network.TelegramMediaType.AUDIO, audioType)
        fakeAudioFile.delete()

        val docTaggedAsPhoto = java.io.File(context.cacheDir, "fake_doc_tagged_as_photo.pdf").apply {
            writeBytes(byteArrayOf(0x25, 0x50, 0x44, 0x46))
        }
        val demotedDocType = com.example.core.network.TelegramBotClient.resolveEffectiveMediaType(
            com.example.core.network.TelegramMediaUpload(
                file = docTaggedAsPhoto,
                mediaType = com.example.core.network.TelegramMediaType.PHOTO
            )
        )
        assertEquals(com.example.core.network.TelegramMediaType.DOCUMENT, demotedDocType)
        docTaggedAsPhoto.delete()

        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = com.example.data.preferences.UserPreferencesRepository(context)
        val backup = com.example.data.backup.BackupManager(context, db, prefs)

        prefs.updateFocusSettings(
            com.example.core.model.FocusSettings(
                dailyGoalMinutes = 90,
                doNotDisturbInFocus = true
            )
        )
        prefs.updateNotifications(
            com.example.core.model.NotificationSettings(
                enabled = true,
                reminderHour = 8,
                reminderMinute = 15,
                quietHoursEnabled = true,
                quietStartHour = 22,
                quietStartMinute = 30,
                quietEndHour = 7,
                quietEndMinute = 45,
                vibrateEnabled = false,
                highPriorityEnabled = false,
                taskRemindersEnabled = false
            )
        )

        val snap = backup.buildFullJsonSnapshot(includePhotoBase64 = false)
        prefs.updateFocusSettings(com.example.core.model.FocusSettings(doNotDisturbInFocus = false))
        prefs.updateNotifications(com.example.core.model.NotificationSettings())
        backup.restoreFromJson(snap)

        val restoredFocus = prefs.focusSettingsFlow.first()
        val restoredNotif = prefs.notificationSettingsFlow.first()
        assertEquals(true, restoredFocus.doNotDisturbInFocus)
        assertEquals(true, restoredNotif.quietHoursEnabled)
        assertEquals(22, restoredNotif.quietStartHour)
        assertEquals(30, restoredNotif.quietStartMinute)
        assertEquals(7, restoredNotif.quietEndHour)
        assertEquals(45, restoredNotif.quietEndMinute)
        assertEquals(false, restoredNotif.vibrateEnabled)
        assertEquals(false, restoredNotif.highPriorityEnabled)
        assertEquals(false, restoredNotif.taskRemindersEnabled)
        db.close()
    }
}
