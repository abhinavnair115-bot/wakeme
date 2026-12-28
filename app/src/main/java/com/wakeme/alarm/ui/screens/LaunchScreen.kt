package com.wakeme.alarm.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakeme.alarm.ui.theme.WakeColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class DawnRipple(val x: Float, val y: Float, var r: Float, var alpha: Float, val color: Color)
private data class DawnSpark(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val size: Float, val color: Color)

/**
 * Interactive 60fps sunrise & chime-ripple launch screen.
 * Drag vertically to raise the sun; tap anywhere for acoustic chime ripples.
 */
@Composable
fun LaunchScreen(onEnter: () -> Unit) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    val sunIntro = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleScale = remember { Animatable(0.78f) }
    val exitAlpha = remember { Animatable(1f) }

    var sunDragBoost by remember { mutableFloatStateOf(0f) }
    var bursting by remember { mutableStateOf(false) }
    var tick by remember { mutableLongStateOf(0L) }
    var centerRef by remember { mutableStateOf(Offset.Zero) }

    val ripples = remember { mutableStateListOf<DawnRipple>() }
    val sparks = remember { mutableStateListOf<DawnSpark>() }

    val inf = rememberInfiniteTransition(label = "wm_launch")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(24000, easing = LinearEasing)), label = "spin")
    val pulse by inf.animateFloat(0.94f, 1.06f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")

    fun spawnBurst() {
        if (bursting) return
        bursting = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        ripples.add(DawnRipple(centerRef.x, centerRef.y, 30f, 0.9f, WakeColors.Sunrise))
        repeat(48) { i ->
            val a = i * 2f * PI.toFloat() / 48f + Random.nextFloat() * 0.12f
            val spd = 6f + Random.nextFloat() * 18f
            sparks.add(
                DawnSpark(
                    x = centerRef.x,
                    y = centerRef.y,
                    vx = cos(a) * spd,
                    vy = sin(a) * spd,
                    life = 1f,
                    size = 3.5f + Random.nextFloat() * 6.5f,
                    color = when {
                        i % 3 == 0 -> WakeColors.Sunrise
                        i % 2 == 0 -> WakeColors.Mint
                        else -> WakeColors.Gold
                    }
                )
            )
        }
        scope.launch {
            delay(180)
            exitAlpha.animateTo(0f, tween(340))
            onEnter()
        }
    }

    LaunchedEffect(Unit) {
        launch { sunIntro.animateTo(1f, tween(950, easing = FastOutSlowInEasing)) }
        delay(180)
        launch { titleAlpha.animateTo(1f, tween(520)) }
        launch { titleScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
    }

    LaunchedEffect(Unit) {
        var prev = 0L
        while (true) {
            withFrameNanos { ns ->
                val dt = if (prev == 0L) 0.016f else ((ns - prev) / 1e9f).coerceIn(0.001f, 0.05f)
                prev = ns
                val rIt = ripples.listIterator()
                while (rIt.hasNext()) {
                    val rp = rIt.next()
                    rp.r += 260f * dt
                    rp.alpha -= 1.05f * dt
                    if (rp.alpha <= 0f) rIt.remove()
                }
                val sIt = sparks.listIterator()
                while (sIt.hasNext()) {
                    val s = sIt.next()
                    s.x += s.vx; s.y += s.vy
                    s.vx *= 0.94f; s.vy *= 0.94f
                    s.life -= dt * 1.45f
                    if (s.life <= 0f) sIt.remove()
                }
                tick = ns
            }
        }
    }

    val glowTop = Color(
        red = (0.09f + sunDragBoost * 0.28f).coerceIn(0f, 1f),
        green = (0.08f + sunDragBoost * 0.14f).coerceIn(0f, 1f),
        blue = (0.18f + (1f - sunDragBoost) * 0.08f).coerceIn(0f, 1f)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(exitAlpha.value)
            .background(Brush.verticalGradient(listOf(WakeColors.Bg, glowTop, Color(0xFF070A14))))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDrag = { change, drag ->
                        change.consume()
                        sunDragBoost = (sunDragBoost - drag.y / 650f).coerceIn(0f, 1f)
                    },
                    onDragEnd = { sunDragBoost *= 0.7f }
                )
            }
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    ripples.add(DawnRipple(pos.x, pos.y, 18f, 0.75f, WakeColors.Mint))
                    repeat(10) {
                        val a = Random.nextFloat() * 2f * PI.toFloat()
                        val spd = 2.5f + Random.nextFloat() * 6f
                        sparks.add(DawnSpark(pos.x, pos.y, cos(a) * spd, sin(a) * spd, 0.75f, 3f + Random.nextFloat() * 3.5f, WakeColors.Gold))
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (tick < 0L) return@Canvas
            val cx = size.width / 2f
            val horizonY = size.height * 0.50f
            val lift = (sunIntro.value * 44f) + (sunDragBoost * 85f)
            val sunCenter = Offset(cx, horizonY - lift * 0.45f)
            centerRef = sunCenter
            val sunR = size.minDimension * 0.19f * (0.4f + 0.6f * sunIntro.value) * pulse

            // Sun radial aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(WakeColors.Sunrise.copy(0.45f + sunDragBoost * 0.25f), WakeColors.Coral.copy(0.12f), Color.Transparent),
                    center = sunCenter,
                    radius = sunR * 2.8f
                ),
                radius = sunR * 2.8f,
                center = sunCenter
            )

            // Rotating dawn tick dial
            val ringR = size.minDimension * 0.31f * sunIntro.value
            rotate(spin, sunCenter) {
                for (i in 0 until 24) {
                    val ang = i * (2f * PI.toFloat() / 24f)
                    val len = if (i % 6 == 0) 24f else 12f
                    val start = Offset(sunCenter.x + cos(ang) * (ringR - len), sunCenter.y + sin(ang) * (ringR - len))
                    val end = Offset(sunCenter.x + cos(ang) * ringR, sunCenter.y + sin(ang) * ringR)
                    drawLine(
                        color = (if (i % 6 == 0) WakeColors.Sunrise else WakeColors.Mint).copy(alpha = 0.55f),
                        start = start,
                        end = end,
                        strokeWidth = if (i % 6 == 0) 5f else 2.5f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Sun disc
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(WakeColors.Gold, WakeColors.Sunrise, WakeColors.Coral),
                    start = Offset(sunCenter.x, sunCenter.y - sunR),
                    end = Offset(sunCenter.x, sunCenter.y + sunR)
                ),
                radius = sunR,
                center = sunCenter
            )

            // Minimalist clock hands inside sun
            drawLine(WakeColors.SunriseDark, sunCenter, Offset(sunCenter.x, sunCenter.y - sunR * 0.52f), strokeWidth = 8f, cap = StrokeCap.Round)
            drawLine(WakeColors.SunriseDark, sunCenter, Offset(sunCenter.x + sunR * 0.42f, sunCenter.y + sunR * 0.14f), strokeWidth = 8f, cap = StrokeCap.Round)
            drawCircle(WakeColors.SunriseDark, 7f, sunCenter)

            // Horizon line
            drawLine(
                brush = Brush.horizontalGradient(listOf(Color.Transparent, WakeColors.Mint.copy(0.75f), WakeColors.Sunrise, WakeColors.Mint.copy(0.75f), Color.Transparent)),
                start = Offset(0f, horizonY + sunR * 0.58f),
                end = Offset(size.width, horizonY + sunR * 0.58f),
                strokeWidth = 4f
            )

            // Acoustic chime ripples
            for (rp in ripples) {
                drawCircle(
                    color = rp.color.copy(alpha = rp.alpha.coerceIn(0f, 1f)),
                    radius = rp.r,
                    center = Offset(rp.x, rp.y),
                    style = Stroke(width = 4f)
                )
            }

            // Sparks
            for (s in sparks) {
                drawCircle(
                    color = s.color.copy(alpha = s.life.coerceIn(0f, 1f)),
                    radius = s.size * s.life.coerceAtLeast(0.2f),
                    center = Offset(s.x, s.y)
                )
            }
        }

        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = WakeColors.Sunrise.copy(alpha = 0.16f)
            ) {
                Text(
                    "FREE · ZERO ADS · 100% OFFLINE",
                    color = WakeColors.Sunrise,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = WakeColors.SurfaceAlt.copy(alpha = 0.9f),
                modifier = Modifier.clickable { onEnter() }
            ) {
                Text(
                    "Skip",
                    color = WakeColors.Text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Bottom wordmark & CTA
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 28.dp, vertical = 48.dp)
                .alpha(titleAlpha.value)
                .scale(titleScale.value),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "WakeMe",
                fontSize = 44.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1.2).sp,
                color = WakeColors.Text
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Customizable wake-up tasks by amount or time.\nTyping, Math, Walking, Squats, Memory & more.",
                fontSize = 13.sp,
                color = WakeColors.Muted,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(26.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = WakeColors.Sunrise,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clickable { spawnBurst() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        "Rise & Shine",
                        color = WakeColors.SunriseDark,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
