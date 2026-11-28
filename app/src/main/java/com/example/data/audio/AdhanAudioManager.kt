package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import com.example.R
import com.example.data.model.AdhanMuezzin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AdhanAudioManager(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var mediaPlayer: MediaPlayer? = null
    private var activeRingtone: Ringtone? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _currentPlayingMuezzin = MutableStateFlow<AdhanMuezzin?>(null)
    val currentPlayingMuezzin: StateFlow<AdhanMuezzin?> = _currentPlayingMuezzin.asStateFlow()

    fun playAdhan(muezzin: AdhanMuezzin, onCompletion: (() -> Unit)? = null) {
        stopAdhan()
        _currentPlayingMuezzin.value = muezzin

        if (muezzin == AdhanMuezzin.SOFT_TONE) {
            playSoftNotificationTone(onCompletion)
            return
        }

        requestAudioFocus()

        if (muezzin.isOfflineBundled || muezzin.previewUrl.isBlank()) {
            playBundledVocalAdhan(onCompletion)
        } else {
            // Try streaming chosen muezzin; seamlessly fallback to authentic bundled vocal Adhan if offline or stream error
            playRemoteWithOfflineFallback(muezzin.previewUrl, onCompletion)
        }
    }

    private fun buildAudioAttributes(): AudioAttributes {
        return AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }

    private fun playBundledVocalAdhan(onCompletion: (() -> Unit)? = null) {
        try {
            val afd = appContext.resources.openRawResourceFd(R.raw.adhan_qatami)
            if (afd == null) {
                playSoftNotificationTone(onCompletion)
                return
            }

            // Instantiate fresh MediaPlayer in IDLE state, set AudioAttributes FIRST before setDataSource (avoids state 8 error!)
            val player = MediaPlayer().apply {
                setAudioAttributes(buildAudioAttributes())
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                setOnPreparedListener { mp ->
                    _isLoading.value = false
                    _isPlaying.value = true
                    try {
                        mp.start()
                    } catch (e: Exception) {
                        Log.e("AdhanAudioManager", "Error starting bundled Adhan", e)
                        stopAdhan()
                    }
                }
                setOnCompletionListener {
                    stopAdhan()
                    onCompletion?.invoke()
                }
                setOnErrorListener { _, what, extra ->
                    Log.w("AdhanAudioManager", "Bundled MediaPlayer error what=$what extra=$extra")
                    stopAdhan()
                    playSoftNotificationTone(onCompletion)
                    true
                }
            }
            afd.close()

            mediaPlayer = player
            _isLoading.value = true
            player.prepareAsync()
        } catch (e: Exception) {
            Log.e("AdhanAudioManager", "Error preparing bundled vocal Adhan", e)
            stopAdhan()
            playSoftNotificationTone(onCompletion)
        }
    }

    private fun playRemoteWithOfflineFallback(url: String, onCompletion: (() -> Unit)? = null) {
        try {
            val player = MediaPlayer().apply {
                // MUST call setAudioAttributes in IDLE state BEFORE setDataSource!
                setAudioAttributes(buildAudioAttributes())
                setDataSource(url)
                setOnPreparedListener { mp ->
                    _isLoading.value = false
                    _isPlaying.value = true
                    try {
                        mp.start()
                    } catch (e: Exception) {
                        Log.e("AdhanAudioManager", "Error starting streamed Adhan", e)
                        fallbackToBundledAdhan(onCompletion)
                    }
                }
                setOnCompletionListener {
                    stopAdhan()
                    onCompletion?.invoke()
                }
                setOnErrorListener { _, what, extra ->
                    Log.w("AdhanAudioManager", "Stream error what=$what extra=$extra, falling back to offline vocal Adhan")
                    fallbackToBundledAdhan(onCompletion)
                    true
                }
            }
            mediaPlayer = player
            _isLoading.value = true
            player.prepareAsync()
        } catch (e: Exception) {
            Log.w("AdhanAudioManager", "Cannot stream remote Adhan, using bundled offline Adhan", e)
            fallbackToBundledAdhan(onCompletion)
        }
    }

    private fun fallbackToBundledAdhan(onCompletion: (() -> Unit)? = null) {
        val current = _currentPlayingMuezzin.value
        releasePlayerOnly()
        _currentPlayingMuezzin.value = current
        playBundledVocalAdhan(onCompletion)
    }

    private fun playSoftNotificationTone(onCompletion: (() -> Unit)? = null) {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            val ringtone = RingtoneManager.getRingtone(appContext, uri)
            activeRingtone = ringtone
            _isLoading.value = false
            _isPlaying.value = true
            ringtone?.play()
        } catch (e: Exception) {
            Log.e("AdhanAudioManager", "Failed to play soft notification tone", e)
            _isPlaying.value = false
            _currentPlayingMuezzin.value = null
            onCompletion?.invoke()
        }
    }

    private fun requestAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(buildAudioAttributes())
                    .setAcceptsDelayedFocusGain(false)
                    .build()
                audioFocusRequest = req
                audioManager?.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                audioManager?.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
            }
        } catch (e: Exception) {
            Log.w("AdhanAudioManager", "Audio focus request failed", e)
        }
    }

    private fun abandonAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager?.abandonAudioFocus(null)
            }
        } catch (_: Exception) {}
    }

    private fun releasePlayerOnly() {
        try {
            mediaPlayer?.let { mp ->
                mp.setOnPreparedListener(null)
                mp.setOnCompletionListener(null)
                mp.setOnErrorListener(null)
                try {
                    if (mp.isPlaying) mp.stop()
                } catch (_: IllegalStateException) {}
                mp.reset()
                mp.release()
            }
        } catch (e: Exception) {
            Log.e("AdhanAudioManager", "Error releasing MediaPlayer", e)
        } finally {
            mediaPlayer = null
        }

        try {
            activeRingtone?.stop()
        } catch (_: Exception) {}
        activeRingtone = null
    }

    fun stopAdhan() {
        releasePlayerOnly()
        abandonAudioFocus()
        _isLoading.value = false
        _isPlaying.value = false
        _currentPlayingMuezzin.value = null
    }

    companion object {
        @Volatile
        private var sharedInstance: AdhanAudioManager? = null

        fun getInstance(context: Context): AdhanAudioManager {
            return sharedInstance ?: synchronized(this) {
                sharedInstance ?: AdhanAudioManager(context.applicationContext).also { sharedInstance = it }
            }
        }
    }
}
