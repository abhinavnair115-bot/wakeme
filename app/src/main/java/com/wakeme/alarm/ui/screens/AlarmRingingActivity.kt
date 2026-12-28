package com.wakeme.alarm.ui.screens

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakeme.alarm.alarm.AlarmScheduler
import com.wakeme.alarm.alarm.AlarmService
import com.wakeme.alarm.data.AlarmStore
import com.wakeme.alarm.model.MissionConfig
import com.wakeme.alarm.model.MissionDifficulty
import com.wakeme.alarm.model.MissionType
import com.wakeme.alarm.model.TaskTargetMode
import com.wakeme.alarm.model.WakeLogEntry
import com.wakeme.alarm.ui.theme.WakeColors
import com.wakeme.alarm.ui.theme.WakeMeTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmRingingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockscreenFlags()
        AlarmStore.init(this)

        val alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        val snoozeCount = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 0)
        val isWakeCheck = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_WAKE_CHECK, false)
        val customLabel = intent.getStringExtra(AlarmScheduler.EXTRA_CUSTOM_LABEL)
        val startedAtMs = intent.getLongExtra(AlarmService.EXTRA_STARTED_AT_MS, System.currentTimeMillis())

        val alarm = AlarmStore.loadAlarms().firstOrNull { it.id == alarmId }
        val label = customLabel ?: alarm?.label ?: "WakeMe Alarm"
        val missions = when {
            isWakeCheck -> listOf(
                MissionConfig(MissionType.MATH, MissionDifficulty.EASY, TaskTargetMode.AMOUNT, 1, 30)
            )
            alarm != null && alarm.missions.isNotEmpty() -> alarm.missions
            else -> emptyList()
        }
        val canSnooze = !isWakeCheck && alarm != null && snoozeCount < alarm.maxSnoozes

        setContent {
            WakeMeTheme {
                var missionIdx by remember { mutableIntStateOf(0) }
                var nowText by remember { mutableStateOf(formatClockNow()) }

                LaunchedEffect(Unit) {
                    while (true) {
                        nowText = formatClockNow()
                        delay(1000L)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF1F1208), WakeColors.Bg, Color(0xFF070A14))
                            )
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = (if (isWakeCheck) WakeColors.Mint else WakeColors.Coral).copy(0.22f)
                        ) {
                            Text(
                                if (isWakeCheck) "WAKE-UP CHECK" else "ALARM RINGING · NO ADS",
                                color = if (isWakeCheck) WakeColors.Mint else WakeColors.Coral,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }

                        Text(
                            nowText,
                            fontSize = 56.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WakeColors.Text
                        )
                        Text(
                            label,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = WakeColors.Sunrise,
                            textAlign = TextAlign.Center
                        )

                        if (missions.isNotEmpty()) {
                            // Task chain progress indicator
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                missions.forEachIndexed { idx, m ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = when {
                                            idx < missionIdx -> WakeColors.Mint.copy(0.28f)
                                            idx == missionIdx -> WakeColors.Sunrise.copy(0.28f)
                                            else -> WakeColors.SurfaceAlt
                                        }
                                    ) {
                                        Text(
                                            "${idx + 1}. ${m.summary()}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                idx < missionIdx -> WakeColors.Mint
                                                idx == missionIdx -> WakeColors.Sunrise
                                                else -> WakeColors.Muted
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            val curMission = missions[missionIdx.coerceIn(0, missions.lastIndex)]
                            MissionRunner(
                                config = curMission,
                                isPractice = false,
                                onCompleted = {
                                    if (missionIdx + 1 < missions.size) {
                                        missionIdx++
                                    } else {
                                        finishDismissal(alarmId, label, missions.joinToString(" + ") { it.summary() }, startedAtMs, isWakeCheck, alarm?.wakeUpCheckMinutes ?: 0)
                                    }
                                }
                            )
                        } else {
                            Spacer(Modifier.height(18.dp))
                            Button(
                                onClick = {
                                    finishDismissal(alarmId, label, "Direct Dismiss", startedAtMs, isWakeCheck, alarm?.wakeUpCheckMinutes ?: 0)
                                },
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = WakeColors.Sunrise)
                            ) {
                                Text("I'm Awake — Dismiss", color = WakeColors.SunriseDark, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (canSnooze) {
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = {
                                    startService(Intent(this@AlarmRingingActivity, AlarmService::class.java).apply {
                                        action = AlarmService.ACTION_SNOOZE
                                    })
                                    finish()
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    "Snooze ${alarm!!.snoozeMinutes}m (${alarm.maxSnoozes - snoozeCount} left · Free, No Ad)",
                                    color = WakeColors.Text
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun finishDismissal(
        alarmId: Int,
        label: String,
        missionSummary: String,
        startedAtMs: Long,
        isWakeCheck: Boolean,
        wakeUpCheckMinutes: Int
    ) {
        startService(Intent(this, AlarmService::class.java).apply {
            action = AlarmService.ACTION_STOP
        })
        if (!isWakeCheck) {
            val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).toInt().coerceAtLeast(1)
            AlarmStore.recordDismissal(
                WakeLogEntry(
                    alarmLabel = label,
                    dismissedAtMs = System.currentTimeMillis(),
                    missionSummary = missionSummary,
                    elapsedSec = elapsedSec
                )
            )
            if (wakeUpCheckMinutes > 0 && alarmId > 0) {
                AlarmScheduler.scheduleWakeCheck(this, alarmId, label, wakeUpCheckMinutes)
            }
        }
        finish()
    }

    private fun configureLockscreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(KeyguardManager::class.java)
            km?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun formatClockNow(): String =
        SimpleDateFormat("h:mm", Locale.US).format(Date())
}
