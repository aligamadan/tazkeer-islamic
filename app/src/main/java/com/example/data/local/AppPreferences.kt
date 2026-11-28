package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.*
import com.example.data.prayer.CityData
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.TimeZone

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("tazkeer_app_prefs", Context.MODE_PRIVATE)

    var isFirstLaunch: Boolean
        get() = prefs.getBoolean("is_first_launch", true)
        set(value) = prefs.edit().putBoolean("is_first_launch", value).apply()

    var userName: String
        get() = prefs.getString("user_name", "") ?: ""
        set(value) = prefs.edit().putString("user_name", value).apply()

    var selectedCityName: String
        get() = prefs.getString("selected_city", CityData.DEFAULT_CITY.nameArabic) ?: CityData.DEFAULT_CITY.nameArabic
        set(value) = prefs.edit().putString("selected_city", value).apply()

    var customLatitude: Double
        get() = prefs.getString("custom_lat", CityData.DEFAULT_CITY.latitude.toString())?.toDoubleOrNull()
            ?: CityData.DEFAULT_CITY.latitude
        set(value) = prefs.edit().putString("custom_lat", value.toString()).apply()

    var customLongitude: Double
        get() = prefs.getString("custom_lng", CityData.DEFAULT_CITY.longitude.toString())?.toDoubleOrNull()
            ?: CityData.DEFAULT_CITY.longitude
        set(value) = prefs.edit().putString("custom_lng", value.toString()).apply()

    var timezoneOffset: Double
        get() = prefs.getString("timezone_offset", CityData.DEFAULT_CITY.timezoneOffsetHours.toString())?.toDoubleOrNull()
            ?: CityData.DEFAULT_CITY.timezoneOffsetHours
        set(value) = prefs.edit().putString("timezone_offset", value.toString()).apply()

    var calculationMethod: CalculationMethod
        get() {
            val name = prefs.getString("calc_method", CalculationMethod.EGYPTIAN.name)
            return try { CalculationMethod.valueOf(name ?: CalculationMethod.EGYPTIAN.name) }
            catch (e: Exception) { CalculationMethod.EGYPTIAN }
        }
        set(value) = prefs.edit().putString("calc_method", value.name).apply()

    var juristicSchool: JuristicSchool
        get() {
            val name = prefs.getString("juristic_school", JuristicSchool.SHAFI.name)
            return try { JuristicSchool.valueOf(name ?: JuristicSchool.SHAFI.name) }
            catch (e: Exception) { JuristicSchool.SHAFI }
        }
        set(value) = prefs.edit().putString("juristic_school", value.name).apply()

    var adhanMuezzin: AdhanMuezzin
        get() {
            val id = prefs.getString("adhan_muezzin", AdhanMuezzin.QATAMI.name)
            return try { AdhanMuezzin.valueOf(id ?: AdhanMuezzin.QATAMI.name) }
            catch (e: Exception) { AdhanMuezzin.QATAMI }
        }
        set(value) = prefs.edit().putString("adhan_muezzin", value.name).apply()

    var followUpDelayMinutes: Int
        get() = prefs.getInt("followup_delay_mins", 15)
        set(value) = prefs.edit().putInt("followup_delay_mins", value).apply()

    var hijriAdjustment: Int
        get() = prefs.getInt("hijri_adjustment", 0)
        set(value) = prefs.edit().putInt("hijri_adjustment", value).apply()

    var isDstEnabled: Boolean
        get() {
            if (!prefs.contains("is_dst_enabled_v2")) {
                return TimeZone.getDefault().inDaylightTime(Date())
            }
            return prefs.getBoolean("is_dst_enabled_v2", false)
        }
        set(value) = prefs.edit().putBoolean("is_dst_enabled_v2", value).apply()

    fun getEffectiveTimezoneOffset(): Double {
        return timezoneOffset + if (isDstEnabled) 1.0 else 0.0
    }

    var isDarkMode: Boolean
        get() = prefs.getBoolean("is_dark_mode", false)
        set(value) = prefs.edit().putBoolean("is_dark_mode", value).apply()

    // Persisted Quran Bookmark
    var lastReadSurahNumber: Int
        get() = prefs.getInt("last_read_surah_num", 1)
        set(value) = prefs.edit().putInt("last_read_surah_num", value).apply()

    var lastReadSurahName: String
        get() = prefs.getString("last_read_surah_name", "الفاتحة") ?: "الفاتحة"
        set(value) = prefs.edit().putString("last_read_surah_name", value).apply()

    var quranReciterId: String
        get() = prefs.getString("quran_reciter_id", "ar.alafasy") ?: "ar.alafasy"
        set(value) = prefs.edit().putString("quran_reciter_id", value).apply()

    var isFullScreenAdhanEnabled: Boolean
        get() = prefs.getBoolean("full_screen_adhan_enabled", true)
        set(value) = prefs.edit().putBoolean("full_screen_adhan_enabled", value).apply()

    var contentSyncUrl: String
        get() = prefs.getString("content_sync_url", "") ?: ""
        set(value) = prefs.edit().putString("content_sync_url", value.trim()).apply()

    var dismissedAnnouncementId: String
        get() = prefs.getString("dismissed_announcement_id", "") ?: ""
        set(value) = prefs.edit().putString("dismissed_announcement_id", value).apply()

    var lastTriggeredAdhanKey: String
        get() = prefs.getString("last_triggered_adhan_key", "") ?: ""
        set(value) = prefs.edit().putString("last_triggered_adhan_key", value).apply()

    // Persisted Tasbeeh Stats
    var tasbeehTotalCount: Int
        get() = prefs.getInt("tasbeeh_total_count", 0)
        set(value) = prefs.edit().putInt("tasbeeh_total_count", value).apply()

    var tasbeehCurrentCount: Int
        get() = prefs.getInt("tasbeeh_current_count", 0)
        set(value) = prefs.edit().putInt("tasbeeh_current_count", value).apply()

    var tasbeehSelectedDhikr: String
        get() = prefs.getString("tasbeeh_dhikr", "سُبْحَانَ اللَّهِ") ?: "سُبْحَانَ اللَّهِ"
        set(value) = prefs.edit().putString("tasbeeh_dhikr", value).apply()

    var tasbeehTarget: Int
        get() = prefs.getInt("tasbeeh_target", 33)
        set(value) = prefs.edit().putInt("tasbeeh_target", value).apply()

    fun getNotificationMode(prayer: PrayerName): NotificationMode {
        val defaultMode = if (prayer == PrayerName.SUNRISE) NotificationMode.OFF else NotificationMode.ADHAN
        val name = prefs.getString("notif_mode_${prayer.name}", defaultMode.name)
        return try { NotificationMode.valueOf(name ?: defaultMode.name) }
        catch (e: Exception) { defaultMode }
    }

    fun setNotificationMode(prayer: PrayerName, mode: NotificationMode) {
        prefs.edit().putString("notif_mode_${prayer.name}", mode.name).apply()
    }

    // Per-prayer minute fine adjustments
    fun getPrayerAdjustment(prayer: PrayerName): Int {
        return prefs.getInt("adj_${prayer.name}", 0)
    }

    fun setPrayerAdjustment(prayer: PrayerName, minutes: Int) {
        prefs.edit().putInt("adj_${prayer.name}", minutes).apply()
    }

    // Save prayer logging answer
    fun recordPrayerStatus(date: LocalDate, prayer: PrayerName, status: PrayerStatus) {
        val key = "prayer_status_${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}_${prayer.name}"
        prefs.edit().putString(key, status.name).apply()
    }

    fun getPrayerStatus(date: LocalDate, prayer: PrayerName): PrayerStatus? {
        val key = "prayer_status_${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}_${prayer.name}"
        val value = prefs.getString(key, null) ?: return null
        return try { PrayerStatus.valueOf(value) } catch (e: Exception) { null }
    }

    // Streak & Statistics calculation
    fun getCompletedPrayersCount(date: LocalDate): Int {
        var count = 0
        PrayerName.entries.filter { it.isFard }.forEach { p ->
            val status = getPrayerStatus(date, p)
            if (status == PrayerStatus.ON_TIME || status == PrayerStatus.IN_MOSQUE || status == PrayerStatus.LATE) {
                count++
            }
        }
        return count
    }

    fun calculateCurrentStreak(): Int {
        var streak = 0
        var checkDate = LocalDate.now()
        val todayCount = getCompletedPrayersCount(checkDate)
        if (todayCount >= 1) {
            streak++
        }
        checkDate = checkDate.minusDays(1)
        while (streak < 365) {
            val count = getCompletedPrayersCount(checkDate)
            if (count >= 4) {
                streak++
                checkDate = checkDate.minusDays(1)
            } else {
                break
            }
        }
        return streak
    }

    fun getMosquePrayersCount(): Int {
        var mosqueCount = 0
        for (i in 0..30) {
            val d = LocalDate.now().minusDays(i.toLong())
            PrayerName.entries.forEach { p ->
                if (getPrayerStatus(d, p) == PrayerStatus.IN_MOSQUE) {
                    mosqueCount++
                }
            }
        }
        return mosqueCount
    }

    // Daily Adhkar Progress Persistence (for Home Dashboard completion ring)
    fun getDhikrCategoryCompletedToday(categoryName: String, date: LocalDate = LocalDate.now()): Int {
        val key = "adhkar_done_${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}_$categoryName"
        return prefs.getInt(key, 0)
    }

    fun setDhikrCategoryCompletedToday(categoryName: String, completedCount: Int, date: LocalDate = LocalDate.now()) {
        val key = "adhkar_done_${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}_$categoryName"
        prefs.edit().putInt(key, completedCount).apply()
    }
}
