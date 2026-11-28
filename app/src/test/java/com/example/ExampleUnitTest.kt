package com.example

import com.example.data.adhkar.AdhkarData
import com.example.data.adhkar.DhikrCategory
import com.example.data.adhkar.NamesOfAllahData
import com.example.data.model.CalculationMethod
import com.example.data.model.JuristicSchool
import com.example.data.prayer.CityData
import com.example.data.prayer.PrayerCalculationEngine
import com.example.data.quran.QuranAudioPlayer
import com.example.data.quran.QuranData
import com.example.data.quran.QuranRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

class ExampleUnitTest {

    @Test
    fun testPrayerCalculationEngine_Cairo_AccurateRange() {
        val date = LocalDate.of(2026, 10, 17)
        val times = PrayerCalculationEngine.calculateTimes(
            date = date,
            latitude = 30.0444,
            longitude = 31.2357,
            timezoneOffsetHours = 2.0,
            method = CalculationMethod.EGYPTIAN,
            school = JuristicSchool.SHAFI
        )

        assertTrue("Fajr must be before Sunrise", times.fajr.isBefore(times.sunrise))
        assertTrue("Sunrise must be before Dhuhr", times.sunrise.isBefore(times.dhuhr))
        assertTrue("Dhuhr must be before Asr", times.dhuhr.isBefore(times.asr))
        assertTrue("Asr must be before Maghrib", times.asr.isBefore(times.maghrib))
        assertTrue("Maghrib must be before Isha", times.maghrib.isBefore(times.isha))

        assertTrue("Cairo Fajr expected ~04:15..04:50, was ${times.fajr}", times.fajr in LocalTime.of(4, 15)..LocalTime.of(4, 50))
        assertTrue("Cairo Dhuhr expected ~11:30..12:00, was ${times.dhuhr}", times.dhuhr in LocalTime.of(11, 30)..LocalTime.of(12, 0))
        assertTrue("Cairo Maghrib expected ~17:10..17:45, was ${times.maghrib}", times.maghrib in LocalTime.of(17, 10)..LocalTime.of(17, 45))
    }

    @Test
    fun testPrayerCalculationEngine_Makkah() {
        val date = LocalDate.of(2026, 3, 21)
        val times = PrayerCalculationEngine.calculateTimes(
            date = date,
            latitude = 21.4225,
            longitude = 39.8262,
            timezoneOffsetHours = 3.0,
            method = CalculationMethod.UMM_AL_QURA,
            school = JuristicSchool.SHAFI
        )

        assertTrue(times.fajr.isBefore(times.sunrise))
        assertTrue(times.sunrise.isBefore(times.dhuhr))
        assertTrue(times.dhuhr.isBefore(times.asr))
        assertTrue(times.asr.isBefore(times.maghrib))
        assertTrue(times.maghrib.isBefore(times.isha))
        assertTrue("Makkah Dhuhr on equinox expected ~12:15..12:45, was ${times.dhuhr}", times.dhuhr in LocalTime.of(12, 15)..LocalTime.of(12, 45))
    }

    @Test
    fun testHijriDateMatchesOfficialUmmAlQura() {
        val date = LocalDate.of(2026, 11, 21)
        val hijri = PrayerCalculationEngine.getHijriDate(date)
        val official = HijrahDate.from(date)

        assertEquals(official.get(ChronoField.YEAR_OF_ERA), hijri.year)
        assertEquals(official.get(ChronoField.MONTH_OF_YEAR), hijri.month)
        assertEquals(official.get(ChronoField.DAY_OF_MONTH), hijri.day)
        assertTrue("Month name must not be empty", hijri.monthNameArabic.isNotEmpty())
    }

    @Test
    fun testBasmalahStrippingFromAyahOne() {
        val uthmaniWithBom = "\uFEFFبِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ الٓمٓ"
        assertEquals("الٓمٓ", QuranRepository.stripLeadingBasmalah(uthmaniWithBom))

        val standardArabic = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ قُلْ هُوَ اللَّهُ أَحَدٌ"
        assertEquals("قُلْ هُوَ اللَّهُ أَحَدٌ", QuranRepository.stripLeadingBasmalah(standardArabic))

        val reversedShaddaOrder = "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ تَبَٰرَكَ ٱلَّذِى بِيَدِهِ ٱلْمُلْكُ"
        assertEquals("تَبَٰرَكَ ٱلَّذِى بِيَدِهِ ٱلْمُلْكُ", QuranRepository.stripLeadingBasmalah(reversedShaddaOrder))
    }

    @Test
    fun testGlobalAyahNumberingForAudio() {
        assertEquals(1, QuranAudioPlayer.computeGlobalAyahNumber(1, 1))
        assertEquals(8, QuranAudioPlayer.computeGlobalAyahNumber(2, 1))
        assertEquals(6236, QuranAudioPlayer.computeGlobalAyahNumber(114, 6))
    }

    @Test
    fun testCompleteIslamicDataIntegrity() {
        assertEquals("Quran must contain all 114 surahs", 114, QuranData.SURAHS.size)
        assertEquals("Names of Allah must contain all 99 names", 99, NamesOfAllahData.ALL_99_NAMES.size)
        assertTrue("Nawawi hadiths must be populated", AdhkarData.HADITHS.isNotEmpty())

        DhikrCategory.entries
            .filter { it != DhikrCategory.NAWAWI_HADITH }
            .forEach { category ->
                val items = AdhkarData.ITEMS.filter { it.category == category }
                assertTrue("Category ${category.name} must not be empty", items.isNotEmpty())
            }

        val nearestToCairo = CityData.findNearestCity(30.05, 31.24)
        assertNotNull(nearestToCairo)
        assertEquals("القاهرة", nearestToCairo.nameArabic)
    }

    @Test
    fun testSearchableHadithLibrary() {
        val all = com.example.data.adhkar.HadithLibraryData.HADITHS
        assertTrue("Hadith library should contain at least 40 authentic hadiths", all.size >= 40)

        // Diacritic-insensitive search (without tashkeel, hamza/ta-marbuta normalized)
        val prayerMatches = com.example.data.adhkar.HadithLibraryData.search("الصلاه")
        assertTrue("Searching 'الصلاه' must find prayer hadiths", prayerMatches.isNotEmpty())

        val parentsMatches = com.example.data.adhkar.HadithLibraryData.search("الوالدين")
        assertTrue("Searching 'الوالدين' must find parents hadiths", parentsMatches.isNotEmpty())

        val topicFiltered = com.example.data.adhkar.HadithLibraryData.search(
            "",
            com.example.data.adhkar.HadithTopic.DHIKR_QURAN
        )
        assertTrue("Dhikr & Quran topic must have hadiths", topicFiltered.isNotEmpty())
        assertTrue(
            com.example.data.adhkar.HadithLibraryData.YOUTUBE_CHANNEL_URL.startsWith("https://www.youtube.com/@")
        )
    }

    @Test
    fun testRemoteContentSyncManifestParsing() {
        val sampleJson = """
            {
              "content_version": 5,
              "latest_version_code": 2,
              "latest_version_name": "2.0",
              "update_url": "https://play.google.com/store/apps/details?id=com.aistudio.tazkeer.app",
              "update_notes": "تحسينات جديدة وإضافات رمضانية",
              "youtube_channel_url": "https://www.youtube.com/@test",
              "announcement": {
                "id": "ramadan_1448",
                "title": "رمضان مبارك",
                "body": "تقبل الله منا ومنكم صالح الأعمال",
                "link_url": "javascript:alert(1)"
              },
              "extra_hadiths": [
                {
                  "id": 1001,
                  "title": "حديث مضاف سحابيًا",
                  "narrator": "أبو هريرة رضي الله عنه",
                  "text": "الكلمة الطيبة صدقة.",
                  "source": "متفق عليه",
                  "grade": "صحيح",
                  "explanation": "فضل الكلمة الطيبة.",
                  "topic": "MANNERS"
                }
              ]
            }
        """.trimIndent()

        val parsed = com.example.data.sync.RemoteContentSyncManager.parseManifestJson(sampleJson, currentVersionCode = 1)
        assertEquals(5, parsed.contentVersion)
        assertNotNull("Update must be detected when latest_version_code > current", parsed.availableUpdate)
        assertEquals("2.0", parsed.availableUpdate?.latestVersionName)
        assertEquals(1, parsed.extraHadiths.size)
        assertEquals("حديث مضاف سحابيًا", parsed.extraHadiths.first().titleArabic)
        assertNotNull(parsed.announcement)
        // Unsafe javascript: URL must be rejected
        assertEquals("", parsed.announcement?.linkUrl)

        val noUpdate = com.example.data.sync.RemoteContentSyncManager.parseManifestJson(sampleJson, currentVersionCode = 2)
        assertEquals(null, noUpdate.availableUpdate)
    }

    @Test
    fun testQuranRecitationJsonParsing() {
        val sampleAiJson = """
            {
              "accuracyPercent": 75,
              "heardTranscript": "قُلْ هُوَ اللَّهُ أَحَدٌ",
              "summaryArabic": "أحسنت في معظم الآية، انتبه لحركة الضم في أَحَدٌ.",
              "words": [
                {"expectedWord": "قُلْ", "status": "CORRECT", "spokenWord": "", "correctionNote": ""},
                {"expectedWord": "هُوَ", "status": "CORRECT", "spokenWord": "", "correctionNote": ""},
                {"expectedWord": "اللَّهُ", "status": "WRONG", "spokenWord": "اللهَ", "correctionNote": "لفظ الجلالة مرفوع بالضمة: اللَّهُ"},
                {"expectedWord": "أَحَدٌ", "status": "MISSING", "spokenWord": "", "correctionNote": "كلمة منسية لم تُتلَ."}
              ]
            }
        """.trimIndent()

        val result = com.example.data.ai.QuranRecitationRepository.parseAnalysisJson(
            sampleAiJson,
            "قُلْ هُوَ اللَّهُ أَحَدٌ"
        )
        assertEquals(75, result.accuracyPercent)
        assertEquals(4, result.words.size)
        assertEquals(2, result.correctCount)
        assertEquals(2, result.mistakesCount)
        assertEquals(com.example.data.ai.WordRecitationStatus.CORRECT, result.words[0].status)
        assertEquals(com.example.data.ai.WordRecitationStatus.WRONG, result.words[2].status)
        assertEquals("اللهَ", result.words[2].spokenWord)
        assertEquals(com.example.data.ai.WordRecitationStatus.MISSING, result.words[3].status)
    }
}
