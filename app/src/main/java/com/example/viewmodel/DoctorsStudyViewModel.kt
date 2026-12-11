package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.DoctorsAiService
import com.example.alarm.StudyAlarmScheduler
import com.example.data.FocusSession
import com.example.data.GenerationMode
import com.example.data.McqItem
import com.example.data.MistakeItem
import com.example.data.MockTestRecord
import com.example.data.PdfExportConfig
import com.example.data.PdfExportRecord
import com.example.data.StudyChapter
import com.example.data.StudyDateUtils
import com.example.data.StudyRepository
import com.example.data.StudySchedule
import com.example.data.TutorMessage
import com.example.data.UserProfile
import com.example.pdf.GeneratedPdfResult
import com.example.pdf.StudyPdfGenerator
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "DoctorsStudyVM"

data class AlarmPromptPayload(
    val scheduleId: String,
    val subject: String,
    val chapterTitle: String,
    val durationMinutes: Int,
    val requestCode: Int
)

data class FocusSessionPreset(
    val subject: String = "Biology",
    val chapterTitle: String = "General Study",
    val durationMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val scheduleId: String = ""
)

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data class Loading(val statusText: String) : AiTaskState
    data class Success(val message: String, val chapterId: String = "") : AiTaskState
    data class Error(val message: String) : AiTaskState
}

data class StudyAnalyticsSummary(
    val todayMinutes: Int = 0,
    val weeklyMinutes: Int = 0,
    val monthlyMinutes: Int = 0,
    val totalMinutes: Int = 0,
    val dailyProgressFraction: Float = 0f,
    val completedChapters: Int = 0,
    val pendingChapters: Int = 0,
    val mcqsAttemptedToday: Int = 0,
    val totalMcqsAttempted: Int = 0,
    val mcqAccuracyPercent: Int = 0,
    val scheduleCompletionPercent: Int = 0,
    val weeklyBarData: List<Pair<String, Int>> = emptyList(),
    val subjectAccuracy: Map<String, Int> = emptyMap(),
    val strongSubjects: List<String> = emptyList(),
    val weakSubjects: List<String> = emptyList()
)

data class DoctorsAppUiState(
    val isLoaded: Boolean = false,
    val profile: UserProfile? = null,
    val chapters: List<StudyChapter> = emptyList(),
    val schedules: List<StudySchedule> = emptyList(),
    val sessions: List<FocusSession> = emptyList(),
    val mistakes: List<MistakeItem> = emptyList(),
    val mockTests: List<MockTestRecord> = emptyList(),
    val pdfExports: List<PdfExportRecord> = emptyList(),
    val analytics: StudyAnalyticsSummary = StudyAnalyticsSummary(),
    val errorMessage: String? = null
)

class DoctorsStudyViewModel(
    private val repository: StudyRepository,
    private val aiService: DoctorsAiService,
    val currentUserId: String
) : ViewModel() {

    private val _streamError = MutableStateFlow<String?>(null)

    private fun <T> Flow<T>.safeStream(defaultValue: T, label: String): StateFlow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Error observing $label", root)
            _streamError.value = root.localizedMessage ?: "Failed to sync $label"
            emit(defaultValue)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), defaultValue)

    private val profileFlow: StateFlow<Pair<Boolean, UserProfile?>> =
        repository.observeProfile(currentUserId)
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing profile", root)
                _streamError.value = root.localizedMessage ?: "Failed to load profile"
                emit(null)
            }
            .combine(MutableStateFlow(true)) { prof, _ -> true to prof }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false to null)

    private val chaptersFlow = repository.observeChapters(currentUserId).safeStream(emptyList(), "chapters")
    private val schedulesFlow = repository.observeSchedules(currentUserId).safeStream(emptyList(), "schedules")
    private val sessionsFlow = repository.observeFocusSessions(currentUserId).safeStream(emptyList(), "sessions")
    private val mistakesFlow = repository.observeMistakes(currentUserId).safeStream(emptyList(), "mistakes")
    private val mockTestsFlow = repository.observeMockTests(currentUserId).safeStream(emptyList(), "mock_tests")
    private val pdfExportsFlow = repository.observePdfExports(currentUserId).safeStream(emptyList(), "pdf_exports")

    private val coreDataFlow = combine(
        profileFlow,
        chaptersFlow,
        schedulesFlow,
        sessionsFlow
    ) { profPair, chapters, schedules, sessions ->
        Quad(profPair, chapters, schedules, sessions)
    }

    val appState: StateFlow<DoctorsAppUiState> = combine(
        coreDataFlow,
        mistakesFlow,
        mockTestsFlow,
        pdfExportsFlow,
        _streamError
    ) { core, mistakes, mockTests, pdfExports, streamErr ->
        val (loaded, profile) = core.first
        val chapters = core.second
        val schedules = core.third
        val sessions = core.fourth
        val analytics = computeAnalytics(profile, chapters, schedules, sessions, mockTests)
        DoctorsAppUiState(
            isLoaded = loaded,
            profile = profile,
            chapters = chapters,
            schedules = schedules,
            sessions = sessions,
            mistakes = mistakes,
            mockTests = mockTests,
            pdfExports = pdfExports,
            analytics = analytics,
            errorMessage = streamErr
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DoctorsAppUiState())

    private val _aiTaskState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiTaskState: StateFlow<AiTaskState> = _aiTaskState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _focusPreset = MutableStateFlow(FocusSessionPreset())
    val focusPreset: StateFlow<FocusSessionPreset> = _focusPreset.asStateFlow()

    private val _activeAlarmPrompt = MutableStateFlow<AlarmPromptPayload?>(null)
    val activeAlarmPrompt: StateFlow<AlarmPromptPayload?> = _activeAlarmPrompt.asStateFlow()

    // Multi-turn Gemini AI Study Tutor state
    private val tutorHistory = mutableListOf<Content>()
    private val _tutorMessages = MutableStateFlow(
        listOf(
            TutorMessage(
                id = "welcome_tutor",
                fromUser = false,
                text = "Hello Future Doctor! I am your AI Medical Study Tutor. Ask me to explain tough Biology, Chemistry, or Physics concepts, create mnemonics, or quiz you on any chapter.",
                timestampLabel = nowTimeLabel()
            )
        )
    )
    val tutorMessages: StateFlow<List<TutorMessage>> = _tutorMessages.asStateFlow()

    private val _tutorStreaming = MutableStateFlow<String?>(null)
    val tutorStreaming: StateFlow<String?> = _tutorStreaming.asStateFlow()

    private val _tutorBusy = MutableStateFlow(false)
    val tutorBusy: StateFlow<Boolean> = _tutorBusy.asStateFlow()

    private val _tutorError = MutableStateFlow<String?>(null)
    val tutorError: StateFlow<String?> = _tutorError.asStateFlow()

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearAiTaskState() {
        _aiTaskState.value = AiTaskState.Idle
    }

    fun setAlarmPrompt(payload: AlarmPromptPayload?) {
        _activeAlarmPrompt.value = payload
    }

    fun setFocusPreset(preset: FocusSessionPreset) {
        _focusPreset.value = preset
    }

    // --- PROFILE & ONBOARDING ---

    fun saveOnboardingOrProfile(
        fullName: String,
        email: String,
        examType: String,
        subjects: List<String>,
        targetExamDate: String,
        dailyStudyHours: Double,
        preferredSlot: String,
        dailyMcqGoal: Long,
        notificationsEnabled: Boolean = true,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveUserProfile(
                fullName = fullName,
                email = email,
                examType = examType,
                subjects = subjects,
                targetExamDate = targetExamDate,
                dailyStudyHours = dailyStudyHours,
                preferredSlot = preferredSlot,
                dailyMcqGoal = dailyMcqGoal,
                onboardingDone = true,
                notificationsEnabled = notificationsEnabled,
                existingProfile = appState.value.profile
            )
            result.onSuccess {
                _snackbarMessage.value = "Study profile saved!"
                onComplete()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Failed to save profile"
            }
        }
    }

    fun toggleNotifications(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateNotificationsEnabled(enabled).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not update notification setting"
            }
        }
    }

    // --- AI CHAPTER PHOTO / PDF ANALYZER ---

    fun analyzeChapterWithAi(
        bitmaps: List<Bitmap>,
        subject: String,
        chapterTitleHint: String,
        sourceType: String,
        generationMode: GenerationMode,
        mcqCount: Int,
        difficulty: String,
        extraNotes: String = "",
        onSaved: (String) -> Unit = {}
    ) {
        if (bitmaps.isEmpty() && extraNotes.isBlank()) {
            _aiTaskState.value = AiTaskState.Error("Upload textbook photos, a PDF, or paste chapter notes first.")
            return
        }
        viewModelScope.launch {
            _aiTaskState.value = AiTaskState.Loading("Extracting chapter text and generating study package...")
            try {
                val exam = appState.value.profile?.examType ?: "MDCAT"
                val analyzed = withContext(Dispatchers.IO) {
                    aiService.analyzeChapterPages(
                        bitmaps = bitmaps,
                        subject = subject,
                        chapterTitleHint = chapterTitleHint,
                        sourceType = sourceType,
                        generationMode = generationMode,
                        mcqCount = mcqCount,
                        difficulty = difficulty,
                        examType = exam,
                        extraNotes = extraNotes
                    )
                }
                val savedId = repository.saveChapter(analyzed).getOrThrow()
                repository.bumpStudyStreak(appState.value.profile)
                val warningSuffix = if (analyzed.clarityWarning.isNotBlank()) {
                    " Note: ${analyzed.clarityWarning}"
                } else ""
                _aiTaskState.value = AiTaskState.Success(
                    message = "Study package ready! (${analyzed.mcqs.size} MCQs, ${analyzed.qaItems.size} Q&As)$warningSuffix",
                    chapterId = savedId
                )
                onSaved(savedId)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chapter analysis timed out", e)
                _aiTaskState.value = AiTaskState.Error("Analysis timed out. Try fewer pages at once or clearer photos.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chapter analysis failed", e)
                _aiTaskState.value = AiTaskState.Error(e.localizedMessage ?: "Chapter analysis failed.")
            }
        }
    }

    fun regenerateChapterSection(chapter: StudyChapter, section: String, mcqCount: Int = 10, difficulty: String = "MIXED") {
        viewModelScope.launch {
            _aiTaskState.value = AiTaskState.Loading("Regenerating $section from chapter notes...")
            try {
                val exam = appState.value.profile?.examType ?: "MDCAT"
                val updated = withContext(Dispatchers.IO) {
                    aiService.regenerateStudySection(chapter, section, mcqCount, difficulty, exam)
                }
                repository.updateChapter(updated).getOrThrow()
                _aiTaskState.value = AiTaskState.Success("Section regenerated and saved!", chapter.id)
                _snackbarMessage.value = "Updated $section successfully"
            } catch (e: TimeoutCancellationException) {
                _aiTaskState.value = AiTaskState.Error("Regeneration timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Section regeneration failed", e)
                _aiTaskState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to regenerate section.")
            }
        }
    }

    fun updateChapter(chapter: StudyChapter, message: String = "Chapter updated") {
        viewModelScope.launch {
            repository.updateChapter(chapter).onSuccess {
                _snackbarMessage.value = message
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to update chapter"
            }
        }
    }

    fun markChapterRevised(chapter: StudyChapter) {
        viewModelScope.launch {
            repository.markChapterRevised(chapter).onSuccess {
                repository.bumpStudyStreak(appState.value.profile)
                _snackbarMessage.value = "Revision logged! Next review scheduled via spaced repetition."
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to update revision"
            }
        }
    }

    fun deleteChapter(chapterId: String) {
        viewModelScope.launch {
            repository.deleteChapter(chapterId).onSuccess {
                _snackbarMessage.value = "Chapter removed from library"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to delete chapter"
            }
        }
    }

    // --- PDF EXPORT ---

    fun generateAndSavePdf(
        context: Context,
        chapter: StudyChapter,
        config: PdfExportConfig,
        saveToLibrary: Boolean,
        onGenerated: (GeneratedPdfResult) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val studentName = appState.value.profile?.fullName.orEmpty()
                val result = withContext(Dispatchers.IO) {
                    StudyPdfGenerator.generateStudyPackagePdf(context, chapter, studentName, config)
                }
                if (saveToLibrary) {
                    repository.savePdfExportRecord(
                        PdfExportRecord(
                            title = "${chapter.title} (${config.packageMode.label})",
                            subject = chapter.subject,
                            chapterTitle = chapter.title,
                            packageMode = config.packageMode.name,
                            fileName = result.fileName,
                            localFilePath = result.file.absolutePath,
                            pageCount = result.pageCount.toLong()
                        )
                    )
                    repository.updateChapter(chapter.copy(pdfFilePath = result.file.absolutePath))
                    _snackbarMessage.value = "PDF saved to My Library (${result.pageCount} pages)"
                }
                onGenerated(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "PDF generation failed", e)
                _snackbarMessage.value = e.localizedMessage ?: "PDF generation failed"
            }
        }
    }

    fun deletePdfExport(exportId: String) {
        viewModelScope.launch {
            repository.deletePdfExportRecord(exportId).onSuccess {
                _snackbarMessage.value = "PDF entry removed"
            }
        }
    }

    // --- SMART SCHEDULER & ALARMS ---

    fun saveScheduleWithAlarm(context: Context, schedule: StudySchedule, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveSchedule(schedule).onSuccess { saved ->
                if (saved.alarmEnabled) {
                    val exact = StudyAlarmScheduler.scheduleStudyAlarm(context, saved)
                    _snackbarMessage.value = if (exact) {
                        "Study alarm set for ${StudyDateUtils.formatTime(saved.hour.toInt(), saved.minute.toInt())}"
                    } else {
                        "Study reminder scheduled (enable Exact Alarms in settings for exact timing)"
                    }
                } else {
                    StudyAlarmScheduler.cancelStudyAlarm(context, saved.alarmRequestCode.toInt(), saved.id)
                    _snackbarMessage.value = "Schedule saved"
                }
                onDone()
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to save schedule"
            }
        }
    }

    fun updateScheduleStatus(scheduleId: String, status: String) {
        viewModelScope.launch {
            repository.updateScheduleStatus(scheduleId, status).onSuccess {
                _snackbarMessage.value = "Session marked $status"
            }
        }
    }

    fun deleteScheduleAndAlarm(context: Context, schedule: StudySchedule) {
        viewModelScope.launch {
            StudyAlarmScheduler.cancelStudyAlarm(context, schedule.alarmRequestCode.toInt(), schedule.id)
            repository.deleteSchedule(schedule.id).onSuccess {
                _snackbarMessage.value = "Schedule deleted"
            }
        }
    }

    fun generateAiTimetable(context: Context) {
        viewModelScope.launch {
            _aiTaskState.value = AiTaskState.Loading("Building personalized study timetable with AI...")
            try {
                val prof = appState.value.profile
                val today = StudyDateUtils.todayKey()
                val pending = appState.value.chapters.filter { !it.completed }
                val dueRevisions = appState.value.chapters.filter { it.nextRevisionDate.isNotBlank() && it.nextRevisionDate <= today }
                val generated = withContext(Dispatchers.IO) {
                    aiService.generateSmartTimetable(
                        examType = prof?.examType ?: "MDCAT",
                        targetExamDate = prof?.targetExamDate ?: "2026-12-31",
                        dailyStudyHours = prof?.dailyStudyHours ?: 4.0,
                        preferredSlot = prof?.preferredSlot ?: "MORNING",
                        subjects = prof?.subjects?.ifEmpty { listOf("Biology", "Chemistry", "Physics") }
                            ?: listOf("Biology", "Chemistry", "Physics"),
                        pendingChapters = pending,
                        dueRevisionChapters = dueRevisions
                    )
                }
                generated.forEach { sched ->
                    repository.saveSchedule(sched).onSuccess { saved ->
                        if (saved.alarmEnabled) {
                            StudyAlarmScheduler.scheduleStudyAlarm(context, saved)
                        }
                    }
                }
                _aiTaskState.value = AiTaskState.Success("Generated ${generated.size} study sessions with alarms!")
                _snackbarMessage.value = "Added ${generated.size} AI-planned sessions to your schedule"
            } catch (e: TimeoutCancellationException) {
                _aiTaskState.value = AiTaskState.Error("Timetable generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Timetable generation failed", e)
                _aiTaskState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to generate timetable")
            }
        }
    }

    // --- FOCUS MODE ---

    fun completeFocusSession(
        subject: String,
        chapterTitle: String,
        durationMinutes: Int,
        topicCompleted: Boolean,
        scheduleId: String = ""
    ) {
        viewModelScope.launch {
            repository.logFocusSession(
                subject = subject,
                chapterTitle = chapterTitle,
                durationMinutes = durationMinutes.coerceAtLeast(1),
                topicCompleted = topicCompleted
            ).onSuccess {
                repository.bumpStudyStreak(appState.value.profile)
                if (scheduleId.isNotBlank()) {
                    repository.updateScheduleStatus(scheduleId, "COMPLETED")
                }
                if (topicCompleted) {
                    val matchingChapter = appState.value.chapters.firstOrNull {
                        it.title.equals(chapterTitle, ignoreCase = true)
                    }
                    if (matchingChapter != null && !matchingChapter.completed) {
                        repository.updateChapter(matchingChapter.copy(completed = true))
                    }
                }
                _snackbarMessage.value = "Logged $durationMinutes min study session!"
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to log session"
            }
        }
    }

    // --- MCQ PRACTICE & MISTAKE NOTEBOOK ---

    fun recordMockTestAndMistakes(
        title: String,
        subject: String,
        mode: String,
        mcqs: List<McqItem>,
        answers: Map<Int, Int>,
        durationSeconds: Int
    ) {
        viewModelScope.launch {
            var correct = 0
            var wrong = 0
            val weakTopics = mutableListOf<String>()

            mcqs.forEachIndexed { idx, mcq ->
                val chosen = answers[idx]
                if (chosen != null) {
                    if (chosen == mcq.correctIndex.toInt()) {
                        correct++
                    } else {
                        wrong++
                        if (mcq.topic.isNotBlank()) weakTopics.add(mcq.topic)
                        repository.saveMistake(
                            MistakeItem(
                                subject = subject,
                                chapterTitle = title,
                                topic = mcq.topic.ifBlank { title },
                                question = mcq.question,
                                options = mcq.options,
                                correctIndex = mcq.correctIndex,
                                selectedIndex = chosen.toLong(),
                                explanation = mcq.explanation,
                                difficulty = mcq.difficulty
                            )
                        )
                    }
                }
            }

            repository.saveMockTestRecord(
                MockTestRecord(
                    title = title,
                    subject = subject,
                    mode = mode,
                    totalQuestions = maxOf(1, mcqs.size).toLong(),
                    correctCount = correct.toLong(),
                    wrongCount = wrong.toLong(),
                    durationSeconds = durationSeconds.toLong(),
                    weakTopics = weakTopics.distinct(),
                    dateKey = StudyDateUtils.todayKey()
                )
            )
            repository.bumpStudyStreak(appState.value.profile)
            _snackbarMessage.value = if (wrong > 0) {
                "Test saved! $wrong incorrect MCQ(s) added to Mistake Notebook."
            } else {
                "Perfect score! Test result saved."
            }
        }
    }

    fun toggleMistakeMastered(mistake: MistakeItem, mastered: Boolean) {
        viewModelScope.launch {
            repository.updateMistakeMastery(mistake, mastered).onSuccess {
                _snackbarMessage.value = if (mastered) "Marked as mastered!" else "Moved back to active review"
            }
        }
    }

    fun deleteMistake(mistakeId: String) {
        viewModelScope.launch {
            repository.deleteMistake(mistakeId)
        }
    }

    // --- MULTI-TURN GEMINI AI TUTOR CHAT ---

    fun sendTutorMessage(userInput: String) {
        val trimmed = userInput.trim()
        if (trimmed.isBlank() || _tutorBusy.value) return

        val userMsg = TutorMessage(
            id = UUID.randomUUID().toString(),
            fromUser = true,
            text = trimmed,
            timestampLabel = nowTimeLabel()
        )
        _tutorMessages.value = _tutorMessages.value + userMsg
        _tutorError.value = null
        _tutorBusy.value = true
        _tutorStreaming.value = ""

        viewModelScope.launch {
            try {
                val contextPrefix = appState.value.profile?.let { prof ->
                    "[Student Context: Preparing for ${prof.examType}, Subjects: ${prof.subjects.joinToString()}] "
                }.orEmpty()
                val promptToSend = if (tutorHistory.isEmpty()) "$contextPrefix$trimmed" else trimmed

                val reply = aiService.sendTutorMessageStream(
                    history = tutorHistory.toList(),
                    userMessage = promptToSend,
                    onChunk = { partial ->
                        _tutorStreaming.value = partial
                    }
                )
                if (reply.isNotBlank()) {
                    tutorHistory.add(content("user") { text(promptToSend) })
                    tutorHistory.add(content("model") { text(reply) })
                    _tutorMessages.value = _tutorMessages.value + TutorMessage(
                        id = UUID.randomUUID().toString(),
                        fromUser = false,
                        text = reply,
                        timestampLabel = nowTimeLabel()
                    )
                } else {
                    _tutorError.value = "Tutor returned an empty response. Please try again."
                }
            } catch (e: TimeoutCancellationException) {
                _tutorError.value = "Response timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Tutor failed", e)
                _tutorError.value = e.localizedMessage ?: "Failed to reach AI Tutor."
            } finally {
                _tutorBusy.value = false
                _tutorStreaming.value = null
            }
        }
    }

    fun clearTutorChat() {
        tutorHistory.clear()
        _tutorError.value = null
        _tutorMessages.value = listOf(
            TutorMessage(
                id = "welcome_reset",
                fromUser = false,
                text = "Conversation cleared. Ask any MDCAT/NEET biology, chemistry, or physics question!",
                timestampLabel = nowTimeLabel()
            )
        )
    }

    // --- ANALYTICS COMPUTATION ---

    private fun computeAnalytics(
        profile: UserProfile?,
        chapters: List<StudyChapter>,
        schedules: List<StudySchedule>,
        sessions: List<FocusSession>,
        mockTests: List<MockTestRecord>
    ): StudyAnalyticsSummary {
        val today = StudyDateUtils.todayKey()
        val weekStart = StudyDateUtils.dateKeyOffset(-6)
        val monthStart = StudyDateUtils.dateKeyOffset(-29)

        val todayMin = sessions.filter { it.dateKey == today }.sumOf { it.durationMinutes.toInt() }
        val weekMin = sessions.filter { it.dateKey >= weekStart }.sumOf { it.durationMinutes.toInt() }
        val monthMin = sessions.filter { it.dateKey >= monthStart }.sumOf { it.durationMinutes.toInt() }
        val totalMin = sessions.sumOf { it.durationMinutes.toInt() }

        val targetMin = ((profile?.dailyStudyHours ?: 4.0) * 60.0).toInt().coerceAtLeast(30)
        val dailyFrac = (todayMin.toFloat() / targetMin.toFloat()).coerceIn(0f, 1f)

        val completedCh = chapters.count { it.completed }
        val pendingCh = chapters.count { !it.completed }

        val attemptedToday = mockTests.filter { it.dateKey == today }.sumOf { it.totalQuestions.toInt() }
        val totalAttempted = mockTests.sumOf { it.totalQuestions.toInt() }
        val totalCorrect = mockTests.sumOf { it.correctCount.toInt() }
        val accuracy = if (totalAttempted > 0) ((totalCorrect * 100) / totalAttempted) else 0

        val completedSched = schedules.count { it.status == "COMPLETED" }
        val schedPct = if (schedules.isNotEmpty()) ((completedSched * 100) / schedules.size) else 0

        val last7 = StudyDateUtils.last7DateKeys().map { (key, dayLabel) ->
            val mins = sessions.filter { it.dateKey == key }.sumOf { it.durationMinutes.toInt() }
            dayLabel to mins
        }

        val bySubject = mockTests.groupBy { it.subject }.mapValues { (_, list) ->
            val q = list.sumOf { it.totalQuestions.toInt() }
            val c = list.sumOf { it.correctCount.toInt() }
            if (q > 0) (c * 100) / q else 0
        }
        val strong = bySubject.filter { it.value >= 75 }.keys.toList()
        val weak = bySubject.filter { it.value in 1..74 }.keys.toList()

        return StudyAnalyticsSummary(
            todayMinutes = todayMin,
            weeklyMinutes = weekMin,
            monthlyMinutes = monthMin,
            totalMinutes = totalMin,
            dailyProgressFraction = dailyFrac,
            completedChapters = completedCh,
            pendingChapters = pendingCh,
            mcqsAttemptedToday = attemptedToday,
            totalMcqsAttempted = totalAttempted,
            mcqAccuracyPercent = accuracy,
            scheduleCompletionPercent = schedPct,
            weeklyBarData = last7,
            subjectAccuracy = bySubject,
            strongSubjects = strong,
            weakSubjects = weak
        )
    }

    private fun nowTimeLabel(): String =
        SimpleDateFormat("hh:mm a", Locale.US).format(Date())

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
