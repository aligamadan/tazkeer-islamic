package com.example.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.example.data.audio.AdhanAudioManager
import com.example.data.local.AppPreferences
import com.example.data.model.NotificationMode
import com.example.data.model.PrayerName
import com.example.data.model.PrayerStatus
import java.time.LocalDate

class PrayerAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = AppPreferences(context)
        val prayerNameStr = intent.getStringExtra(EXTRA_PRAYER_NAME)
        val prayerTimeText = intent.getStringExtra(EXTRA_PRAYER_TIME_TEXT)
        val prayer = prayerNameStr?.let {
            try { PrayerName.valueOf(it) } catch (_: Exception) { null }
        }

        when (intent.action) {
            ACTION_PRAYER_TIME -> {
                if (prayer != null) {
                    val mode = prefs.getNotificationMode(prayer)
                    val dedupKey = "${LocalDate.now()}_${prayer.name}"
                    if (mode != NotificationMode.OFF && prefs.lastTriggeredAdhanKey != dedupKey) {
                        prefs.lastTriggeredAdhanKey = dedupKey
                        val wakeLock = acquireShortWakeLock(context)
                        try {
                            PrayerNotificationManager.showPrayerNotification(
                                context = context,
                                prayer = prayer,
                                cityName = prefs.selectedCityName,
                                mode = mode,
                                prayerTimeText = prayerTimeText
                            )
                        } finally {
                            try {
                                if (wakeLock?.isHeld == true) wakeLock.release()
                            } catch (_: Exception) {}
                        }
                    }
                }
                // Schedule next occurrence (tomorrow's exact prayer time) automatically
                PrayerAlarmScheduler.scheduleAllPrayers(context, prefs)
            }

            ACTION_FOLLOWUP_REMINDER -> {
                if (prayer != null) {
                    val alreadyLogged = prefs.getPrayerStatus(LocalDate.now(), prayer) != null
                    if (!alreadyLogged) {
                        PrayerNotificationManager.showFollowUpNotification(
                            context = context,
                            prayer = prayer,
                            userName = prefs.userName
                        )
                    }
                }
            }

            ACTION_STOP_ADHAN -> {
                AdhanAudioManager.getInstance(context).stopAdhan()
                val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
                if (notifId != -1) {
                    PrayerNotificationManager.cancelNotification(context, notifId)
                }
            }

            ACTION_MARK_PRAYED -> {
                AdhanAudioManager.getInstance(context).stopAdhan()
                if (prayer != null) {
                    prefs.recordPrayerStatus(LocalDate.now(), prayer, PrayerStatus.ON_TIME)
                }
                val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
                if (notifId != -1) {
                    PrayerNotificationManager.cancelNotification(context, notifId)
                }
            }
        }
    }

    private fun acquireShortWakeLock(context: Context): PowerManager.WakeLock? {
        return try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return null
            pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Tazkeer::PrayerAlarmWakeLock").apply {
                acquire(15_000L)
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val ACTION_PRAYER_TIME = "com.aistudio.tazkeer.ACTION_PRAYER_TIME"
        const val ACTION_FOLLOWUP_REMINDER = "com.aistudio.tazkeer.ACTION_FOLLOWUP_REMINDER"
        const val ACTION_STOP_ADHAN = "com.aistudio.tazkeer.ACTION_STOP_ADHAN"
        const val ACTION_MARK_PRAYED = "com.aistudio.tazkeer.ACTION_MARK_PRAYED"
        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_PRAYER_TIME_TEXT = "extra_prayer_time_text"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
