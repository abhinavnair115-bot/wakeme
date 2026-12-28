package com.wakeme.alarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pm = context.getSystemService(PowerManager::class.java)
        val wl = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WakeMe:TriggerLock")
        wl?.acquire(30_000L)

        val svcIntent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_START
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1))
            putExtra(AlarmScheduler.EXTRA_IS_WAKE_CHECK, intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_WAKE_CHECK, false))
            putExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 0))
            putExtra(AlarmScheduler.EXTRA_CUSTOM_LABEL, intent.getStringExtra(AlarmScheduler.EXTRA_CUSTOM_LABEL))
        }
        ContextCompat.startForegroundService(context, svcIntent)
    }
}
