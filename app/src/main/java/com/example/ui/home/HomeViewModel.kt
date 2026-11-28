package com.example.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.adhkar.AdhkarData
import com.example.data.adhkar.DhikrCategory
import com.example.data.adhkar.HadithItem
import com.example.data.adhkar.HadithLibraryData
import com.example.data.audio.AdhanAudioManager
import com.example.data.local.AppPreferences
import com.example.data.model.*
import com.example.data.notification.PrayerAlarmScheduler
import com.example.data.notification.PrayerNotificationManager
import com.example.data.prayer.PrayerCalculationEngine
import com.example.data.sync.RemoteContentSyncManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

data class DailyAyah(
    val text: String,
    val reference: String,
    val reflection: String = "تأمل في نور هذه الآية الكريمة واستشعر أثرها في طمأنينة قلبك ويومك.",
    val surahNumber: Int = 13,
    val ayahNumber: Int = 28
)

data class HomeUiState(
    val userName: String = "",
    val cityName: String = "",
    val hijriDateText: String = "",
    val gregorianDateText: String = "",
    val greeting: String = "",
    val nextPrayer: PrayerName = PrayerName.DHUHR,
    val nextPrayerTime: LocalTime = LocalTime.NOON,
    val remainingHours: Long = 0,
    val remainingMinutes: Long = 0,
    val remainingSeconds: Long = 0,
    val progressFraction: Float = 0.5f,
    val prayerTimes: Map<PrayerName, LocalTime> = emptyMap(),
    val prayerStatuses: Map<PrayerName, PrayerStatus?> = emptyMap(),
    val notificationModes: Map<PrayerName, NotificationMode> = emptyMap(),
    val promptPrayer: PrayerName? = null,
    val midnightTime: LocalTime = LocalTime.MIDNIGHT,
    val lastThirdTime: LocalTime = LocalTime.MIDNIGHT,
    val isDst: Boolean = false,
    val todayCompletedCount: Int = 0,
    val streakDays: Int = 0,
    val mosqueCount: Int = 0,
    val lastReadSurahName: String = "الفاتحة",
    val lastReadSurahNumber: Int = 1,
    val tasbeehTotalCount: Int = 0,
    val qiblaBearingDegrees: Int = 136,
    val morningAdhkarDone: Int = 0,
    val morningAdhkarTotal: Int = 1,
    val eveningAdhkarDone: Int = 0,
    val eveningAdhkarTotal: Int = 1,
    val sleepAdhkarDone: Int = 0,
    val sleepAdhkarTotal: Int = 1,
    val adhkarCompletionPercent: Int = 0,
    val dailyAyah: DailyAyah = DAILY_AYAHS.first(),
    val dailyHadith: HadithItem = HadithLibraryData.HADITHS.first()
)

private val DAILY_AYAHS = listOf(
    DailyAyah(
        text = "الَّذِينَ آمَنُوا وَتَطْمَئِنُّ قُلُوبُهُم بِذِكْرِ اللَّهِ ۗ أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ",
        reference = "سورة الرعد • ٢٨",
        reflection = "حقيقة الطمأنينة هي سكون النفس وزوال قلقها واضطرابها، ولا يحصل ذلك على وجه الكمال إلا بمداومة صلتها بربها ولهج اللسان بذكره وشكره.",
        surahNumber = 13,
        ayahNumber = 28
    ),
    DailyAyah(
        text = "وَأَقِمِ الصَّلَاةَ طَرَفَيِ النَّهَارِ وَزُلَفًا مِّنَ اللَّيْلِ ۚ إِنَّ الْحَسَناتِ يُذْهِبْنَ السَّيِّئَاتِ ۚ ذَٰلِكَ ذِكْرَىٰ لِلذَّاكِرِينَ",
        reference = "سورة هود • ١١٤",
        reflection = "المحافظة على الصلوات الخمس في أوقاتها تمحو أثر الذنوب وتجدد صفاء القلب طوال اليوم والليلة.",
        surahNumber = 11,
        ayahNumber = 114
    ),
    DailyAyah(
        text = "إِنَّ الصَّلَاةَ كَانَتْ عَلَى الْمُؤْمِنِينَ كِتَابًا مَّوْقُوتًا",
        reference = "سورة النساء • ١٠٣",
        reflection = "الصلاة فريضة محددة الأوقات؛ فمن حافظ على مواقيتها أفلح وبارك الله له في وقته وعمره.",
        surahNumber = 4,
        ayahNumber = 103
    ),
    DailyAyah(
        text = "وَاسْتَعِينُوا بِالصَّبْرِ وَالصَّلَاةِ ۚ وَإِنَّهَا لَكَبِيرَةٌ إِلَّا عَلَى الْخَاشِعِينَ",
        reference = "سورة البقرة • ٤٥",
        reflection = "الصبر والصلاة هما أعظم معين للمؤمن عند الشدائد؛ ففي الصلاة راحة للقلب وقرب من الله.",
        surahNumber = 2,
        ayahNumber = 45
    ),
    DailyAyah(
        text = "فَاذْكُرُونِي أَذْكُرْكُمْ وَاشْكُرُوا لِي وَلَا تَكْفُرُونِ",
        reference = "سورة البقرة • ١٥٢",
        reflection = "أي شرف أعظم من أن يذكرك الله في الملأ الأعلى كلما ذكرته بقلبك ولسانك وشكرت نعمه!",
        surahNumber = 2,
        ayahNumber = 152
    ),
    DailyAyah(
        text = "قَدْ أَفْلَحَ الْمُؤْمِنُونَ ۝ الَّذِينَ هُمْ فِي صَلَاتِهِمْ خَاشِعُونَ",
        reference = "سورة المؤمنون • ١-٢",
        reflection = "الخشوع وحضور القلب هما روح الصلاة وبداية طريق الفلاح الحقيقي في الدنيا والآخرة.",
        surahNumber = 23,
        ayahNumber = 1
    ),
    DailyAyah(
        text = "وَمَن يَتَّقِ اللَّهَ يَجْعَل لَّهُ مَخْرَجًا ۝ وَيَرْزُقْهُ مِنْ حَيْثُ لَا يَحْتَسِبُ",
        reference = "سورة الطلاق • ٢-٣",
        reflection = "تقوى الله في السر والعلن تفتح أبواب الفرج والرزق من حيث لا يظن العبد ولا يحتسب.",
        surahNumber = 65,
        ayahNumber = 2
    ),
    DailyAyah(
        text = "رَبِّ اجْعَلْنِي مُقِيمَ الصَّلَاةِ وَمِن ذُرِّيَّتِي ۚ رَبَّنَا وَتَقَبَّلْ دُعَاءِ",
        reference = "سورة إبراهيم • ٤٠",
        reflection = "دعاء نبي الله إبراهيم عليه السلام يعلّمنا أن نسأل الله الثبات على الصلاة لنا ولأهلنا وذرياتنا.",
        surahNumber = 14,
        ayahNumber = 40
    )
)

class HomeViewModel(
    private val appContext: Context,
    private val appPreferences: AppPreferences,
    val audioManager: AdhanAudioManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var currentPromptShownFor: PrayerName? = null
    private var lastTriggeredAdhanKey: String = ""
    private var lastLoadedDate: LocalDate = LocalDate.now()

    init {
        loadData()
        startClockTicker()
        observeRemoteContent()
    }

    private fun observeRemoteContent() {
        viewModelScope.launch {
            RemoteContentSyncManager.state.collect { syncState ->
                if (syncState.extraDailyAyahs.isNotEmpty()) {
                    val combined = DAILY_AYAHS + syncState.extraDailyAyahs.map {
                        DailyAyah(text = it.text, reference = it.reference)
                    }
                    val today = LocalDate.now()
                    val picked = combined[today.dayOfYear % combined.size]
                    _uiState.value = _uiState.value.copy(dailyAyah = picked)
                }
            }
        }
    }

    fun loadData() {
        val today = LocalDate.now()
        lastLoadedDate = today
        val lat = appPreferences.customLatitude
        val lng = appPreferences.customLongitude
        val isDst = appPreferences.isDstEnabled
        val tz = appPreferences.getEffectiveTimezoneOffset()
        val method = appPreferences.calculationMethod
        val school = appPreferences.juristicSchool

        val dayTimes = PrayerCalculationEngine.calculateTimes(
            date = today,
            latitude = lat,
            longitude = lng,
            timezoneOffsetHours = tz,
            method = method,
            school = school,
            fajrAdjustmentMins = appPreferences.getPrayerAdjustment(PrayerName.FAJR),
            sunriseAdjustmentMins = appPreferences.getPrayerAdjustment(PrayerName.SUNRISE),
            dhuhrAdjustmentMins = appPreferences.getPrayerAdjustment(PrayerName.DHUHR),
            asrAdjustmentMins = appPreferences.getPrayerAdjustment(PrayerName.ASR),
            maghribAdjustmentMins = appPreferences.getPrayerAdjustment(PrayerName.MAGHRIB),
            ishaAdjustmentMins = appPreferences.getPrayerAdjustment(PrayerName.ISHA)
        )

        val timesMap = mapOf(
            PrayerName.FAJR to dayTimes.fajr,
            PrayerName.SUNRISE to dayTimes.sunrise,
            PrayerName.DHUHR to dayTimes.dhuhr,
            PrayerName.ASR to dayTimes.asr,
            PrayerName.MAGHRIB to dayTimes.maghrib,
            PrayerName.ISHA to dayTimes.isha
        )

        val statusMap = PrayerName.entries.associateWith { prayer ->
            appPreferences.getPrayerStatus(today, prayer)
        }

        val notifMap = PrayerName.entries.associateWith { prayer ->
            appPreferences.getNotificationMode(prayer)
        }

        val hijri = PrayerCalculationEngine.getHijriDate(today, appPreferences.hijriAdjustment)
        val hijriStr = "${hijri.day} ${hijri.monthNameArabic} ${hijri.year} هـ"

        val gregorianFormatter = DateTimeFormatter.ofPattern("EEEE، d MMMM yyyy", Locale.forLanguageTag("ar"))
        val gregorianStr = today.format(gregorianFormatter)

        val greeting = computeGreeting(appPreferences.userName)
        val remoteAyahs = RemoteContentSyncManager.state.value.extraDailyAyahs.map {
            DailyAyah(text = it.text, reference = it.reference)
        }
        val allDailyAyahs = if (remoteAyahs.isNotEmpty()) DAILY_AYAHS + remoteAyahs else DAILY_AYAHS
        val dailyAyah = allDailyAyahs[today.dayOfYear % allDailyAyahs.size]

        val allHadiths = HadithLibraryData.allHadithsFlow.value
        val dailyHadith = allHadiths[today.dayOfYear % allHadiths.size.coerceAtLeast(1)]

        val morningTotal = AdhkarData.ITEMS.count { it.category == DhikrCategory.MORNING }.coerceAtLeast(1)
        val eveningTotal = AdhkarData.ITEMS.count { it.category == DhikrCategory.EVENING }.coerceAtLeast(1)
        val sleepTotal = AdhkarData.ITEMS.count { it.category == DhikrCategory.SLEEP }.coerceAtLeast(1)

        val morningDone = appPreferences.getDhikrCategoryCompletedToday(DhikrCategory.MORNING.name, today).coerceIn(0, morningTotal)
        val eveningDone = appPreferences.getDhikrCategoryCompletedToday(DhikrCategory.EVENING.name, today).coerceIn(0, eveningTotal)
        val sleepDone = appPreferences.getDhikrCategoryCompletedToday(DhikrCategory.SLEEP.name, today).coerceIn(0, sleepTotal)
        val totalAll = morningTotal + eveningTotal + sleepTotal
        val doneAll = morningDone + eveningDone + sleepDone
        val adhkarPct = ((doneAll * 100f) / totalAll.toFloat()).toInt().coerceIn(0, 100)

        val qiblaBearing = computeQiblaBearing(lat, lng)

        _uiState.value = _uiState.value.copy(
            userName = appPreferences.userName,
            cityName = appPreferences.selectedCityName,
            hijriDateText = hijriStr,
            gregorianDateText = gregorianStr,
            greeting = greeting,
            prayerTimes = timesMap,
            prayerStatuses = statusMap,
            notificationModes = notifMap,
            midnightTime = dayTimes.midnight,
            lastThirdTime = dayTimes.lastThirdOfNight,
            isDst = isDst,
            todayCompletedCount = appPreferences.getCompletedPrayersCount(today),
            streakDays = appPreferences.calculateCurrentStreak(),
            mosqueCount = appPreferences.getMosquePrayersCount(),
            lastReadSurahName = appPreferences.lastReadSurahName,
            lastReadSurahNumber = appPreferences.lastReadSurahNumber,
            tasbeehTotalCount = appPreferences.tasbeehTotalCount,
            qiblaBearingDegrees = qiblaBearing,
            morningAdhkarDone = morningDone,
            morningAdhkarTotal = morningTotal,
            eveningAdhkarDone = eveningDone,
            eveningAdhkarTotal = eveningTotal,
            sleepAdhkarDone = sleepDone,
            sleepAdhkarTotal = sleepTotal,
            adhkarCompletionPercent = adhkarPct,
            dailyAyah = dailyAyah,
            dailyHadith = dailyHadith
        )

        updateCountdown()
        PrayerAlarmScheduler.scheduleAllPrayers(appContext, appPreferences)
    }

    fun refreshDynamicCounters() {
        val today = LocalDate.now()
        val morningTotal = AdhkarData.ITEMS.count { it.category == DhikrCategory.MORNING }.coerceAtLeast(1)
        val eveningTotal = AdhkarData.ITEMS.count { it.category == DhikrCategory.EVENING }.coerceAtLeast(1)
        val sleepTotal = AdhkarData.ITEMS.count { it.category == DhikrCategory.SLEEP }.coerceAtLeast(1)
        val morningDone = appPreferences.getDhikrCategoryCompletedToday(DhikrCategory.MORNING.name, today).coerceIn(0, morningTotal)
        val eveningDone = appPreferences.getDhikrCategoryCompletedToday(DhikrCategory.EVENING.name, today).coerceIn(0, eveningTotal)
        val sleepDone = appPreferences.getDhikrCategoryCompletedToday(DhikrCategory.SLEEP.name, today).coerceIn(0, sleepTotal)
        val totalAll = morningTotal + eveningTotal + sleepTotal
        val doneAll = morningDone + eveningDone + sleepDone
        val adhkarPct = ((doneAll * 100f) / totalAll.toFloat()).toInt().coerceIn(0, 100)

        _uiState.value = _uiState.value.copy(
            lastReadSurahName = appPreferences.lastReadSurahName,
            lastReadSurahNumber = appPreferences.lastReadSurahNumber,
            tasbeehTotalCount = appPreferences.tasbeehTotalCount,
            morningAdhkarDone = morningDone,
            morningAdhkarTotal = morningTotal,
            eveningAdhkarDone = eveningDone,
            eveningAdhkarTotal = eveningTotal,
            sleepAdhkarDone = sleepDone,
            sleepAdhkarTotal = sleepTotal,
            adhkarCompletionPercent = adhkarPct
        )
    }

    private fun computeQiblaBearing(userLat: Double, userLng: Double): Int {
        val lat1 = Math.toRadians(userLat)
        val lat2 = Math.toRadians(21.4225)
        val dLng = Math.toRadians(39.8262 - userLng)
        val y = sin(dLng)
        val x = cos(lat1) * tan(lat2) - sin(lat1) * cos(dLng)
        var b = Math.toDegrees(atan2(y, x))
        if (b < 0) b += 360.0
        return b.toInt()
    }

    fun toggleDst() {
        appPreferences.isDstEnabled = !appPreferences.isDstEnabled
        loadData()
    }

    fun openPromptForPrayer(prayer: PrayerName) {
        if (prayer.isFard) {
            _uiState.value = _uiState.value.copy(promptPrayer = prayer)
        }
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (true) {
                val today = LocalDate.now()
                if (today != lastLoadedDate) {
                    currentPromptShownFor = null
                    loadData()
                } else {
                    updateCountdown()
                    checkLivePrayerArrival()
                    checkDidYouPrayPrompt()
                }
                delay(1000)
            }
        }
    }

    private fun checkLivePrayerArrival() {
        val now = LocalTime.now()
        val today = LocalDate.now()
        val times = _uiState.value.prayerTimes

        for (prayer in listOf(PrayerName.FAJR, PrayerName.DHUHR, PrayerName.ASR, PrayerName.MAGHRIB, PrayerName.ISHA)) {
            val prayerTime = times[prayer] ?: continue
            val key = "${today}_${prayer.name}"
            if (now.hour == prayerTime.hour && now.minute == prayerTime.minute && now.second <= 2 &&
                lastTriggeredAdhanKey != key && appPreferences.lastTriggeredAdhanKey != key
            ) {
                lastTriggeredAdhanKey = key
                appPreferences.lastTriggeredAdhanKey = key
                val mode = appPreferences.getNotificationMode(prayer)
                if (mode != NotificationMode.OFF) {
                    val timeStr = prayerTime.format(DateTimeFormatter.ofPattern("hh:mm a"))
                        .replace("AM", "ص")
                        .replace("PM", "م")
                    PrayerNotificationManager.showPrayerNotification(
                        context = appContext,
                        prayer = prayer,
                        cityName = appPreferences.selectedCityName,
                        mode = mode,
                        prayerTimeText = timeStr
                    )
                    if (mode == NotificationMode.ADHAN) {
                        if (appPreferences.isFullScreenAdhanEnabled) {
                            try {
                                val alertIntent = com.example.ui.adhan.AdhanAlertActivity.createIntent(
                                    context = appContext,
                                    prayer = prayer,
                                    cityName = appPreferences.selectedCityName,
                                    prayerTimeText = timeStr,
                                    autoPlayAdhan = true
                                )
                                appContext.startActivity(alertIntent)
                            } catch (_: Exception) {
                                audioManager.playAdhan(appPreferences.adhanMuezzin)
                            }
                        } else {
                            audioManager.playAdhan(appPreferences.adhanMuezzin)
                        }
                    }
                }
            }
        }
    }

    private fun updateCountdown() {
        val now = LocalTime.now()
        val times = _uiState.value.prayerTimes
        if (times.isEmpty()) return

        val orderedPrayers = listOf(
            PrayerName.FAJR,
            PrayerName.SUNRISE,
            PrayerName.DHUHR,
            PrayerName.ASR,
            PrayerName.MAGHRIB,
            PrayerName.ISHA
        )

        var nextP = PrayerName.FAJR
        var nextTime = times[PrayerName.FAJR] ?: LocalTime.of(5, 0)
        var prevTime = times[PrayerName.ISHA] ?: LocalTime.of(20, 0)

        var foundNext = false
        for (i in orderedPrayers.indices) {
            val p = orderedPrayers[i]
            val t = times[p] ?: continue
            if (t.isAfter(now)) {
                nextP = p
                nextTime = t
                val prevIndex = if (i > 0) i - 1 else orderedPrayers.lastIndex
                prevTime = times[orderedPrayers[prevIndex]] ?: LocalTime.of(4, 0)
                foundNext = true
                break
            }
        }

        val remainingSecs = if (foundNext) {
            Duration.between(now, nextTime).seconds
        } else {
            nextP = PrayerName.FAJR
            nextTime = times[PrayerName.FAJR] ?: LocalTime.of(5, 0)
            prevTime = times[PrayerName.ISHA] ?: LocalTime.of(20, 0)
            Duration.between(now, LocalTime.MAX).seconds + Duration.between(LocalTime.MIN, nextTime).seconds + 1
        }

        val h = maxOf(0L, remainingSecs / 3600)
        val m = maxOf(0L, (remainingSecs % 3600) / 60)
        val s = maxOf(0L, remainingSecs % 60)

        val totalSecsBetween = try {
            if (nextTime.isAfter(prevTime)) {
                Duration.between(prevTime, nextTime).seconds.toFloat()
            } else {
                (Duration.between(prevTime, LocalTime.MAX).seconds + Duration.between(LocalTime.MIN, nextTime).seconds + 1).toFloat()
            }
        } catch (_: Exception) {
            3600f * 3
        }

        val elapsed = (totalSecsBetween - remainingSecs).coerceAtLeast(0f)
        val progress = if (totalSecsBetween > 0f) (elapsed / totalSecsBetween).coerceIn(0.01f, 1f) else 0.5f

        _uiState.value = _uiState.value.copy(
            nextPrayer = nextP,
            nextPrayerTime = nextTime,
            remainingHours = h,
            remainingMinutes = m,
            remainingSeconds = s,
            progressFraction = progress
        )
    }

    private fun checkDidYouPrayPrompt() {
        val now = LocalTime.now()
        val delayMins = appPreferences.followUpDelayMinutes
        val today = LocalDate.now()
        val times = _uiState.value.prayerTimes

        val fardPrayers = listOf(
            PrayerName.ISHA,
            PrayerName.MAGHRIB,
            PrayerName.ASR,
            PrayerName.DHUHR,
            PrayerName.FAJR
        )

        for (prayer in fardPrayers) {
            val prayerTime = times[prayer] ?: continue
            val promptTime = prayerTime.plusMinutes(delayMins.toLong())
            if (now.isAfter(promptTime) && Duration.between(promptTime, now).toMinutes() in 0..90) {
                val currentStatus = appPreferences.getPrayerStatus(today, prayer)
                if (currentStatus == null && currentPromptShownFor != prayer) {
                    currentPromptShownFor = prayer
                    _uiState.value = _uiState.value.copy(promptPrayer = prayer)
                    break
                }
            }
        }
    }

    fun dismissPrompt() {
        _uiState.value = _uiState.value.copy(promptPrayer = null)
    }

    fun recordPrayerStatus(prayer: PrayerName, status: PrayerStatus) {
        val today = LocalDate.now()
        appPreferences.recordPrayerStatus(today, prayer, status)
        val updatedStatuses = _uiState.value.prayerStatuses.toMutableMap()
        updatedStatuses[prayer] = status
        _uiState.value = _uiState.value.copy(
            prayerStatuses = updatedStatuses,
            todayCompletedCount = appPreferences.getCompletedPrayersCount(today),
            streakDays = appPreferences.calculateCurrentStreak(),
            mosqueCount = appPreferences.getMosquePrayersCount()
        )
    }

    fun toggleNotificationMode(prayer: PrayerName) {
        val current = appPreferences.getNotificationMode(prayer)
        val next = when (current) {
            NotificationMode.ADHAN -> NotificationMode.NOTIFICATION
            NotificationMode.NOTIFICATION -> NotificationMode.OFF
            NotificationMode.OFF -> NotificationMode.ADHAN
        }
        appPreferences.setNotificationMode(prayer, next)
        val updatedModes = _uiState.value.notificationModes.toMutableMap()
        updatedModes[prayer] = next
        _uiState.value = _uiState.value.copy(notificationModes = updatedModes)
        PrayerAlarmScheduler.scheduleAllPrayers(appContext, appPreferences)
    }

    private fun computeGreeting(name: String): String {
        val hour = LocalTime.now().hour
        val namePart = if (name.isNotBlank()) " يا $name" else ""
        return when (hour) {
            in 4..11 -> "صباح الخير والبركة$namePart"
            in 12..16 -> "السلام عليكم ورحمة الله$namePart"
            in 17..22 -> "مساء الخير والسكينة$namePart"
            else -> "طاب ليلك بذكر الله$namePart"
        }
    }
}
