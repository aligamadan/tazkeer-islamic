package com.example.data.quran

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

sealed class QuranLoadResult {
    data class Success(val ayahs: List<Ayah>, val isOfflineCached: Boolean) : QuranLoadResult()
    data class Error(val messageArabic: String) : QuranLoadResult()
}

class QuranRepository(context: Context) {
    private val cacheDir = File(context.applicationContext.filesDir, "quran_surahs_cache").apply {
        if (!exists()) mkdirs()
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun isSurahCachedOffline(surahNumber: Int): Boolean {
        if (QuranData.BUNDLED_SURAHS.containsKey(surahNumber)) return true
        return File(cacheDir, "surah_v2_$surahNumber.json").exists()
    }

    suspend fun loadSurah(surahNumber: Int): QuranLoadResult = withContext(Dispatchers.IO) {
        // 1. Check bundled authentic Surahs first (instant offline)
        QuranData.BUNDLED_SURAHS[surahNumber]?.let { bundled ->
            val sanitized = sanitizeAyahs(surahNumber, bundled)
            return@withContext QuranLoadResult.Success(sanitized, isOfflineCached = true)
        }

        // Remove legacy v1 cache if present so Basmalah stripping is guaranteed fresh
        val legacyCache = File(cacheDir, "surah_$surahNumber.json")
        if (legacyCache.exists()) {
            legacyCache.delete()
        }

        // 2. Check permanent local disk cache (v2)
        val cacheFile = File(cacheDir, "surah_v2_$surahNumber.json")
        if (cacheFile.exists()) {
            try {
                val cached = sanitizeAyahs(surahNumber, parseCachedJson(cacheFile.readText()))
                if (cached.isNotEmpty()) {
                    return@withContext QuranLoadResult.Success(cached, isOfflineCached = true)
                }
            } catch (_: Exception) {
                cacheFile.delete()
            }
        }

        // 3. Fetch full Uthmani text + Tafsir Al-Muyassar from Al-Quran Cloud API and cache permanently
        try {
            val url = "https://api.alquran.cloud/v1/surah/$surahNumber/editions/quran-uthmani,ar.muyassar"
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext QuranLoadResult.Error("تعذّر تحميل السورة الآن (رمز ${response.code}). تأكد من الاتصال بالإنترنت ثم أعد المحاولة.")
                }
                val body = response.body?.string()
                    ?: return@withContext QuranLoadResult.Error("لم يتم استلام بيانات السورة. أعد المحاولة.")

                val ayahs = sanitizeAyahs(surahNumber, parseApiResponse(surahNumber, body))
                if (ayahs.isEmpty()) {
                    return@withContext QuranLoadResult.Error("تعذّر قراءة آيات السورة. يرجى المحاولة مرة أخرى.")
                }

                // Persist to local offline cache so user never needs internet for this Surah again
                saveToCache(cacheFile, ayahs)
                return@withContext QuranLoadResult.Success(ayahs, isOfflineCached = false)
            }
        } catch (e: Exception) {
            return@withContext QuranLoadResult.Error(
                "لا يوجد اتصال بالإنترنت لتحميل هذه السورة لأول مرة.\nبعد تحميلها مرة واحدة ستعمل معك دائمًا بدون إنترنت."
            )
        }
    }

    private fun parseApiResponse(surahNumber: Int, jsonStr: String): List<Ayah> {
        val root = JSONObject(jsonStr)
        val dataArray = root.optJSONArray("data") ?: return emptyList()
        if (dataArray.length() == 0) return emptyList()

        val uthmaniObj = dataArray.getJSONObject(0)
        val uthmaniAyahs = uthmaniObj.optJSONArray("ayahs") ?: return emptyList()

        val tafsirAyahs = if (dataArray.length() > 1) {
            dataArray.getJSONObject(1).optJSONArray("ayahs")
        } else null

        val result = ArrayList<Ayah>(uthmaniAyahs.length())

        for (i in 0 until uthmaniAyahs.length()) {
            val ayahObj = uthmaniAyahs.getJSONObject(i)
            val numInSurah = ayahObj.optInt("numberInSurah", i + 1)
            var text = ayahObj.optString("text", "").trim()

            // Remove Basmalah prefix from Ayah 1 in Surahs other than Al-Fatihah (1) & At-Tawbah (9)
            if (surahNumber != 1 && surahNumber != 9 && numInSurah == 1) {
                text = stripLeadingBasmalah(text)
            } else {
                text = text.trimStart('\uFEFF').trim()
            }

            val tafsirText = if (tafsirAyahs != null && i < tafsirAyahs.length()) {
                tafsirAyahs.getJSONObject(i).optString("text", "").trim()
            } else ""

            if (text.isNotEmpty()) {
                result.add(Ayah(numInSurah, text, tafsirText))
            }
        }
        return result
    }

    private fun sanitizeAyahs(surahNumber: Int, ayahs: List<Ayah>): List<Ayah> {
        if (surahNumber == 1 || surahNumber == 9) return ayahs
        return ayahs.map { ayah ->
            if (ayah.numberInSurah == 1) {
                val cleaned = stripLeadingBasmalah(ayah.textArabic)
                ayah.copy(textArabic = cleaned.ifBlank { ayah.textArabic })
            } else {
                ayah
            }
        }
    }

    private fun saveToCache(file: File, ayahs: List<Ayah>) {
        try {
            val arr = JSONArray()
            ayahs.forEach { ayah ->
                val obj = JSONObject()
                obj.put("n", ayah.numberInSurah)
                obj.put("t", ayah.textArabic)
                obj.put("f", ayah.tafsir)
                arr.put(obj)
            }
            file.writeText(arr.toString())
        } catch (_: Exception) {}
    }

    private fun parseCachedJson(jsonStr: String): List<Ayah> {
        val arr = JSONArray(jsonStr)
        val list = ArrayList<Ayah>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                Ayah(
                    numberInSurah = obj.getInt("n"),
                    textArabic = obj.getString("t"),
                    tafsir = obj.optString("f", "")
                )
            )
        }
        return list
    }

    companion object {
        // Matches any Unicode/Uthmani diacritic variant of "بسم الله الرحمن الرحيم" at the start of Ayah 1
        private val BASMALAH_REGEX = Regex(
            "^[\uFEFF\\s]*ب[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*س[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*م[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*\\s+" +
                "[اٱأإ][\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*ل[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*ل[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*ه[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*\\s+" +
                "[اٱأإ][\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*ل[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*ر[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*ح[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*م[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*ن[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*\\s+" +
                "[اٱأإ][\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*ل[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*ر[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*ح[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*ي[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*م[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]*\\s*"
        )

        fun stripLeadingBasmalah(rawText: String): String {
            val cleaned = rawText.trimStart('\uFEFF').trim()
            val stripped = BASMALAH_REGEX.replaceFirst(cleaned, "").trim()
            return if (stripped.isNotEmpty()) stripped else cleaned
        }
    }
}
