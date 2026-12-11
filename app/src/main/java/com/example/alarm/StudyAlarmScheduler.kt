package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.data.StudySchedule
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

private const val TAG = "StudyAlarmScheduler"
private const val PREFS_NAME = "doctors_study_alarms_store"
private const val KEY_ALARMS_JSON = "saved_alarms_json"

object StudyAlarmScheduler {

    const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
    const val EXTRA_SUBJECT = "extra_subject"
    const val EXTRA_CHAPTER = "extra_chapter"
    const val EXTRA_DURATION_MIN = "extra_duration_min"
    const val EXTRA_REQUEST_CODE = "extra_request_code"
    const val EXTRA_REPEAT_MODE = "extra_repeat_mode"
    const val EXTRA_HOUR = "extra_hour"
    const val EXTRA_MINUTE = "extra_minute"

    fun canScheduleExactAlarms(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else true
    }

    fun scheduleStudyAlarm(context: Context, schedule: StudySchedule): Boolean {
        if (!schedule.alarmEnabled) {
            cancelStudyAlarm(context, schedule.alarmRequestCode.toInt(), schedule.id)
            return false
        }

        val triggerMillis = computeNextTriggerMillis(
            hour = schedule.hour.toInt(),
            minute = schedule.minute.toInt(),
            repeatMode = schedule.repeatMode,
            dayOfWeekMon1Sun7 = schedule.dayOfWeek.toInt()
        )
        persistAlarmLocally(context, schedule)
        return setAlarmAtMillis(
            context = context,
            triggerAtMillis = triggerMillis,
            scheduleId = schedule.id,
            subject = schedule.subject,
            chapter = schedule.chapterTitle,
            durationMin = schedule.durationMinutes.toInt(),
            requestCode = schedule.alarmRequestCode.toInt(),
            repeatMode = schedule.repeatMode,
            hour = schedule.hour.toInt(),
            minute = schedule.minute.toInt()
        )
    }

    fun scheduleSnooze(
        context: Context,
        scheduleId: String,
        subject: String,
        chapter: String,
        durationMin: Int,
        requestCode: Int,
        snoozeMinutes: Int = 5
    ) {
        val triggerAt = System.currentTimeMillis() + snoozeMinutes * 60_000L
        setAlarmAtMillis(
            context = context,
            triggerAtMillis = triggerAt,
            scheduleId = scheduleId,
            subject = subject,
            chapter = chapter,
            durationMin = durationMin,
            requestCode = requestCode + 500_000,
            repeatMode = "ONCE",
            hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
            minute = Calendar.getInstance().get(Calendar.MINUTE)
        )
    }

    fun cancelStudyAlarm(context: Context, requestCode: Int, scheduleId: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, StudyAlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
        removePersistedAlarm(context, scheduleId)
    }

    fun rescheduleAllPersistedAlarms(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ALARMS_JSON, "[]") ?: "[]"
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val schedule = StudySchedule(
                    id = obj.optString("id"),
                    subject = obj.optString("subject", "Biology"),
                    chapterTitle = obj.optString("chapterTitle", "Study Session"),
                    dayOfWeek = obj.optLong("dayOfWeek", 0L),
                    hour = obj.optLong("hour", 8L),
                    minute = obj.optLong("minute", 0L),
                    durationMinutes = obj.optLong("durationMinutes", 45L),
                    repeatMode = obj.optString("repeatMode", "DAILY"),
                    alarmEnabled = true,
                    alarmRequestCode = obj.optLong("alarmRequestCode", 1001L)
                )
                scheduleStudyAlarm(context, schedule)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed rescheduling alarms", e)
        }
    }

    fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        repeatMode: String,
        dayOfWeekMon1Sun7: Int = 0
    ): Long {
        val now = Calendar.getInstance()
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= now.timeInMillis + 1000L) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        if (repeatMode == "WEEKDAYS") {
            while (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
                cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
            ) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
        } else if (repeatMode == "WEEKLY" && dayOfWeekMon1Sun7 in 1..7) {
            val targetCalDow = if (dayOfWeekMon1Sun7 == 7) Calendar.SUNDAY else dayOfWeekMon1Sun7 + 1
            while (cal.get(Calendar.DAY_OF_WEEK) != targetCalDow) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    private fun setAlarmAtMillis(
        context: Context,
        triggerAtMillis: Long,
        scheduleId: String,
        subject: String,
        chapter: String,
        durationMin: Int,
        requestCode: Int,
        repeatMode: String,
        hour: Int,
        minute: Int
    ): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            action = StudyAlarmReceiver.ACTION_TRIGGER_ALARM
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
            putExtra(EXTRA_SUBJECT, subject)
            putExtra(EXTRA_CHAPTER, chapter)
            putExtra(EXTRA_DURATION_MIN, durationMin)
            putExtra(EXTRA_REQUEST_CODE, requestCode)
            putExtra(EXTRA_REPEAT_MODE, repeatMode)
            putExtra(EXTRA_HOUR, hour)
            putExtra(EXTRA_MINUTE, minute)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
            true
        } catch (se: SecurityException) {
            Log.w(TAG, "Exact alarm permission denied; falling back to inexact alarm", se)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            false
        }
    }

    private fun persistAlarmLocally(context: Context, schedule: StudySchedule) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ALARMS_JSON, "[]") ?: "[]"
        val updated = JSONArray()
        try {
            val existing = JSONArray(raw)
            for (i in 0 until existing.length()) {
                val obj = existing.optJSONObject(i) ?: continue
                if (obj.optString("id") != schedule.id) {
                    updated.put(obj)
                }
            }
            updated.put(
                JSONObject().apply {
                    put("id", schedule.id)
                    put("subject", schedule.subject)
                    put("chapterTitle", schedule.chapterTitle)
                    put("dayOfWeek", schedule.dayOfWeek)
                    put("hour", schedule.hour)
                    put("minute", schedule.minute)
                    put("durationMinutes", schedule.durationMinutes)
                    put("repeatMode", schedule.repeatMode)
                    put("alarmRequestCode", schedule.alarmRequestCode)
                }
            )
            prefs.edit().putString(KEY_ALARMS_JSON, updated.toString()).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Failed persisting alarm", e)
        }
    }

    private fun removePersistedAlarm(context: Context, scheduleId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ALARMS_JSON, "[]") ?: "[]"
        val updated = JSONArray()
        try {
            val existing = JSONArray(raw)
            for (i in 0 until existing.length()) {
                val obj = existing.optJSONObject(i) ?: continue
                if (obj.optString("id") != scheduleId) updated.put(obj)
            }
            prefs.edit().putString(KEY_ALARMS_JSON, updated.toString()).apply()
        } catch (_: Exception) {
        }
    }
}
