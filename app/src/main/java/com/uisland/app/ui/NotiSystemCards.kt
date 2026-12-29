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
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import com.uisland.app.ui.motion.AnimatedCheckmark
import com.uisland.app.ui.motion.OdometerNumberText
import com.uisland.app.ui.motion.UislandMotion
import com.uisland.app.ui.motion.pressScale
import com.uisland.app.ui.theme.OledColors
import kotlinx.coroutines.delay
import kotlin.math.sin
@Composable
internal fun GeminiCompact(reduced: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(Icons.Rounded.AutoAwesome, "Gemini", tint = Color(0xFF9B72CB), modifier = Modifier.size(16.dp))
        Spacer(Modifier.weight(1f))
        AudioWaveform(isPlaying = true, color = Color(0xFF64B5F6), reduced = reduced)
    }
}

@Composable
internal fun GeminiExpanded(
    gemini: IslandActivity.Gemini,
    onHaptic: (Int) -> Unit,
    onCollapse: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    val launched = safeSendPendingIntent(context, gemini.contentIntent)
                    if (!launched) {
                        val i = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.bard")
                        if (i != null) {
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(i) }
                        }
                    }
                    onCollapse()
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0x335B9BFF), Color(0x33A175FF), Color(0x33F08A7E)),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFA175FF), modifier = Modifier.size(22.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    gemini.status,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("Listening...", color = Color.White.copy(alpha = 0.60f), fontSize = 12.sp)
            }
        }
        Box(
            modifier = Modifier
                .height(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(OledColors.Red)
                .clickable {
                    onHaptic(HapticFeedbackConstants.REJECT)
                    runCatching { gemini.endIntent?.send() }
                    onDismiss()
                }
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("End", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun TimerCompact(timer: IslandActivity.Timer) {
    var nowMs by remember(timer.targetEpochMs) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timer.targetEpochMs, timer.isCountDown) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val displayMs = if (timer.isCountDown) (timer.targetEpochMs - nowMs).coerceAtLeast(0L) else (nowMs - timer.targetEpochMs).coerceAtLeast(0L)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(Icons.Rounded.Timer, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(16.dp))
        Text(
            formatMs(displayMs),
            color = Color(0xFFF59E0B),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
internal fun TimerExpanded(
    timer: IslandActivity.Timer,
    reduced: Boolean = false,
    onHaptic: (Int) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var nowMs by remember(timer.targetEpochMs) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timer.targetEpochMs, timer.isCountDown) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val displayMs = if (timer.isCountDown) (timer.targetEpochMs - nowMs).coerceAtLeast(0L) else (nowMs - timer.targetEpochMs).coerceAtLeast(0L)
    val inFinal10s = timer.isCountDown && displayMs in 1L..10_000L
    val isFinished = timer.isCountDown && displayMs == 0L
    val shakeX = remember { Animatable(0f) }
    val pulseScale = remember { Animatable(1f) }

    // Subtle 180ms amber heartbeat below 0:10
    LaunchedEffect(displayMs / 1000L, inFinal10s, reduced) {
        if (inFinal10s && !reduced) {
            pulseScale.animateTo(1.06f, tween(90, easing = UislandMotion.EaseOutStrong))
            pulseScale.animateTo(1f, tween(180, easing = UislandMotion.EaseOutStrong))
        }
    }
    // Damped ±5dp micro-shake at 0:00 paired with REJECT haptic until dismissed
    LaunchedEffect(isFinished, reduced) {
        if (isFinished) {
            onHaptic(HapticFeedbackConstants.REJECT)
            if (!reduced) {
                listOf(5f, -5f, 3.5f, -3.5f, 1.5f, 0f).forEach { target ->
                    shakeX.animateTo(target, tween(48))
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { translationX = shakeX.value.dp.toPx() }
            .clickable {
                timer.contentIntent?.let { launchPopup(context, it) }
                onDismiss()
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .graphicsLayer {
                        scaleX = pulseScale.value
                        scaleY = pulseScale.value
                    }
                    .clip(CircleShape)
                    .background(if (inFinal10s || isFinished) Color(0x40F59E0B) else Color(0x26F59E0B)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Timer, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(20.dp))
            }
            Column {
                Text(timer.label, color = Color.White.copy(alpha = 0.60f), fontSize = 12.sp, maxLines = 1)
                Text(
                    formatMs(displayMs),
                    color = Color(0xFFF59E0B),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }
        if (timer.actions.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                timer.actions.take(2).forEach { action ->
                    MicroActionChip(label = action.label, onClick = {
                        safeSendPendingIntent(context, action.pendingIntent)
                    })
                }
            }
        }
    }
}

@Composable
internal fun ChargingView(charging: IslandActivity.Charging, reduced: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("Charging", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OdometerNumberText(
                value = charging.percent,
                suffix = "%",
                color = OledColors.Green,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                reduced = reduced,
            )
            Icon(Icons.Rounded.BatteryChargingFull, null, tint = OledColors.Green, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun NotificationCompact(notif: IslandActivity.Notification, isLocked: Boolean) {
    // Keep text out of the dead-center camera cutout; show app icon left of lens + cyan dot right of lens
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (notif.appIcon != null) {
            Image(
                bitmap = notif.appIcon.asImageBitmap(),
                contentDescription = notif.appName,
                modifier = Modifier.size(18.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(Icons.Rounded.Notifications, null, tint = OledColors.Accent, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(OledColors.Accent),
        )
    }
}

@Composable
internal fun NotificationExpanded(
    notif: IslandActivity.Notification,
    replyMode: Boolean,
    isLocked: Boolean,
    onHaptic: (Int) -> Unit,
    onOpenPopup: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var replyText by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(OledColors.SurfaceElevated)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            onOpenPopup()
                            onDismiss()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (notif.appIcon != null) {
                    Image(
                        bitmap = notif.appIcon.asImageBitmap(),
                        contentDescription = notif.appName,
                        modifier = Modifier.size(36.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(Icons.Rounded.Notifications, null, tint = OledColors.Accent, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    if (isLocked) notif.appName else notif.title.ifBlank { notif.appName },
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!isLocked && notif.text.isNotBlank()) {
                    Text(
                        notif.text,
                        color = Color.White.copy(alpha = 0.60f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (!isLocked && !replyMode && (notif.contentIntent != null || notif.packageName.isNotBlank() || notif.replyAction != null)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (notif.contentIntent != null) {
                    MicroActionChip(
                        label = "Pop-Up",
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = {
                            onOpenPopup()
                            onDismiss()
                        },
                    )
                }
                if (notif.packageName.isNotBlank()) {
                    MicroActionChip(
                        label = "Mute",
                        icon = Icons.Rounded.NotificationsOff,
                        onClick = {
                            IslandPrefs.getInstance(context).mutePackage(notif.packageName)
                            onHaptic(HapticFeedbackConstants.REJECT)
                            onDismiss()
                        },
                    )
                }
                if (notif.replyAction != null) {
                    MicroActionChip(
                        label = "Reply",
                        icon = Icons.AutoMirrored.Rounded.Reply,
                        tint = OledColors.Accent,
                        onClick = { IslandStateHolder.setReplyMode(true) },
                    )
                }
            }
        }

        if (replyMode && !isLocked && notif.replyAction != null) {
            val sendReply = {
                val msg = replyText.trim()
                if (msg.isNotEmpty()) {
                    val intent = Intent()
                    val results = Bundle().apply {
                        putCharSequence(notif.replyAction.remoteInput.resultKey, msg)
                    }
                    RemoteInput.addResultsToIntent(arrayOf(notif.replyAction.remoteInput), intent, results)
                    runCatching { notif.replyAction.pendingIntent.send(context, 0, intent) }
                    onHaptic(HapticFeedbackConstants.CONFIRM)
                    replyText = ""
                    IslandStateHolder.setReplyMode(false)
                    onDismiss()
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(OledColors.SurfaceElevated)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = replyText,
                    onValueChange = { replyText = it },
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                    cursorBrush = SolidColor(OledColors.Accent),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendReply() }),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (replyText.isEmpty()) Text("Reply...", color = OledColors.TextSecondary, fontSize = 13.sp)
                        inner()
                    },
                )
                IconButton(onClick = sendReply, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Send, "Send", tint = OledColors.Accent, modifier = Modifier.size(16.dp))
                }
            }
        } else if (!replyMode) {
            // Subtle bottom pill handle signaling swipe-up-to-discard
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(32.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                )
            }
        }
    }
}