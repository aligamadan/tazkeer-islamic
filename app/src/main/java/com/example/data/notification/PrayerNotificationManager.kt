package com.example.data.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppPreferences
import com.example.data.model.NotificationMode
import com.example.data.model.PrayerName
import com.example.ui.adhan.AdhanAlertActivity

object PrayerNotificationManager {

    const val CHANNEL_ADHAN_ID = "tazkeer_adhan_channel_v2"
    const val CHANNEL_REMINDER_ID = "tazkeer_reminder_channel_v2"
    const val CHANNEL_FOLLOWUP_ID = "tazkeer_followup_channel_v2"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun canUseFullScreenIntent(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.canUseFullScreenIntent() ?: true
        } else {
            true
        }
    }

    fun buildFullScreenIntentSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }
    }

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

            val adhanUri = Uri.parse("android.resource://${context.packageName}/${R.raw.adhan_qatami}")
            val adhanAudioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()

            val adhanChannel = NotificationChannel(
                CHANNEL_ADHAN_ID,
                "مواقيت الصلاة والأذان",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تنبيهات دخول وقت الصلاة بشاشة الأذان الكاملة وصوت الأذان"
                setSound(adhanUri, adhanAudioAttrs)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 250, 400)
                setShowBadge(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                setBypassDnd(true)
            }

            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDER_ID,
                "إشعارات الصلاة الهادئة",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تنبيهات دخول وقت الصلاة بنغمة إشعار هادئة"
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 200, 250)
                setShowBadge(true)
            }

            val followUpChannel = NotificationChannel(
                CHANNEL_FOLLOWUP_ID,
                "متابعة أداء الصلاة (هل صليت؟)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "تذكير لطيف بعد الأذان لمتابعة أداء الفريضة وأذكار ما بعد الصلاة"
                enableVibration(true)
                setShowBadge(true)
            }

            manager.createNotificationChannel(adhanChannel)
            manager.createNotificationChannel(reminderChannel)
            manager.createNotificationChannel(followUpChannel)
        }
    }

    fun showPrayerNotification(
        context: Context,
        prayer: PrayerName,
        cityName: String,
        mode: NotificationMode = NotificationMode.ADHAN,
        notificationId: Int = prayer.ordinal + 100,
        prayerTimeText: String? = null
    ): Boolean {
        createNotificationChannels(context)
        if (!hasNotificationPermission(context)) return false

        val prefs = AppPreferences(context)
        val channelId = if (mode == NotificationMode.ADHAN) CHANNEL_ADHAN_ID else CHANNEL_REMINDER_ID

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("OPEN_PRAYER", prayer.name)
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Full-Screen Lock-Screen Adhan Alert Activity PendingIntent
        val fullScreenIntent = AdhanAlertActivity.createIntent(
            context = context,
            prayer = prayer,
            cityName = cityName,
            prayerTimeText = prayerTimeText,
            notificationId = notificationId,
            autoPlayAdhan = (mode == NotificationMode.ADHAN)
        )
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            notificationId + 900,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action 1: Mark prayed right from notification
        val markPrayedIntent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = PrayerAlarmReceiver.ACTION_MARK_PRAYED
            putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_NAME, prayer.name)
            putExtra(PrayerAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val markPrayedPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 500,
            markPrayedIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action 2: Stop audio / dismiss
        val stopIntent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = PrayerAlarmReceiver.ACTION_STOP_ADHAN
            putExtra(PrayerAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 600,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIcon = try {
            BitmapFactory.decodeResource(context.resources, R.drawable.app_logo_master)
        } catch (_: Exception) { null }

        val timeSuffix = if (!prayerTimeText.isNullOrBlank()) " ($prayerTimeText)" else ""
        val title = "حان الآن موعد صلاة ${prayer.arabicName} — اذهب للصلاة"
        val shortText = "اذهب للصلاة الآن • «حي على الصلاة، حي على الفلاح» بتوقيت $cityName"
        val bigText = "اذهب للصلاة الآن!\n" +
            "«حي على الصلاة، حي على الفلاح»\n" +
            "حان الوقت الأصلي لصلاة ${prayer.arabicName}$timeSuffix بتوقيت $cityName.\n" +
            "قم وتوضأ وأقبل على ربك بخشوع وسكينة، تقبّل الله صلاتك."

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_tazkeer)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(if (mode == NotificationMode.ADHAN && prefs.isFullScreenAdhanEnabled) fullScreenPendingIntent else openPendingIntent)
            .setAutoCancel(true)
            .addAction(0, "صليت الحمد لله ✅", markPrayedPendingIntent)
            .addAction(0, "إيقاف الأذان", stopPendingIntent)

        // Launch full-screen Adhan Alert UI automatically even when screen is locked!
        if (mode == NotificationMode.ADHAN && prefs.isFullScreenAdhanEnabled) {
            builder.setFullScreenIntent(fullScreenPendingIntent, true)
        }

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            val soundUri = if (mode == NotificationMode.ADHAN) {
                Uri.parse("android.resource://${context.packageName}/${R.raw.adhan_qatami}")
            } else {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }
            builder.setSound(soundUri)
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(notificationId, builder.build())
        return true
    }

    fun showFollowUpNotification(
        context: Context,
        prayer: PrayerName,
        userName: String,
        notificationId: Int = prayer.ordinal + 200
    ): Boolean {
        createNotificationChannels(context)
        if (!hasNotificationPermission(context)) return false

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("OPEN_PRAYER", prayer.name)
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val markPrayedIntent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            action = PrayerAlarmReceiver.ACTION_MARK_PRAYED
            putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_NAME, prayer.name)
            putExtra(PrayerAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val markPrayedPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 700,
            markPrayedIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nameGreeting = if (userName.isNotBlank()) " يا $userName" else ""
        val notification = NotificationCompat.Builder(context, CHANNEL_FOLLOWUP_ID)
            .setSmallIcon(R.drawable.ic_stat_tazkeer)
            .setContentTitle("هل صليت صلاة ${prayer.arabicName}$nameGreeting؟")
            .setContentText("سجل صلاتك واقرأ أذكار ما بعد الصلاة لنيل الأجر والسكينة.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openPendingIntent)
            .setAutoCancel(true)
            .addAction(0, "نعم صليت ✅", markPrayedPendingIntent)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(notificationId, notification)
        return true
    }

    fun cancelNotification(context: Context, notificationId: Int) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.cancel(notificationId)
    }
}
