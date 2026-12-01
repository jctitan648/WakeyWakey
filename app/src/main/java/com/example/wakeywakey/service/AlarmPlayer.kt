package com.example.wakeywakey.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.net.toUri

object AlarmPlayer {

    private var activeMediaPlayer: MediaPlayer? = null
    private var activeRingtone: Ringtone? = null
    private var activeVibrator: Vibrator? = null
    private var focusRequest: AudioFocusRequest? = null
    var isRinging: Boolean = false
        private set

    @Synchronized
    fun startAlarm(context: Context) {
        if (isRinging) return
        isRinging = true

        val sharedPrefs = context.getSharedPreferences("wakeywakey_prefs", Context.MODE_PRIVATE)
        val ringtoneUriString = sharedPrefs.getString("ringtone_uri", "") ?: ""
        val isVibrationEnabled = sharedPrefs.getBoolean("vibration_enabled", true)
        val isHeadsetOnlyEnabled = sharedPrefs.getBoolean("headset_only_enabled", false)

        val defaultAlarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: Settings.System.DEFAULT_ALARM_ALERT_URI

        val soundUri = try {
            if (ringtoneUriString.isNotEmpty()) ringtoneUriString.toUri() else defaultAlarmUri
        } catch (_: Exception) {
            defaultAlarmUri
        }

        val usage = if (isHeadsetOnlyEnabled) AudioAttributes.USAGE_MEDIA else AudioAttributes.USAGE_ALARM
        val attributes = AudioAttributes.Builder()
            .setUsage(usage)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        // 1. Request Audio Focus with TRANSIENT gain (Notifies background media players to auto-resume when focus is abandoned)
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attributes)
                    .setWillPauseWhenDucked(true)
                    .setOnAudioFocusChangeListener { _ -> }
                    .build()
                focusRequest = req
                audioManager.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    { _ -> },
                    if (isHeadsetOnlyEnabled) AudioManager.STREAM_MUSIC else AudioManager.STREAM_ALARM,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
            }
        }

        // 2. Play Audio (Try RingtoneManager first, then MediaPlayer)
        var played = false
        try {
            var ringtone = RingtoneManager.getRingtone(context, soundUri)
            if (ringtone == null) {
                ringtone = RingtoneManager.getRingtone(context, defaultAlarmUri)
            }
            if (ringtone != null) {
                ringtone.audioAttributes = attributes
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ringtone.isLooping = true
                }
                ringtone.play()
                activeRingtone = ringtone
                played = true
            }
        } catch (_: Exception) {
        }

        if (!played) {
            try {
                val mp = MediaPlayer().apply {
                    setDataSource(context, soundUri)
                    setAudioAttributes(attributes)
                    isLooping = true
                    prepare()
                    start()
                }
                activeMediaPlayer = mp
            } catch (_: Exception) {
            }
        }

        // 3. Start Continuous Vibration Loop
        if (isVibrationEnabled) {
            startVibration(context)
        }
    }

    @Synchronized
    fun stopAlarm(context: Context) {
        isRinging = false

        // Stop Audio
        try {
            activeRingtone?.stop()
            activeRingtone = null

            activeMediaPlayer?.apply {
                if (isPlaying) stop()
                release()
            }
            activeMediaPlayer = null
        } catch (_: Exception) {
        }

        // Abandon Audio Focus
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (audioManager != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                    focusRequest = null
                } else {
                    @Suppress("DEPRECATION")
                    audioManager.abandonAudioFocus(null)
                }
            }
        } catch (_: Exception) {
        }

        // Cancel Vibration
        stopVibration(context)
    }

    private fun startVibration(context: Context) {
        try {
            val timings = longArrayOf(0, 500, 200, 500, 200, 500, 1000)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                val vibrator = vibratorManager?.defaultVibrator
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, 0))
                activeVibrator = vibrator
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                @Suppress("DEPRECATION")
                vibrator?.vibrate(timings, 0)
                activeVibrator = vibrator
            }
        } catch (_: Exception) {
        }
    }

    private fun stopVibration(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator?.cancel()
            }
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            vibrator?.cancel()
            activeVibrator?.cancel()
            activeVibrator = null
        } catch (_: Exception) {
        }
    }
}