package com.example.data.ai

import android.util.Log
import com.example.data.sync.SimpleJsonParser
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

private const val TAG = "QuranRecitationRepo"

enum class WordRecitationStatus {
    CORRECT,
    WRONG,
    MISSING
}

data class RecitationWordFeedback(
    val expectedWord: String,
    val status: WordRecitationStatus,
    val spokenWord: String = "",
    val correctionNote: String = ""
)

data class RecitationAnalysisResult(
    val accuracyPercent: Int,
    val heardTranscript: String,
    val summaryArabic: String,
    val words: List<RecitationWordFeedback>
) {
    val mistakesCount: Int
        get() = words.count { it.status != WordRecitationStatus.CORRECT }

    val correctCount: Int
        get() = words.count { it.status == WordRecitationStatus.CORRECT }
}

/**
 * Uses Firebase AI Logic (Gemini 3.8 Flash) with multimodal audio input and structured JSON schema
 * to verify Quran recitation word-by-word and pinpoint pronunciation, harakat, or memorization errors.
 */
class QuranRecitationRepository {

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "accuracyPercent" to Schema.integer(
                description = "Overall recitation accuracy percentage from 0 to 100."
            ),
            "heardTranscript" to Schema.string(
                description = "Exact Arabic transcription of what the user actually recited in the audio."
            ),
            "summaryArabic" to Schema.string(
                description = "Brief encouraging feedback in Arabic summarizing performance and main tajweed/memorization tip."
            ),
            "words" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "expectedWord" to Schema.string(
                            description = "Exact reference word from the Quran verse in order."
                        ),
                        "status" to Schema.enumeration(
                            values = listOf("CORRECT", "WRONG", "MISSING"),
                            description = "CORRECT if recited accurately, WRONG if mispronounced/wrong harakah/replaced, MISSING if skipped."
                        ),
                        "spokenWord" to Schema.string(
                            description = "What the user actually said for this word (empty if CORRECT or MISSING)."
                        ),
                        "correctionNote" to Schema.string(
                            description = "Short Arabic explanation of the mistake and correct pronunciation/harakah (empty if CORRECT)."
                        )
                    ),
                    optionalProperties = listOf("spokenWord", "correctionNote")
                ),
                description = "Ordered word-by-word alignment against the reference Quran verse."
            )
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = this@QuranRecitationRepository.responseSchema
                temperature = 0.1f
            }
        )
    }

    suspend fun evaluateRecitation(
        audioBytes: ByteArray,
        surahNameArabic: String,
        ayahRangeLabel: String,
        expectedArabicText: String
    ): RecitationAnalysisResult {
        val prompt = buildString {
            appendLine("أنت معلم قرآن مجاز خبير في التسميع والتجويد وضبط التلاوة برواية حفص عن عاصم.")
            appendLine("استمع بدقة شديدة للتسجيل الصوتي المرفق للمستخدم وهو يسمّع من سورة $surahNameArabic ($ayahRangeLabel).")
            appendLine("النص القرآني المرجعي الصحيح:")
            appendLine(expectedArabicText)
            appendLine()
            appendLine("القواعد الصارمة للتقييم:")
            appendLine("1. قارن تلاوة المستخدم كلمة بكلمة بالترتيب مع كل كلمة في النص المرجعي.")
            appendLine("2. إذا كان الصوت صامتاً أو غير مفهوم أو لا يحتوي على تلاوة قرآنية، فاجعل accuracyPercent = 0 واجعل حالة الكلمات MISSING واذكر ذلك بوضوح في summaryArabic.")
            appendLine("3. إذا نطق المستخدم الكلمة بشكل صحيح (حروفاً وتشكيلًا أساسياً) فاجعل status = CORRECT.")
            appendLine("4. إذا أخطأ في حرف أو حركة إعرابية/تشكيل يغيّر النطق أو أبدل كلمة بأخرى فاجعل status = WRONG، واكتب ما نطقه في spokenWord، واشرح التصحيح باختصار واضح بالعربية في correctionNote.")
            appendLine("5. إذا نسي كلمة أو تجاوزها فاجعل status = MISSING واكتب في correctionNote: كلمة منسية لم تُتلَ.")
            appendLine("6. أدرج كل كلمات النص المرجعي بالترتيب في مصفوفة words دون اختصار.")
        }

        try {
            val response = withTimeout(60_000L) {
                model.generateContent(
                    content {
                        inlineData(audioBytes, "audio/mp4")
                        text(prompt)
                    }
                )
            }
            val rawJson = response.text
                ?: throw IllegalStateException("لم يُرجع الذكاء الاصطناعي نتيجة، يرجى إعادة المحاولة.")

            return parseAnalysisJson(rawJson, expectedArabicText)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Recitation analysis timed out", e)
            throw IllegalStateException("استغرق فحص التلاوة وقتاً أطول من المعتاد. تأكد من الاتصال بالإنترنت وحاول مرة أخرى.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Recitation analysis failed", e)
            throw e
        }
    }

    companion object {
        fun parseAnalysisJson(jsonString: String, fallbackExpectedText: String): RecitationAnalysisResult {
            val root = SimpleJsonParser.parseObject(jsonString)
            val accuracy = ((root["accuracyPercent"] as? Number)?.toInt() ?: 0).coerceIn(0, 100)
            val transcript = (root["heardTranscript"] as? String)?.trim().orEmpty()
            val summary = (root["summaryArabic"] as? String)?.trim()
                ?.ifBlank { "تم فحص تلاوتك بنجاح." }
                ?: "تم فحص تلاوتك بنجاح."

            val parsedWords = mutableListOf<RecitationWordFeedback>()
            val rawWords = root["words"] as? List<*>
            if (rawWords != null) {
                for (entry in rawWords) {
                    @Suppress("UNCHECKED_CAST")
                    val map = entry as? Map<String, Any?> ?: continue
                    val expected = (map["expectedWord"] as? String)?.trim().orEmpty()
                    if (expected.isBlank()) continue
                    val statusStr = (map["status"] as? String)?.trim()?.uppercase() ?: "WRONG"
                    val status = when (statusStr) {
                        "CORRECT" -> WordRecitationStatus.CORRECT
                        "MISSING" -> WordRecitationStatus.MISSING
                        else -> WordRecitationStatus.WRONG
                    }
                    val spoken = (map["spokenWord"] as? String)?.trim().orEmpty()
                    val note = (map["correctionNote"] as? String)?.trim().orEmpty()
                    parsedWords.add(
                        RecitationWordFeedback(
                            expectedWord = expected,
                            status = status,
                            spokenWord = spoken,
                            correctionNote = note
                        )
                    )
                }
            }

            if (parsedWords.isEmpty() && fallbackExpectedText.isNotBlank()) {
                fallbackExpectedText.split(Regex("\\s+"))
                    .filter { it.isNotBlank() }
                    .forEach { w ->
                        parsedWords.add(
                            RecitationWordFeedback(
                                expectedWord = w,
                                status = if (accuracy >= 85) WordRecitationStatus.CORRECT else WordRecitationStatus.MISSING
                            )
                        )
                    }
            }

            return RecitationAnalysisResult(
                accuracyPercent = accuracy,
                heardTranscript = transcript,
                summaryArabic = summary,
                words = parsedWords
            )
        }
    }
}
