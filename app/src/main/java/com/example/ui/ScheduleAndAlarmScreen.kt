package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AlarmOff
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.alarm.StudyAlarmScheduler
import com.example.data.DefaultMedicalSubjects
import com.example.data.RepeatMode
import com.example.data.StudyDateUtils
import com.example.data.StudySchedule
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
import com.example.viewmodel.AiTaskState
import com.example.viewmodel.DoctorsAppUiState
import java.util.Calendar
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleAndAlarmScreen(
    state: DoctorsAppUiState,
    aiTaskState: AiTaskState,
    onSaveSchedule: (StudySchedule) -> Unit,
    onDeleteSchedule: (StudySchedule) -> Unit,
    onUpdateStatus: (String, String) -> Unit,
    onGenerateAiTimetable: () -> Unit,
    onStartFocus: (StudySchedule) -> Unit
) {
    val context = LocalContext.current
    val todayDow = remember { StudyDateUtils.currentDayOfWeekMon1Sun7() }
    var selectedDayFilter by remember { mutableIntStateOf(0) } // 0 = All / Today, 1..7 = Mon..Sun
    var editingSchedule by remember { mutableStateOf<StudySchedule?>(null) }
    var showSheet by remember { mutableStateOf(false) }

    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }
    val exactAlarmAllowed = StudyAlarmScheduler.canScheduleExactAlarms(context)

    val dayItems = remember {
        val cal = Calendar.getInstance()
        val mondayOffset = if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) -6 else Calendar.MONDAY - cal.get(Calendar.DAY_OF_WEEK)
        val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        (0..6).map { idx ->
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, mondayOffset + idx) }
            Triple(idx + 1, labels[idx], c.get(Calendar.DAY_OF_MONTH))
        }
    }

    val filteredSchedules = remember(state.schedules, selectedDayFilter) {
        if (selectedDayFilter == 0) {
            state.schedules
        } else {
            state.schedules.filter { sched ->
                sched.repeatMode == "DAILY" ||
                    (sched.repeatMode == "WEEKDAYS" && selectedDayFilter in 1..5) ||
                    sched.dayOfWeek.toInt() == selectedDayFilter ||
                    sched.dayOfWeek == 0L
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftLavender)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Study Schedule", style = MaterialTheme.typography.headlineMedium, color = RoyalIndigo)
                        Text(
                            "${StudyDateUtils.formatDisplayDate()} • Real AlarmManager Reminders",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Button(
                        onClick = {
                            editingSchedule = null
                            showSheet = true
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("schedule_add_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }

            // Permission Helper Banner (Notifications / Exact Alarms)
            if (!hasNotifPermission || !exactAlarmAllowed) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF4E6)),
                        border = BorderStroke(1.dp, WarmCoral.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = WarmCoral)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Enable Alarm Permissions for Reliable Reminders",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = RoyalIndigo
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    OutlinedButton(
                                        onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Text("Allow Notifications")
                                    }
                                }
                                if (!exactAlarmAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    OutlinedButton(
                                        onClick = {
                                            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                                        },
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Text("Allow Exact Alarms")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Weekly Strip
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, LavenderBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                DayPill(
                                    label = "All",
                                    dayNum = "Plan",
                                    selected = selectedDayFilter == 0,
                                    isToday = false,
                                    onClick = { selectedDayFilter = 0 }
                                )
                            }
                            items(dayItems) { (dow, label, dom) ->
                                DayPill(
                                    label = label,
                                    dayNum = dom.toString(),
                                    selected = selectedDayFilter == dow,
                                    isToday = dow == todayDow,
                                    onClick = { selectedDayFilter = dow }
                                )
                            }
                        }
                    }
                }
            }

            // AI Auto Timetable Generator Card
            item {
                val isGenerating = aiTaskState is AiTaskState.Loading
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MistLavender),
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
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(DeepPurple),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = PureWhite)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Smart Timetable Generator", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                            Text(
                                "Auto-build sessions from your exam date, daily hours & pending chapters.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onGenerateAiTimetable,
                            enabled = !isGenerating,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("schedule_auto_generate_button")
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = PureWhite, strokeWidth = 2.dp)
                            } else {
                                Text("Generate")
                            }
                        }
                    }
                }
            }

            // Schedule List
            if (filteredSchedules.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, LavenderBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = DeepPurple, modifier = Modifier.size(44.dp))
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("No Study Sessions Yet", style = MaterialTheme.typography.titleMedium, color = RoyalIndigo)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Tap 'Add' to schedule a session with a real Android study alarm, or let AI generate your timetable.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                items(filteredSchedules, key = { it.id }) { sched ->
                    ScheduleSessionCard(
                        schedule = sched,
                        onStartFocus = { onStartFocus(sched) },
                        onToggleAlarm = { enabled ->
                            onSaveSchedule(sched.copy(alarmEnabled = enabled))
                        },
                        onEdit = {
                            editingSchedule = sched
                            showSheet = true
                        },
                        onReschedule = {
                            onSaveSchedule(
                                sched.copy(
                                    status = "UPCOMING",
                                    scheduledDate = StudyDateUtils.dateKeyOffset(1),
                                    alarmEnabled = true
                                )
                            )
                        },
                        onMarkCompleted = {
                            onUpdateStatus(sched.id, "COMPLETED")
                        },
                        onDelete = { onDeleteSchedule(sched) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showSheet) {
        AddEditScheduleSheet(
            initial = editingSchedule,
            subjects = state.profile?.subjects?.ifEmpty { DefaultMedicalSubjects } ?: DefaultMedicalSubjects,
            chapterSuggestions = state.chapters.map { it.title },
            onDismiss = { showSheet = false },
            onSave = { newSched ->
                if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                onSaveSchedule(newSched)
                showSheet = false
            }
        )
    }
}

@Composable
private fun DayPill(
    label: String,
    dayNum: String,
    selected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit
) {
    val bg = when {
        selected -> DeepPurple
        isToday -> MistLavender
        else -> SoftLavender
    }
    val textColor = if (selected) PureWhite else RoyalIndigo
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) MistLavender else TextSecondary)
        Spacer(modifier = Modifier.height(2.dp))
        Text(dayNum, style = MaterialTheme.typography.titleSmall, color = textColor, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ScheduleSessionCard(
    schedule: StudySchedule,
    onStartFocus: () -> Unit,
    onToggleAlarm: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onReschedule: () -> Unit,
    onMarkCompleted: () -> Unit,
    onDelete: () -> Unit
) {
    val statusBg = when (schedule.status) {
        "COMPLETED" -> MintContainer
        "MISSED", "SKIPPED" -> RoseContainer
        else -> SoftBlueContainer
    }
    val statusColor = when (schedule.status) {
        "COMPLETED" -> MintGreen
        "MISSED", "SKIPPED" -> RoseError
        else -> SoftBlue
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, LavenderBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MistLavender),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (schedule.alarmEnabled) Icons.Filled.Alarm else Icons.Filled.AlarmOff,
                        contentDescription = null,
                        tint = if (schedule.alarmEnabled) DeepPurple else TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = StudyDateUtils.formatTime(schedule.hour.toInt(), schedule.minute.toInt()),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                            color = DeepPurple
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(color = statusBg, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = schedule.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = schedule.subject,
                        style = MaterialTheme.typography.titleMedium,
                        color = RoyalIndigo
                    )
                    Text(
                        text = "${schedule.chapterTitle} • ${schedule.durationMinutes} min (${schedule.breakMinutes} min break) • ${schedule.repeatMode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = schedule.alarmEnabled,
                    onCheckedChange = onToggleAlarm,
                    colors = SwitchDefaults.colors(checkedTrackColor = DeepPurple)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = onStartFocus,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Study", style = MaterialTheme.typography.labelMedium)
                    }
                    if (schedule.status != "COMPLETED") {
                        OutlinedButton(
                            onClick = onMarkCompleted,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp), tint = MintGreen)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Done", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (schedule.status in listOf("MISSED", "SKIPPED")) {
                        TextButton(onClick = onReschedule) {
                            Text("Reschedule", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit Schedule", tint = TextSecondary, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Schedule", tint = RoseError, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddEditScheduleSheet(
    initial: StudySchedule?,
    subjects: List<String>,
    chapterSuggestions: List<String>,
    onDismiss: () -> Unit,
    onSave: (StudySchedule) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var subject by remember { mutableStateOf(initial?.subject ?: subjects.firstOrNull() ?: "Biology") }
    var chapter by remember { mutableStateOf(initial?.chapterTitle ?: chapterSuggestions.firstOrNull() ?: "Chapter 1") }
    var hour by remember { mutableIntStateOf(initial?.hour?.toInt() ?: 8) }
    var minute by remember { mutableIntStateOf(initial?.minute?.toInt() ?: 0) }
    var duration by remember { mutableIntStateOf(initial?.durationMinutes?.toInt() ?: 45) }
    var breakMin by remember { mutableIntStateOf(initial?.breakMinutes?.toInt() ?: 5) }
    var repeatMode by remember { mutableStateOf(RepeatMode.fromRaw(initial?.repeatMode ?: "DAILY")) }
    var alarmEnabled by remember { mutableStateOf(initial?.alarmEnabled ?: true) }
    var showTimePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (initial == null) "Add Study Alarm & Session" else "Edit Study Session",
                style = MaterialTheme.typography.headlineSmall,
                color = RoyalIndigo
            )

            // Subject Chips
            Text("Subject", style = MaterialTheme.typography.labelLarge, color = RoyalIndigo)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                subjects.take(8).forEach { subj ->
                    FilterChip(
                        selected = subject == subj,
                        onClick = { subject = subj },
                        label = { Text(subj) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepPurple,
                            selectedLabelColor = PureWhite
                        )
                    )
                }
            }

            OutlinedTextField(
                value = chapter,
                onValueChange = { chapter = it.take(120) },
                label = { Text("Chapter / Topic") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("alarm_chapter_input")
            )

            // Time Selector Row
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SoftLavender,
                border = BorderStroke(1.dp, LavenderBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showTimePicker = true }
                    .testTag("alarm_time_picker_row")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = DeepPurple)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Alarm Time", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                    }
                    Text(
                        StudyDateUtils.formatTime(hour, minute),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                        color = DeepPurple
                    )
                }
            }

            // Duration & Break
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Study Duration", style = MaterialTheme.typography.labelLarge, color = RoyalIndigo)
                    Text("$duration min (Break: $breakMin min)", style = MaterialTheme.typography.labelLarge, color = DeepPurple)
                }
                Slider(
                    value = duration.toFloat(),
                    onValueChange = { duration = (it / 5f).roundToInt() * 5 },
                    valueRange = 15f..120f,
                    colors = SliderDefaults.colors(thumbColor = DeepPurple, activeTrackColor = DeepPurple)
                )
            }

            // Repeat Mode
            Text("Repeat", style = MaterialTheme.typography.labelLarge, color = RoyalIndigo)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RepeatMode.entries.forEach { mode ->
                    FilterChip(
                        selected = repeatMode == mode,
                        onClick = { repeatMode = mode },
                        label = { Text(mode.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepPurple,
                            selectedLabelColor = PureWhite
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Enable Prominent Study Alarm", style = MaterialTheme.typography.titleSmall, color = RoyalIndigo)
                    Text("Triggers full-screen reminder & alarm tone", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Switch(
                    checked = alarmEnabled,
                    onCheckedChange = { alarmEnabled = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = DeepPurple)
                )
            }

            Button(
                onClick = {
                    val saved = (initial ?: StudySchedule()).copy(
                        subject = subject,
                        chapterTitle = chapter.ifBlank { "$subject Study Session" },
                        hour = hour.toLong(),
                        minute = minute.toLong(),
                        durationMinutes = duration.toLong(),
                        breakMinutes = breakMin.toLong(),
                        repeatMode = repeatMode.name,
                        alarmEnabled = alarmEnabled,
                        scheduledDate = StudyDateUtils.todayKey(),
                        status = "UPCOMING"
                    )
                    onSave(saved)
                },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("alarm_set_save_button")
            ) {
                Text(if (alarmEnabled) "Set Alarm & Save Schedule" else "Save Schedule", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showTimePicker) {
        val tpState = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    hour = tpState.hour
                    minute = tpState.minute
                    showTimePicker = false
                }) { Text("Set Time") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            },
            title = { Text("Select Study Alarm Time") },
            text = { TimePicker(state = tpState) }
        )
    }
}
