package com.example.data.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.MainActivity
import com.example.data.local.AppPreferences
import com.example.data.model.NotificationMode
import com.example.data.model.PrayerName
import com.example.data.prayer.PrayerCalculationEngine
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object PrayerAlarmScheduler {

    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a")

    fun scheduleAllPrayers(context: Context, appPreferences: AppPreferences = AppPreferences(context)) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val tomorrow = today.plusDays(1)

        val todayTimes = computeDayTimes(today, appPreferences)
        val tomorrowTimes = computeDayTimes(tomorrow, appPreferences)

        val fardPrayers = listOf(
            PrayerName.FAJR,
            PrayerName.DHUHR,
            PrayerName.ASR,
            PrayerName.MAGHRIB,
            PrayerName.ISHA
        )

        val delayMins = appPreferences.followUpDelayMinutes.toLong()

        for (prayer in fardPrayers) {
            val mode = appPreferences.getNotificationMode(prayer)
            val prayerRequestCode = 1000 + prayer.ordinal
            val followUpRequestCode = 2000 + prayer.ordinal

            if (mode == NotificationMode.OFF) {
                cancelAlarm(context, alarmManager, prayerRequestCode, PrayerAlarmReceiver.ACTION_PRAYER_TIME)
                cancelAlarm(context, alarmManager, followUpRequestCode, PrayerAlarmReceiver.ACTION_FOLLOWUP_REMINDER)
                continue
            }

            val todayTime = todayTimes[prayer] ?: continue
            val tomorrowTime = tomorrowTimes[prayer] ?: todayTime

            // Trigger at the exact original prayer time (:00 seconds) without skipping imminent prayers
            val todayExact = LocalDateTime.of(today, todayTime).withSecond(0).withNano(0)
            val targetDateTime = if (todayExact.isAfter(now)) {
                todayExact
            } else {
                LocalDateTime.of(tomorrow, tomorrowTime).withSecond(0).withNano(0)
            }

            val triggerMillis = targetDateTime
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()

            val exactTimeLabel = targetDateTime.toLocalTime()
                .format(TIME_FMT)
                .replace("AM", "ص")
                .replace("PM", "م")

            val prayerIntent = Intent(context, PrayerAlarmReceiver::class.java).apply {
                action = PrayerAlarmReceiver.ACTION_PRAYER_TIME
                putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_NAME, prayer.name)
                putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_TIME_TEXT, exactTimeLabel)
            }
            val prayerPending = PendingIntent.getBroadcast(
                context,
                prayerRequestCode,
                prayerIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Intent shown when user taps the system alarm clock icon
            val showAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("OPEN_PRAYER", prayer.name)
            }
            val showAppPending = PendingIntent.getActivity(
                context,
                3000 + prayer.ordinal,
                showAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Use AlarmManager.setAlarmClock so Adhan fires at the EXACT original prayer time
            // even in deep Doze mode, without requiring SCHEDULE_EXACT_ALARM permission.
            try {
                val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerMillis, showAppPending)
                alarmManager.setAlarmClock(alarmClockInfo, prayerPending)
            } catch (e: Exception) {
                Log.w("PrayerAlarmScheduler", "setAlarmClock fallback for $prayer", e)
                try {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerMillis,
                        prayerPending
                    )
                } catch (e2: Exception) {
                    Log.w("PrayerAlarmScheduler", "Unable to schedule alarm for $prayer", e2)
                }
            }

            // Schedule "Did you pray?" follow-up reminder after the exact prayer time
            val followUpTriggerMillis = targetDateTime
                .plusMinutes(delayMins)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()

            val followUpIntent = Intent(context, PrayerAlarmReceiver::class.java).apply {
                action = PrayerAlarmReceiver.ACTION_FOLLOWUP_REMINDER
                putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_NAME, prayer.name)
            }
            val followUpPending = PendingIntent.getBroadcast(
                context,
                followUpRequestCode,
                followUpIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    followUpTriggerMillis,
                    followUpPending
                )
            } catch (e: Exception) {
                Log.w("PrayerAlarmScheduler", "Unable to schedule follow-up for $prayer", e)
            }
        }
    }

    private fun cancelAlarm(context: Context, alarmManager: AlarmManager, requestCode: Int, action: String) {
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            this.action = action
        }
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pending != null) {
            alarmManager.cancel(pending)
            pending.cancel()
        }
    }

    private fun computeDayTimes(date: LocalDate, prefs: AppPreferences): Map<PrayerName, LocalTime> {
        val calculated = PrayerCalculationEngine.calculateTimes(
            date = date,
            latitude = prefs.customLatitude,
            longitude = prefs.customLongitude,
            timezoneOffsetHours = prefs.getEffectiveTimezoneOffset(),
            method = prefs.calculationMethod,
            school = prefs.juristicSchool,
            fajrAdjustmentMins = prefs.getPrayerAdjustment(PrayerName.FAJR),
            sunriseAdjustmentMins = prefs.getPrayerAdjustment(PrayerName.SUNRISE),
            dhuhrAdjustmentMins = prefs.getPrayerAdjustment(PrayerName.DHUHR),
            asrAdjustmentMins = prefs.getPrayerAdjustment(PrayerName.ASR),
            maghribAdjustmentMins = prefs.getPrayerAdjustment(PrayerName.MAGHRIB),
            ishaAdjustmentMins = prefs.getPrayerAdjustment(PrayerName.ISHA)
        )
        return mapOf(
            PrayerName.FAJR to calculated.fajr,
            PrayerName.SUNRISE to calculated.sunrise,
            PrayerName.DHUHR to calculated.dhuhr,
            PrayerName.ASR to calculated.asr,
            PrayerName.MAGHRIB to calculated.maghrib,
            PrayerName.ISHA to calculated.isha
        )
    }
}
