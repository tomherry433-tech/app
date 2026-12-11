package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.logAndRethrow(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- REALTIME STREAMS ---

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .logAndRethrow(userId, OperationType.GET, path)
        )
    }

    fun observeChapters(userId: String): Flow<List<StudyChapter>> = flow {
        val path = "users/$userId/chapters"
        emitAll(
            userDoc(userId).collection("chapters").snapshots()
                .map { snap ->
                    snap.toObjects(
                        StudyChapter::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeSchedules(userId: String): Flow<List<StudySchedule>> = flow {
        val path = "users/$userId/schedules"
        emitAll(
            userDoc(userId).collection("schedules").snapshots()
                .map { snap ->
                    snap.toObjects(
                        StudySchedule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<StudySchedule> { it.hour }.thenBy { it.minute })
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeFocusSessions(userId: String): Flow<List<FocusSession>> = flow {
        val path = "users/$userId/sessions"
        emitAll(
            userDoc(userId).collection("sessions").snapshots()
                .map { snap ->
                    snap.toObjects(
                        FocusSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeMistakes(userId: String): Flow<List<MistakeItem>> = flow {
        val path = "users/$userId/mistakes"
        emitAll(
            userDoc(userId).collection("mistakes").snapshots()
                .map { snap ->
                    snap.toObjects(
                        MistakeItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeMockTests(userId: String): Flow<List<MockTestRecord>> = flow {
        val path = "users/$userId/mock_tests"
        emitAll(
            userDoc(userId).collection("mock_tests").snapshots()
                .map { snap ->
                    snap.toObjects(
                        MockTestRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observePdfExports(userId: String): Flow<List<PdfExportRecord>> = flow {
        val path = "users/$userId/pdf_exports"
        emitAll(
            userDoc(userId).collection("pdf_exports").snapshots()
                .map { snap ->
                    snap.toObjects(
                        PdfExportRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    // --- PROFILE MUTATIONS ---

    suspend fun saveUserProfile(
        fullName: String,
        email: String,
        examType: String,
        subjects: List<String>,
        targetExamDate: String,
        dailyStudyHours: Double,
        preferredSlot: String,
        dailyMcqGoal: Long,
        onboardingDone: Boolean,
        notificationsEnabled: Boolean,
        existingProfile: UserProfile?
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val safeName = fullName.trim().ifBlank { "Future Doctor" }.take(80)
            val safeExam = ExamType.fromRaw(examType).name
            val safeSlot = PreferredSlot.fromRaw(preferredSlot).name
            val safeSubjects = subjects.map { it.trim() }.filter { it.isNotBlank() }.take(15)
                .ifEmpty { listOf("Biology", "Chemistry", "Physics") }
            val safeHours = dailyStudyHours.coerceIn(0.5, 18.0)
            val safeGoal = dailyMcqGoal.coerceIn(1L, 500L)

            if (existingProfile == null) {
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to safeName,
                    "email" to email.trim().take(120),
                    "examType" to safeExam,
                    "subjects" to safeSubjects,
                    "targetExamDate" to targetExamDate.trim().take(40),
                    "dailyStudyHours" to safeHours,
                    "preferredSlot" to safeSlot,
                    "dailyMcqGoal" to safeGoal,
                    "onboardingDone" to onboardingDone,
                    "streakDays" to 1L,
                    "lastStudyDate" to StudyDateUtils.todayKey().take(20),
                    "notificationsEnabled" to notificationsEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "fullName" to safeName,
                    "email" to email.trim().take(120),
                    "examType" to safeExam,
                    "subjects" to safeSubjects,
                    "targetExamDate" to targetExamDate.trim().take(40),
                    "dailyStudyHours" to safeHours,
                    "preferredSlot" to safeSlot,
                    "dailyMcqGoal" to safeGoal,
                    "onboardingDone" to onboardingDone,
                    "notificationsEnabled" to notificationsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val op = if (existingProfile == null) OperationType.CREATE else OperationType.UPDATE
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "notificationsEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun bumpStudyStreak(currentProfile: UserProfile?): Result<Unit> {
        val profile = currentProfile ?: return Result.success(Unit)
        val today = StudyDateUtils.todayKey()
        if (profile.lastStudyDate == today && profile.streakDays >= 1L) return Result.success(Unit)
        val yesterday = StudyDateUtils.dateKeyOffset(-1)
        val newStreak = if (profile.lastStudyDate == yesterday) {
            (profile.streakDays + 1L).coerceAtMost(10000L)
        } else {
            maxOf(1L, if (profile.lastStudyDate.isBlank()) 1L else 1L)
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "streakDays" to newStreak,
                    "lastStudyDate" to today,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CHAPTERS ---

    suspend fun saveChapter(chapter: StudyChapter): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chapters"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("chapters").document()
            path = ref.path
            val safeSourceType = chapter.sourceType.uppercase()
                .takeIf { it in setOf("PHOTO", "PDF", "NOTES") } ?: "PHOTO"
            val payload = mapOf(
                "userId" to uid,
                "subject" to chapter.subject.trim().take(60).ifBlank { "Biology" },
                "title" to chapter.title.trim().take(120).ifBlank { "Untitled Chapter" },
                "sourceType" to safeSourceType,
                "pageCount" to chapter.pageCount.coerceIn(0L, 100L),
                "extractedText" to chapter.extractedText.take(30000),
                "clarityWarning" to chapter.clarityWarning.take(500),
                "importantPoints" to chapter.importantPoints.take(60),
                "chapterSummary" to chapter.chapterSummary.take(6000),
                "revisionNotes" to chapter.revisionNotes.take(6000),
                "mcqs" to chapter.mcqs.take(50).map { it.toMap() },
                "qaItems" to chapter.qaItems.take(50).map { it.toMap() },
                "completed" to chapter.completed,
                "revisionStage" to chapter.revisionStage.coerceIn(0L, 10L),
                "nextRevisionDate" to chapter.nextRevisionDate.ifBlank { StudyDateUtils.dateKeyOffset(1) }.take(20),
                "lastRevisedDate" to chapter.lastRevisedDate.take(20),
                "pdfFilePath" to chapter.pdfFilePath.take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateChapter(chapter: StudyChapter): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chapters/${chapter.id}"
        return try {
            val uid = requireUserId()
            require(chapter.id.isNotBlank()) { "Chapter ID required for update" }
            val ref = userDoc(uid).collection("chapters").document(chapter.id)
            path = ref.path
            val updates = mapOf(
                "subject" to chapter.subject.trim().ifBlank { "Biology" }.take(60),
                "title" to chapter.title.trim().ifBlank { "Untitled Chapter" }.take(120),
                "extractedText" to chapter.extractedText.take(30000),
                "clarityWarning" to chapter.clarityWarning.take(500),
                "importantPoints" to chapter.importantPoints.take(60),
                "chapterSummary" to chapter.chapterSummary.take(6000),
                "revisionNotes" to chapter.revisionNotes.take(6000),
                "mcqs" to chapter.mcqs.take(50).map { it.toMap() },
                "qaItems" to chapter.qaItems.take(50).map { it.toMap() },
                "completed" to chapter.completed,
                "revisionStage" to chapter.revisionStage.coerceIn(0L, 10L),
                "nextRevisionDate" to chapter.nextRevisionDate.take(20),
                "lastRevisedDate" to chapter.lastRevisedDate.take(20),
                "pdfFilePath" to chapter.pdfFilePath.take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markChapterRevised(chapter: StudyChapter): Result<Unit> {
        val nextStage = (chapter.revisionStage + 1L).coerceAtMost(10L)
        val interval = StudyDateUtils.spacedRepetitionIntervalDays(nextStage.toInt())
        val updated = chapter.copy(
            completed = true,
            revisionStage = nextStage,
            lastRevisedDate = StudyDateUtils.todayKey(),
            nextRevisionDate = StudyDateUtils.dateKeyOffset(interval)
        )
        return updateChapter(updated)
    }

    suspend fun deleteChapter(chapterId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chapters/$chapterId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("chapters").document(chapterId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- SCHEDULES & ALARMS ---

    suspend fun saveSchedule(schedule: StudySchedule): Result<StudySchedule> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/schedules"
        val isNew = schedule.id.isBlank()
        return try {
            val uid = requireUserId()
            val ref = if (isNew) {
                userDoc(uid).collection("schedules").document()
            } else {
                userDoc(uid).collection("schedules").document(schedule.id)
            }
            path = ref.path
            val reqCode = if (schedule.alarmRequestCode in 1L..2_000_000_000L) {
                schedule.alarmRequestCode
            } else {
                ((ref.id.hashCode().toLong() and 0x7FFFFFFFL) % 1_000_000L + 1000L)
            }
            val safeSubject = schedule.subject.trim().take(60).ifBlank { "Biology" }
            val safeChapter = schedule.chapterTitle.trim().take(120).ifBlank { "Study Session" }
            val safeRepeat = RepeatMode.fromRaw(schedule.repeatMode).name
            val safeStatus = schedule.status.uppercase()
                .takeIf { it in setOf("UPCOMING", "COMPLETED", "MISSED", "SKIPPED") } ?: "UPCOMING"
            val safeDate = schedule.scheduledDate.trim().ifBlank { StudyDateUtils.todayKey() }.take(20)

            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "subject" to safeSubject,
                    "chapterTitle" to safeChapter,
                    "dayOfWeek" to schedule.dayOfWeek.coerceIn(0L, 7L),
                    "scheduledDate" to safeDate,
                    "hour" to schedule.hour.coerceIn(0L, 23L),
                    "minute" to schedule.minute.coerceIn(0L, 59L),
                    "durationMinutes" to schedule.durationMinutes.coerceIn(5L, 360L),
                    "breakMinutes" to schedule.breakMinutes.coerceIn(0L, 60L),
                    "repeatMode" to safeRepeat,
                    "alarmEnabled" to schedule.alarmEnabled,
                    "alarmRequestCode" to reqCode,
                    "status" to safeStatus,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "subject" to safeSubject,
                    "chapterTitle" to safeChapter,
                    "dayOfWeek" to schedule.dayOfWeek.coerceIn(0L, 7L),
                    "scheduledDate" to safeDate,
                    "hour" to schedule.hour.coerceIn(0L, 23L),
                    "minute" to schedule.minute.coerceIn(0L, 59L),
                    "durationMinutes" to schedule.durationMinutes.coerceIn(5L, 360L),
                    "breakMinutes" to schedule.breakMinutes.coerceIn(0L, 60L),
                    "repeatMode" to safeRepeat,
                    "alarmEnabled" to schedule.alarmEnabled,
                    "alarmRequestCode" to reqCode,
                    "status" to safeStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(
                schedule.copy(
                    id = ref.id,
                    userId = uid,
                    subject = safeSubject,
                    chapterTitle = safeChapter,
                    repeatMode = safeRepeat,
                    status = safeStatus,
                    scheduledDate = safeDate,
                    alarmRequestCode = reqCode
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val op = if (isNew) OperationType.CREATE else OperationType.UPDATE
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    suspend fun updateScheduleStatus(scheduleId: String, status: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/schedules/$scheduleId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("schedules").document(scheduleId)
            path = ref.path
            val safeStatus = status.uppercase()
                .takeIf { it in setOf("UPCOMING", "COMPLETED", "MISSED", "SKIPPED") } ?: "UPCOMING"
            ref.update(
                mapOf(
                    "status" to safeStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSchedule(scheduleId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/schedules/$scheduleId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("schedules").document(scheduleId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- FOCUS SESSIONS ---

    suspend fun logFocusSession(
        subject: String,
        chapterTitle: String,
        durationMinutes: Int,
        topicCompleted: Boolean
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("sessions").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "subject" to subject.trim().ifBlank { "Biology" }.take(60),
                "chapterTitle" to chapterTitle.trim().take(120),
                "durationMinutes" to durationMinutes.coerceIn(1, 600).toLong(),
                "topicCompleted" to topicCompleted,
                "dateKey" to StudyDateUtils.todayKey(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- MISTAKE NOTEBOOK ---

    suspend fun saveMistake(mistake: MistakeItem): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/mistakes"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("mistakes").document()
            path = ref.path
            val safeOptions = mistake.options.map { it.trim() }.filter { it.isNotBlank() }.take(6)
                .let { if (it.size >= 2) it else listOf("Option A", "Option B") }
            val safeDifficulty = mistake.difficulty.uppercase()
                .takeIf { it in setOf("EASY", "MEDIUM", "DIFFICULT") } ?: "MEDIUM"
            val payload = mapOf(
                "userId" to uid,
                "subject" to mistake.subject.trim().take(60).ifBlank { "Biology" },
                "chapterTitle" to mistake.chapterTitle.trim().take(120).ifBlank { "General" },
                "topic" to mistake.topic.trim().take(100),
                "question" to mistake.question.trim().take(1000).ifBlank { "Practice Question" },
                "options" to safeOptions,
                "correctIndex" to mistake.correctIndex.coerceIn(0L, (safeOptions.lastIndex).toLong()),
                "selectedIndex" to mistake.selectedIndex.coerceIn(0L, (safeOptions.lastIndex).toLong()),
                "explanation" to mistake.explanation.take(2000),
                "difficulty" to safeDifficulty,
                "mastered" to false,
                "reviewCount" to 0L,
                "nextRevisionDate" to StudyDateUtils.dateKeyOffset(1),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMistakeMastery(mistake: MistakeItem, mastered: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/mistakes/${mistake.id}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("mistakes").document(mistake.id)
            path = ref.path
            val nextCount = (mistake.reviewCount + 1L).coerceAtMost(500L)
            val nextDate = StudyDateUtils.dateKeyOffset(if (mastered) 14 else 2)
            ref.update(
                mapOf(
                    "mastered" to mastered,
                    "reviewCount" to nextCount,
                    "nextRevisionDate" to nextDate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMistake(mistakeId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/mistakes/$mistakeId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("mistakes").document(mistakeId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- MOCK TESTS ---

    suspend fun saveMockTestRecord(record: MockTestRecord): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/mock_tests"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("mock_tests").document()
            path = ref.path
            val safeMode = record.mode.uppercase()
                .takeIf { it in setOf("CHAPTER", "SUBJECT", "RANDOM", "TIMED_MOCK") } ?: "CHAPTER"
            val payload = mapOf(
                "userId" to uid,
                "title" to record.title.trim().take(120).ifBlank { "MCQ Practice" },
                "subject" to record.subject.trim().take(60).ifBlank { "All Subjects" },
                "mode" to safeMode,
                "totalQuestions" to record.totalQuestions.coerceIn(1L, 500L),
                "correctCount" to record.correctCount.coerceIn(0L, 500L),
                "wrongCount" to record.wrongCount.coerceIn(0L, 500L),
                "durationSeconds" to record.durationSeconds.coerceIn(0L, 36000L),
                "weakTopics" to record.weakTopics.distinct().take(30),
                "dateKey" to StudyDateUtils.todayKey(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- PDF EXPORTS ---

    suspend fun savePdfExportRecord(record: PdfExportRecord): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/pdf_exports"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("pdf_exports").document()
            path = ref.path
            val safePackageMode = record.packageMode.uppercase()
                .takeIf { it in setOf("MCQS_ONLY", "QA_ONLY", "MCQS_AND_QA", "COMPLETE") } ?: "COMPLETE"
            val payload = mapOf(
                "userId" to uid,
                "title" to record.title.trim().take(150).ifBlank { "Study Package PDF" },
                "subject" to record.subject.trim().take(60).ifBlank { "Biology" },
                "chapterTitle" to record.chapterTitle.trim().take(120).ifBlank { "Chapter" },
                "packageMode" to safePackageMode,
                "fileName" to record.fileName.trim().take(150).ifBlank { "study_package.pdf" },
                "localFilePath" to record.localFilePath.trim().take(400).ifBlank { "study_package.pdf" },
                "pageCount" to record.pageCount.coerceIn(1L, 500L),
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePdfExportRecord(exportId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/pdf_exports/$exportId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("pdf_exports").document(exportId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
