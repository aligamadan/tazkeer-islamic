package com.example.data.ai

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File

private const val TAG = "VoiceRecorderHelper"

/**
 * Lightweight AAC/M4A microphone recorder for Quran recitation checking.
 * Produces compact audio/mp4 recordings well under Gemini's 20MB inline limit.
 */
class VoiceRecorderHelper(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var isRecordingActive = false

    fun startRecording(): Result<File> {
        stopAndReleaseOnly()
        return try {
            val file = File(context.cacheDir, "recitation_${System.currentTimeMillis()}.m4a")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64_000)
                setAudioSamplingRate(16_000)
                setAudioChannels(1)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }

            recorder = mediaRecorder
            outputFile = file
            isRecordingActive = true
            Result.success(file)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start audio recording", e)
            stopAndReleaseOnly()
            Result.failure(e)
        }
    }

    fun getNormalizedAmplitude(): Float {
        if (!isRecordingActive) return 0f
        return try {
            val maxAmp = recorder?.maxAmplitude ?: 0
            (maxAmp / 18_000f).coerceIn(0f, 1f)
        } catch (_: Exception) {
            0f
        }
    }

    fun stopAndReadBytes(): Result<ByteArray> {
        val file = outputFile
        if (!isRecordingActive || file == null) {
            return Result.failure(IllegalStateException("لا يوجد تسجيل نشط حالياً"))
        }
        return try {
            recorder?.stop()
            stopAndReleaseOnly()
            val bytes = if (file.exists()) file.readBytes() else ByteArray(0)
            try { file.delete() } catch (_: Exception) {}
            if (bytes.size < 512) {
                Result.failure(IllegalStateException("التسجيل قصير جداً أو لم يتم التقاط صوت، يرجى المحاولة مرة أخرى."))
            } else if (bytes.size > 18 * 1024 * 1024) {
                Result.failure(IllegalStateException("التسجيل طويل جداً، يرجى تسميع مقطع أقصر."))
            } else {
                Result.success(bytes)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stop recording", e)
            stopAndReleaseOnly()
            try { file.delete() } catch (_: Exception) {}
            Result.failure(IllegalStateException("تعذّر حفظ التسجيل الصوتي، يرجى التسميع لمدة ثانية على الأقل."))
        }
    }

    fun cancelRecording() {
        val file = outputFile
        stopAndReleaseOnly()
        try { file?.delete() } catch (_: Exception) {}
    }

    private fun stopAndReleaseOnly() {
        isRecordingActive = false
        try {
            recorder?.reset()
            recorder?.release()
        } catch (_: Exception) {
        } finally {
            recorder = null
        }
    }
}
