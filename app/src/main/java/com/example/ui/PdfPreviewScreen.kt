package com.example.ui

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.PdfExportConfig
import com.example.data.PdfPackageMode
import com.example.data.StudyChapter
import com.example.pdf.GeneratedPdfResult
import com.example.pdf.StudyPdfGenerator
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.LavenderBorder
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PdfPreviewScreen(
    chapter: StudyChapter?,
    studentName: String,
    onBack: () -> Unit,
    onGeneratePdf: (StudyChapter, PdfExportConfig, Boolean, (GeneratedPdfResult) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var config by remember { mutableStateOf(PdfExportConfig()) }
    var generatedResult by remember { mutableStateOf<GeneratedPdfResult?>(null) }
    var previewPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isRendering by remember { mutableStateOf(false) }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        val srcFile = generatedResult?.file
        if (destUri != null && srcFile != null && srcFile.exists()) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(destUri)?.use { out ->
                            srcFile.inputStream().use { inp -> inp.copyTo(out) }
                        }
                    }
                    onShowMessage("PDF downloaded to device storage!")
                } catch (e: Exception) {
                    onShowMessage(e.localizedMessage ?: "Failed to download PDF")
                }
            }
        }
    }

    fun renderPreview(saveToLibrary: Boolean) {
        val ch = chapter ?: return
        isRendering = true
        onGeneratePdf(ch, config, saveToLibrary) { result ->
            generatedResult = result
            scope.launch {
                val pages = withContext(Dispatchers.IO) {
                    StudyPdfGenerator.renderPdfFileToBitmaps(result.file, maxPages = 6)
                }
                previewPages = pages
                isRendering = false
            }
        }
    }

    LaunchedEffect(chapter?.id, config) {
        if (chapter != null) {
            renderPreview(saveToLibrary = false)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PDF Preview & Export", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("pdf_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val file = generatedResult?.file
                            if (file != null && file.exists()) {
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Share Study Package PDF"))
                            }
                        },
                        modifier = Modifier.testTag("pdf_share_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share PDF", tint = DeepPurple)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PureWhite)
            )
        },
        containerColor = SoftLavender
    ) { innerPadding ->
        if (chapter == null) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text("Select a chapter to preview its PDF.", color = TextSecondary)
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Customization Panel
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, LavenderBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Customize PDF Study Package", style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PdfPackageMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = config.packageMode == mode,
                                    onClick = { config = config.copy(packageMode = mode) },
                                    label = { Text(mode.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = DeepPurple,
                                        selectedLabelColor = PureWhite
                                    )
                                )
                            }
                        }

                        if (config.packageMode != PdfPackageMode.QA_ONLY) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Max MCQs", style = MaterialTheme.typography.labelLarge, color = RoyalIndigo)
                                Text("${config.maxQuestions} Questions", style = MaterialTheme.typography.labelLarge, color = DeepPurple)
                            }
                            Slider(
                                value = config.maxQuestions.toFloat(),
                                onValueChange = { config = config.copy(maxQuestions = it.roundToInt()) },
                                valueRange = 5f..30f,
                                colors = SliderDefaults.colors(thumbColor = DeepPurple, activeTrackColor = DeepPurple)
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("ALL", "EASY", "MEDIUM", "DIFFICULT").forEach { diff ->
                                    FilterChip(
                                        selected = config.difficultyFilter == diff,
                                        onClick = { config = config.copy(difficultyFilter = diff) },
                                        label = { Text(diff.lowercase().replaceFirstChar { it.uppercase() }) }
                                    )
                                }
                            }
                        }

                        PdfToggleRow("Include Student Name ($studentName)", config.includeStudentName) {
                            config = config.copy(includeStudentName = it)
                        }
                        PdfToggleRow("Include Answer Key", config.includeAnswers) {
                            config = config.copy(includeAnswers = it)
                        }
                        PdfToggleRow("Include Explanations", config.includeExplanations) {
                            config = config.copy(includeExplanations = it)
                        }
                        PdfToggleRow("Include Important Points", config.includeImportantPoints) {
                            config = config.copy(includeImportantPoints = it)
                        }
                        PdfToggleRow("Include Chapter Summary & Notes", config.includeSummary) {
                            config = config.copy(includeSummary = it)
                        }
                    }
                }
            }

            // Action Buttons (Download / Save to Library / Refresh)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val name = generatedResult?.fileName ?: "DoctorsStudy_Package.pdf"
                            saveDocumentLauncher.launch(name)
                        },
                        enabled = generatedResult != null && !isRendering,
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(52.dp)
                            .testTag("pdf_download_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download PDF", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { renderPreview(saveToLibrary = true) },
                        enabled = !isRendering,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("pdf_save_library_button")
                    ) {
                        Icon(Icons.Filled.BookmarkAdded, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save")
                    }
                }
            }

            // Live Rendered PDF Pages Preview
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Live Printable Preview (${generatedResult?.pageCount ?: 0} pages)",
                        style = MaterialTheme.typography.titleMedium,
                        color = RoyalIndigo
                    )
                    IconButton(onClick = { renderPreview(saveToLibrary = false) }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh Preview", tint = DeepPurple)
                    }
                }
            }

            if (isRendering) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = DeepPurple)
                    }
                }
            } else {
                itemsIndexed(previewPages) { idx, bmp ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, LavenderBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "PDF preview page ${idx + 1}",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(595f / 842f)
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun PdfToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = RoyalIndigo, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = DeepPurple)
        )
    }
}
