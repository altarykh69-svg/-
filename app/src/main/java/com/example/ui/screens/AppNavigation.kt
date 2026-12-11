package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.FeedbackHelper
import com.example.core.NetworkMonitor
import com.example.data.curriculum.CurriculumCatalog
import com.example.data.curriculum.LanguagesAndTasksData
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesManager
import com.example.data.model.Lesson
import com.example.data.model.UserProfile
import com.example.data.remote.FirestoreRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.LanguageSelectorSheet
import com.example.ui.components.TopGamificationBar
import com.example.ui.viewmodel.AiViewModel
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

enum class MainTab(val labelAr: String) {
    HOME("الرئيسية"),
    LEARN("التعلم"),
    PRACTICE("الممارسة"),
    LEADERBOARD("الترتيب"),
    PROFILE("الملف"),
}

sealed interface SubRoute {
    data object None : SubRoute
    data class LessonPlayer(val lesson: Lesson) : SubRoute
    data object PlacementTest : SubRoute
    data object AiTutor : SubRoute
    data object VoiceChat : SubRoute
    data object Roleplay : SubRoute
    data object Vocabulary : SubRoute
    data object Grammar : SubRoute
    data object Listening : SubRoute
    data object SpeakingCoach : SubRoute
    data object Stories : SubRoute
    data object Games : SubRoute
    data object SkillTest : SubRoute
    data object AdminDashboard : SubRoute
}

@Composable
fun AiLanguageLearningApp() {
    val context = LocalContext.current
    val feedbackHelper = remember { FeedbackHelper(context) }
    DisposableEffect(Unit) {
        onDispose { feedbackHelper.release() }
    }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    var guestLocalMode by remember { mutableStateOf(false) }

    val user = currentUser
    if (user == null) {
        if (guestLocalMode) {
            GuestStudyScreen(
                feedbackHelper = feedbackHelper,
                onRequestSignIn = { guestLocalMode = false },
            )
        } else {
            AuthScreen(
                onAuthSuccess = { guestLocalMode = false },
                onContinueGuestLocal = { guestLocalMode = true },
            )
        }
        return
    }

    val uid = user.uid
    key(uid) {
        val appContext = context.applicationContext
        val mainVm: MainViewModel = viewModel(
            key = "main_$uid",
            factory = viewModelFactory {
                initializer {
                    MainViewModel(
                        currentUserId = uid,
                        firestoreRepo = FirestoreRepository(appContext),
                        offlineDao = AppDatabase.getInstance(appContext).offlineDao(),
                        prefsManager = PreferencesManager(appContext),
                        networkMonitor = NetworkMonitor(appContext),
                        appContext = appContext,
                    )
                }
            },
        )
        val aiVm: AiViewModel = viewModel(key = "ai_$uid")

        AuthenticatedShell(
            uid = uid,
            mainVm = mainVm,
            aiVm = aiVm,
            feedbackHelper = feedbackHelper,
        )
    }
}

@Composable
private fun AuthenticatedShell(
    uid: String,
    mainVm: MainViewModel,
    aiVm: AiViewModel,
    feedbackHelper: FeedbackHelper,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val statusBanner by mainVm.statusBanner.collectAsStateWithLifecycle()
    val isOnline by mainVm.isOnline.collectAsStateWithLifecycle()
    val preferences by mainVm.preferences.collectAsStateWithLifecycle()
    val profileState by mainVm.profileState.collectAsStateWithLifecycle()
    val lessonProgressState by mainVm.lessonProgressState.collectAsStateWithLifecycle()
    val vocabState by mainVm.vocabularyState.collectAsStateWithLifecycle()
    val dailyTasksState by mainVm.dailyTasksState.collectAsStateWithLifecycle()
    val activityLogsState by mainVm.activityLogsState.collectAsStateWithLifecycle()
    val conversationsState by mainVm.conversationsState.collectAsStateWithLifecycle()
    val friendsState by mainVm.friendsState.collectAsStateWithLifecycle()
    val achievementsState by mainVm.achievementsState.collectAsStateWithLifecycle()
    val notificationsState by mainVm.notificationsState.collectAsStateWithLifecycle()
    val leaderboardState by mainVm.leaderboardState.collectAsStateWithLifecycle()
    val customContentState by mainVm.customContentState.collectAsStateWithLifecycle()
    val reportsState by mainVm.reportsState.collectAsStateWithLifecycle()
    val downloadedUnits by mainVm.downloadedUnits.collectAsStateWithLifecycle()
    val offlinePending by mainVm.offlineProgress.collectAsStateWithLifecycle()

    LaunchedEffect(preferences.soundEffectsEnabled) {
        feedbackHelper.soundEffectsEnabled = preferences.soundEffectsEnabled
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            mainVm.clearBanner()
        }
    }

    val profile: UserProfile = (profileState as? DataUiState.Success)?.data ?: UserProfile(
        id = uid,
        userId = uid,
        displayName = Firebase.auth.currentUser?.displayName ?: "متعلم",
        photoUrl = Firebase.auth.currentUser?.photoUrl?.toString(),
    )
    val lessonProgress = (lessonProgressState as? DataUiState.Success)?.data.orEmpty()
    val vocabulary = (vocabState as? DataUiState.Success)?.data.orEmpty()
    val dailyTasks = (dailyTasksState as? DataUiState.Success)?.data.orEmpty()
    val activityLogs = (activityLogsState as? DataUiState.Success)?.data.orEmpty()
    val savedConversations = (conversationsState as? DataUiState.Success)?.data.orEmpty()
    val friends = (friendsState as? DataUiState.Success)?.data.orEmpty()
    val achievements = (achievementsState as? DataUiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? DataUiState.Success)?.data.orEmpty()
    val leaderboard = (leaderboardState as? DataUiState.Success)?.data.orEmpty()
    val customContent = (customContentState as? DataUiState.Success)?.data.orEmpty()
    val reports = (reportsState as? DataUiState.Success)?.data.orEmpty()

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var subRoute by remember { mutableStateOf<SubRoute>(SubRoute.None) }
    var showLanguagePicker by remember { mutableStateOf(false) }

    val activeLang = LanguagesAndTasksData.languageByCode(profile.activeTargetLanguageCode)

    // Render full-screen sub-routes above bottom bar
    when (val route = subRoute) {
        is SubRoute.LessonPlayer -> {
            LessonPlayerScreen(
                lesson = route.lesson,
                currentHearts = profile.hearts,
                feedbackHelper = feedbackHelper,
                onLoseHeart = { mainVm.loseHeart() },
                onRestoreHeartsFree = {
                    feedbackHelper.playReward()
                    mainVm.restoreHeartsFree("استعادة أثناء الدرس")
                },
                onLessonFinished = { score, mistakes ->
                    mainVm.completeLesson(route.lesson, score, mistakes)
                    subRoute = SubRoute.None
                },
                onReportIssue = { id, reason -> mainVm.submitContentReport(id, reason) },
                onExit = { subRoute = SubRoute.None },
            )
            return
        }

        SubRoute.PlacementTest -> {
            PlacementTestScreen(
                languageCode = profile.activeTargetLanguageCode,
                feedbackHelper = feedbackHelper,
                onCompleted = { level, pct ->
                    mainVm.applyPlacementTestResult(level, pct)
                    subRoute = SubRoute.None
                },
                onExit = { subRoute = SubRoute.None },
            )
            return
        }

        SubRoute.AiTutor -> {
            AiSmartTutorScreen(
                profile = profile,
                activityLogs = activityLogs,
                aiViewModel = aiVm,
                feedbackHelper = feedbackHelper,
                onQuizCompleted = { score, xp ->
                    mainVm.recordPracticeActivity(
                        type = "quiz",
                        title = "تمرين الذكاء الاصطناعي المخصص",
                        detail = "درجة التمرين: $score%",
                        score = score,
                        xpEarned = xp,
                    )
                },
                onBack = { subRoute = SubRoute.None },
            )
            return
        }

        SubRoute.VoiceChat -> {
            VoiceConversationScreen(
                profile = profile,
                savedSessions = savedConversations,
                aiViewModel = aiVm,
                feedbackHelper = feedbackHelper,
                onSaveSession = { mainVm.saveConversationSession(it) },
                onRecordVoiceXp = { fluency ->
                    mainVm.recordPracticeActivity(
                        type = "speaking",
                        title = "محادثة صوتية بالذكاء الاصطناعي",
                        detail = "تقييم الطلاقة: $fluency%",
                        score = fluency,
                        xpEarned = 20,
                        taskIdToIncrement = "task_voice_chat",
                    )
                },
                onBack = { subRoute = SubRoute.None },
            )
            return
        }

        SubRoute.Roleplay -> {
            RoleplayScenariosScreen(
                profile = profile,
                aiViewModel = aiVm,
                feedbackHelper = feedbackHelper,
                onRoleplayCompleted = { scenarioTitle, overallScore, xpReward ->
                    mainVm.recordPracticeActivity(
                        type = "speaking",
                        title = "محاكاة: $scenarioTitle",
                        detail = "تقييم الأداء: $overallScore%",
                        score = overallScore,
                        xpEarned = xpReward,
                        taskIdToIncrement = "task_voice_chat",
                    )
                },
                onSavePhraseToVocabulary = { term, translationAr, topic ->
                    mainVm.addCustomVocabulary(term, translationAr, "", topic)
                },
                onBack = {
                    aiVm.exitRoleplay()
                    subRoute = SubRoute.None
                },
            )
            return
        }

        SubRoute.Vocabulary -> {
            VocabularyScreen(
                profile = profile,
                vocabulary = vocabulary,
                currentEpochDay = mainVm.currentEpochDay(),
                feedbackHelper = feedbackHelper,
                onToggleFavorite = { mainVm.addOrToggleFavoriteVocab(it) },
                onAddWord = { t, tr, ex, top -> mainVm.addCustomVocabulary(t, tr, ex, top) },
                onReviewSrs = { w, ok -> mainVm.reviewVocabularySrs(w, ok) },
                onBack = { subRoute = SubRoute.None },
            )
            return
        }

        SubRoute.Grammar -> {
            GrammarLabScreen(
                languageCode = profile.activeTargetLanguageCode,
                feedbackHelper = feedbackHelper,
                onCompletedLesson = { title ->
                    mainVm.recordPracticeActivity("grammar", "إتقان قاعدة: $title", "مختبر القواعد", 100, 20)
                },
                onBack = { subRoute = SubRoute.None },
            )
            return
        }

        SubRoute.Listening -> {
            ListeningStudioScreen(
                languageCode = profile.activeTargetLanguageCode,
                feedbackHelper = feedbackHelper,
                onCompletedTrack = { title ->
                    mainVm.recordPracticeActivity("listening", "تدريب استماع: $title", "استوديو الاستماع", 100, 20, "task_listening")
                },
                onBack = { subRoute = SubRoute.None },
            )
            return
        }

        SubRoute.SpeakingCoach -> {
            SpeakingCoachScreen(
                languageCode = profile.activeTargetLanguageCode,
                aiViewModel = aiVm,
                feedbackHelper = feedbackHelper,
                onScoreSaved = { phrase, score ->
                    mainVm.recordPracticeActivity("speaking", "تدريب النطق", "$phrase ($score%)", score, 15)
                },
                onBack = { subRoute = SubRoute.None },
            )
            return
        }

        SubRoute.Stories -> {
            StoriesLibraryScreen(
                languageCode = profile.activeTargetLanguageCode,
                feedbackHelper = feedbackHelper,
                onCompletedStory = { title ->
                    mainVm.recordPracticeActivity("story", "قصة: $title", "مكتبة القصص", 100, 25, "task_story")
                },
                onBack = { subRoute = SubRoute.None },
            )
            return
        }

        SubRoute.Games -> {
            GamesScreen(
                languageCode = profile.activeTargetLanguageCode,
                feedbackHelper = feedbackHelper,
                onGameWon = { game, score ->
                    mainVm.recordPracticeActivity("game", game.titleAr, "فوز في اللعبة بدرجة $score%", score, game.xpReward)
                },
                onBack = { subRoute = SubRoute.None },
            )
            return
        }

        SubRoute.SkillTest -> {
            ComprehensiveSkillTestScreen(
                profile = profile,
                feedbackHelper = feedbackHelper,
                onCompleted = { pct, level ->
                    if (pct >= 60) {
                        mainVm.recordPracticeActivity(
                            type = "certificate",
                            title = "شهادة إتمام ${level.code} — ${activeLang.nameAr}",
                            detail = "شهادة إتمام داخل التطبيق بدرجة $pct% (غير معتمدة خارجيًا)",
                            score = pct,
                            xpEarned = 50,
                        )
                    } else {
                        mainVm.recordPracticeActivity("test", "اختبار الكفاءة", "النتيجة: $pct%", pct, 20)
                    }
                },
                onBack = { subRoute = SubRoute.None },
            )
            return
        }

        SubRoute.AdminDashboard -> {
            AdminDashboardScreen(
                isAdmin = mainVm.isCurrentUserAdmin,
                customContent = customContent,
                reports = reports,
                leaderboardCount = leaderboard.size,
                onPublishContent = { type, lang, title, body, tr, lvl ->
                    mainVm.publishAdminContent(type, lang, title, body, tr, lvl)
                },
                onResolveReport = { mainVm.resolveAdminReport(it) },
                onSendNotification = { t, b -> mainVm.sendAdminNotification(t, b) },
                onBack = { subRoute = SubRoute.None },
            )
            return
        }

        SubRoute.None -> Unit
    }

    val navItems = listOf(
        Triple(MainTab.HOME, Icons.Filled.Home, Icons.Outlined.Home),
        Triple(MainTab.LEARN, Icons.Filled.School, Icons.Outlined.School),
        Triple(MainTab.PRACTICE, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
        Triple(MainTab.LEADERBOARD, Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents),
        Triple(MainTab.PROFILE, Icons.Filled.Person, Icons.Outlined.Person),
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        navItems.forEach { (tab, filledIcon, outlinedIcon) ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = { Icon(if (selected) filledIcon else outlinedIcon, contentDescription = tab.labelAr) },
                                label = { Text(tab.labelAr) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail {
                        navItems.forEach { (tab, filledIcon, outlinedIcon) ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = { Icon(if (selected) filledIcon else outlinedIcon, contentDescription = tab.labelAr) },
                                label = { Text(tab.labelAr) },
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    TopGamificationBar(
                        profile = profile,
                        isOnline = isOnline && !preferences.offlineModeOnly,
                        unreadNotifications = notifications.count { !it.read },
                        onLanguageClick = { showLanguagePicker = true },
                        onNotificationsClick = { currentTab = MainTab.PROFILE },
                        onHeartsClick = {
                            feedbackHelper.playReward()
                            mainVm.restoreHeartsFree("استعادة من الشريط العلوي")
                        },
                    )

                    if (profileState is DataUiState.Loading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        when (currentTab) {
                            MainTab.HOME -> HomeScreen(
                                profile = profile,
                                lessonProgress = lessonProgress,
                                vocabulary = vocabulary,
                                dailyTasks = dailyTasks,
                                achievements = achievements,
                                todayKey = mainVm.todayKey(),
                                onContinueLesson = { subRoute = SubRoute.LessonPlayer(it) },
                                onOpenPlacementTest = { subRoute = SubRoute.PlacementTest },
                                onOpenLearnMap = { currentTab = MainTab.LEARN },
                                onOpenAiTutor = { subRoute = SubRoute.AiTutor },
                                onOpenVoicePractice = { subRoute = SubRoute.VoiceChat },
                                onOpenRoleplay = { subRoute = SubRoute.Roleplay },
                                onOpenVocabulary = { subRoute = SubRoute.Vocabulary },
                                onRestoreHearts = {
                                    feedbackHelper.playReward()
                                    mainVm.restoreHeartsFree("مراجعة مجانية")
                                },
                                onClaimTask = { id, dk, xp ->
                                    feedbackHelper.playReward()
                                    mainVm.claimDailyTaskReward(id, dk, xp)
                                },
                                onMascotSpeak = { greeting -> feedbackHelper.speak(greeting, activeLang.ttsLocaleTag) },
                            )

                            MainTab.LEARN -> LearnScreen(
                                profile = profile,
                                lessonProgress = lessonProgress,
                                downloadedUnits = downloadedUnits,
                                customContent = customContent,
                                onStartLesson = { subRoute = SubRoute.LessonPlayer(it) },
                                onOpenPlacementTest = { subRoute = SubRoute.PlacementTest },
                                onOpenLanguagePicker = { showLanguagePicker = true },
                                onDownloadUnit = { mainVm.downloadUnitForOffline(it) },
                                onRemoveOfflineUnit = { mainVm.removeOfflineUnit(it) },
                            )

                            MainTab.PRACTICE -> PracticeHubScreen(
                                profile = profile,
                                vocabCount = vocabulary.count { it.languageCode == profile.activeTargetLanguageCode },
                                onOpenAiTutor = { subRoute = SubRoute.AiTutor },
                                onOpenVoiceChat = { subRoute = SubRoute.VoiceChat },
                                onOpenRoleplay = { subRoute = SubRoute.Roleplay },
                                onOpenVocabulary = { subRoute = SubRoute.Vocabulary },
                                onOpenGrammar = { subRoute = SubRoute.Grammar },
                                onOpenListening = { subRoute = SubRoute.Listening },
                                onOpenSpeakingCoach = { subRoute = SubRoute.SpeakingCoach },
                                onOpenStories = { subRoute = SubRoute.Stories },
                                onOpenGames = { subRoute = SubRoute.Games },
                                onOpenSkillTest = { subRoute = SubRoute.SkillTest },
                            )

                            MainTab.LEADERBOARD -> LeaderboardScreen(
                                profile = profile,
                                entries = leaderboard,
                                friends = friends,
                                onToggleOptIn = { mainVm.toggleLeaderboardOptIn(it) },
                                onAddFriend = { name, lang -> mainVm.addFriend(name, lang) },
                            )

                            MainTab.PROFILE -> ProfileScreen(
                                profile = profile,
                                preferences = preferences,
                                activityLogs = activityLogs,
                                notifications = notifications,
                                offlinePending = offlinePending,
                                isAdmin = mainVm.isCurrentUserAdmin,
                                onUpdateName = { mainVm.updateDisplayName(it) },
                                onSelectNativeLanguage = { mainVm.setNativeLanguage(it) },
                                onOpenTargetLanguagePicker = { showLanguagePicker = true },
                                onOpenPlacementTest = { subRoute = SubRoute.PlacementTest },
                                onOpenSkillTest = { subRoute = SubRoute.SkillTest },
                                onSetTheme = { mainVm.setThemePreference(it) },
                                onSetRtlArabic = { mainVm.setUiRtlArabic(it) },
                                onSetOfflineOnly = { mainVm.setOfflineModeOnly(it) },
                                onSetSoundEffects = { enabled ->
                                    feedbackHelper.soundEffectsEnabled = enabled
                                    mainVm.setSoundEffectsEnabled(enabled)
                                    if (enabled) feedbackHelper.playCorrect()
                                },
                                onUpdateNotifications = { en, hr, min -> mainVm.updateNotificationSettings(en, hr, min) },
                                onMarkNotificationRead = { mainVm.markNotificationRead(it) },
                                onSubmitReport = { t, r -> mainVm.submitContentReport(t, r) },
                                onOpenAdminDashboard = { subRoute = SubRoute.AdminDashboard },
                                onSignOut = { signOutUser(credentialManager, scope) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLanguagePicker) {
        LanguageSelectorSheet(
            title = "اختر اللغة التي تريد تعلمها",
            selectedCode = profile.activeTargetLanguageCode,
            enrolledCodes = profile.enrolledLanguages,
            onSelect = { mainVm.switchTargetLanguage(it.code) },
            onDismiss = { showLanguagePicker = false },
        )
    }
}
