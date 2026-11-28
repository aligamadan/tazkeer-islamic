package com.example.data.quran

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class QuranReciter(
    val editionId: String,
    val nameArabic: String,
    val styleArabic: String
) {
    ALAFASY("ar.alafasy", "مشاري راشد العفاسي", "مرتّل • صوت نقي"),
    ABDUL_BASIT("ar.abdulbasitmurattal", "عبد الباسط عبد الصمد", "مرتّل • تلاوة خاشعة"),
    MAHER("ar.mahermuaiqly", "ماهر المعيقلي", "إمام الحرم المكي"),
    HUSARY("ar.husary", "محمود خليل الحصري", "مرتّل • ضبط وتجويد"),
    MINSHAWI("ar.minshawi", "محمد صديق المنشاوي", "مرتّل • صوت مؤثر");

    companion object {
        fun fromId(id: String?): QuranReciter {
            return entries.find { it.editionId == id } ?: ALAFASY
        }
    }
}

data class QuranPlaybackState(
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val isPaused: Boolean = false,
    val surahNumber: Int? = null,
    val ayahInSurah: Int? = null,
    val totalAyahsInSurah: Int = 0,
    val reciter: QuranReciter = QuranReciter.ALAFASY,
    val continuousPlay: Boolean = true,
    val errorMessage: String? = null
)

class QuranAudioPlayer(context: Context, initialReciter: QuranReciter = QuranReciter.ALAFASY) {
    private val appContext = context.applicationContext
    private val systemAudioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var mediaPlayer: MediaPlayer? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private val _state = MutableStateFlow(QuranPlaybackState(reciter = initialReciter))
    val state: StateFlow<QuranPlaybackState> = _state.asStateFlow()

    fun setReciter(reciter: QuranReciter) {
        val current = _state.value
        _state.value = current.copy(reciter = reciter, errorMessage = null)
        if ((current.isPlaying || current.isLoading) && current.surahNumber != null && current.ayahInSurah != null) {
            playAyah(current.surahNumber, current.ayahInSurah, current.totalAyahsInSurah, current.continuousPlay)
        }
    }

    fun playAyah(
        surahNumber: Int,
        ayahInSurah: Int,
        totalAyahsInSurah: Int,
        continuousPlay: Boolean = true
    ) {
        releasePlayerOnly()
        val reciter = _state.value.reciter
        val globalAyahNumber = computeGlobalAyahNumber(surahNumber, ayahInSurah)
        val primaryUrl = "https://cdn.islamic.network/quran/audio/128/${reciter.editionId}/$globalAyahNumber.mp3"
        val fallbackUrl = "https://cdn.islamic.network/quran/audio/64/${reciter.editionId}/$globalAyahNumber.mp3"

        _state.value = _state.value.copy(
            isPlaying = false,
            isLoading = true,
            isPaused = false,
            surahNumber = surahNumber,
            ayahInSurah = ayahInSurah,
            totalAyahsInSurah = totalAyahsInSurah,
            continuousPlay = continuousPlay,
            errorMessage = null
        )

        startStreamingUrl(
            url = primaryUrl,
            fallbackUrl = fallbackUrl,
            surahNumber = surahNumber,
            ayahInSurah = ayahInSurah,
            totalAyahsInSurah = totalAyahsInSurah
        )
    }

    private fun startStreamingUrl(
        url: String,
        fallbackUrl: String?,
        surahNumber: Int,
        ayahInSurah: Int,
        totalAyahsInSurah: Int
    ) {
        try {
            requestAudioFocus()
            val player = MediaPlayer()
            // Always set AudioAttributes in IDLE state BEFORE setDataSource
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            player.setDataSource(url)
            player.setOnPreparedListener { mp ->
                mp.start()
                _state.value = _state.value.copy(
                    isPlaying = true,
                    isLoading = false,
                    isPaused = false,
                    errorMessage = null
                )
            }
            player.setOnCompletionListener {
                val current = _state.value
                if (current.continuousPlay && ayahInSurah < totalAyahsInSurah) {
                    mainHandler.post {
                        playAyah(surahNumber, ayahInSurah + 1, totalAyahsInSurah, true)
                    }
                } else {
                    stop()
                }
            }
            player.setOnErrorListener { _, _, _ ->
                if (fallbackUrl != null) {
                    releasePlayerOnly()
                    mainHandler.post {
                        startStreamingUrl(fallbackUrl, null, surahNumber, ayahInSurah, totalAyahsInSurah)
                    }
                } else {
                    releasePlayerOnly()
                    abandonAudioFocus()
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        isLoading = false,
                        isPaused = false,
                        errorMessage = "تعذّر تشغيل التلاوة. تأكد من الاتصال بالإنترنت أو جرّب قارئًا آخر."
                    )
                }
                true
            }
            mediaPlayer = player
            player.prepareAsync()
        } catch (_: Exception) {
            if (fallbackUrl != null) {
                releasePlayerOnly()
                startStreamingUrl(fallbackUrl, null, surahNumber, ayahInSurah, totalAyahsInSurah)
            } else {
                releasePlayerOnly()
                abandonAudioFocus()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    isLoading = false,
                    isPaused = false,
                    errorMessage = "تعذّر الاتصال بخادم التلاوة الصوتية."
                )
            }
        }
    }

    fun togglePlayPause() {
        val current = _state.value
        val mp = mediaPlayer
        if (mp != null) {
            try {
                if (current.isPlaying && mp.isPlaying) {
                    mp.pause()
                    _state.value = current.copy(isPlaying = false, isPaused = true)
                    return
                } else if (current.isPaused) {
                    requestAudioFocus()
                    mp.start()
                    _state.value = current.copy(isPlaying = true, isPaused = false)
                    return
                }
            } catch (_: Exception) {
                // Fall through to replay
            }
        }
        val s = current.surahNumber ?: return
        val a = current.ayahInSurah ?: 1
        playAyah(s, a, current.totalAyahsInSurah, current.continuousPlay)
    }

    fun playNextAyah() {
        val current = _state.value
        val s = current.surahNumber ?: return
        val a = current.ayahInSurah ?: return
        if (a < current.totalAyahsInSurah) {
            playAyah(s, a + 1, current.totalAyahsInSurah, current.continuousPlay)
        }
    }

    fun playPreviousAyah() {
        val current = _state.value
        val s = current.surahNumber ?: return
        val a = current.ayahInSurah ?: return
        if (a > 1) {
            playAyah(s, a - 1, current.totalAyahsInSurah, current.continuousPlay)
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    fun stop() {
        releasePlayerOnly()
        abandonAudioFocus()
        _state.value = _state.value.copy(
            isPlaying = false,
            isLoading = false,
            isPaused = false,
            surahNumber = null,
            ayahInSurah = null,
            errorMessage = null
        )
    }

    private fun releasePlayerOnly() {
        try {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        } catch (_: Exception) {
        } finally {
            mediaPlayer = null
        }
    }

    private fun requestAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .build()
                audioFocusRequest = focusRequest
                systemAudioManager.requestAudioFocus(focusRequest)
            } else {
                @Suppress("DEPRECATION")
                systemAudioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
        } catch (_: Exception) {}
    }

    private fun abandonAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { systemAudioManager.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            }
        } catch (_: Exception) {}
    }

    companion object {
        fun computeGlobalAyahNumber(surahNumber: Int, ayahInSurah: Int): Int {
            var offset = 0
            for (surah in QuranData.SURAHS) {
                if (surah.number < surahNumber) {
                    offset += surah.ayahsCount
                } else {
                    break
                }
            }
            return (offset + ayahInSurah).coerceIn(1, 6236)
        }
    }
}
