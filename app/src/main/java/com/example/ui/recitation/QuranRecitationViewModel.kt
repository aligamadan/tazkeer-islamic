package com.example.ui.recitation

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.QuranRecitationRepository
import com.example.data.ai.RecitationAnalysisResult
import com.example.data.ai.VoiceRecorderHelper
import com.example.data.quran.Ayah
import com.example.data.quran.QuranData
import com.example.data.quran.QuranLoadResult
import com.example.data.quran.QuranRepository
import com.example.data.quran.SurahInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "QuranRecitationVM"
private const val MAX_AYAH_SPAN = 7

sealed interface RecitationStage {
    data object Idle : RecitationStage
    data class Recording(val elapsedSeconds: Int, val amplitude: Float) : RecitationStage
    data object Analyzing : RecitationStage
    data class Result(val analysis: RecitationAnalysisResult) : RecitationStage
    data class Error(val message: String) : RecitationStage
}

data class MushafToken(
    val globalWordIndex: Int,
    val text: String,
    val ayahNumber: Int,
    val isAyahEndMarker: Boolean = false
)

data class RecitationUiState(
    val selectedSurah: SurahInfo = QuranData.SURAHS.first(),
    val surahAyahs: List<Ayah> = emptyList(),
    val isLoadingSurah: Boolean = true,
    val surahLoadError: String? = null,
    val startAyahNumber: Int = 1,
    val endAyahNumber: Int = 5,
    val hideTextWhileReciting: Boolean = true,
    val revealedHintCount: Int = 0,
    val stage: RecitationStage = RecitationStage.Idle
) {
    val activeAyahs: List<Ayah>
        get() = surahAyahs.filter { it.numberInSurah in startAyahNumber..endAyahNumber }

    val expectedCombinedText: String
        get() = activeAyahs.joinToString(separator = " ") { it.textArabic }

    val totalWordCount: Int
        get() = expectedCombinedText.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    val mushafTokens: List<MushafToken>
        get() {
            val result = mutableListOf<MushafToken>()
            var wordIdx = 0
            activeAyahs.forEach { ayah ->
                val words = ayah.textArabic.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                words.forEach { w ->
                    result.add(MushafToken(globalWordIndex = wordIdx, text = w, ayahNumber = ayah.numberInSurah))
                    wordIdx++
                }
                result.add(
                    MushafToken(
                        globalWordIndex = -1,
                        text = "﴿${toArabicDigits(ayah.numberInSurah)}﴾",
                        ayahNumber = ayah.numberInSurah,
                        isAyahEndMarker = true
                    )
                )
            }
            return result
        }

    val ayahRangeLabel: String
        get() = if (startAyahNumber == endAyahNumber) {
            "الآية ${toArabicDigits(startAyahNumber)}"
        } else {
            "الآيات ${toArabicDigits(startAyahNumber)} - ${toArabicDigits(endAyahNumber)}"
        }

    private fun toArabicDigits(num: Int): String {
        val arabic = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        return num.toString().map { if (it in '0'..'9') arabic[it - '0'] else it }.joinToString("")
    }
}

class QuranRecitationViewModel(
    context: Context,
    initialSurahNumber: Int = 1,
    initialStartAyah: Int = 1
) : ViewModel() {

    private val quranRepository = QuranRepository(context.applicationContext)
    private val aiRepository = QuranRecitationRepository()
    private val voiceRecorder = VoiceRecorderHelper(context.applicationContext)

    private val _uiState = MutableStateFlow(
        RecitationUiState(
            selectedSurah = QuranData.SURAHS.find { it.number == initialSurahNumber } ?: QuranData.SURAHS.first(),
            startAyahNumber = initialStartAyah.coerceAtLeast(1)
        )
    )
    val uiState: StateFlow<RecitationUiState> = _uiState.asStateFlow()

    private var recordingTickerJob: Job? = null

    init {
        selectSurah(_uiState.value.selectedSurah, initialStartAyah.coerceAtLeast(1))
    }

    fun selectSurah(surah: SurahInfo, startAyah: Int = 1) {
        cancelRecording()
        val safeStart = startAyah.coerceIn(1, surah.ayahsCount.coerceAtLeast(1))
        val defaultSpan = if (surah.ayahsCount <= MAX_AYAH_SPAN) surah.ayahsCount else 5
        val defaultEnd = minOf(safeStart + defaultSpan - 1, surah.ayahsCount.coerceAtLeast(1))
        _uiState.value = _uiState.value.copy(
            selectedSurah = surah,
            isLoadingSurah = true,
            surahLoadError = null,
            startAyahNumber = safeStart,
            endAyahNumber = defaultEnd,
            revealedHintCount = 0,
            stage = RecitationStage.Idle
        )
        viewModelScope.launch {
            when (val res = quranRepository.loadSurah(surah.number)) {
                is QuranLoadResult.Success -> {
                    val maxAyah = res.ayahs.size.coerceAtLeast(1)
                    val loadedStart = safeStart.coerceIn(1, maxAyah)
                    val loadedSpan = if (maxAyah <= MAX_AYAH_SPAN) maxAyah else 5
                    val loadedEnd = minOf(loadedStart + loadedSpan - 1, maxAyah)
                    _uiState.value = _uiState.value.copy(
                        surahAyahs = res.ayahs,
                        isLoadingSurah = false,
                        surahLoadError = null,
                        startAyahNumber = loadedStart,
                        endAyahNumber = loadedEnd,
                        revealedHintCount = 0
                    )
                }
                is QuranLoadResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        surahAyahs = emptyList(),
                        isLoadingSurah = false,
                        surahLoadError = res.messageArabic
                    )
                }
            }
        }
    }

    fun setAyahRange(start: Int, end: Int) {
        val maxAyah = _uiState.value.surahAyahs.size.coerceAtLeast(1)
        val safeStart = start.coerceIn(1, maxAyah)
        val safeEnd = end.coerceIn(safeStart, minOf(safeStart + MAX_AYAH_SPAN - 1, maxAyah))
        _uiState.value = _uiState.value.copy(
            startAyahNumber = safeStart,
            endAyahNumber = safeEnd,
            revealedHintCount = 0,
            stage = RecitationStage.Idle
        )
    }

    fun moveToNextRange() {
        val state = _uiState.value
        val maxAyah = state.surahAyahs.size.coerceAtLeast(1)
        val span = (state.endAyahNumber - state.startAyahNumber + 1).coerceIn(1, MAX_AYAH_SPAN)
        if (state.endAyahNumber < maxAyah) {
            val nextStart = state.endAyahNumber + 1
            val nextEnd = minOf(nextStart + span - 1, maxAyah)
            setAyahRange(nextStart, nextEnd)
        } else {
            val nextSurahNum = if (state.selectedSurah.number < 114) state.selectedSurah.number + 1 else 1
            val nextSurah = QuranData.SURAHS.find { it.number == nextSurahNum } ?: QuranData.SURAHS.first()
            selectSurah(nextSurah, 1)
        }
    }

    fun toggleHideText() {
        val nextHide = !_uiState.value.hideTextWhileReciting
        _uiState.value = _uiState.value.copy(
            hideTextWhileReciting = nextHide,
            revealedHintCount = if (nextHide) 0 else _uiState.value.revealedHintCount
        )
    }

    // Tarteel "تلميح" — reveal the next hidden word on the Mushaf page
    fun revealNextHintWord() {
        val state = _uiState.value
        val maxWords = state.totalWordCount
        if (state.revealedHintCount < maxWords) {
            _uiState.value = state.copy(revealedHintCount = state.revealedHintCount + 1)
        }
    }

    // Tarteel tap-to-peek — reveal up to a tapped hidden word
    fun revealUpToWord(wordIndex: Int) {
        val state = _uiState.value
        val target = (wordIndex + 1).coerceIn(0, state.totalWordCount)
        if (target > state.revealedHintCount) {
            _uiState.value = state.copy(revealedHintCount = target)
        }
    }

    fun resetHints() {
        _uiState.value = _uiState.value.copy(revealedHintCount = 0)
    }

    fun startRecording() {
        val state = _uiState.value
        if (state.expectedCombinedText.isBlank()) {
            _uiState.value = state.copy(stage = RecitationStage.Error("يرجى انتظار تحميل آيات السورة أولاً."))
            return
        }

        val startRes = voiceRecorder.startRecording()
        if (startRes.isFailure) {
            val msg = startRes.exceptionOrNull()?.localizedMessage ?: "تعذّر تشغيل الميكروفون، تأكد من منح الإذن."
            _uiState.value = state.copy(stage = RecitationStage.Error(msg))
            return
        }

        _uiState.value = state.copy(stage = RecitationStage.Recording(elapsedSeconds = 0, amplitude = 0.1f))
        recordingTickerJob?.cancel()
        recordingTickerJob = viewModelScope.launch {
            var ticks = 0
            while (true) {
                delay(150)
                ticks++
                val amp = voiceRecorder.getNormalizedAmplitude()
                val secs = (ticks * 150) / 1000
                _uiState.value = _uiState.value.copy(
                    stage = RecitationStage.Recording(elapsedSeconds = secs, amplitude = amp)
                )
                if (secs >= 60) {
                    stopAndEvaluate()
                    break
                }
            }
        }
    }

    fun cancelRecording() {
        recordingTickerJob?.cancel()
        recordingTickerJob = null
        voiceRecorder.cancelRecording()
        if (_uiState.value.stage is RecitationStage.Recording) {
            _uiState.value = _uiState.value.copy(stage = RecitationStage.Idle)
        }
    }

    fun resetToIdle() {
        cancelRecording()
        _uiState.value = _uiState.value.copy(
            stage = RecitationStage.Idle,
            revealedHintCount = 0
        )
    }

    fun stopAndEvaluate() {
        recordingTickerJob?.cancel()
        recordingTickerJob = null

        val state = _uiState.value
        val expectedText = state.expectedCombinedText
        val surahName = state.selectedSurah.nameArabic
        val rangeLabel = state.ayahRangeLabel

        val audioResult = voiceRecorder.stopAndReadBytes()
        if (audioResult.isFailure) {
            val msg = audioResult.exceptionOrNull()?.localizedMessage
                ?: "لم يتم التقاط صوت كافٍ، يرجى المحاولة مرة أخرى."
            _uiState.value = state.copy(stage = RecitationStage.Error(msg))
            return
        }

        val audioBytes = audioResult.getOrThrow()
        _uiState.value = state.copy(stage = RecitationStage.Analyzing)

        viewModelScope.launch {
            try {
                val analysis = aiRepository.evaluateRecitation(
                    audioBytes = audioBytes,
                    surahNameArabic = surahName,
                    ayahRangeLabel = rangeLabel,
                    expectedArabicText = expectedText
                )
                _uiState.value = _uiState.value.copy(stage = RecitationStage.Result(analysis))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI recitation evaluation failed", e)
                val userMsg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "تعذّر تحليل التلاوة بالذكاء الاصطناعي. تأكد من الاتصال بالإنترنت وحاول مجدداً."
                _uiState.value = _uiState.value.copy(stage = RecitationStage.Error(userMsg))
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelRecording()
    }
}
