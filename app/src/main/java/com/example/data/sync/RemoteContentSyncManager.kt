package com.example.data.sync

import android.content.Context
import com.example.BuildConfig
import com.example.data.adhkar.HadithItem
import com.example.data.adhkar.HadithLibraryData
import com.example.data.adhkar.HadithTopic
import com.example.data.local.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

data class RemoteAnnouncement(
    val id: String,
    val title: String,
    val body: String,
    val linkUrl: String = ""
)

data class AppUpdateInfo(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val updateUrl: String,
    val releaseNotes: String
)

data class RemoteDailyAyah(
    val text: String,
    val reference: String
)

data class RemoteSyncState(
    val contentVersion: Int = 1,
    val announcement: RemoteAnnouncement? = null,
    val extraDailyAyahs: List<RemoteDailyAyah> = emptyList(),
    val youtubeChannelUrl: String = HadithLibraryData.YOUTUBE_CHANNEL_URL,
    val availableUpdate: AppUpdateInfo? = null,
    val lastSyncedAtMillis: Long = 0L,
    val isSyncing: Boolean = false
)

/**
 * Play-Policy compliant silent background content & version sync manager.
 *
 * Syncs strictly JSON data (new Hadiths, daily Ayahs, announcements, YouTube link, and Play Store
 * version metadata) over HTTPS without any executable code loading or background APK installation.
 */
object RemoteContentSyncManager {

    private const val CACHE_FILE_NAME = "tazkeer_remote_content_cache.json"
    private const val MIN_SYNC_INTERVAL_MS = 15L * 60L * 1000L // 15 minutes silent throttle

    // Optional default HTTPS raw JSON manifest URL (set when hosting tazkeer_content.json on GitHub/CDN)
    const val DEFAULT_MANIFEST_URL = ""

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow(RemoteSyncState())
    val state: StateFlow<RemoteSyncState> = _state.asStateFlow()

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        val cacheFile = File(appContext.filesDir, CACHE_FILE_NAME)
        if (!cacheFile.exists()) return
        try {
            val cachedJson = cacheFile.readText()
            val parsed = parseManifestJson(cachedJson, BuildConfig.VERSION_CODE)
            applyParsedManifest(parsed, lastSyncedMillis = cacheFile.lastModified())
        } catch (_: Exception) {
            // Corrupted cache is silently ignored; bundled offline content stays active
        }
    }

    suspend fun syncSilently(context: Context, force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val prefs = AppPreferences(appContext)
        val manifestUrl = prefs.contentSyncUrl.ifBlank { DEFAULT_MANIFEST_URL }.trim()

        if (!isSafeHttpsUrl(manifestUrl)) {
            return@withContext false
        }

        val now = System.currentTimeMillis()
        if (!force && (now - _state.value.lastSyncedAtMillis) < MIN_SYNC_INTERVAL_MS) {
            return@withContext false
        }

        _state.value = _state.value.copy(isSyncing = true)
        return@withContext try {
            val request = Request.Builder()
                .url(manifestUrl)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    _state.value = _state.value.copy(isSyncing = false)
                    return@withContext false
                }
                val body = response.body?.string()?.take(512_000) // Cap payload size safely at 512 KB
                if (body.isNullOrBlank()) {
                    _state.value = _state.value.copy(isSyncing = false)
                    return@withContext false
                }

                val parsed = parseManifestJson(body, BuildConfig.VERSION_CODE)
                File(appContext.filesDir, CACHE_FILE_NAME).writeText(body)
                applyParsedManifest(parsed, lastSyncedMillis = System.currentTimeMillis())
                true
            }
        } catch (_: Exception) {
            _state.value = _state.value.copy(isSyncing = false)
            false
        }
    }

    data class ParsedManifest(
        val contentVersion: Int,
        val announcement: RemoteAnnouncement?,
        val extraHadiths: List<HadithItem>,
        val extraDailyAyahs: List<RemoteDailyAyah>,
        val youtubeChannelUrl: String,
        val availableUpdate: AppUpdateInfo?
    )

    private fun Map<String, Any?>.str(key: String, default: String = ""): String =
        (this[key] as? String)?.trim() ?: default

    private fun Map<String, Any?>.intVal(key: String, default: Int): Int =
        (this[key] as? Number)?.toInt() ?: default

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.obj(key: String): Map<String, Any?>? =
        this[key] as? Map<String, Any?>

    private fun Map<String, Any?>.arr(key: String): List<Any?>? =
        this[key] as? List<Any?>

    fun parseManifestJson(jsonStr: String, currentVersionCode: Int): ParsedManifest {
        val root = SimpleJsonParser.parseObject(jsonStr)
        val contentVersion = root.intVal("content_version", 1).coerceAtLeast(1)

        // Optional Play Store / Official Release version check
        val latestVersionCode = root.intVal("latest_version_code", currentVersionCode)
        val latestVersionName = root.str("latest_version_name").take(32)
        val rawUpdateUrl = root.str("update_url")
        val updateNotes = root.str("update_notes").take(400)
        val availableUpdate = if (latestVersionCode > currentVersionCode && isSafeHttpsUrl(rawUpdateUrl)) {
            AppUpdateInfo(
                latestVersionCode = latestVersionCode,
                latestVersionName = latestVersionName.ifBlank { "$latestVersionCode" },
                updateUrl = rawUpdateUrl,
                releaseNotes = updateNotes
            )
        } else {
            null
        }

        // Optional updated YouTube channel URL (HTTPS only)
        val rawYoutubeUrl = root.str("youtube_channel_url")
        val youtubeUrl = if (isSafeHttpsUrl(rawYoutubeUrl)) rawYoutubeUrl else HadithLibraryData.YOUTUBE_CHANNEL_URL

        // Optional live announcement banner
        val annObj = root.obj("announcement")
        val announcement = if (annObj != null) {
            val id = annObj.str("id").take(64)
            val title = annObj.str("title").take(120)
            val body = annObj.str("body").take(400)
            val link = annObj.str("link_url")
            if (id.isNotBlank() && title.isNotBlank() && body.isNotBlank()) {
                RemoteAnnouncement(
                    id = id,
                    title = title,
                    body = body,
                    linkUrl = if (isSafeHttpsUrl(link)) link else ""
                )
            } else null
        } else null

        // Optional extra authentic Hadiths
        val extraHadiths = mutableListOf<HadithItem>()
        val hadithsArr = root.arr("extra_hadiths")
        if (hadithsArr != null) {
            val baseId = 1000
            for (i in 0 until minOf(hadithsArr.size, 200)) {
                @Suppress("UNCHECKED_CAST")
                val obj = hadithsArr[i] as? Map<String, Any?> ?: continue
                val title = obj.str("title").take(120)
                val text = obj.str("text").take(1200)
                if (title.isBlank() || text.isBlank()) continue
                val narrator = obj.str("narrator", "أحد الصحابة رضي الله عنه").take(100)
                val source = obj.str("source", "حديث شريف").take(100)
                val grade = obj.str("grade", "صحيح").take(40)
                val explanation = obj.str("explanation").take(400)
                val topicName = obj.str("topic", HadithTopic.FAITH.name)
                val topic = HadithTopic.entries.find { it.name.equals(topicName, ignoreCase = true) }
                    ?: HadithTopic.FAITH

                extraHadiths.add(
                    HadithItem(
                        id = obj.intVal("id", baseId + i + 1),
                        titleArabic = title,
                        narrator = narrator,
                        arabicText = text,
                        source = source,
                        grade = grade,
                        explanation = explanation,
                        topic = topic
                    )
                )
            }
        }

        // Optional extra daily Ayahs
        val extraAyahs = mutableListOf<RemoteDailyAyah>()
        val ayahsArr = root.arr("extra_daily_ayahs")
        if (ayahsArr != null) {
            for (i in 0 until minOf(ayahsArr.size, 60)) {
                @Suppress("UNCHECKED_CAST")
                val obj = ayahsArr[i] as? Map<String, Any?> ?: continue
                val text = obj.str("text").take(400)
                val ref = obj.str("reference").take(80)
                if (text.isNotBlank() && ref.isNotBlank()) {
                    extraAyahs.add(RemoteDailyAyah(text, ref))
                }
            }
        }

        return ParsedManifest(
            contentVersion = contentVersion,
            announcement = announcement,
            extraHadiths = extraHadiths,
            extraDailyAyahs = extraAyahs,
            youtubeChannelUrl = youtubeUrl,
            availableUpdate = availableUpdate
        )
    }

    private fun applyParsedManifest(parsed: ParsedManifest, lastSyncedMillis: Long) {
        HadithLibraryData.updateRemoteHadiths(parsed.extraHadiths)
        HadithLibraryData.activeYouTubeUrl = parsed.youtubeChannelUrl

        _state.value = RemoteSyncState(
            contentVersion = parsed.contentVersion,
            announcement = parsed.announcement,
            extraDailyAyahs = parsed.extraDailyAyahs,
            youtubeChannelUrl = parsed.youtubeChannelUrl,
            availableUpdate = parsed.availableUpdate,
            lastSyncedAtMillis = lastSyncedMillis,
            isSyncing = false
        )
    }

    fun isSafeHttpsUrl(url: String): Boolean {
        if (url.isBlank() || url.length > 512) return false
        return url.startsWith("https://", ignoreCase = true) && !url.contains(" ")
    }
}
