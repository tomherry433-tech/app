package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.alarm.StudyAlarmScheduler
import com.example.data.StudyDateUtils
import com.example.data.StudySchedule
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.DeepPurpleDark
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LavenderAccent
import com.example.ui.theme.LavenderBorder
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintGreen
import com.example.ui.theme.MistLavender
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SoftBlue
import com.example.ui.theme.SoftBlueContainer
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmCoral
import com.example.viewmodel.DoctorsAppUiState
import kotlinx.coroutines.delay
import java.util.Calendar

@Composable
fun HomeDashboardScreen(
    state: DoctorsAppUiState,
    onNavigateToUpload: () -> Unit,
    onNavigateToPractice: () -> Unit,
    onNavigateToSchedule: () -> Unit,
    onNavigateToFocus: (subject: String, chapter: String, minutes: Int, scheduleId: String) -> Unit,
    onNavigateToRevision: () -> Unit,
    onNavigateToLibrary: () -> Unit,
    onNavigateToAnalytics: () -> Unit,
    onNavigateToAiTutor: () -> Unit
) {
    val profile = state.profile
    val analytics = state.analytics
    val today = StudyDateUtils.todayKey()
    val greeting = remember {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            h < 12 -> "Good Morning"
            h < 17 -> "Good Afternoon"
            else -> "Good Evening"
        }
    }

    val nextSession: StudySchedule? = remember(state.schedules) {
        state.schedules
            .filter { it.status == "UPCOMING" }
            .minByOrNull {
                StudyAlarmScheduler.computeNextTriggerMillis(
                    it.hour.toInt(),
                    it.minute.toInt(),
                    it.repeatMode,
                    it.dayOfWeek.toInt()
                )
            }
    }

    var countdownMillis by remember { mutableLongStateOf(0L) }
    LaunchedEffect(nextSession) {
        while (nextSession != null) {
            val trigger = StudyAlarmScheduler.computeNextTriggerMillis(
                nextSession.hour.toInt(),
                nextSession.minute.toInt(),
                nextSession.repeatMode,
                nextSession.dayOfWeek.toInt()
            )
            countdownMillis = (trigger - System.currentTimeMillis()).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    val dueRevisions = remember(state.chapters) {
        state.chapters.filter { it.nextRevisionDate.isNotBlank() && it.nextRevisionDate <= today }
    }
    val activeMistakes = remember(state.mistakes) {
        state.mistakes.count { !it.mastered }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftLavender),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Personalized Greeting Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$greeting,",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextSecondary
                    )
                    Text(
                        text = "Future Doctor ${profile?.fullName?.split(" ")?.firstOrNull() ?: ""}".trim() + "!",
                        style = MaterialTheme.typography.headlineMedium,
                        color = RoyalIndigo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${profile?.examType ?: "MDCAT"} Target: ${profile?.targetExamDate ?: "Set Exam Date"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = DeepPurple
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = PureWhite,
                    border = BorderStroke(1.dp, LavenderBorder)
                ) {
                    IconButton(
                        onClick = onNavigateToSchedule,
                        modifier = Modifier.testTag("dashboard_alarm_bell_button")
                    ) {
                        Icon(
                            Icons.Filled.NotificationsActive,
                            contentDescription = "Study Alarms",
                            tint = DeepPurple
                        )
                    }
                }
            }
        }

        // 2. Study Streak Banner + 3D Graduation Books Card (matching mockup)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.45f)
                        .height(112.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(DeepPurpleDark, DeepPurple, LavenderAccent)
                            )
                        )
                        .clickable { onNavigateToAnalytics() }
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(PureWhite.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.LocalFireDepartment,
                                contentDescription = "Study Streak",
                                tint = WarmCoral,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Your Study Streak",
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite.copy(alpha = 0.85f)
                            )
                            Text(
                                text = "${profile?.streakDays ?: 0} Days",
                                style = MaterialTheme.typography.headlineMedium,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Stay consistent!",
                                style = MaterialTheme.typography.labelSmall,
                                color = MistLavender
                            )
                        }
                    }
                }

                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF3ECFF)),
                    border = BorderStroke(1.dp, LavenderBorder),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(112.dp)
                        .clickable { onNavigateToLibrary() }
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_study_stack_1797005199306),
                        contentDescription = "Medical textbooks library",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // 3. Today's Progress Ring + Study Hours Card (matching mockup)
        item {
            val pct = (analytics.dailyProgressFraction * 100).toInt()
            val hrsDone = analytics.todayMinutes / 60.0
            val hrsGoal = profile?.dailyStudyHours ?: 4.0

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, LavenderBorder),
                    modifier = Modifier
                        .weight(1.1f)
                        .clickable { onNavigateToAnalytics() }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(102.dp)) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(
                                    color = MistLavender,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = stroke
                                )
                                drawArc(
                                    color = DeepPurple,
                                    startAngle = -90f,
                                    sweepAngle = (analytics.dailyProgressFraction * 360f).coerceAtLeast(if (pct > 0) 10f else 0f),
                                    useCenter = false,
                                    style = stroke
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                                    color = RoyalIndigo,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Today",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Daily Progress",
                            style = MaterialTheme.typography.labelLarge,
                            color = RoyalIndigo
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, LavenderBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Study Hours", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${String.format("%.1f", hrsDone)}h",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMono),
                                    color = RoyalIndigo,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = " / ${String.format("%.0f", hrsGoal)}h",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, LavenderBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Chapters", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${analytics.completedChapters} Done • ${analytics.pendingChapters} Left",
                                style = MaterialTheme.typography.titleSmall,
                                color = DeepPurple
                            )
                        }
                    }
                }
            }
        }

        // 4. Next Upcoming Study Session & Live Alarm Countdown
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, LavenderBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (nextSession != null) {
                    val hrs = (countdownMillis / 3_600_000L)
                    val mins = (countdownMillis % 3_600_000L) / 60_000L
                    val secs = (countdownMillis % 60_000L) / 1000L
                    val countdownText = String.format("%02dh %02dm %02ds", hrs, mins, secs)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MistLavender),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Alarm, contentDescription = null, tint = DeepPurple, modifier = Modifier.size(28.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Next Study Session", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            Text(
                                text = "${nextSession.subject} — ${nextSession.chapterTitle}",
                                style = MaterialTheme.typography.titleMedium,
                                color = RoyalIndigo,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${StudyDateUtils.formatTime(nextSession.hour.toInt(), nextSession.minute.toInt())} • In $countdownText",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                color = DeepPurple
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onNavigateToFocus(
                                    nextSession.subject,
                                    nextSession.chapterTitle,
                                    nextSession.durationMinutes.toInt(),
                                    nextSession.id
                                )
                            },
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                            modifier = Modifier.testTag("dashboard_start_next_session_button")
                        ) {
                            Text("Start", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MistLavender),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = DeepPurple)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("No Study Alarm Scheduled", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                            Text(
                                "Create a session or auto-generate your timetable",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Button(
                            onClick = onNavigateToSchedule,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("dashboard_plan_now_button")
                        ) {
                            Text("Plan")
                        }
                    }
                }
            }
        }

        // 5. Quick Access Grid (2 rows of 4 cards)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Quick Actions", style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = "Upload Chapter",
                        icon = Icons.Filled.UploadFile,
                        bg = MistLavender,
                        tint = DeepPurple,
                        tag = "quick_upload_chapter",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToUpload
                    )
                    QuickActionTile(
                        title = "MCQ Practice",
                        icon = Icons.Filled.Quiz,
                        bg = SoftBlueContainer,
                        tint = SoftBlue,
                        tag = "quick_mcq_practice",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToPractice
                    )
                    QuickActionTile(
                        title = "Focus Mode",
                        icon = Icons.Filled.Timer,
                        bg = MintContainer,
                        tint = MintGreen,
                        tag = "quick_focus_mode",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToFocus(profile?.subjects?.firstOrNull() ?: "Biology", "Focused Study", 25, "") }
                    )
                    QuickActionTile(
                        title = "AI Tutor",
                        icon = Icons.Filled.AutoAwesome,
                        bg = Color(0xFFFFF1E6),
                        tint = WarmCoral,
                        tag = "quick_ai_tutor",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToAiTutor
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = "Study Plan",
                        icon = Icons.Filled.CalendarMonth,
                        bg = PureWhite,
                        tint = DeepPurple,
                        tag = "quick_study_plan",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToSchedule
                    )
                    QuickActionTile(
                        title = "Revisions",
                        icon = Icons.Filled.Refresh,
                        bg = PureWhite,
                        tint = SoftBlue,
                        tag = "quick_revisions",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToRevision
                    )
                    QuickActionTile(
                        title = "My Library",
                        icon = Icons.Filled.MenuBook,
                        bg = PureWhite,
                        tint = LavenderAccent,
                        tag = "quick_my_library",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToLibrary
                    )
                    QuickActionTile(
                        title = "Analytics",
                        icon = Icons.Filled.BarChart,
                        bg = PureWhite,
                        tint = MintGreen,
                        tag = "quick_analytics",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToAnalytics
                    )
                }
            }
        }

        // 6. Daily MCQ Target & Revision Reminders
        item {
            val mcqGoal = (profile?.dailyMcqGoal ?: 50L).toInt().coerceAtLeast(1)
            val mcqProgress = (analytics.mcqsAttemptedToday.toFloat() / mcqGoal.toFloat()).coerceIn(0f, 1f)

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, LavenderBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Daily MCQ Target", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                        Text(
                            "${analytics.mcqsAttemptedToday} / $mcqGoal MCQs",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                            color = DeepPurple
                        )
                    }
                    LinearProgressIndicator(
                        progress = { mcqProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        color = DeepPurple,
                        trackColor = MistLavender
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${dueRevisions.size} chapter(s) due for spaced revision",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "$activeMistakes mistake(s) to review",
                            style = MaterialTheme.typography.labelMedium,
                            color = WarmCoral,
                            modifier = Modifier.clickable { onNavigateToRevision() }
                        )
                    }
                }
            }
        }

        // 7. Today's Schedule Snapshot
        if (state.schedules.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Today's Schedule", style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
                        Text(
                            "View All >",
                            style = MaterialTheme.typography.labelLarge,
                            color = DeepPurple,
                            modifier = Modifier.clickable { onNavigateToSchedule() }
                        )
                    }
                    state.schedules.take(3).forEach { sched ->
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, LavenderBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (sched.status == "COMPLETED") MintContainer else MistLavender),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (sched.status == "COMPLETED") Icons.Filled.CheckCircle else Icons.Filled.BookmarkAdded,
                                        contentDescription = null,
                                        tint = if (sched.status == "COMPLETED") MintGreen else DeepPurple,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${StudyDateUtils.formatTime(sched.hour.toInt(), sched.minute.toInt())} • ${sched.durationMinutes} min",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = "${sched.subject} — ${sched.chapterTitle}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = RoyalIndigo,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onNavigateToFocus(
                                            sched.subject,
                                            sched.chapterTitle,
                                            sched.durationMinutes.toInt(),
                                            sched.id
                                        )
                                    }
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Start Session", tint = DeepPurple)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    bg: Color,
    tint: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, LavenderBorder),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = RoyalIndigo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
