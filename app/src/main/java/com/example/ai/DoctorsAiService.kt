package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.GenerationMode
import com.example.data.McqItem
import com.example.data.QaItem
import com.example.data.StudyChapter
import com.example.data.StudyDateUtils
import com.example.data.StudySchedule
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "DoctorsAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class DoctorsAiService {

    private val mcqSchema = Schema.obj(
        properties = mapOf(
            "question" to Schema.string(description = "Clear MCQ stem grounded strictly in the uploaded textbook material"),
            "options" to Schema.array(items = Schema.string(), description = "Exactly four answer options"),
            "correctIndex" to Schema.integer(description = "Zero-based index (0 to 3) of the single correct option"),
            "explanation" to Schema.string(description = "Educational explanation grounded in the uploaded chapter"),
            "difficulty" to Schema.enumeration(values = listOf("EASY", "MEDIUM", "DIFFICULT")),
            "topic" to Schema.string(description = "Topic or subheading from the chapter")
        )
    )

    private val qaSchema = Schema.obj(
        properties = mapOf(
            "question" to Schema.string(description = "Important written study question based on the uploaded chapter"),
            "answer" to Schema.string(description = "Clear, structured educational answer"),
            "category" to Schema.enumeration(values = listOf("SHORT", "LONG", "DEFINITION", "CONCEPTUAL")),
            "topic" to Schema.string(description = "Topic or subheading from the chapter")
        )
    )

    private val chapterPackageSchema = Schema.obj(
        properties = mapOf(
            "chapterTitle" to Schema.string(description = "Detected chapter title or provided title"),
            "clarityWarning" to Schema.string(description = "Empty string if legible; otherwise clearly warn the student which parts were blurry or unreadable without guessing"),
            "extractedText" to Schema.string(description = "Cleanly organized OCR extracted text by headings from the uploaded pages"),
            "importantPoints" to Schema.array(items = Schema.string(), description = "Key facts, definitions, classifications, and high-yield study points strictly from the source"),
            "chapterSummary" to Schema.string(description = "Concise topic-wise chapter summary"),
            "revisionNotes" to Schema.string(description = "Quick high-yield revision notes and key processes"),
            "mcqs" to Schema.array(items = mcqSchema, description = "Multiple choice questions based strictly on the uploaded chapter"),
            "qaItems" to Schema.array(items = qaSchema, description = "Short, long, definition, and conceptual questions and answers")
        )
    )

    private val timetableSchema = Schema.obj(
        properties = mapOf(
            "sessions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "subject" to Schema.string(),
                        "chapterTitle" to Schema.string(),
                        "hour" to Schema.integer(description = "24-hour clock 5 to 22"),
                        "minute" to Schema.integer(description = "0, 15, 30, or 45"),
                        "durationMinutes" to Schema.integer(description = "25 to 90"),
                        "breakMinutes" to Schema.integer(description = "5 to 15"),
                        "repeatMode" to Schema.enumeration(values = listOf("DAILY", "WEEKDAYS", "WEEKLY", "ONCE"))
                    )
                )
            )
        )
    )

    private val chapterSystemInstruction = content {
        text(
            "You are an expert medical entrance exam educator for MDCAT, NEET, and pre-medical exams. " +
                "STRICT GROUNDING RULES: " +
                "1) Prioritize ONLY the uploaded textbook photos or source text. " +
                "2) NEVER invent medical facts not supported by the uploaded source. " +
                "3) NEVER claim a question is an official past-paper question or guaranteed exam question without evidence in the source. " +
                "4) If any image or passage is blurry, cut off, or unreadable, state that clearly in clarityWarning instead of guessing."
        )
    }

    private val tutorSystemInstruction = content {
        text(
            "You are the Doctors Study App AI Medical Study Tutor helping students prepare for MDCAT, NEET, and medical entrance exams. " +
                "Explain biology, chemistry, physics, and medical concepts clearly with structured bullet points, mnemonics, and quick self-check questions. " +
                "Never invent official past-paper statistics or fabricate textbook citations. Keep answers focused, accurate, encouraging, and concise."
        )
    }

    private fun createStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int = 8192
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = chapterSystemInstruction,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primaryChapterModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, chapterPackageSchema, 8192)
    }
    private val fallbackChapterModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, chapterPackageSchema, 8192)
    }

    private val primaryTimetableModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, timetableSchema, 4096)
    }
    private val fallbackTimetableModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, timetableSchema, 4096)
    }

    private val primaryTutorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            systemInstruction = tutorSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }
    private val fallbackTutorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            systemInstruction = tutorSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeChapterPages(
        bitmaps: List<Bitmap>,
        subject: String,
        chapterTitleHint: String,
        sourceType: String,
        generationMode: GenerationMode,
        mcqCount: Int,
        difficulty: String,
        examType: String,
        extraNotes: String = ""
    ): StudyChapter {
        val requestedMcqs = when (generationMode) {
            GenerationMode.QA_ONLY -> 0
            else -> mcqCount.coerceIn(4, 25)
        }
        val requestedQa = when (generationMode) {
            GenerationMode.MCQS_ONLY -> 0
            else -> 8
        }

        val prompt = content {
            bitmaps.take(8).forEach { bmp ->
                image(downscaleForUpload(bmp))
            }
            val difficultyHint = if (difficulty == "MIXED") {
                "mix of EASY, MEDIUM, and DIFFICULT"
            } else {
                "$difficulty difficulty"
            }
            text(
                buildString {
                    appendLine("Analyze the uploaded medical textbook page(s) for $examType preparation.")
                    appendLine("Subject: $subject")
                    if (chapterTitleHint.isNotBlank()) appendLine("Suggested Chapter Title: $chapterTitleHint")
                    if (extraNotes.isNotBlank()) {
                        appendLine("Additional student notes/text provided:")
                        appendLine(extraNotes.take(8000))
                    }
                    appendLine("Tasks:")
                    appendLine("1. Perform careful OCR to extract all readable text organized by headings/topics.")
                    appendLine("2. If any page is blurry, low-resolution, or partially cut off, describe it clearly in clarityWarning instead of guessing.")
                    appendLine("3. Extract 6 to 12 concise important points (definitions, facts, classifications, processes) strictly from the uploaded content.")
                    appendLine("4. Write a clean chapterSummary and actionable revisionNotes.")
                    if (requestedMcqs > 0) {
                        appendLine("5. Generate $requestedMcqs MCQs ($difficultyHint) with exactly 4 options each, 1 correctIndex (0..3), topic tag, and educational explanation strictly grounded in the source.")
                    } else {
                        appendLine("5. Return an empty mcqs array [].")
                    }
                    if (requestedQa > 0) {
                        appendLine("6. Generate $requestedQa written Questions & Answers across SHORT, LONG, DEFINITION, and CONCEPTUAL categories grounded strictly in the source.")
                    } else {
                        appendLine("6. Return an empty qaItems array [].")
                    }
                }
            )
        }

        val jsonStr = runWithFallback(primaryChapterModel, fallbackChapterModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        if (jsonStr.isBlank()) {
            throw IllegalStateException("AI returned an empty analysis. Please try again with clearer photos.")
        }

        return parseChapterJson(
            jsonStr = jsonStr,
            subject = subject,
            fallbackTitle = chapterTitleHint,
            sourceType = sourceType,
            pageCount = maxOf(1, bitmaps.size)
        )
    }

    suspend fun regenerateStudySection(
        chapter: StudyChapter,
        section: String,
        mcqCount: Int = 10,
        difficulty: String = "MIXED",
        examType: String = "MDCAT"
    ): StudyChapter {
        val sourceBasis = buildString {
            appendLine("Chapter: ${chapter.title} (${chapter.subject})")
            if (chapter.extractedText.isNotBlank()) {
                appendLine("Extracted Textbook Content:")
                appendLine(chapter.extractedText.take(14000))
            } else {
                appendLine("Important Points:")
                chapter.importantPoints.forEach { appendLine("- $it") }
                appendLine("Summary: ${chapter.chapterSummary}")
            }
        }

        val instruction = when (section) {
            "MCQS" -> "Regenerate $mcqCount fresh MCQs ($difficulty) strictly from this chapter text. Preserve the existing extractedText, summary, revisionNotes, and importantPoints."
            "QA" -> "Regenerate 8 fresh written Questions & Answers (SHORT, LONG, DEFINITION, CONCEPTUAL) strictly from this chapter text."
            else -> "Refresh importantPoints, chapterSummary, and revisionNotes to be ultra-clear and well-organized for $examType revision."
        }

        val jsonStr = runWithFallback(primaryChapterModel, fallbackChapterModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream("$instruction\n\n$sourceBasis").collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        if (jsonStr.isBlank()) throw IllegalStateException("AI returned an empty response.")
        val parsed = parseChapterJson(
            jsonStr = jsonStr,
            subject = chapter.subject,
            fallbackTitle = chapter.title,
            sourceType = chapter.sourceType,
            pageCount = chapter.pageCount.toInt()
        )
        return when (section) {
            "MCQS" -> chapter.copy(mcqs = parsed.mcqs.ifEmpty { chapter.mcqs })
            "QA" -> chapter.copy(qaItems = parsed.qaItems.ifEmpty { chapter.qaItems })
            else -> chapter.copy(
                importantPoints = parsed.importantPoints.ifEmpty { chapter.importantPoints },
                chapterSummary = parsed.chapterSummary.ifBlank { chapter.chapterSummary },
                revisionNotes = parsed.revisionNotes.ifBlank { chapter.revisionNotes }
            )
        }
    }

    suspend fun generateSmartTimetable(
        examType: String,
        targetExamDate: String,
        dailyStudyHours: Double,
        preferredSlot: String,
        subjects: List<String>,
        pendingChapters: List<StudyChapter>,
        dueRevisionChapters: List<StudyChapter>
    ): List<StudySchedule> {
        val prompt = buildString {
            appendLine("Create a realistic, balanced daily study timetable for a $examType student.")
            appendLine("Target Exam Date: $targetExamDate")
            appendLine("Daily Available Study Hours: $dailyStudyHours hours")
            appendLine("Preferred Study Slot: $preferredSlot")
            appendLine("Subjects: ${subjects.joinToString(", ")}")
            if (pendingChapters.isNotEmpty()) {
                appendLine("Pending Chapters to prioritize: ${pendingChapters.take(6).joinToString { "${it.subject}: ${it.title}" }}")
            }
            if (dueRevisionChapters.isNotEmpty()) {
                appendLine("Due Revisions: ${dueRevisionChapters.take(4).joinToString { "${it.subject}: ${it.title}" }}")
            }
            appendLine("Return 3 to 5 focused study sessions (30-60 min each with 5-10 min breaks) fitting within the student's preferred slot and daily hours.")
        }

        val jsonStr = runWithFallback(primaryTimetableModel, fallbackTimetableModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        if (jsonStr.isBlank()) throw IllegalStateException("AI returned an empty timetable.")
        val root = JSONObject(jsonStr)
        val arr = root.optJSONArray("sessions") ?: JSONArray()
        val list = mutableListOf<StudySchedule>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val subj = obj.optString("subject", subjects.firstOrNull() ?: "Biology").take(60)
            val chap = obj.optString("chapterTitle", "$subj Study Session").take(120)
            val hour = obj.optInt("hour", 8 + i * 2).coerceIn(5, 22)
            val minute = obj.optInt("minute", 0).coerceIn(0, 59)
            val duration = obj.optInt("durationMinutes", 45).coerceIn(15, 120)
            val breakMin = obj.optInt("breakMinutes", 5).coerceIn(0, 30)
            val repeat = obj.optString("repeatMode", "DAILY")
                .takeIf { it in listOf("ONCE", "DAILY", "WEEKDAYS", "WEEKLY") } ?: "DAILY"
            list.add(
                StudySchedule(
                    subject = subj,
                    chapterTitle = chap,
                    dayOfWeek = 0L,
                    scheduledDate = StudyDateUtils.todayKey(),
                    hour = hour.toLong(),
                    minute = minute.toLong(),
                    durationMinutes = duration.toLong(),
                    breakMinutes = breakMin.toLong(),
                    repeatMode = repeat,
                    alarmEnabled = true,
                    status = "UPCOMING"
                )
            )
        }
        return list
    }

    suspend fun sendTutorMessageStream(
        history: List<Content>,
        userMessage: String,
        onChunk: (String) -> Unit
    ): String {
        return runWithFallback(primaryTutorModel, fallbackTutorModel) { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    private fun parseChapterJson(
        jsonStr: String,
        subject: String,
        fallbackTitle: String,
        sourceType: String,
        pageCount: Int
    ): StudyChapter {
        val obj = JSONObject(jsonStr)
        val title = obj.optString("chapterTitle").ifBlank {
            fallbackTitle.ifBlank { "$subject Chapter Notes" }
        }.take(120)
        val clarityWarning = obj.optString("clarityWarning", "").take(500)
        val extractedText = obj.optString("extractedText", "").take(30000)
        val summary = obj.optString("chapterSummary", "").take(6000)
        val revisionNotes = obj.optString("revisionNotes", "").take(6000)

        val pointsArr = obj.optJSONArray("importantPoints") ?: JSONArray()
        val points = (0 until pointsArr.length())
            .mapNotNull { pointsArr.optString(it).takeIf { s -> s.isNotBlank() } }
            .take(60)

        val mcqsArr = obj.optJSONArray("mcqs") ?: JSONArray()
        val mcqs = mutableListOf<McqItem>()
        for (i in 0 until mcqsArr.length()) {
            val m = mcqsArr.optJSONObject(i) ?: continue
            val qText = m.optString("question").trim()
            if (qText.isBlank()) continue
            val optsArr = m.optJSONArray("options") ?: JSONArray()
            val opts = (0 until optsArr.length()).map { optsArr.optString(it).trim() }.filter { it.isNotBlank() }
            if (opts.size < 2) continue
            val paddedOpts = if (opts.size >= 4) opts.take(4) else opts
            val correctIdx = m.optInt("correctIndex", 0).coerceIn(0, paddedOpts.lastIndex)
            val diff = m.optString("difficulty", "MEDIUM").uppercase()
                .takeIf { it in listOf("EASY", "MEDIUM", "DIFFICULT") } ?: "MEDIUM"
            mcqs.add(
                McqItem(
                    id = UUID.randomUUID().toString().take(8),
                    question = qText,
                    options = paddedOpts,
                    correctIndex = correctIdx.toLong(),
                    explanation = m.optString("explanation", ""),
                    difficulty = diff,
                    topic = m.optString("topic", title)
                )
            )
        }

        val qaArr = obj.optJSONArray("qaItems") ?: JSONArray()
        val qaItems = mutableListOf<QaItem>()
        for (i in 0 until qaArr.length()) {
            val q = qaArr.optJSONObject(i) ?: continue
            val qText = q.optString("question").trim()
            val aText = q.optString("answer").trim()
            if (qText.isBlank() || aText.isBlank()) continue
            val cat = q.optString("category", "SHORT").uppercase()
                .takeIf { it in listOf("SHORT", "LONG", "DEFINITION", "CONCEPTUAL") } ?: "SHORT"
            qaItems.add(
                QaItem(
                    id = UUID.randomUUID().toString().take(8),
                    question = qText,
                    answer = aText,
                    category = cat,
                    topic = q.optString("topic", title)
                )
            )
        }

        return StudyChapter(
            subject = subject,
            title = title,
            sourceType = sourceType,
            pageCount = pageCount.toLong(),
            extractedText = extractedText,
            clarityWarning = clarityWarning,
            importantPoints = points,
            chapterSummary = summary,
            revisionNotes = revisionNotes,
            mcqs = mcqs,
            qaItems = qaItems,
            completed = false,
            revisionStage = 0L,
            nextRevisionDate = StudyDateUtils.dateKeyOffset(1)
        )
    }

    private fun downscaleForUpload(bitmap: Bitmap, maxEdge: Int = 1400): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = maxOf(w, h)
        if (longest <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
