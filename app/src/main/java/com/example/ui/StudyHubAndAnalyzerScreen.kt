package com.example.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.DefaultMedicalSubjects
import com.example.data.GenerationMode
import com.example.data.StudyChapter
import com.example.pdf.StudyPdfGenerator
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
import com.example.ui.theme.WarmAmber
import com.example.viewmodel.AiTaskState
import com.example.viewmodel.DoctorsAppUiState
import com.example.viewmodel.FocusSessionPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@Composable
fun StudyHubScreen(
    state: DoctorsAppUiState,
    aiTaskState: AiTaskState,
    initialTab: Int,
    focusPreset: FocusSessionPreset,
    onAnalyzeChapter: (
        bitmaps: List<Bitmap>,
        subject: String,
        chapterTitle: String,
        sourceType: String,
        mode: GenerationMode,
        mcqCount: Int,
        difficulty: String,
        extraNotes: String,
        onSaved: (String) -> Unit
    ) -> Unit,
    onRegenerateSection: (StudyChapter, String) -> Unit,
    onUpdateChapter: (StudyChapter) -> Unit,
    onOpenPdfExport: (String) -> Unit,
    onPracticeChapter: (String) -> Unit,
    onCompleteFocusSession: (subject: String, chapter: String, minutes: Int, topicCompleted: Boolean, scheduleId: String) -> Unit,
    onClearAiState: () -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var activeChapterId by remember { mutableStateOf(state.chapters.firstOrNull()?.id.orEmpty()) }

    LaunchedEffect(state.chapters) {
        if (activeChapterId.isBlank() && state.chapters.isNotEmpty()) {
            activeChapterId = state.chapters.first().id
        }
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
                    text = { Text("AI Analyzer", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("study_tab_analyzer")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Packages (${state.chapters.size})", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("study_tab_packages")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Focus Mode", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("study_tab_focus")
                )
            }
        }

        when (selectedTab) {
            0 -> ChapterAnalyzerSection(
                subjects = state.profile?.subjects?.ifEmpty { DefaultMedicalSubjects } ?: DefaultMedicalSubjects,
                aiTaskState = aiTaskState,
                onClearAiState = onClearAiState,
                onAnalyze = { bmps, subj, title, srcType, mode, count, diff, notes ->
                    onAnalyzeChapter(bmps, subj, title, srcType, mode, count, diff, notes) { savedId ->
                        activeChapterId = savedId
                        selectedTab = 1
                    }
                }
            )

            1 -> StudyPackageViewerSection(
                chapters = state.chapters,
                activeChapterId = activeChapterId,
                aiTaskState = aiTaskState,
                onSelectChapter = { activeChapterId = it },
                onRegenerateSection = onRegenerateSection,
                onUpdateChapter = onUpdateChapter,
                onOpenPdfExport = onOpenPdfExport,
                onPracticeChapter = onPracticeChapter,
                onGoUpload = { selectedTab = 0 }
            )

            2 -> FocusModeSection(
                preset = focusPreset,
                subjects = state.profile?.subjects?.ifEmpty { DefaultMedicalSubjects } ?: DefaultMedicalSubjects,
                onLogSession = onCompleteFocusSession
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChapterAnalyzerSection(
    subjects: List<String>,
    aiTaskState: AiTaskState,
    onClearAiState: () -> Unit,
    onAnalyze: (
        bitmaps: List<Bitmap>,
        subject: String,
        chapterTitle: String,
        sourceType: String,
        mode: GenerationMode,
        mcqCount: Int,
        difficulty: String,
        extraNotes: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedSubject by remember { mutableStateOf(subjects.firstOrNull() ?: "Biology") }
    var chapterTitle by remember { mutableStateOf("") }
    var pastedNotes by remember { mutableStateOf("") }
    var sourceType by remember { mutableStateOf("PHOTO") }
    var generationMode by remember { mutableStateOf(GenerationMode.COMPLETE) }
    var mcqCount by remember { mutableIntStateOf(10) }
    var difficulty by remember { mutableStateOf("MIXED") }
    val uploadedBitmaps = remember { mutableStateListOf<Bitmap>() }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    var uploadNotice by remember { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        if (uris.isNotEmpty()) {
            sourceType = "PHOTO"
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    uris.mapNotNull { decodeSampledBitmap(context, it) }
                }
                uploadedBitmaps.addAll(decoded)
                uploadNotice = "Added ${decoded.size} textbook photo(s)."
            }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            sourceType = "PDF"
            scope.launch {
                uploadNotice = "Rendering textbook PDF pages..."
                val pages = withContext(Dispatchers.IO) {
                    StudyPdfGenerator.extractBitmapsFromPdfUri(context, uri, maxPages = 6)
                }
                uploadedBitmaps.addAll(pages)
                uploadNotice = if (pages.isNotEmpty()) {
                    "Loaded ${pages.size} PDF page(s) for AI analysis."
                } else {
                    "Could not read pages from that PDF."
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = tempCameraUri
        if (success && uri != null) {
            sourceType = "PHOTO"
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { decodeSampledBitmap(context, uri) }
                if (bmp != null) {
                    uploadedBitmaps.add(bmp)
                    uploadNotice = "Captured textbook page photo."
                }
            }
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createTempCameraUri(context)
            tempCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            uploadNotice = "Camera permission is required to photograph textbook pages."
        }
    }

    val isAnalyzing = aiTaskState is AiTaskState.Loading

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Upload Textbook Chapter", style = MaterialTheme.typography.headlineSmall, color = RoyalIndigo)
            Text(
                "Upload multiple chapter photos or a textbook PDF. AI extracts text strictly from your source without fabricating exam facts.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        // Upload Dropzone Card (matching mockup)
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.5.dp, LavenderBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MistLavender),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = DeepPurple, modifier = Modifier.size(30.dp))
                    }
                    Text(
                        "Capture or Upload Textbook Pages",
                        style = MaterialTheme.typography.titleMedium,
                        color = RoyalIndigo
                    )
                    Text(
                        "Supported: Camera Photos, Multi-Page Gallery (JPG/PNG), Textbook PDF",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                if (hasCam) {
                                    val uri = createTempCameraUri(context)
                                    tempCameraUri = uri
                                    cameraLauncher.launch(uri)
                                } else {
                                    cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("analyzer_camera_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Camera", style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = {
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("analyzer_gallery_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Photos", style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("analyzer_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("PDF", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (!uploadNotice.isNullOrBlank()) {
                        Text(uploadNotice.orEmpty(), style = MaterialTheme.typography.labelMedium, color = DeepPurple)
                    }

                    if (uploadedBitmaps.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(uploadedBitmaps) { idx, bmp ->
                                Box(modifier = Modifier.size(width = 88.dp, height = 114.dp)) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Uploaded chapter page ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = RoyalIndigo.copy(alpha = 0.85f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(24.dp)
                                            .clickable { uploadedBitmaps.removeAt(idx) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Filled.Close, contentDescription = "Remove page", tint = PureWhite, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Subject, Title & Optional Notes
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, LavenderBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Subject", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        subjects.take(8).forEach { subj ->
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

                    OutlinedTextField(
                        value = chapterTitle,
                        onValueChange = { chapterTitle = it.take(120) },
                        label = { Text("Chapter Title (optional — AI also detects headings)") },
                        placeholder = { Text("e.g., Chapter 5 — Cell Biology & Homeostasis") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("analyzer_chapter_title_input")
                    )

                    OutlinedTextField(
                        value = pastedNotes,
                        onValueChange = {
                            pastedNotes = it.take(8000)
                            if (uploadedBitmaps.isEmpty()) sourceType = "NOTES"
                        },
                        label = { Text("Optional Textbook Passage / Notes") },
                        placeholder = { Text("Paste textbook text here if you don't have a photo handy...") },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("analyzer_notes_input")
                    )
                }
            }
        }

        // Generation Options (Option A / B / C)
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, LavenderBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Study Material Generation Option", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                    GenerationMode.entries.forEach { mode ->
                        val picked = generationMode == mode
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (picked) MistLavender else SoftLavender,
                            border = BorderStroke(if (picked) 1.5.dp else 1.dp, if (picked) DeepPurple else LavenderBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { generationMode = mode }
                                .testTag("analyzer_mode_${mode.name.lowercase()}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(mode.label, style = MaterialTheme.typography.titleSmall, color = if (picked) DeepPurple else RoyalIndigo)
                                Text(mode.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }

                    if (generationMode != GenerationMode.QA_ONLY) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Number of MCQs", style = MaterialTheme.typography.labelLarge, color = RoyalIndigo)
                            Text("$mcqCount MCQs", style = MaterialTheme.typography.labelLarge, color = DeepPurple)
                        }
                        Slider(
                            value = mcqCount.toFloat(),
                            onValueChange = { mcqCount = it.roundToInt() },
                            valueRange = 5f..25f,
                            colors = SliderDefaults.colors(thumbColor = DeepPurple, activeTrackColor = DeepPurple)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("MIXED", "EASY", "MEDIUM", "DIFFICULT").forEach { diff ->
                                FilterChip(
                                    selected = difficulty == diff,
                                    onClick = { difficulty = diff },
                                    label = { Text(diff.lowercase().replaceFirstChar { it.uppercase() }) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = DeepPurple,
                                        selectedLabelColor = PureWhite
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // AI Status / Error
        if (aiTaskState is AiTaskState.Error) {
            item {
                Surface(color = RoseContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = RoseError)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(aiTaskState.message, color = RoseError, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearAiState) { Text("Dismiss") }
                    }
                }
            }
        }

        // Primary CTA
        item {
            Button(
                onClick = {
                    onAnalyze(
                        uploadedBitmaps.toList(),
                        selectedSubject,
                        chapterTitle,
                        sourceType,
                        generationMode,
                        mcqCount,
                        difficulty,
                        pastedNotes
                    )
                },
                enabled = !isAnalyzing && (uploadedBitmaps.isNotEmpty() || pastedNotes.isNotBlank()),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("analyzer_run_button")
            ) {
                if (isAnalyzing) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = PureWhite, strokeWidth = 2.5.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text((aiTaskState as? AiTaskState.Loading)?.statusText ?: "Analyzing...", fontWeight = FontWeight.SemiBold)
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Analyze Chapter", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StudyPackageViewerSection(
    chapters: List<StudyChapter>,
    activeChapterId: String,
    aiTaskState: AiTaskState,
    onSelectChapter: (String) -> Unit,
    onRegenerateSection: (StudyChapter, String) -> Unit,
    onUpdateChapter: (StudyChapter) -> Unit,
    onOpenPdfExport: (String) -> Unit,
    onPracticeChapter: (String) -> Unit,
    onGoUpload: () -> Unit
) {
    val activeChapter = chapters.firstOrNull { it.id == activeChapterId } ?: chapters.firstOrNull()
    var innerSection by remember { mutableIntStateOf(0) } // 0=Points/Notes, 1=MCQs, 2=Q&As
    var mcqDiffFilter by remember { mutableStateOf("ALL") }
    var qaCatFilter by remember { mutableStateOf("ALL") }
    var showEditDialog by remember { mutableStateOf(false) }

    if (activeChapter == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, LavenderBorder)
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = DeepPurple, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("No Analyzed Chapters Yet", style = MaterialTheme.typography.titleLarge, color = RoyalIndigo)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Upload photos of any textbook chapter or a PDF to generate MCQs, Q&As, notes, and printable PDFs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onGoUpload,
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DeepPurple)
                    ) {
                        Text("Upload First Chapter")
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Chapter Switcher
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(chapters, key = { it.id }) { ch ->
                    FilterChip(
                        selected = ch.id == activeChapter.id,
                        onClick = { onSelectChapter(ch.id) },
                        label = { Text("${ch.subject}: ${ch.title.take(22)}") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepPurple,
                            selectedLabelColor = PureWhite
                        )
                    )
                }
            }
        }

        // Clarity Warning Banner if AI flagged unreadable areas
        if (activeChapter.clarityWarning.isNotBlank()) {
            item {
                Surface(
                    color = Color(0xFFFFF6E5),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, WarmAmber),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = WarmAmber)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(activeChapter.clarityWarning, style = MaterialTheme.typography.bodySmall, color = RoyalIndigo)
                    }
                }
            }
        }

        // Header Action Card
        item {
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(activeChapter.subject.uppercase(), style = MaterialTheme.typography.labelMedium, color = DeepPurple)
                            Text(activeChapter.title, style = MaterialTheme.typography.titleLarge, color = RoyalIndigo)
                            Text(
                                "${activeChapter.importantPoints.size} Points • ${activeChapter.mcqs.size} MCQs • ${activeChapter.qaItems.size} Q&As",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit Study Material", tint = DeepPurple)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onOpenPdfExport(activeChapter.id) },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("package_export_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export PDF")
                        }
                        OutlinedButton(
                            onClick = { onPracticeChapter(activeChapter.id) },
                            enabled = activeChapter.mcqs.isNotEmpty(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("package_practice_mcqs_button")
                        ) {
                            Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Practice")
                        }
                    }
                }
            }
        }

        // Inner Section Pills
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Points & Notes", "MCQs (${activeChapter.mcqs.size})", "Q&As (${activeChapter.qaItems.size})").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = innerSection == idx,
                        onClick = { innerSection = idx },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepPurple,
                            selectedLabelColor = PureWhite
                        )
                    )
                }
            }
        }

        if (aiTaskState is AiTaskState.Loading) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = DeepPurple, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(aiTaskState.statusText, style = MaterialTheme.typography.bodySmall, color = DeepPurple)
                }
            }
        }

        when (innerSection) {
            0 -> {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, LavenderBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Important Points", style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
                                TextButton(onClick = { onRegenerateSection(activeChapter, "SUMMARY") }) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Regenerate")
                                }
                            }
                            activeChapter.importantPoints.forEach { pt ->
                                Text("•  $pt", style = MaterialTheme.typography.bodyMedium, color = RoyalIndigo)
                            }
                        }
                    }
                }
                if (activeChapter.chapterSummary.isNotBlank()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, LavenderBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Chapter Summary", style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
                                Text(activeChapter.chapterSummary, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                        }
                    }
                }
                if (activeChapter.revisionNotes.isNotBlank()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MistLavender),
                            border = BorderStroke(1.dp, LavenderBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Revision Notes", style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
                                Text(activeChapter.revisionNotes, style = MaterialTheme.typography.bodyMedium, color = RoyalIndigo)
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("ALL", "EASY", "MEDIUM", "DIFFICULT").forEach { d ->
                                FilterChip(
                                    selected = mcqDiffFilter == d,
                                    onClick = { mcqDiffFilter = d },
                                    label = { Text(d.lowercase().replaceFirstChar { it.uppercase() }) }
                                )
                            }
                        }
                        IconButton(onClick = { onRegenerateSection(activeChapter, "MCQS") }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Regenerate MCQs", tint = DeepPurple)
                        }
                    }
                }
                val filteredMcqs = activeChapter.mcqs.filter { mcqDiffFilter == "ALL" || it.difficulty == mcqDiffFilter }
                itemsIndexed(filteredMcqs) { idx, mcq ->
                    val letters = listOf("A", "B", "C", "D")
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, LavenderBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("MCQ ${idx + 1} • ${mcq.topic}", style = MaterialTheme.typography.labelMedium, color = DeepPurple)
                                Surface(color = MistLavender, shape = RoundedCornerShape(8.dp)) {
                                    Text(mcq.difficulty, style = MaterialTheme.typography.labelSmall, color = DeepPurple, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                }
                            }
                            Text(mcq.question, style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                            mcq.options.forEachIndexed { oIdx, opt ->
                                val isCorrect = oIdx == mcq.correctIndex.toInt()
                                Surface(
                                    color = if (isCorrect) MintContainer else SoftLavender,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${letters.getOrElse(oIdx) { "${oIdx + 1}" }}.  $opt",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isCorrect) MintGreen else RoyalIndigo,
                                            fontWeight = if (isCorrect) FontWeight.SemiBold else FontWeight.Normal,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isCorrect) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = "Correct Answer", tint = MintGreen, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                            if (mcq.explanation.isNotBlank()) {
                                Text("Explanation: ${mcq.explanation}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }

            2 -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            items(listOf("ALL", "SHORT", "LONG", "DEFINITION", "CONCEPTUAL")) { cat ->
                                FilterChip(
                                    selected = qaCatFilter == cat,
                                    onClick = { qaCatFilter = cat },
                                    label = { Text(cat.lowercase().replaceFirstChar { it.uppercase() }) }
                                )
                            }
                        }
                        IconButton(onClick = { onRegenerateSection(activeChapter, "QA") }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Regenerate Q&As", tint = DeepPurple)
                        }
                    }
                }
                val filteredQa = activeChapter.qaItems.filter { qaCatFilter == "ALL" || it.category == qaCatFilter }
                itemsIndexed(filteredQa) { idx, qa ->
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, LavenderBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(color = SoftBlueContainer, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    "${qa.category} • ${qa.topic}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoftBlue,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text("Q${idx + 1}. ${qa.question}", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                            Text("Ans: ${qa.answer}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showEditDialog) {
        var editedTitle by remember(activeChapter) { mutableStateOf(activeChapter.title) }
        var editedSummary by remember(activeChapter) { mutableStateOf(activeChapter.chapterSummary) }
        var editedNotes by remember(activeChapter) { mutableStateOf(activeChapter.revisionNotes) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Study Material") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editedTitle,
                        onValueChange = { editedTitle = it.take(120) },
                        label = { Text("Chapter Title") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editedSummary,
                        onValueChange = { editedSummary = it.take(6000) },
                        label = { Text("Chapter Summary") },
                        minLines = 3,
                        maxLines = 5
                    )
                    OutlinedTextField(
                        value = editedNotes,
                        onValueChange = { editedNotes = it.take(6000) },
                        label = { Text("Revision Notes") },
                        minLines = 3,
                        maxLines = 5
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateChapter(
                        activeChapter.copy(
                            title = editedTitle.ifBlank { activeChapter.title },
                            chapterSummary = editedSummary,
                            revisionNotes = editedNotes
                        )
                    )
                    showEditDialog = false
                }) { Text("Save Changes") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FocusModeSection(
    preset: FocusSessionPreset,
    subjects: List<String>,
    onLogSession: (subject: String, chapter: String, minutes: Int, topicCompleted: Boolean, scheduleId: String) -> Unit
) {
    var selectedSubject by remember(preset) { mutableStateOf(preset.subject) }
    var chapterTitle by remember(preset) { mutableStateOf(preset.chapterTitle) }
    var isBreakMode by remember { mutableStateOf(false) }
    var totalMinutes by remember(preset) { mutableIntStateOf(preset.durationMinutes.coerceIn(5, 120)) }
    var remainingSeconds by remember(totalMinutes, isBreakMode) {
        mutableIntStateOf((if (isBreakMode) 5 else totalMinutes) * 60)
    }
    var running by remember { mutableStateOf(false) }
    var elapsedFocusSeconds by remember { mutableIntStateOf(0) }
    var showCompletionDialog by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
            if (!isBreakMode) elapsedFocusSeconds++
            if (remainingSeconds == 0) {
                running = false
                if (!isBreakMode) {
                    showCompletionDialog = true
                }
            }
        }
    }

    val totalSecs = ((if (isBreakMode) 5 else totalMinutes) * 60).coerceAtLeast(1)
    val progress = 1f - (remainingSeconds.toFloat() / totalSecs.toFloat())
    val mm = remainingSeconds / 60
    val ss = remainingSeconds % 60

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Focus Mode", style = MaterialTheme.typography.headlineMedium, color = RoyalIndigo)
                Text("Stay Focused, Achieve More", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }

        // Circular Countdown Ring (matching mockup)
        item {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(236.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = MistLavender,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke
                    )
                    drawArc(
                        color = if (isBreakMode) MintGreen else DeepPurple,
                        startAngle = -90f,
                        sweepAngle = (progress * 360f).coerceIn(6f, 360f),
                        useCenter = false,
                        style = stroke
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = String.format("%02d:%02d", mm, ss),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = JetBrainsMono,
                            fontSize = 44.sp
                        ),
                        color = RoyalIndigo
                    )
                    Text(
                        text = if (isBreakMode) "Break Time" else "Focus Time",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        // Play / Pause + Reset + Complete Controls
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        running = false
                        remainingSeconds = (if (isBreakMode) 5 else totalMinutes) * 60
                    },
                    shape = CircleShape,
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Reset Timer")
                }

                Button(
                    onClick = { running = !running },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                    modifier = Modifier
                        .size(72.dp)
                        .testTag("focus_play_pause_button")
                ) {
                    Icon(
                        if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (running) "Pause" else "Start",
                        modifier = Modifier.size(34.dp)
                    )
                }

                OutlinedButton(
                    onClick = {
                        running = false
                        showCompletionDialog = true
                    },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("focus_finish_early_button")
                ) {
                    Text("Finish")
                }
            }
        }

        // Break Pill (matching mockup)
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = PureWhite,
                border = BorderStroke(1.dp, LavenderBorder),
                modifier = Modifier.clickable {
                    running = false
                    isBreakMode = !isBreakMode
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Coffee, contentDescription = null, tint = DeepPurple, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBreakMode) "Switch to Focus (${totalMinutes} min)" else "Break: 5 min",
                        style = MaterialTheme.typography.titleSmall,
                        color = RoyalIndigo
                    )
                }
            }
        }

        // Custom Session Duration & Subject Assignment
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, LavenderBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Session Settings", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 25, 45, 60).forEach { mins ->
                            FilterChip(
                                selected = !isBreakMode && totalMinutes == mins,
                                onClick = {
                                    running = false
                                    isBreakMode = false
                                    totalMinutes = mins
                                },
                                label = { Text("${mins}m") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DeepPurple,
                                    selectedLabelColor = PureWhite
                                )
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(subjects.take(8)) { subj ->
                            FilterChip(
                                selected = selectedSubject == subj,
                                onClick = { selectedSubject = subj },
                                label = { Text(subj) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = chapterTitle,
                        onValueChange = { chapterTitle = it.take(120) },
                        label = { Text("Assigned Topic / Chapter") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            Text(
                text = "You can do it! Every focused session brings you closer to becoming a doctor.",
                style = MaterialTheme.typography.bodySmall,
                color = DeepPurple,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showCompletionDialog) {
        val loggedMinutes = maxOf(1, if (elapsedFocusSeconds >= 60) elapsedFocusSeconds / 60 else totalMinutes)
        AlertDialog(
            onDismissRequest = { showCompletionDialog = false },
            title = { Text("Focus Session Complete!") },
            text = {
                Text("Did you complete your assigned topic \"$chapterTitle\" ($selectedSubject)? We will log $loggedMinutes min to your study progress.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onLogSession(selectedSubject, chapterTitle, loggedMinutes, true, preset.scheduleId)
                        elapsedFocusSeconds = 0
                        remainingSeconds = totalMinutes * 60
                        showCompletionDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepPurple)
                ) {
                    Text("Yes, Topic Completed")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onLogSession(selectedSubject, chapterTitle, loggedMinutes, false, preset.scheduleId)
                        elapsedFocusSeconds = 0
                        remainingSeconds = totalMinutes * 60
                        showCompletionDialog = false
                    }
                ) {
                    Text("Still In Progress")
                }
            }
        )
    }
}

private fun createTempCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply { if (!exists()) mkdirs() }
    val file = File(dir, "chapter_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int = 1400): Bitmap? {
    return try {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        val longest = maxOf(opts.outWidth, opts.outHeight)
        while (longest / sample > maxDim) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
    } catch (_: Exception) {
        null
    }
}
