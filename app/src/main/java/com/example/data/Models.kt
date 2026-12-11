package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ExamType(val label: String) {
    MDCAT("MDCAT"),
    NEET("NEET"),
    OTHER("Other Medical Exam");

    companion object {
        fun fromRaw(raw: String): ExamType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MDCAT
    }
}

enum class PreferredSlot(val label: String) {
    MORNING("Morning (5 AM - 11 AM)"),
    AFTERNOON("Afternoon (12 PM - 5 PM)"),
    EVENING("Evening (5 PM - 9 PM)"),
    NIGHT("Night Owl (9 PM - 1 AM)"),
    FLEXIBLE("Flexible Schedule");

    companion object {
        fun fromRaw(raw: String): PreferredSlot =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MORNING
    }
}

enum class RepeatMode(val label: String) {
    ONCE("Once"),
    DAILY("Daily"),
    WEEKDAYS("Weekdays"),
    WEEKLY("Weekly");

    companion object {
        fun fromRaw(raw: String): RepeatMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DAILY
    }
}

enum class GenerationMode(val label: String, val subtitle: String) {
    MCQS_ONLY("Option A — Generate MCQs", "Chapter & topic-wise MCQs with answer key and explanations"),
    QA_ONLY("Option B — Questions & Answers", "Short, long, definition & conceptual Q&As with revision points"),
    COMPLETE("Option C — Complete Package", "Important points, MCQs, Q&As, summary & revision notes")
}

enum class PdfPackageMode(val label: String) {
    MCQS_ONLY("MCQs Only"),
    QA_ONLY("Questions & Answers Only"),
    MCQS_AND_QA("MCQs + Questions & Answers"),
    COMPLETE("Complete Study Package")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val examType: String = "MDCAT",
    val subjects: List<String> = listOf("Biology", "Chemistry", "Physics"),
    val targetExamDate: String = "2026-12-31",
    val dailyStudyHours: Double = 4.0,
    val preferredSlot: String = "MORNING",
    val dailyMcqGoal: Long = 50L,
    val onboardingDone: Boolean = false,
    val streakDays: Long = 0L,
    val lastStudyDate: String = "",
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class McqItem(
    val id: String = "",
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Long = 0L,
    val explanation: String = "",
    val difficulty: String = "MEDIUM",
    val topic: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "question" to question,
        "options" to options,
        "correctIndex" to correctIndex,
        "explanation" to explanation,
        "difficulty" to difficulty,
        "topic" to topic
    )
}

@Keep
@IgnoreExtraProperties
data class QaItem(
    val id: String = "",
    val question: String = "",
    val answer: String = "",
    val category: String = "SHORT",
    val topic: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "question" to question,
        "answer" to answer,
        "category" to category,
        "topic" to topic
    )
}

@Keep
@IgnoreExtraProperties
data class StudyChapter(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "Biology",
    val title: String = "",
    val sourceType: String = "PHOTO",
    val pageCount: Long = 1L,
    val extractedText: String = "",
    val clarityWarning: String = "",
    val importantPoints: List<String> = emptyList(),
    val chapterSummary: String = "",
    val revisionNotes: String = "",
    val mcqs: List<McqItem> = emptyList(),
    val qaItems: List<QaItem> = emptyList(),
    val completed: Boolean = false,
    val revisionStage: Long = 0L,
    val nextRevisionDate: String = "",
    val lastRevisedDate: String = "",
    val pdfFilePath: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudySchedule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "Biology",
    val chapterTitle: String = "",
    val dayOfWeek: Long = 0L,
    val scheduledDate: String = "",
    val hour: Long = 8L,
    val minute: Long = 0L,
    val durationMinutes: Long = 45L,
    val breakMinutes: Long = 5L,
    val repeatMode: String = "DAILY",
    val alarmEnabled: Boolean = true,
    val alarmRequestCode: Long = 1001L,
    val status: String = "UPCOMING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FocusSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "Biology",
    val chapterTitle: String = "",
    val durationMinutes: Long = 25L,
    val topicCompleted: Boolean = true,
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MistakeItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "Biology",
    val chapterTitle: String = "",
    val topic: String = "",
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Long = 0L,
    val selectedIndex: Long = 0L,
    val explanation: String = "",
    val difficulty: String = "MEDIUM",
    val mastered: Boolean = false,
    val reviewCount: Long = 0L,
    val nextRevisionDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MockTestRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "All Subjects",
    val mode: String = "CHAPTER",
    val totalQuestions: Long = 0L,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val durationSeconds: Long = 0L,
    val weakTopics: List<String> = emptyList(),
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PdfExportRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "",
    val chapterTitle: String = "",
    val packageMode: String = "COMPLETE",
    val fileName: String = "",
    val localFilePath: String = "",
    val pageCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class PdfExportConfig(
    val packageMode: PdfPackageMode = PdfPackageMode.COMPLETE,
    val maxQuestions: Int = 20,
    val difficultyFilter: String = "ALL",
    val includeStudentName: Boolean = true,
    val includeAnswers: Boolean = true,
    val includeExplanations: Boolean = true,
    val includeImportantPoints: Boolean = true,
    val includeSummary: Boolean = true
)

data class TutorMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val timestampLabel: String
)

object StudyDateUtils {
    private val keyFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val displayFormatter = SimpleDateFormat("dd MMM yyyy", Locale.US)
    private val timeFormatter = SimpleDateFormat("hh:mm a", Locale.US)

    fun todayKey(): String = keyFormatter.format(Date())

    fun dateKeyOffset(daysFromToday: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, daysFromToday)
        return keyFormatter.format(cal.time)
    }

    fun spacedRepetitionIntervalDays(stage: Int): Int = when (stage) {
        0 -> 1
        1 -> 3
        2 -> 7
        3 -> 14
        else -> 30
    }

    fun formatTime(hour: Int, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
        }
        return timeFormatter.format(cal.time)
    }

    fun formatDisplayDate(date: Date = Date()): String = displayFormatter.format(date)

    fun currentDayOfWeekMon1Sun7(): Int {
        val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        return if (dow == Calendar.SUNDAY) 7 else dow - 1
    }

    fun last7DateKeys(): List<Pair<String, String>> {
        val dayFmt = SimpleDateFormat("EEE", Locale.US)
        return (-6..0).map { offset ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
            keyFormatter.format(cal.time) to dayFmt.format(cal.time)
        }
    }
}

val DefaultMedicalSubjects = listOf(
    "Biology",
    "Chemistry",
    "Physics",
    "English",
    "Logical Reasoning",
    "Anatomy",
    "Physiology",
    "Biochemistry"
)
