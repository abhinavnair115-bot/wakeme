package com.wakeme.alarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.wakeme.alarm.MainActivity
import com.wakeme.alarm.data.AlarmStore
import com.wakeme.alarm.model.AlarmItem

object AlarmScheduler {
    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_IS_WAKE_CHECK = "extra_is_wake_check"
    const val EXTRA_SNOOZE_COUNT = "extra_snooze_count"
    const val EXTRA_CUSTOM_LABEL = "extra_custom_label"

    fun scheduleAlarm(context: Context, alarm: AlarmItem, overrideTriggerMs: Long? = null, snoozeCount: Int = 0): Long? {
        if (!alarm.enabled && overrideTriggerMs == null) {
            cancelAlarm(context, alarm.id)
            return null
        }
        val am = context.getSystemService(AlarmManager::class.java) ?: return null
        val triggerMs = overrideTriggerMs ?: AlarmStore.computeNextTriggerMillis(alarm, System.currentTimeMillis())

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "com.wakeme.alarm.TRIGGER_${alarm.id}"
            putExtra(EXTRA_ALARM_ID, alarm.id)
            putExtra(EXTRA_SNOOZE_COUNT, snoozeCount)
            putExtra(EXTRA_CUSTOM_LABEL, alarm.label)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alarm.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val showIntent = PendingIntent.getActivity(
            context,
            alarm.id + 50_000,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val info = AlarmManager.AlarmClockInfo(triggerMs, showIntent)
        runCatching {
            am.setAlarmClock(info, pi)
        }
        return triggerMs
    }

    fun scheduleWakeCheck(context: Context, alarmId: Int, label: String, minutesLater: Int) {
        if (minutesLater <= 0) return
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val reqCode = (alarmId + 100_000) and 0x7FFFFFFF
        val triggerMs = System.currentTimeMillis() + minutesLater * 60_000L
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "com.wakeme.alarm.WAKECHECK_$alarmId"
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_IS_WAKE_CHECK, true)
            putExtra(EXTRA_CUSTOM_LABEL, "Wake-Up Check · $label")
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val showIntent = PendingIntent.getActivity(
            context,
            reqCode + 1,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerMs, showIntent), pi)
        }
    }

    fun cancelAlarm(context: Context, alarmId: Int) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "com.wakeme.alarm.TRIGGER_$alarmId"
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alarmId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }

    fun rescheduleAll(context: Context) {
        AlarmStore.init(context)
        AlarmStore.loadAlarms().filter { it.enabled }.forEach { scheduleAlarm(context, it) }
    }
}
