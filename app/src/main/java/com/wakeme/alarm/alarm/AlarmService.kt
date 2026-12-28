package com.wakeme.alarm.alarm

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.wakeme.alarm.R
import com.wakeme.alarm.WakeMeApp
import com.wakeme.alarm.audio.AlarmToneSynth
import com.wakeme.alarm.data.AlarmStore
import com.wakeme.alarm.model.AlarmItem
import com.wakeme.alarm.model.AlarmTonePreset
import com.wakeme.alarm.ui.screens.AlarmRingingActivity

class AlarmService : Service() {
    private var mediaPlayer: MediaPlayer? = null
    private var synthFallback: AlarmToneSynth? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())
    private var fadeRunnable: Runnable? = null

    private var activeAlarmId: Int = -1
    private var activeSnoozeCount: Int = 0
    private var isWakeCheck: Boolean = false
    private var activeStartedAtMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopAlarmAndSelf()
                return START_NOT_STICKY
            }
            ACTION_SNOOZE -> {
                val alarm = AlarmStore.loadAlarms().firstOrNull { it.id == activeAlarmId }
                if (alarm != null && activeSnoozeCount < alarm.maxSnoozes) {
                    val nextTrigger = System.currentTimeMillis() + alarm.snoozeMinutes * 60_000L
                    AlarmScheduler.scheduleAlarm(this, alarm, overrideTriggerMs = nextTrigger, snoozeCount = activeSnoozeCount + 1)
                }
                stopAlarmAndSelf()
                return START_NOT_STICKY
            }
            else -> {
                activeAlarmId = intent?.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1) ?: -1
                activeSnoozeCount = intent?.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 0) ?: 0
                isWakeCheck = intent?.getBooleanExtra(AlarmScheduler.EXTRA_IS_WAKE_CHECK, false) ?: false
                activeStartedAtMs = System.currentTimeMillis()
                val customLabel = intent?.getStringExtra(AlarmScheduler.EXTRA_CUSTOM_LABEL)

                AlarmStore.init(this)
                val alarm = AlarmStore.loadAlarms().firstOrNull { it.id == activeAlarmId }
                val label = customLabel ?: alarm?.label ?: "WakeMe Alarm"

                acquireWakeLock()
                startForegroundCompat(buildNotification(label))
                if (alarm != null && !isWakeCheck) {
                    if (alarm.repeatDays.isNotEmpty()) {
                        AlarmScheduler.scheduleAlarm(this, alarm)
                    } else if (!alarm.isQuickAlarm) {
                        AlarmStore.upsertAlarm(alarm.copy(enabled = false))
                    }
                }
                playAlarmAudio(alarm)
                if (alarm?.vibrate != false) startVibration()
                launchRingingScreen(label)

                // Safety auto-stop after 20 minutes to protect speaker & battery if phone left unattended
                handler.removeCallbacks(safetyStopRunnable)
                handler.postDelayed(safetyStopRunnable, 20 * 60_000L)
                return START_STICKY
            }
        }
    }

    private val safetyStopRunnable = Runnable { stopAlarmAndSelf() }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun buildNotification(label: String): Notification {
        val fullScreenIntent = Intent(this, AlarmRingingActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, activeAlarmId)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, activeSnoozeCount)
            putExtra(AlarmScheduler.EXTRA_IS_WAKE_CHECK, isWakeCheck)
            putExtra(AlarmScheduler.EXTRA_CUSTOM_LABEL, label)
            putExtra(EXTRA_STARTED_AT_MS, activeStartedAtMs)
        }
        val fullScreenPi = PendingIntent.getActivity(
            this,
            9001,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, WakeMeApp.CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(label)
            .setContentText(if (isWakeCheck) "Tap to confirm you're awake!" else "Complete your wake-up task to dismiss")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPi, true)
            .setContentIntent(fullScreenPi)
            .build()
    }

    private fun launchRingingScreen(label: String) {
        val i = Intent(this, AlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, activeAlarmId)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, activeSnoozeCount)
            putExtra(AlarmScheduler.EXTRA_IS_WAKE_CHECK, isWakeCheck)
            putExtra(AlarmScheduler.EXTRA_CUSTOM_LABEL, label)
            putExtra(EXTRA_STARTED_AT_MS, activeStartedAtMs)
        }
        runCatching { startActivity(i) }
    }

    private fun playAlarmAudio(alarm: AlarmItem?) {
        stopAudio()
        val preset = alarm?.tonePreset ?: AlarmTonePreset.SUNRISE_CHIME
        val targetVol = ((alarm?.volumePct ?: 90) / 100f).coerceIn(0.15f, 1f)
        val fadeSec = (alarm?.fadeInSeconds ?: 15).coerceIn(0, 120)
        val strict = alarm?.strictVolume ?: true

        if (strict) {
            runCatching {
                val am = getSystemService(AudioManager::class.java)
                val max = am?.getStreamMaxVolume(AudioManager.STREAM_ALARM) ?: 15
                val minWanted = (max * targetVol).toInt().coerceAtLeast(1)
                if ((am?.getStreamVolume(AudioManager.STREAM_ALARM) ?: 0) < minWanted) {
                    am?.setStreamVolume(AudioManager.STREAM_ALARM, minWanted, 0)
                }
            }
        }

        // Try custom local audio URI first when selected; otherwise use crisp offline AlarmToneSynth
        val customUri = alarm?.customAudioUri
        if (preset == AlarmTonePreset.CUSTOM_AUDIO && !customUri.isNullOrBlank()) {
            val ok = runCatching {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setDataSource(this@AlarmService, Uri.parse(customUri))
                    isLooping = true
                    val startVol = if (fadeSec > 0) 0.12f else targetVol
                    setVolume(startVol, startVol)
                    prepare()
                    start()
                }
                mediaPlayer = mp
            }.isSuccess
            if (ok) {
                scheduleFadeIn(targetVol, fadeSec, strict)
                return
            }
        }

        // Guaranteed offline synthesized tone (never silently fails!)
        synthFallback = AlarmToneSynth().apply {
            setGain(if (fadeSec > 0) 0.15f else targetVol)
            start(preset)
        }
        scheduleFadeIn(targetVol, fadeSec, strict)
    }

    private fun scheduleFadeIn(targetVol: Float, fadeSec: Int, strict: Boolean) {
        val startMs = System.currentTimeMillis()
        val durationMs = (fadeSec * 1000L).coerceAtLeast(1L)
        fadeRunnable?.let { handler.removeCallbacks(it) }
        fadeRunnable = object : Runnable {
            override fun run() {
                val frac = if (fadeSec <= 0) 1f else ((System.currentTimeMillis() - startMs).toFloat() / durationMs).coerceIn(0f, 1f)
                val cur = (0.15f + (targetVol - 0.15f) * frac).coerceIn(0.15f, targetVol)
                mediaPlayer?.let { runCatching { it.setVolume(cur, cur) } }
                synthFallback?.setGain(cur)
                if (strict && frac >= 1f) {
                    runCatching {
                        val am = getSystemService(AudioManager::class.java)
                        val max = am?.getStreamMaxVolume(AudioManager.STREAM_ALARM) ?: 15
                        val want = (max * targetVol).toInt().coerceAtLeast(1)
                        if ((am?.getStreamVolume(AudioManager.STREAM_ALARM) ?: 0) < want) {
                            am?.setStreamVolume(AudioManager.STREAM_ALARM, want, 0)
                        }
                    }
                }
                handler.postDelayed(this, 1000L)
            }
        }
        handler.post(fadeRunnable!!)
    }

    private fun startVibration() {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        } ?: return
        vibrator = vib
        val pattern = longArrayOf(0, 500, 300, 500, 700)
        runCatching {
            vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }

    private fun stopAudio() {
        fadeRunnable?.let { handler.removeCallbacks(it) }
        fadeRunnable = null
        mediaPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        mediaPlayer = null
        synthFallback?.stop()
        synthFallback = null
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java) ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WakeMe:RingingLock").apply {
            acquire(20 * 60_000L)
        }
    }

    private fun stopAlarmAndSelf() {
        handler.removeCallbacks(safetyStopRunnable)
        stopAudio()
        vibrator?.let { runCatching { it.cancel() } }
        vibrator = null
        wakeLock?.let { if (it.isHeld) runCatching { it.release() } }
        wakeLock = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopAudio()
        vibrator?.let { runCatching { it.cancel() } }
        wakeLock?.let { if (it.isHeld) runCatching { it.release() } }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.wakeme.alarm.ACTION_START"
        const val ACTION_STOP = "com.wakeme.alarm.ACTION_STOP"
        const val ACTION_SNOOZE = "com.wakeme.alarm.ACTION_SNOOZE"
        const val EXTRA_STARTED_AT_MS = "extra_started_at_ms"
        private const val NOTIF_ID = 4201
    }
}
