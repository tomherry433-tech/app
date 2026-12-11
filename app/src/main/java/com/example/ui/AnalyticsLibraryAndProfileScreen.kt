package com.example.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.StudyChapter
import com.example.data.TutorMessage
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LavenderAccent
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
import com.example.viewmodel.DoctorsAppUiState
import java.io.File

// --- 1. PROGRESS & ANALYTICS SCREEN ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressAnalyticsScreen(
    state: DoctorsAppUiState,
    onBack: () -> Unit
) {
    val analytics = state.analytics
    var tabIndex by remember { mutableIntStateOf(0) } // 0 = Overview, 1 = Subject Wise
    val overallScore = remember(analytics) {
        val parts = listOf(
            (analytics.dailyProgressFraction * 100).toInt(),
            analytics.mcqAccuracyPercent,
            analytics.scheduleCompletionPercent
        ).filter { it > 0 }
        if (parts.isEmpty()) 0 else parts.average().toInt()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Progress", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PureWhite)
            )
        },
        containerColor = SoftLavender
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = tabIndex == 0,
                        onClick = { tabIndex = 0 },
                        label = { Text("Overview") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = tabIndex == 1,
                        onClick = { tabIndex = 1 },
                        label = { Text("Subject Wise") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (tabIndex == 0) {
                // Overall Progress Ring Card (matching mockup)
                item {
                    Card(
                        shape = RoundedCornerShape(26.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, LavenderBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(144.dp)) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                                    drawArc(MistLavender, -90f, 360f, false, style = stroke)
                                    drawArc(
                                        DeepPurple,
                                        -90f,
                                        (overallScore / 100f * 360f).coerceAtLeast(if (overallScore > 0) 12f else 0f),
                                        false,
                                        style = stroke
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        "$overallScore%",
                                        style = MaterialTheme.typography.headlineLarge.copy(fontFamily = JetBrainsMono),
                                        color = RoyalIndigo
                                    )
                                    Text("Overall Progress", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                MetricMiniCol("${analytics.totalMinutes / 60}h ${analytics.totalMinutes % 60}m", "Total Time")
                                MetricMiniCol("${analytics.completedChapters}/${analytics.completedChapters + analytics.pendingChapters}", "Chapters")
                                MetricMiniCol("${analytics.mcqAccuracyPercent}%", "MCQ Accuracy")
                            }
                        }
                    }
                }

                // Weekly / Monthly / Streak / Schedule Row
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTileCard("Weekly Study", "${String.format("%.1f", analytics.weeklyMinutes / 60.0)} hrs", Modifier.weight(1f))
                        StatTileCard("Monthly Study", "${String.format("%.1f", analytics.monthlyMinutes / 60.0)} hrs", Modifier.weight(1f))
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTileCard("MCQs Attempted", "${analytics.totalMcqsAttempted}", Modifier.weight(1f))
                        StatTileCard("Schedule Done", "${analytics.scheduleCompletionPercent}%", Modifier.weight(1f))
                    }
                }

                // Weekly Activity Bar Chart (matching mockup)
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, LavenderBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Weekly Activity (Minutes)", style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
                            val maxMins = (analytics.weeklyBarData.maxOfOrNull { it.second } ?: 60).coerceAtLeast(30)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val count = analytics.weeklyBarData.size.coerceAtLeast(1)
                                    val slotW = size.width / count
                                    val barW = (slotW * 0.42f).coerceAtMost(28.dp.toPx())
                                    analytics.weeklyBarData.forEachIndexed { i, (_, mins) ->
                                        val frac = (mins.toFloat() / maxMins.toFloat()).coerceIn(0.06f, 1f)
                                        val barH = size.height * frac
                                        val left = i * slotW + (slotW - barW) / 2f
                                        drawRoundRect(
                                            color = if (mins > 0) DeepPurple else MistLavender,
                                            topLeft = Offset(left, size.height - barH),
                                            size = Size(barW, barH),
                                            cornerRadius = CornerRadius(12f, 12f)
                                        )
                                    }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                analytics.weeklyBarData.forEach { (day, mins) ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(day, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        Text("${mins}m", style = MaterialTheme.typography.labelSmall, color = DeepPurple)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Subject-Wise Breakdown
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, LavenderBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Subject Performance", style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
                            if (analytics.subjectAccuracy.isEmpty()) {
                                Text("Complete MCQ quizzes to see strong & weak subjects.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            } else {
                                analytics.subjectAccuracy.forEach { (subj, acc) ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(subj, style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                                            Text("$acc%", style = MaterialTheme.typography.labelLarge, color = if (acc >= 75) MintGreen else RoseError)
                                        }
                                        LinearProgressIndicator(
                                            progress = { (acc / 100f).coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
                                            color = if (acc >= 75) MintGreen else DeepPurple,
                                            trackColor = MistLavender
                                        )
                                    }
                                }
                            }
                            if (analytics.strongSubjects.isNotEmpty()) {
                                Text("Strong Subjects: ${analytics.strongSubjects.joinToString(", ")}", style = MaterialTheme.typography.labelMedium, color = MintGreen)
                            }
                            if (analytics.weakSubjects.isNotEmpty()) {
                                Text("Needs Focus: ${analytics.weakSubjects.joinToString(", ")}", style = MaterialTheme.typography.labelMedium, color = RoseError)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMiniCol(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono), color = RoyalIndigo, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun StatTileCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, LavenderBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono), color = DeepPurple)
        }
    }
}

// --- 2. MY LIBRARY SCREEN ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyLibraryScreen(
    state: DoctorsAppUiState,
    onBack: () -> Unit,
    onOpenChapterPdf: (String) -> Unit,
    onRenameChapter: (StudyChapter, String) -> Unit,
    onDeleteChapter: (String) -> Unit,
    onDeletePdfRecord: (String) -> Unit,
    onOpenMistakes: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var filterTab by remember { mutableIntStateOf(0) } // 0=Chapters, 1=PDFs, 2=Mock History
    var renamingChapter by remember { mutableStateOf<StudyChapter?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Library", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PureWhite)
            )
        },
        containerColor = SoftLavender
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search chapters, PDFs, or mock tests...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = DeepPurple) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filterTab == 0,
                            onClick = { filterTab = 0 },
                            label = { Text("Chapters (${state.chapters.size})") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterTab == 1,
                            onClick = { filterTab = 1 },
                            label = { Text("PDFs (${state.pdfExports.size})") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterTab == 2,
                            onClick = { filterTab = 2 },
                            label = { Text("Tests (${state.mockTests.size})") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = onOpenMistakes,
                            label = { Text("Mistakes (${state.mistakes.size})") }
                        )
                    }
                }
            }

            when (filterTab) {
                0 -> {
                    val list = state.chapters.filter {
                        searchQuery.isBlank() ||
                            it.title.contains(searchQuery, ignoreCase = true) ||
                            it.subject.contains(searchQuery, ignoreCase = true)
                    }
                    if (list.isEmpty()) {
                        item { EmptyLibraryCard("No matching chapters found.") }
                    } else {
                        items(list, key = { it.id }) { ch ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, LavenderBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${ch.subject} • ${ch.sourceType} (${ch.pageCount}p)", style = MaterialTheme.typography.labelSmall, color = DeepPurple)
                                        Text(ch.title, style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                                        Text("${ch.mcqs.size} MCQs • ${ch.qaItems.size} Q&As", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                    IconButton(onClick = { onOpenChapterPdf(ch.id) }) {
                                        Icon(Icons.Filled.PictureAsPdf, contentDescription = "Export PDF", tint = DeepPurple)
                                    }
                                    IconButton(onClick = { renamingChapter = ch }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Rename", tint = TextSecondary)
                                    }
                                    IconButton(onClick = { onDeleteChapter(ch.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = RoseError)
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    val pdfs = state.pdfExports.filter {
                        searchQuery.isBlank() || it.title.contains(searchQuery, ignoreCase = true)
                    }
                    if (pdfs.isEmpty()) {
                        item { EmptyLibraryCard("No saved study PDFs yet. Export a chapter to save PDFs here.") }
                    } else {
                        items(pdfs, key = { it.id }) { pdf ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, LavenderBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = RoseError, modifier = Modifier.size(30.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pdf.title, style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                                        Text("${pdf.subject} • ${pdf.pageCount} pages", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                    val file = File(pdf.localFilePath)
                                    if (file.exists()) {
                                        TextButton(onClick = {
                                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                            val open = Intent(Intent.ACTION_VIEW).apply {
                                                setDataAndType(uri, "application/pdf")
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(open, "Open PDF"))
                                        }) {
                                            Text("Open")
                                        }
                                    }
                                    IconButton(onClick = { onDeletePdfRecord(pdf.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete PDF", tint = RoseError)
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (state.mockTests.isEmpty()) {
                        item { EmptyLibraryCard("No completed mock tests yet.") }
                    } else {
                        items(state.mockTests, key = { it.id }) { test ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, LavenderBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(test.title, style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                                    Text(
                                        "${test.subject} • ${test.correctCount}/${test.totalQuestions} Correct • ${test.dateKey}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (renamingChapter != null) {
        var newTitle by remember(renamingChapter) { mutableStateOf(renamingChapter!!.title) }
        AlertDialog(
            onDismissRequest = { renamingChapter = null },
            title = { Text("Rename Chapter") },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it.take(120) },
                    label = { Text("Chapter Title") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newTitle.isNotBlank()) {
                        onRenameChapter(renamingChapter!!, newTitle.trim())
                    }
                    renamingChapter = null
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renamingChapter = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EmptyLibraryCard(message: String) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, LavenderBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(28.dp)
        )
    }
}

// --- 3. MULTI-TURN GEMINI AI MEDICAL TUTOR CHAT ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiMedicalTutorScreen(
    messages: List<TutorMessage>,
    streamingText: String?,
    isBusy: Boolean,
    errorText: String?,
    onSendMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    onBack: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streamingText) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("AI Medical Study Tutor", fontWeight = FontWeight.Bold)
                        Text("MDCAT / NEET Concept Coach", style = MaterialTheme.typography.labelSmall, color = DeepPurple)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onClearChat) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Clear chat", tint = DeepPurple)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PureWhite)
            )
        },
        containerColor = SoftLavender
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            // Quick Medical Prompts
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    listOf(
                        "Explain oxidative phosphorylation simply",
                        "Mnemonic for cranial nerves",
                        "Compare mitosis vs meiosis",
                        "Quiz me on acid-base equilibrium"
                    )
                ) { prompt ->
                    FilterChip(
                        selected = false,
                        onClick = { onSendMessage(prompt) },
                        label = { Text(prompt, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (msg.fromUser) 18.dp else 4.dp,
                                bottomEnd = if (msg.fromUser) 4.dp else 18.dp
                            ),
                            color = if (msg.fromUser) DeepPurple else PureWhite,
                            border = if (msg.fromUser) null else BorderStroke(1.dp, LavenderBorder),
                            modifier = Modifier.fillMaxWidth(0.86f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = msg.text,
                                    color = if (msg.fromUser) PureWhite else RoyalIndigo,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = msg.timestampLabel,
                                    color = if (msg.fromUser) MistLavender else TextSecondary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                if (!streamingText.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = PureWhite,
                            border = BorderStroke(1.dp, LavenderBorder),
                            modifier = Modifier.fillMaxWidth(0.86f)
                        ) {
                            Text(
                                text = streamingText,
                                color = RoyalIndigo,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else if (isBusy) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = DeepPurple, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Tutor is thinking...", style = MaterialTheme.typography.bodySmall, color = DeepPurple)
                        }
                    }
                }

                if (!errorText.isNullOrBlank()) {
                    item {
                        Surface(color = RoseContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(errorText, color = RoseError, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            }

            Surface(color = PureWhite, shadowElevation = 4.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Ask any medical exam question...") },
                        singleLine = false,
                        maxLines = 3,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tutor_message_input")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val toSend = input.trim()
                            if (toSend.isNotBlank()) {
                                input = ""
                                onSendMessage(toSend)
                            }
                        },
                        enabled = !isBusy && input.isNotBlank(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("tutor_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                    }
                }
            }
        }
    }
}

// --- 4. PROFILE & SETTINGS SCREEN ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileAndSettingsScreen(
    state: DoctorsAppUiState,
    onUpdateProfile: (
        fullName: String,
        examType: String,
        targetDate: String,
        dailyHours: Double,
        dailyMcqGoal: Long
    ) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenMistakes: () -> Unit,
    onOpenRevision: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenAiTutor: () -> Unit,
    onLogout: () -> Unit
) {
    val profile = state.profile
    var showEditDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftLavender),
        contentPadding = PaddingValues(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profile Header Card (matching mockup)
        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, LavenderBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_welcome_doctor_1797005197505),
                        contentDescription = "Student profile avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CircleShape)
                    )
                    Text(
                        text = profile?.fullName?.ifBlank { "Future Doctor" } ?: "Future Doctor",
                        style = MaterialTheme.typography.headlineSmall,
                        color = RoyalIndigo
                    )
                    Text(
                        text = "${profile?.examType ?: "MDCAT"} Aspirant • Exam: ${profile?.targetExamDate ?: "TBD"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = DeepPurple
                    )
                    OutlinedButton(
                        onClick = { showEditDialog = true },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("profile_edit_button")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit Profile & Goals")
                    }
                }
            }
        }

        // Settings & Vault Menu List
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, LavenderBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    ProfileMenuRow("My Library", "${state.chapters.size} chapters • ${state.pdfExports.size} PDFs", Icons.Filled.MenuBook, onOpenLibrary)
                    ProfileMenuRow("Mistake Notebook", "${state.mistakes.count { !it.mastered }} active mistakes", Icons.Filled.Bookmark, onOpenMistakes)
                    ProfileMenuRow("Smart Revision Center", "Spaced repetition queue", Icons.Filled.Refresh, onOpenRevision)
                    ProfileMenuRow("Study Progress & Analytics", "${state.analytics.mcqAccuracyPercent}% MCQ accuracy", Icons.Filled.BarChart, onOpenAnalytics)
                    ProfileMenuRow("AI Medical Study Tutor", "Concept explanations & Q&A help", Icons.Filled.AutoAwesome, onOpenAiTutor)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MistLavender),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Notifications, contentDescription = null, tint = DeepPurple, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Study Alarm Notifications", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                            Text("Receive scheduled study reminders", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = profile?.notificationsEnabled ?: true,
                            onCheckedChange = onToggleNotifications,
                            colors = SwitchDefaults.colors(checkedTrackColor = DeepPurple)
                        )
                    }

                    ProfileMenuRow("About Doctors Study App", "Study Smart. Stay Consistent. Become a Doctor.", Icons.Filled.Info) {
                        showAboutDialog = true
                    }
                }
            }
        }

        // Sign Out Button
        item {
            OutlinedButton(
                onClick = onLogout,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, RoseError.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("profile_logout_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = RoseError)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out", color = RoseError, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showEditDialog && profile != null) {
        var name by remember { mutableStateOf(profile.fullName) }
        var exam by remember { mutableStateOf(profile.examType) }
        var date by remember { mutableStateOf(profile.targetExamDate) }
        var hrs by remember { mutableStateOf(profile.dailyStudyHours.toString()) }
        var goal by remember { mutableStateOf(profile.dailyMcqGoal.toString()) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Study Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it.take(80) }, label = { Text("Full Name") }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("MDCAT", "NEET", "OTHER").forEach { e ->
                            FilterChip(selected = exam == e, onClick = { exam = e }, label = { Text(e) })
                        }
                    }
                    OutlinedTextField(value = date, onValueChange = { date = it.take(30) }, label = { Text("Target Exam Date") }, singleLine = true)
                    OutlinedTextField(value = hrs, onValueChange = { hrs = it }, label = { Text("Daily Study Hours") }, singleLine = true)
                    OutlinedTextField(value = goal, onValueChange = { goal = it }, label = { Text("Daily MCQ Goal") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateProfile(
                        name.ifBlank { profile.fullName },
                        exam,
                        date.ifBlank { profile.targetExamDate },
                        hrs.toDoubleOrNull()?.coerceIn(0.5, 18.0) ?: profile.dailyStudyHours,
                        goal.toLongOrNull()?.coerceIn(1L, 500L) ?: profile.dailyMcqGoal
                    )
                    showEditDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("Doctors Study App") },
            text = {
                Text(
                    "Study Smart. Stay Consistent. Become a Doctor.\n\n" +
                        "Built for MDCAT, NEET, and medical entrance exam aspirants. Upload textbook chapters to generate MCQs, written Q&As, printable PDFs, smart schedules, real Android study alarms, spaced-repetition reviews, and analytics."
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ProfileMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MistLavender),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = DeepPurple, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextSecondary)
    }
}
