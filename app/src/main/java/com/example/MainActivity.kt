package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.DoctorsAiService
import com.example.alarm.StudyAlarmScheduler
import com.example.auth.signOutUser
import com.example.data.StudyRepository
import com.example.data.configureAppCheck
import com.example.ui.AiMedicalTutorScreen
import com.example.ui.AuthScreen
import com.example.ui.HomeDashboardScreen
import com.example.ui.MyLibraryScreen
import com.example.ui.OnboardingScreen
import com.example.ui.PdfPreviewScreen
import com.example.ui.PracticeAndRevisionScreen
import com.example.ui.ProfileAndSettingsScreen
import com.example.ui.ProgressAnalyticsScreen
import com.example.ui.ScheduleAndAlarmScreen
import com.example.ui.StudyHubScreen
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.DoctorsStudyTheme
import com.example.ui.theme.MistLavender
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AlarmPromptPayload
import com.example.viewmodel.DoctorsStudyViewModel
import com.example.viewmodel.FocusSessionPreset
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_HOME = "home"
const val ROUTE_SCHEDULE = "schedule"
const val ROUTE_STUDY = "study"
const val ROUTE_PRACTICE = "practice"
const val ROUTE_PROFILE = "profile"
const val ROUTE_ANALYTICS = "analytics"
const val ROUTE_LIBRARY = "library"
const val ROUTE_TUTOR = "tutor"
const val ROUTE_PDF_PREVIEW = "pdf_preview/{chapterId}"

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val PrimaryTabs = listOf(
    BottomNavTab(ROUTE_HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    BottomNavTab(ROUTE_SCHEDULE, "Schedule", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    BottomNavTab(ROUTE_STUDY, "Study", Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
    BottomNavTab(ROUTE_PRACTICE, "Practice", Icons.Filled.Quiz, Icons.Outlined.Quiz),
    BottomNavTab(ROUTE_PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person)
)

class MainActivity : ComponentActivity() {

    private var launchAlarmState = mutableStateOf<AlarmPromptPayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1 (MANDATORY): Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        extractAlarmIntent(intent)
        enableEdgeToEdge()

        setContent {
            DoctorsStudyTheme {
                DoctorsStudyAppRoot(
                    incomingAlarm = launchAlarmState.value,
                    onConsumeIncomingAlarm = { launchAlarmState.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractAlarmIntent(intent)
    }

    private fun extractAlarmIntent(intent: Intent?) {
        if (intent?.getBooleanExtra("from_study_alarm", false) == true) {
            launchAlarmState.value = AlarmPromptPayload(
                scheduleId = intent.getStringExtra(StudyAlarmScheduler.EXTRA_SCHEDULE_ID).orEmpty(),
                subject = intent.getStringExtra(StudyAlarmScheduler.EXTRA_SUBJECT) ?: "Biology",
                chapterTitle = intent.getStringExtra(StudyAlarmScheduler.EXTRA_CHAPTER) ?: "Study Session",
                durationMinutes = intent.getIntExtra(StudyAlarmScheduler.EXTRA_DURATION_MIN, 45),
                requestCode = intent.getIntExtra(StudyAlarmScheduler.EXTRA_REQUEST_CODE, 1001)
            )
            intent.removeExtra("from_study_alarm")
        }
    }
}

@Composable
private fun DoctorsStudyAppRoot(
    incomingAlarm: AlarmPromptPayload?,
    onConsumeIncomingAlarm: () -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedDoctorsShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName.orEmpty(),
                userEmail = user.email.orEmpty(),
                incomingAlarm = incomingAlarm,
                onConsumeIncomingAlarm = onConsumeIncomingAlarm
            )
        }
    }
}

@Composable
private fun AuthenticatedDoctorsShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    incomingAlarm: AlarmPromptPayload?,
    onConsumeIncomingAlarm: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: DoctorsStudyViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                DoctorsStudyViewModel(
                    repository = StudyRepository(db),
                    aiService = DoctorsAiService(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val uiState by viewModel.appState.collectAsStateWithLifecycle()
    val aiTaskState by viewModel.aiTaskState.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val focusPreset by viewModel.focusPreset.collectAsStateWithLifecycle()
    val activeAlarmPrompt by viewModel.activeAlarmPrompt.collectAsStateWithLifecycle()
    val tutorMessages by viewModel.tutorMessages.collectAsStateWithLifecycle()
    val tutorStreaming by viewModel.tutorStreaming.collectAsStateWithLifecycle()
    val tutorBusy by viewModel.tutorBusy.collectAsStateWithLifecycle()
    val tutorError by viewModel.tutorError.collectAsStateWithLifecycle()

    LaunchedEffect(incomingAlarm) {
        if (incomingAlarm != null) {
            viewModel.setAlarmPrompt(incomingAlarm)
            onConsumeIncomingAlarm()
        }
    }

    if (!uiState.isLoaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = DeepPurple)
        }
        return
    }

    if (uiState.profile == null || uiState.profile?.onboardingDone == false) {
        OnboardingScreen(
            initialName = uiState.profile?.fullName?.ifBlank { userDisplayName } ?: userDisplayName,
            initialEmail = userEmail,
            onSaveOnboarding = { fullName, email, exam, subjects, date, hrs, slot, goal ->
                viewModel.saveOnboardingOrProfile(
                    fullName = fullName,
                    email = email,
                    examType = exam,
                    subjects = subjects,
                    targetExamDate = date,
                    dailyStudyHours = hrs,
                    preferredSlot = slot,
                    dailyMcqGoal = goal
                )
            }
        )
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }

    var studyInitialTab by remember { mutableIntStateOf(0) }
    var practiceInitialTab by remember { mutableIntStateOf(0) }
    var practiceChapterId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(snackbarMsg) {
        if (!snackbarMsg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMsg!!)
            viewModel.consumeSnackbar()
        }
    }

    val showChrome = currentRoute in PrimaryTabs.map { it.route }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(containerColor = PureWhite) {
                        PrimaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = DeepPurple,
                                    selectedTextColor = DeepPurple,
                                    indicatorColor = MistLavender,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && useRail) {
                    NavigationRail(containerColor = PureWhite) {
                        PrimaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_HOME) {
                        HomeDashboardScreen(
                            state = uiState,
                            onNavigateToUpload = {
                                studyInitialTab = 0
                                navigateTopTab(ROUTE_STUDY)
                            },
                            onNavigateToPractice = {
                                practiceInitialTab = 0
                                practiceChapterId = null
                                navigateTopTab(ROUTE_PRACTICE)
                            },
                            onNavigateToSchedule = { navigateTopTab(ROUTE_SCHEDULE) },
                            onNavigateToFocus = { subject, chapter, mins, schedId ->
                                viewModel.setFocusPreset(
                                    FocusSessionPreset(
                                        subject = subject,
                                        chapterTitle = chapter,
                                        durationMinutes = mins,
                                        scheduleId = schedId
                                    )
                                )
                                studyInitialTab = 2
                                navigateTopTab(ROUTE_STUDY)
                            },
                            onNavigateToRevision = {
                                practiceInitialTab = 1
                                practiceChapterId = null
                                navigateTopTab(ROUTE_PRACTICE)
                            },
                            onNavigateToLibrary = { navController.navigate(ROUTE_LIBRARY) },
                            onNavigateToAnalytics = { navController.navigate(ROUTE_ANALYTICS) },
                            onNavigateToAiTutor = { navController.navigate(ROUTE_TUTOR) }
                        )
                    }

                    composable(ROUTE_SCHEDULE) {
                        ScheduleAndAlarmScreen(
                            state = uiState,
                            aiTaskState = aiTaskState,
                            onSaveSchedule = { sched -> viewModel.saveScheduleWithAlarm(context, sched) },
                            onDeleteSchedule = { sched -> viewModel.deleteScheduleAndAlarm(context, sched) },
                            onUpdateStatus = { id, status -> viewModel.updateScheduleStatus(id, status) },
                            onGenerateAiTimetable = { viewModel.generateAiTimetable(context) },
                            onStartFocus = { sched ->
                                viewModel.setFocusPreset(
                                    FocusSessionPreset(
                                        subject = sched.subject,
                                        chapterTitle = sched.chapterTitle,
                                        durationMinutes = sched.durationMinutes.toInt(),
                                        breakMinutes = sched.breakMinutes.toInt(),
                                        scheduleId = sched.id
                                    )
                                )
                                studyInitialTab = 2
                                navigateTopTab(ROUTE_STUDY)
                            }
                        )
                    }

                    composable(ROUTE_STUDY) {
                        StudyHubScreen(
                            state = uiState,
                            aiTaskState = aiTaskState,
                            initialTab = studyInitialTab,
                            focusPreset = focusPreset,
                            onAnalyzeChapter = { bmps, subj, title, src, mode, count, diff, notes, onSaved ->
                                viewModel.analyzeChapterWithAi(bmps, subj, title, src, mode, count, diff, notes, onSaved)
                            },
                            onRegenerateSection = { ch, section -> viewModel.regenerateChapterSection(ch, section) },
                            onUpdateChapter = { ch -> viewModel.updateChapter(ch) },
                            onOpenPdfExport = { chId -> navController.navigate("pdf_preview/$chId") },
                            onPracticeChapter = { chId ->
                                practiceChapterId = chId
                                practiceInitialTab = 0
                                navigateTopTab(ROUTE_PRACTICE)
                            },
                            onCompleteFocusSession = { subj, chap, mins, done, schedId ->
                                viewModel.completeFocusSession(subj, chap, mins, done, schedId)
                            },
                            onClearAiState = { viewModel.clearAiTaskState() }
                        )
                    }

                    composable(ROUTE_PRACTICE) {
                        PracticeAndRevisionScreen(
                            state = uiState,
                            initialTab = practiceInitialTab,
                            preselectedChapterId = practiceChapterId,
                            onRecordTestResult = { title, subj, mode, mcqs, ans, secs ->
                                practiceChapterId = null
                                viewModel.recordMockTestAndMistakes(title, subj, mode, mcqs, ans, secs)
                            },
                            onMarkChapterRevised = { ch -> viewModel.markChapterRevised(ch) },
                            onToggleMistakeMastered = { m, mastered -> viewModel.toggleMistakeMastered(m, mastered) },
                            onDeleteMistake = { id -> viewModel.deleteMistake(id) },
                            onGoUploadChapter = {
                                studyInitialTab = 0
                                navigateTopTab(ROUTE_STUDY)
                            }
                        )
                    }

                    composable(ROUTE_PROFILE) {
                        ProfileAndSettingsScreen(
                            state = uiState,
                            onUpdateProfile = { name, exam, date, hrs, goal ->
                                val cur = uiState.profile
                                viewModel.saveOnboardingOrProfile(
                                    fullName = name,
                                    email = cur?.email ?: userEmail,
                                    examType = exam,
                                    subjects = cur?.subjects ?: listOf("Biology", "Chemistry", "Physics"),
                                    targetExamDate = date,
                                    dailyStudyHours = hrs,
                                    preferredSlot = cur?.preferredSlot ?: "MORNING",
                                    dailyMcqGoal = goal,
                                    notificationsEnabled = cur?.notificationsEnabled ?: true
                                )
                            },
                            onToggleNotifications = { viewModel.toggleNotifications(it) },
                            onOpenLibrary = { navController.navigate(ROUTE_LIBRARY) },
                            onOpenMistakes = {
                                practiceInitialTab = 2
                                practiceChapterId = null
                                navigateTopTab(ROUTE_PRACTICE)
                            },
                            onOpenRevision = {
                                practiceInitialTab = 1
                                practiceChapterId = null
                                navigateTopTab(ROUTE_PRACTICE)
                            },
                            onOpenAnalytics = { navController.navigate(ROUTE_ANALYTICS) },
                            onOpenAiTutor = { navController.navigate(ROUTE_TUTOR) },
                            onLogout = { signOutUser(credentialManager, scope) }
                        )
                    }

                    composable(ROUTE_ANALYTICS) {
                        ProgressAnalyticsScreen(
                            state = uiState,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_LIBRARY) {
                        MyLibraryScreen(
                            state = uiState,
                            onBack = { navController.popBackStack() },
                            onOpenChapterPdf = { chId -> navController.navigate("pdf_preview/$chId") },
                            onRenameChapter = { ch, newTitle ->
                                viewModel.updateChapter(ch.copy(title = newTitle), "Chapter renamed")
                            },
                            onDeleteChapter = { id -> viewModel.deleteChapter(id) },
                            onDeletePdfRecord = { id -> viewModel.deletePdfExport(id) },
                            onOpenMistakes = {
                                practiceInitialTab = 2
                                practiceChapterId = null
                                navigateTopTab(ROUTE_PRACTICE)
                            }
                        )
                    }

                    composable(ROUTE_TUTOR) {
                        AiMedicalTutorScreen(
                            messages = tutorMessages,
                            streamingText = tutorStreaming,
                            isBusy = tutorBusy,
                            errorText = tutorError,
                            onSendMessage = { viewModel.sendTutorMessage(it) },
                            onClearChat = { viewModel.clearTutorChat() },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = ROUTE_PDF_PREVIEW,
                        arguments = listOf(navArgument("chapterId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val chapterId = backStackEntry.arguments?.getString("chapterId").orEmpty()
                        val chapter = uiState.chapters.firstOrNull { it.id == chapterId }
                        PdfPreviewScreen(
                            chapter = chapter,
                            studentName = uiState.profile?.fullName.orEmpty(),
                            onBack = { navController.popBackStack() },
                            onGeneratePdf = { ch, cfg, save, cb ->
                                viewModel.generateAndSavePdf(context, ch, cfg, save, cb)
                            },
                            onShowMessage = { viewModel.showMessage(it) }
                        )
                    }
                }
            }
        }
    }

    // In-App Study Confirmation Dialog when opened from a scheduled Study Alarm
    val prompt = activeAlarmPrompt
    if (prompt != null) {
        AlertDialog(
            onDismissRequest = { viewModel.setAlarmPrompt(null) },
            title = { Text("Your ${prompt.subject} Study Session Is Ready!") },
            text = {
                Text("${prompt.chapterTitle} • Scheduled for ${prompt.durationMinutes} minutes. Acknowledge below to begin your focused study block.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setAlarmPrompt(null)
                        viewModel.setFocusPreset(
                            FocusSessionPreset(
                                subject = prompt.subject,
                                chapterTitle = prompt.chapterTitle,
                                durationMinutes = prompt.durationMinutes,
                                scheduleId = prompt.scheduleId
                            )
                        )
                        studyInitialTab = 2
                        navigateTopTab(ROUTE_STUDY)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                    modifier = Modifier.testTag("alarm_confirm_start_button")
                ) {
                    Text("Start Studying")
                }
            },
            dismissButton = {
                Row {
                    OutlinedButton(
                        onClick = {
                            StudyAlarmScheduler.scheduleSnooze(
                                context = context,
                                scheduleId = prompt.scheduleId,
                                subject = prompt.subject,
                                chapter = prompt.chapterTitle,
                                durationMin = prompt.durationMinutes,
                                requestCode = prompt.requestCode,
                                snoozeMinutes = 5
                            )
                            viewModel.setAlarmPrompt(null)
                            viewModel.showMessage("Snoozed for 5 minutes")
                        }
                    ) {
                        Text("Snooze 5 Min")
                    }
                    TextButton(
                        onClick = {
                            if (prompt.scheduleId.isNotBlank()) {
                                viewModel.updateScheduleStatus(prompt.scheduleId, "SKIPPED")
                            }
                            viewModel.setAlarmPrompt(null)
                        }
                    ) {
                        Text("Skip")
                    }
                }
            }
        )
    }
}
