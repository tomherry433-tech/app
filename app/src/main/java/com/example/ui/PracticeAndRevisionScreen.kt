package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.McqItem
import com.example.data.MistakeItem
import com.example.data.StudyChapter
import com.example.data.StudyDateUtils
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LavenderBorder
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintGreen
import com.example.ui.theme.MistLavender
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SoftBlue
import com.example.ui.theme.SoftBlueContainer
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmCoral
import com.example.viewmodel.DoctorsAppUiState
import kotlinx.coroutines.delay

private data class ActiveQuizSession(
    val title: String,
    val subject: String,
    val mode: String,
    val mcqs: List<McqItem>,
    val isTimedMock: Boolean,
    val timeLimitSeconds: Int
)

@Composable
fun PracticeAndRevisionScreen(
    state: DoctorsAppUiState,
    initialTab: Int = 0,
    preselectedChapterId: String? = null,
    onRecordTestResult: (
        title: String,
        subject: String,
        mode: String,
        mcqs: List<McqItem>,
        answers: Map<Int, Int>,
        durationSeconds: Int
    ) -> Unit,
    onMarkChapterRevised: (StudyChapter) -> Unit,
    onToggleMistakeMastered: (MistakeItem, Boolean) -> Unit,
    onDeleteMistake: (String) -> Unit,
    onGoUploadChapter: () -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var activeQuiz by remember { mutableStateOf<ActiveQuizSession?>(null) }

    LaunchedEffect(preselectedChapterId) {
        if (!preselectedChapterId.isNullOrBlank()) {
            val ch = state.chapters.firstOrNull { it.id == preselectedChapterId }
            if (ch != null && ch.mcqs.isNotEmpty()) {
                activeQuiz = ActiveQuizSession(
                    title = ch.title,
                    subject = ch.subject,
                    mode = "CHAPTER",
                    mcqs = ch.mcqs,
                    isTimedMock = false,
                    timeLimitSeconds = ch.mcqs.size * 60
                )
            }
        }
    }

    if (activeQuiz != null) {
        QuizRunnerView(
            session = activeQuiz!!,
            onFinish = { answers, elapsedSec ->
                val q = activeQuiz!!
                onRecordTestResult(q.title, q.subject, q.mode, q.mcqs, answers, elapsedSec)
                activeQuiz = null
            },
            onCancel = { activeQuiz = null }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftLavender)
    ) {
        Surface(color = PureWhite, shadowElevation = 1.dp) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = PureWhite,
                contentColor = DeepPurple
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("MCQ Practice", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("practice_tab_mcqs")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Revision Center", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("practice_tab_revision")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Mistakes (${state.mistakes.count { !it.mastered }})", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("practice_tab_mistakes")
                )
            }
        }

        when (selectedTab) {
            0 -> McqPracticeHub(
                state = state,
                onStartQuiz = { activeQuiz = it },
                onGoUploadChapter = onGoUploadChapter
            )

            1 -> SmartRevisionSection(
                state = state,
                onMarkChapterRevised = onMarkChapterRevised,
                onStartChapterQuiz = { ch ->
                    if (ch.mcqs.isNotEmpty()) {
                        activeQuiz = ActiveQuizSession(
                            title = "Revision: ${ch.title}",
                            subject = ch.subject,
                            mode = "CHAPTER",
                            mcqs = ch.mcqs,
                            isTimedMock = false,
                            timeLimitSeconds = ch.mcqs.size * 60
                        )
                    }
                }
            )

            2 -> MistakeNotebookSection(
                mistakes = state.mistakes,
                onToggleMastered = onToggleMistakeMastered,
                onDeleteMistake = onDeleteMistake
            )
        }
    }
}

@Composable
private fun McqPracticeHub(
    state: DoctorsAppUiState,
    onStartQuiz: (ActiveQuizSession) -> Unit,
    onGoUploadChapter: () -> Unit
) {
    val allMcqs = remember(state.chapters) {
        state.chapters.flatMap { ch -> ch.mcqs.map { ch.subject to it } }
    }
    var selectedSubject by remember { mutableStateOf("All") }
    val subjects = remember(state.chapters) {
        listOf("All") + state.chapters.map { it.subject }.distinct()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("MCQ Practice Center", style = MaterialTheme.typography.headlineSmall, color = RoyalIndigo)
            Text(
                "Practice directly from your analyzed textbook chapters. Incorrect answers automatically save to your Mistake Notebook.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        if (allMcqs.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, LavenderBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Filled.Quiz, contentDescription = null, tint = DeepPurple, modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("No Chapter MCQs Yet", style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Upload a textbook chapter photo or PDF in the Study tab to generate authentic chapter-grounded MCQs (we never use fabricated past papers).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onGoUploadChapter,
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                            modifier = Modifier.testTag("practice_empty_upload_button")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Upload Chapter Now")
                        }
                    }
                }
            }
        } else {
            // Quick Modes: Random Test & Timed Mock Test
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = DeepPurple),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                val pool = allMcqs.map { it.second }.shuffled().take(15)
                                onStartQuiz(
                                    ActiveQuizSession(
                                        title = "Random Medical Quiz",
                                        subject = "Mixed Subjects",
                                        mode = "RANDOM",
                                        mcqs = pool,
                                        isTimedMock = false,
                                        timeLimitSeconds = pool.size * 60
                                    )
                                )
                            }
                            .testTag("practice_random_quiz_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Shuffle, contentDescription = null, tint = PureWhite)
                            Text("Random Test", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                            Text("${minOf(15, allMcqs.size)} shuffled MCQs", style = MaterialTheme.typography.bodySmall, color = MistLavender)
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = SoftBlueContainer),
                        border = BorderStroke(1.dp, SoftBlue.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                val pool = allMcqs.map { it.second }.shuffled().take(20)
                                onStartQuiz(
                                    ActiveQuizSession(
                                        title = "Timed Mock Examination",
                                        subject = "Mixed Subjects",
                                        mode = "TIMED_MOCK",
                                        mcqs = pool,
                                        isTimedMock = true,
                                        timeLimitSeconds = pool.size * 45
                                    )
                                )
                            }
                            .testTag("practice_timed_mock_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Timer, contentDescription = null, tint = SoftBlue)
                            Text("Timed Mock", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                            Text("45s per question", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }

            // Subject Filter
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(subjects) { subj ->
                        FilterChip(
                            selected = selectedSubject == subj,
                            onClick = { selectedSubject = subj },
                            label = { Text(subj) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepPurple,
                                selectedLabelColor = PureWhite
                            )
                        )
                    }
                }
            }

            // Subject-Wise Quick Test Button
            if (selectedSubject != "All") {
                val subjPool = allMcqs.filter { it.first == selectedSubject }.map { it.second }
                if (subjPool.isNotEmpty()) {
                    item {
                        Button(
                            onClick = {
                                onStartQuiz(
                                    ActiveQuizSession(
                                        title = "$selectedSubject Subject Practice",
                                        subject = selectedSubject,
                                        mode = "SUBJECT",
                                        mcqs = subjPool.shuffled(),
                                        isTimedMock = false,
                                        timeLimitSeconds = subjPool.size * 60
                                    )
                                )
                            },
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Practice All $selectedSubject MCQs (${subjPool.size})")
                        }
                    }
                }
            }

            // Chapter-wise Practice List
            val visibleChapters = state.chapters.filter { ch ->
                ch.mcqs.isNotEmpty() && (selectedSubject == "All" || ch.subject == selectedSubject)
            }
            items(visibleChapters, key = { it.id }) { ch ->
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, LavenderBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.subject, style = MaterialTheme.typography.labelMedium, color = DeepPurple)
                            Text(ch.title, style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
                            Text("${ch.mcqs.size} MCQs available", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Button(
                            onClick = {
                                onStartQuiz(
                                    ActiveQuizSession(
                                        title = ch.title,
                                        subject = ch.subject,
                                        mode = "CHAPTER",
                                        mcqs = ch.mcqs,
                                        isTimedMock = false,
                                        timeLimitSeconds = ch.mcqs.size * 60
                                    )
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepPurple)
                        ) {
                            Text("Start")
                        }
                    }
                }
            }
        }

        // Previous Test History
        if (state.mockTests.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.History, contentDescription = null, tint = DeepPurple, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Previous Test History", style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
                }
            }
            items(state.mockTests.take(10), key = { it.id }) { rec ->
                val pct = if (rec.totalQuestions > 0) ((rec.correctCount * 100) / rec.totalQuestions).toInt() else 0
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, LavenderBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(rec.title, style = MaterialTheme.typography.titleSmall, color = RoyalIndigo, modifier = Modifier.weight(1f))
                            Text(
                                "$pct%",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                color = if (pct >= 75) MintGreen else WarmCoral
                            )
                        }
                        Text(
                            "${rec.subject} • ${rec.correctCount}/${rec.totalQuestions} Correct • ${rec.dateKey}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        if (rec.weakTopics.isNotEmpty()) {
                            Text(
                                "Weak topics: ${rec.weakTopics.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RoseError
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

@Composable
private fun QuizRunnerView(
    session: ActiveQuizSession,
    onFinish: (Map<Int, Int>, Int) -> Unit,
    onCancel: () -> Unit
) {
    var currentIndex by remember { mutableIntStateOf(0) }
    val selectedAnswers = remember { mutableStateMapOf<Int, Int>() }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var remainingSec by remember { mutableIntStateOf(session.timeLimitSeconds) }
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(finished) {
        while (!finished) {
            delay(1000L)
            elapsedSec++
            if (session.isTimedMock) {
                remainingSec = (remainingSec - 1).coerceAtLeast(0)
                if (remainingSec == 0) {
                    finished = true
                }
            }
        }
    }

    if (finished) {
        val correctCount = session.mcqs.indices.count { idx ->
            selectedAnswers[idx] == session.mcqs[idx].correctIndex.toInt()
        }
        val pct = if (session.mcqs.isNotEmpty()) (correctCount * 100) / session.mcqs.size else 0
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SoftLavender)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, LavenderBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Test Complete!", style = MaterialTheme.typography.headlineMedium, color = RoyalIndigo)
                    Text(
                        "$pct%",
                        style = MaterialTheme.typography.displayLarge.copy(fontFamily = JetBrainsMono),
                        color = if (pct >= 75) MintGreen else DeepPurple
                    )
                    Text(
                        "$correctCount / ${session.mcqs.size} Correct in ${elapsedSec / 60}m ${elapsedSec % 60}s",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                    Button(
                        onClick = { onFinish(selectedAnswers.toMap(), elapsedSec) },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("quiz_save_result_button")
                    ) {
                        Text("Save Result & Mistakes", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    val mcq = session.mcqs[currentIndex]
    val chosen = selectedAnswers[currentIndex]
    val letters = listOf("A", "B", "C", "D")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftLavender),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(session.title, style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
                    Text(
                        "Question ${currentIndex + 1} / ${session.mcqs.size} • ${mcq.difficulty}",
                        style = MaterialTheme.typography.labelMedium,
                        color = DeepPurple
                    )
                }
                if (session.isTimedMock) {
                    Surface(color = RoseContainer, shape = RoundedCornerShape(12.dp)) {
                        Text(
                            String.format("%02d:%02d", remainingSec / 60, remainingSec % 60),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                            color = RoseError,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                OutlinedButton(onClick = onCancel, shape = RoundedCornerShape(14.dp)) {
                    Text("Exit")
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, LavenderBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${currentIndex + 1}. ${mcq.question}", style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)

                    mcq.options.forEachIndexed { optIdx, text ->
                        val isPicked = chosen == optIdx
                        val isCorrect = optIdx == mcq.correctIndex.toInt()
                        val showFeedback = chosen != null && !session.isTimedMock
                        val bg = when {
                            showFeedback && isCorrect -> MintContainer
                            showFeedback && isPicked && !isCorrect -> RoseContainer
                            isPicked -> MistLavender
                            else -> SoftLavender
                        }
                        val border = when {
                            showFeedback && isCorrect -> MintGreen
                            showFeedback && isPicked && !isCorrect -> RoseError
                            isPicked -> DeepPurple
                            else -> LavenderBorder
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = bg,
                            border = BorderStroke(1.5.dp, border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (chosen == null || session.isTimedMock) {
                                        selectedAnswers[currentIndex] = optIdx
                                    }
                                }
                                .testTag("quiz_option_$optIdx")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(if (isPicked) DeepPurple else PureWhite),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        letters.getOrElse(optIdx) { "${optIdx + 1}" },
                                        color = if (isPicked) PureWhite else RoyalIndigo,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(text, style = MaterialTheme.typography.bodyLarge, color = RoyalIndigo, modifier = Modifier.weight(1f))
                                if (showFeedback && isCorrect) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Correct", tint = MintGreen)
                                } else if (showFeedback && isPicked && !isCorrect) {
                                    Icon(Icons.Filled.Cancel, contentDescription = "Wrong", tint = RoseError)
                                }
                            }
                        }
                    }

                    if (chosen != null && !session.isTimedMock && mcq.explanation.isNotBlank()) {
                        Surface(
                            color = SoftBlueContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Explanation: ${mcq.explanation}",
                                style = MaterialTheme.typography.bodySmall,
                                color = RoyalIndigo,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (currentIndex > 0) {
                    OutlinedButton(
                        onClick = { currentIndex-- },
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) {
                        Text("Previous")
                    }
                }
                Button(
                    onClick = {
                        if (currentIndex < session.mcqs.lastIndex) {
                            currentIndex++
                        } else {
                            finished = true
                        }
                    },
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(52.dp)
                        .testTag("quiz_next_button")
                ) {
                    Text(
                        if (currentIndex < session.mcqs.lastIndex) "Next Question" else "Finish Test",
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun SmartRevisionSection(
    state: DoctorsAppUiState,
    onMarkChapterRevised: (StudyChapter) -> Unit,
    onStartChapterQuiz: (StudyChapter) -> Unit
) {
    val today = StudyDateUtils.todayKey()
    val dueChapters = state.chapters.filter { it.nextRevisionDate.isBlank() || it.nextRevisionDate <= today }
    val upcomingChapters = state.chapters.filter { it.nextRevisionDate.isNotBlank() && it.nextRevisionDate > today }
    val weakTopics = state.mockTests.flatMap { it.weakTopics }.distinct()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Smart Revision Center", style = MaterialTheme.typography.headlineSmall, color = RoyalIndigo)
            Text(
                "Spaced-repetition intervals (1d → 3d → 7d → 14d → 30d) keep high-yield concepts fresh before your exam.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        if (weakTopics.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = RoseContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Weak Topics Detected", style = MaterialTheme.typography.titleSmall, color = RoseError)
                        Text(weakTopics.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = RoyalIndigo)
                    }
                }
            }
        }

        item {
            Text("Due For Revision Today (${dueChapters.size})", style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
        }

        if (dueChapters.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MintContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MintGreen)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("All caught up on revisions today!", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                    }
                }
            }
        } else {
            items(dueChapters, key = { it.id }) { ch ->
                RevisionChapterCard(
                    chapter = ch,
                    isDue = true,
                    onMarkRevised = { onMarkChapterRevised(ch) },
                    onQuickQuiz = { onStartChapterQuiz(ch) }
                )
            }
        }

        if (upcomingChapters.isNotEmpty()) {
            item {
                Text("Scheduled Upcoming Revisions", style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
            }
            items(upcomingChapters, key = { it.id }) { ch ->
                RevisionChapterCard(
                    chapter = ch,
                    isDue = false,
                    onMarkRevised = { onMarkChapterRevised(ch) },
                    onQuickQuiz = { onStartChapterQuiz(ch) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

@Composable
private fun RevisionChapterCard(
    chapter: StudyChapter,
    isDue: Boolean,
    onMarkRevised: () -> Unit,
    onQuickQuiz: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, if (isDue) DeepPurple.copy(alpha = 0.4f) else LavenderBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${chapter.subject} • Stage ${chapter.revisionStage}", style = MaterialTheme.typography.labelMedium, color = DeepPurple)
                Text(
                    if (isDue) "Due Today" else "Next: ${chapter.nextRevisionDate}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDue) WarmCoral else TextSecondary
                )
            }
            Text(chapter.title, style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onMarkRevised,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DeepPurple)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Mark Revised")
                }
                if (chapter.mcqs.isNotEmpty()) {
                    OutlinedButton(onClick = onQuickQuiz, shape = RoundedCornerShape(14.dp)) {
                        Text("Quiz (${chapter.mcqs.size})")
                    }
                }
            }
        }
    }
}

@Composable
private fun MistakeNotebookSection(
    mistakes: List<MistakeItem>,
    onToggleMastered: (MistakeItem, Boolean) -> Unit,
    onDeleteMistake: (String) -> Unit
) {
    val letters = listOf("A", "B", "C", "D")
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Mistake Notebook", style = MaterialTheme.typography.headlineSmall, color = RoyalIndigo)
            Text(
                "Review incorrect MCQs until mastered so you never miss the same concept twice.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        if (mistakes.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, LavenderBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Filled.BookmarkRemove, contentDescription = null, tint = DeepPurple, modifier = Modifier.size(44.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No Mistakes Recorded Yet", style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
                        Text(
                            "Incorrect answers from MCQ practice and mock tests appear here automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(mistakes, key = { it.id }) { m ->
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, if (m.mastered) MintGreen.copy(alpha = 0.4f) else LavenderBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${m.subject} • ${m.topic}", style = MaterialTheme.typography.labelMedium, color = DeepPurple)
                            Surface(
                                color = if (m.mastered) MintContainer else RoseContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    if (m.mastered) "Mastered" else "Needs Review",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (m.mastered) MintGreen else RoseError,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(m.question, style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                        val correctLetter = letters.getOrElse(m.correctIndex.toInt()) { "A" }
                        val correctText = m.options.getOrElse(m.correctIndex.toInt()) { "" }
                        Text("Correct: $correctLetter) $correctText", style = MaterialTheme.typography.bodyMedium, color = MintGreen, fontWeight = FontWeight.SemiBold)
                        if (m.explanation.isNotBlank()) {
                            Text(m.explanation, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onToggleMastered(m, !m.mastered) },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(if (m.mastered) "Move to Review" else "Mark Mastered")
                            }
                            IconButton(onClick = { onDeleteMistake(m.id) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete mistake", tint = RoseError)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}
