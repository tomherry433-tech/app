package com.example.alarm

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.MainActivity
import com.example.R
import com.example.ui.theme.AlarmMidnightBottom
import com.example.ui.theme.AlarmMidnightTop
import com.example.ui.theme.AlarmPillBg
import com.example.ui.theme.AlarmPillSecondary
import com.example.ui.theme.DoctorsStudyTheme
import com.example.ui.theme.RoyalIndigo

class AlarmTriggerActivity : ComponentActivity() {
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        val scheduleId = intent.getStringExtra(StudyAlarmScheduler.EXTRA_SCHEDULE_ID).orEmpty()
        val subject = intent.getStringExtra(StudyAlarmScheduler.EXTRA_SUBJECT) ?: "Biology"
        val chapter = intent.getStringExtra(StudyAlarmScheduler.EXTRA_CHAPTER) ?: "Study Session"
        val durationMin = intent.getIntExtra(StudyAlarmScheduler.EXTRA_DURATION_MIN, 45)
        val requestCode = intent.getIntExtra(StudyAlarmScheduler.EXTRA_REQUEST_CODE, 1001)

        startAlarmSoundAndVibration()

        setContent {
            DoctorsStudyTheme {
                FullScreenAlarmContent(
                    subject = subject,
                    chapter = chapter,
                    durationMinutes = durationMin,
                    onOpenAndStart = {
                        stopAlarmAndDismissNotification(requestCode)
                        val openMain = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(StudyAlarmScheduler.EXTRA_SCHEDULE_ID, scheduleId)
                            putExtra(StudyAlarmScheduler.EXTRA_SUBJECT, subject)
                            putExtra(StudyAlarmScheduler.EXTRA_CHAPTER, chapter)
                            putExtra(StudyAlarmScheduler.EXTRA_DURATION_MIN, durationMin)
                            putExtra(StudyAlarmScheduler.EXTRA_REQUEST_CODE, requestCode)
                            putExtra("from_study_alarm", true)
                        }
                        startActivity(openMain)
                        finish()
                    },
                    onSnooze = {
                        stopAlarmAndDismissNotification(requestCode)
                        StudyAlarmScheduler.scheduleSnooze(
                            context = this,
                            scheduleId = scheduleId,
                            subject = subject,
                            chapter = chapter,
                            durationMin = durationMin,
                            requestCode = requestCode,
                            snoozeMinutes = 5
                        )
                        finish()
                    },
                    onSkipOrDismiss = {
                        stopAlarmAndDismissNotification(requestCode)
                        finish()
                    }
                )
            }
        }
    }

    private fun startAlarmSoundAndVibration() {
        try {
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(applicationContext, alarmUri)?.apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    isLooping = true
                }
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                play()
            }
            vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            val pattern = longArrayOf(0, 600, 400, 600, 800)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }
        } catch (_: Exception) {
        }
    }

    private fun stopAlarmAndDismissNotification(requestCode: Int) {
        try {
            ringtone?.stop()
            vibrator?.cancel()
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(requestCode)
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            ringtone?.stop()
            vibrator?.cancel()
        } catch (_: Exception) {
        }
    }
}

@Composable
private fun FullScreenAlarmContent(
    subject: String,
    chapter: String,
    durationMinutes: Int,
    onOpenAndStart: () -> Unit,
    onSnooze: () -> Unit,
    onSkipOrDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(AlarmMidnightTop, AlarmMidnightBottom)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_alarm_clock_1797005198958),
                contentDescription = "Ringing study alarm clock",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(210.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "Study Time!",
                style = MaterialTheme.typography.displayLarge.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "$subject — $chapter",
                style = MaterialTheme.typography.titleLarge.copy(
                    color = Color(0xFFE5DAFF),
                    fontWeight = FontWeight.SemiBold
                ),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Scheduled for $durationMinutes minutes. Start your study session now!",
                style = MaterialTheme.typography.bodyLarge.copy(color = Color(0xFFBDB0DC)),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(36.dp))

            Button(
                onClick = onOpenAndStart,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AlarmPillBg,
                    contentColor = RoyalIndigo
                ),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("alarm_open_start_button")
            ) {
                Text(
                    text = "Open App & Start Studying",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onSnooze,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AlarmPillSecondary,
                        contentColor = RoyalIndigo
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("alarm_snooze_button")
                ) {
                    Text("Snooze 5 min", fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = onSkipOrDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF3E296C),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("alarm_skip_button")
                ) {
                    Text("Skip", fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            TextButton(
                onClick = onSkipOrDismiss,
                modifier = Modifier.testTag("alarm_emergency_dismiss_button")
            ) {
                Text(
                    text = "Emergency Dismiss Alarm",
                    color = Color(0xFFBDB0DC),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
