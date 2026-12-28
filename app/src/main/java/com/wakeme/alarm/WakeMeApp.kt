package com.wakeme.alarm

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.media.AudioAttributes
import com.wakeme.alarm.data.AlarmStore
import java.io.File

class WakeMeApp : Application() {
    lateinit var photosDir: File
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        photosDir = File(filesDir, "mission_photos").apply { mkdirs() }
        AlarmStore.init(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            "Active Alarms",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Full-screen high-priority wake-up alarms"
            setBypassDnd(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            setSound(null, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
        val checkChannel = NotificationChannel(
            CHANNEL_WAKE_CHECK,
            "Wake-Up Check & Sleep Timer",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Optional wake-up check reminders and sleep sound status"
        }
        nm.createNotificationChannel(alarmChannel)
        nm.createNotificationChannel(checkChannel)
    }

    companion object {
        const val CHANNEL_ALARM = "wakeme_alarm_high"
        const val CHANNEL_WAKE_CHECK = "wakeme_check_status"
        lateinit var instance: WakeMeApp
            private set
    }
}
