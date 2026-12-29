package com.uisland.app.ui

import android.app.ActivityOptions
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.media.AudioManager
import android.os.Bundle
import android.os.PersistableBundle
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.uisland.app.IslandActivity
import com.uisland.app.IslandPrefs
import com.uisland.app.IslandStateHolder
import com.uisland.app.LyricsEngine
import com.uisland.app.ui.motion.AnimatedCheckmark
import com.uisland.app.ui.motion.OdometerNumberText
import com.uisland.app.ui.motion.UislandMotion
import com.uisland.app.ui.motion.pressScale
import com.uisland.app.ui.theme.OledColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin
internal fun albumThemeColor(raw: Int?): Color {
    raw ?: return OledColors.Accent
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(raw, hsl)
    // Keep the album's hue & saturation, lift darkness so bars stay crisp on pure #000000 OLED
    if (hsl[2] < 0.58f) hsl[2] = 0.62f
    return Color(ColorUtils.HSLToColor(hsl))
}

@Composable
internal fun MusicCompact(music: IslandActivity.Music, reduced: Boolean) {
    val barColor by animateColorAsState(
        targetValue = albumThemeColor(music.accentColor),
        animationSpec = tween(if (reduced) UislandMotion.DURATION_REDUCED else UislandMotion.DURATION_COLOR),
        label = "barColor",
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (music.art != null) {
            Image(
                bitmap = music.art.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.size(20.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(Icons.Rounded.MusicNote, null, tint = barColor, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.weight(1f))
        AudioWaveform(isPlaying = music.isPlaying, color = barColor, reduced = reduced)
    }
}

internal fun computeLiveMusicPos(music: IslandActivity.Music, nowElapsedMs: Long): Long {
    val maxDur = music.durationMs.coerceAtLeast(0L)
    if (!music.isPlaying || music.positionUpdateTimeMs <= 0L) return music.positionMs.coerceIn(0L, maxDur)
    val delta = ((nowElapsedMs - music.positionUpdateTimeMs).coerceAtLeast(0L) * music.playbackSpeed).toLong()
    return (music.positionMs + delta).coerceIn(0L, maxDur)
}

@Composable
internal fun MusicExpanded(
    music: IslandActivity.Music,
    reduced: Boolean = false,
    showLyrics: Boolean = true,
    skipNudgeDp: Float = 5f,
    onHaptic: (Int) -> Unit = {},
    onCollapse: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accentColor by animateColorAsState(
        targetValue = albumThemeColor(music.accentColor),
        animationSpec = tween(if (reduced) UislandMotion.DURATION_REDUCED else UislandMotion.DURATION_COLOR),
        label = "accentExpanded",
    )
    var scrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(music.positionMs) }
    var pendingSeekMs by remember { mutableStateOf<Long?>(null) }
    var lastScrubBucket by remember { mutableStateOf(-1) }
    var nowElapsedMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val skipOffsetX = remember { Animatable(0f) }
    val artTiltY = remember { Animatable(0f) }
    val thumbScale by animateFloatAsState(
        targetValue = if (scrubbing) 1f else 0f,
        animationSpec = if (reduced) tween(0) else UislandMotion.MicroTapSpring,
        label = "scrubberThumb",
    )
    val trackHeightDp by animateFloatAsState(
        targetValue = if (scrubbing) 7f else 4f,
        animationSpec = tween(140, easing = UislandMotion.EaseOutStrong),
        label = "scrubberTrackH",
    )

    fun triggerSkipNudge(dir: Float) {
        if (reduced) return
        scope.launch {
            launch {
                skipOffsetX.snapTo(dir * skipNudgeDp)
                skipOffsetX.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = 420f))
            }
            launch {
                artTiltY.snapTo(dir * 4f)
                artTiltY.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 420f))
            }
        }
    }

    LaunchedEffect(music.title, music.positionMs, music.positionUpdateTimeMs) {
        pendingSeekMs = null
        nowElapsedMs = SystemClock.elapsedRealtime()
    }
    LaunchedEffect(pendingSeekMs) {
        if (pendingSeekMs != null) {
            delay(1500L)
            pendingSeekMs = null
        }
    }

    LaunchedEffect(
        music.isPlaying,
        music.durationMs,
        music.title,
        music.positionMs,
        music.positionUpdateTimeMs,
        music.playbackSpeed,
        music.syncedLyrics,
        showLyrics,
        scrubbing,
    ) {
        nowElapsedMs = SystemClock.elapsedRealtime()
        if (!music.isPlaying || music.durationMs <= 0L || scrubbing) return@LaunchedEffect
        val speed = music.playbackSpeed.coerceAtLeast(0.25f)
        while (true) {
            val currentPos = computeLiveMusicPos(music, nowElapsedMs)
            if (currentPos >= music.durationMs) break
            // Wake on whichever comes sooner: next whole second OR exact next lyric line timestamp
            val msIntoSec = currentPos % 1000L
            val nextSecMs = 1000L - msIntoSec
            val nextLyricDelta = if (showLyrics && music.syncedLyrics.isNotEmpty()) {
                val idx = LyricsEngine.activeLineIndex(music.syncedLyrics, currentPos)
                val nextLine = music.syncedLyrics.getOrNull(idx + 1)
                if (nextLine != null) (nextLine.timeMs - currentPos).coerceAtLeast(40L) else Long.MAX_VALUE
            } else {
                Long.MAX_VALUE
            }
            val waitMs = (minOf(nextSecMs, nextLyricDelta) / speed).toLong().coerceIn(40L, 1050L)
            delay(waitMs)
            nowElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    val positionMs = when {
        scrubbing -> scrubPositionMs
        pendingSeekMs != null -> pendingSeekMs!!
        else -> computeLiveMusicPos(music, nowElapsedMs)
    }
    val hasLyrics = showLyrics && music.syncedLyrics.isNotEmpty()
    val activeLyric = if (hasLyrics) {
        val idx = LyricsEngine.activeLineIndex(music.syncedLyrics, positionMs)
        if (idx >= 0) music.syncedLyrics[idx].text else ""
    } else {
        ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { translationX = skipOffsetX.value.dp.toPx() }
            .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    val launched = safeSendPendingIntent(context, music.openIntent)
                    if (!launched && music.packageName != null) {
                        val i = context.packageManager.getLaunchIntentForPackage(music.packageName)
                        if (i != null) {
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(i) }
                        }
                    }
                    onCollapse()
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val artShape = RoundedCornerShape(14.dp)
            if (music.art != null) {
                Image(
                    bitmap = music.art.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer {
                            rotationY = artTiltY.value
                            cameraDistance = 12f * density
                        }
                        .clip(artShape)
                        .border(0.75.dp, Color.White.copy(alpha = 0.16f), artShape),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer {
                            rotationY = artTiltY.value
                            cameraDistance = 12f * density
                        }
                        .clip(artShape)
                        .background(OledColors.SurfaceElevated)
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), artShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.MusicNote, null, tint = accentColor, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    music.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    music.artist,
                    color = Color.White.copy(alpha = 0.60f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (hasLyrics) {
            AnimatedContent(
                targetState = activeLyric,
                transitionSpec = {
                    if (reduced) {
                        fadeIn(tween(UislandMotion.DURATION_REDUCED)) togetherWith fadeOut(tween(100))
                    } else {
                        (slideInVertically(tween(220, easing = UislandMotion.EaseOutStrong)) { it / 2 } + fadeIn(tween(180))) togetherWith
                            (slideOutVertically(tween(160, easing = UislandMotion.EaseOutStrong)) { -it / 2 } + fadeOut(tween(110)))
                    }
                },
                label = "musicLyricLine",
            ) { line ->
                Text(
                    text = line.ifBlank { "♪" },
                    color = if (line.isBlank()) accentColor.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.92f),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (music.durationMs > 0L) {
            val frac = (positionMs.toFloat() / music.durationMs.toFloat()).coerceIn(0f, 1f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    formatMs(positionMs),
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(18.dp)
                        .pointerInput(music.durationMs) {
                            detectTapGestures { offset ->
                                val target = ((offset.x / size.width).coerceIn(0f, 1f) * music.durationMs).toLong()
                                pendingSeekMs = target
                                music.onSeekTo?.invoke(target)
                            }
                        }
                        .pointerInput(music.durationMs) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    scrubbing = true
                                    lastScrubBucket = -1
                                    scrubPositionMs = ((offset.x / size.width).coerceIn(0f, 1f) * music.durationMs).toLong()
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    val ratio = (change.position.x / size.width).coerceIn(0f, 1f)
                                    val bucket = (ratio * 20f).toInt()
                                    if (bucket != lastScrubBucket) {
                                        lastScrubBucket = bucket
                                        onHaptic(HapticFeedbackConstants.CLOCK_TICK)
                                    }
                                    scrubPositionMs = (ratio * music.durationMs).toLong()
                                },
                                onDragEnd = {
                                    pendingSeekMs = scrubPositionMs
                                    scrubbing = false
                                    music.onSeekTo?.invoke(scrubPositionMs)
                                },
                                onDragCancel = { scrubbing = false },
                            )
                        }
                        .drawBehind {
                            val trackH = trackHeightDp.dp.toPx()
                            val y = (size.height - trackH) / 2f
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.18f),
                                topLeft = Offset(0f, y),
                                size = Size(size.width, trackH),
                                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                            )
                            drawRoundRect(
                                color = accentColor,
                                topLeft = Offset(0f, y),
                                size = Size(size.width * frac, trackH),
                                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                            )
                            if (thumbScale > 0.02f) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.35f * thumbScale),
                                    radius = 8.dp.toPx() * thumbScale,
                                    center = Offset(size.width * frac, size.height / 2f),
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 6.dp.toPx() * thumbScale,
                                    center = Offset(size.width * frac, size.height / 2f),
                                )
                            }
                        },
                )
                Text(
                    "-${formatMs((music.durationMs - positionMs).coerceAtLeast(0L))}",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {
                    onHaptic(HapticFeedbackConstants.CLOCK_TICK)
                    triggerSkipNudge(-1f)
                    music.onPrev?.invoke()
                }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(28.dp))
                }
                val playInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .pressScale(playInteraction, reduced = reduced, targetScale = 0.92f)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .clickable(
                            interactionSource = playInteraction,
                            indication = null,
                        ) { music.onPlayPause?.invoke() },
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = music.isPlaying,
                        transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(90)) },
                        label = "playPauseIcon",
                    ) { playing ->
                        Icon(
                            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            "Play or Pause",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                IconButton(onClick = {
                    onHaptic(HapticFeedbackConstants.CLOCK_TICK)
                    triggerSkipNudge(1f)
                    music.onNext?.invoke()
                }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }

            // One-tap Samsung Media Output switcher (falls back to system volume panel)
            IconButton(
                onClick = {
                    val launched = runCatching {
                        val intent = Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG").apply {
                            putExtra("package_name", music.packageName)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        true
                    }.getOrDefault(false)
                    if (!launched) {
                        runCatching {
                            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(36.dp),
            ) {
                Icon(
                    Icons.Rounded.Headphones,
                    "Media Output",
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

internal fun formatMs(ms: Long): String {
    val totalSec = ms / 1000L
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "$m:${s.toString().padStart(2, '0')}"
}

@Composable
internal fun AudioWaveform(isPlaying: Boolean, color: Color, reduced: Boolean = false) {
    val phase = if (isPlaying && !reduced) {
        val inf = rememberInfiniteTransition(label = "wave")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2).toFloat(),
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
            label = "wavePhase",
        )
        p
    } else {
        0f
    }

    Box(
        modifier = Modifier
            .size(width = 22.dp, height = 16.dp)
            .drawBehind {
                val barCount = 5
                val barWidth = 2.6.dp.toPx()
                val gap = (size.width - barCount * barWidth) / (barCount - 1)
                for (i in 0 until barCount) {
                    val frac = if (isPlaying) {
                        if (reduced) 0.35f + 0.45f * ((i % 2) * 0.6f + 0.2f)
                        else 0.32f + 0.68f * ((sin(phase + i * 1.15f) + 1f) / 2f)
                    } else {
                        0.22f
                    }
                    val bh = size.height * frac
                    val x = i * (barWidth + gap)
                    val y = (size.height - bh) / 2f
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, bh),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                    )
                }
            },
    )
}
