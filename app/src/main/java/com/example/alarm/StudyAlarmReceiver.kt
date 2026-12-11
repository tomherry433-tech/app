package com.example.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.StudySchedule

class StudyAlarmReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_ID = "doctors_study_alarms_channel"
        const val ACTION_TRIGGER_ALARM = "com.example.alarm.ACTION_TRIGGER_ALARM"
        const val ACTION_SNOOZE = "com.example.alarm.ACTION_SNOOZE"
        const val ACTION_DISMISS = "com.example.alarm.ACTION_DISMISS"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val scheduleId = intent.getStringExtra(StudyAlarmScheduler.EXTRA_SCHEDULE_ID).orEmpty()
        val subject = intent.getStringExtra(StudyAlarmScheduler.EXTRA_SUBJECT) ?: "Biology"
        val chapter = intent.getStringExtra(StudyAlarmScheduler.EXTRA_CHAPTER) ?: "Study Session"
        val durationMin = intent.getIntExtra(StudyAlarmScheduler.EXTRA_DURATION_MIN, 45)
        val requestCode = intent.getIntExtra(StudyAlarmScheduler.EXTRA_REQUEST_CODE, 1001)
        val repeatMode = intent.getStringExtra(StudyAlarmScheduler.EXTRA_REPEAT_MODE) ?: "ONCE"
        val hour = intent.getIntExtra(StudyAlarmScheduler.EXTRA_HOUR, 8)
        val minute = intent.getIntExtra(StudyAlarmScheduler.EXTRA_MINUTE, 0)

        when (intent.action) {
            ACTION_SNOOZE -> {
                notificationManager.cancel(requestCode)
                StudyAlarmScheduler.scheduleSnooze(
                    context = context,
                    scheduleId = scheduleId,
                    subject = subject,
                    chapter = chapter,
                    durationMin = durationMin,
                    requestCode = requestCode,
                    snoozeMinutes = 5
                )
                return
            }

            ACTION_DISMISS -> {
                notificationManager.cancel(requestCode)
                return
            }
        }

        ensureChannel(notificationManager)

        val fullScreenIntent = Intent(context, AlarmTriggerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(StudyAlarmScheduler.EXTRA_SCHEDULE_ID, scheduleId)
            putExtra(StudyAlarmScheduler.EXTRA_SUBJECT, subject)
            putExtra(StudyAlarmScheduler.EXTRA_CHAPTER, chapter)
            putExtra(StudyAlarmScheduler.EXTRA_DURATION_MIN, durationMin)
            putExtra(StudyAlarmScheduler.EXTRA_REQUEST_CODE, requestCode)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(StudyAlarmScheduler.EXTRA_SCHEDULE_ID, scheduleId)
            putExtra(StudyAlarmScheduler.EXTRA_SUBJECT, subject)
            putExtra(StudyAlarmScheduler.EXTRA_CHAPTER, chapter)
            putExtra(StudyAlarmScheduler.EXTRA_DURATION_MIN, durationMin)
            putExtra(StudyAlarmScheduler.EXTRA_REQUEST_CODE, requestCode)
            putExtra("from_study_alarm", true)
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            requestCode + 10_000,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = ACTION_SNOOZE
            putExtra(StudyAlarmScheduler.EXTRA_SCHEDULE_ID, scheduleId)
            putExtra(StudyAlarmScheduler.EXTRA_SUBJECT, subject)
            putExtra(StudyAlarmScheduler.EXTRA_CHAPTER, chapter)
            putExtra(StudyAlarmScheduler.EXTRA_DURATION_MIN, durationMin)
            putExtra(StudyAlarmScheduler.EXTRA_REQUEST_CODE, requestCode)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode + 20_000,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = ACTION_DISMISS
            putExtra(StudyAlarmScheduler.EXTRA_REQUEST_CODE, requestCode)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode + 30_000,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Study Time: $subject")
            .setContentText("$chapter • $durationMin min scheduled session")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openAppPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .addAction(0, "Open & Study", openAppPendingIntent)
            .addAction(0, "Snooze 5 min", snoozePendingIntent)
            .addAction(0, "Dismiss", dismissPendingIntent)
            .build()

        notificationManager.notify(requestCode, notification)

        // Auto-reschedule repeating alarms for next occurrence
        if (repeatMode in listOf("DAILY", "WEEKDAYS", "WEEKLY")) {
            StudyAlarmScheduler.scheduleStudyAlarm(
                context,
                StudySchedule(
                    id = scheduleId,
                    subject = subject,
                    chapterTitle = chapter,
                    hour = hour.toLong(),
                    minute = minute.toLong(),
                    durationMinutes = durationMin.toLong(),
                    repeatMode = repeatMode,
                    alarmEnabled = true,
                    alarmRequestCode = requestCode.toLong()
                )
            )
        }
    }

    private fun ensureChannel(nm: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Study Session Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled study session reminders and full-screen alarms"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 250, 500)
                setSound(alarmUri, audioAttrs)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(channel)
        }
    }
}
