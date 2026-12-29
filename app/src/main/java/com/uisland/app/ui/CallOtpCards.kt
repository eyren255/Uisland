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
internal fun CallerAvatar(call: IslandActivity.Call, size: Dp) {
    if (call.avatar != null && !call.avatar.isRecycled) {
        Image(
            bitmap = call.avatar.asImageBitmap(),
            contentDescription = call.caller,
            modifier = Modifier.size(size).clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    } else {
        val initials = call.caller
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "?" }
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(Color(0xFF1F242D)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                initials,
                color = Color.White,
                fontSize = (size.value * 0.36f).sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
internal fun IncomingCallBanner(
    call: IslandActivity.Call,
    reduced: Boolean = false,
    onHaptic: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CallerAvatar(call, size = 40.dp)
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(call.subtitle, color = Color.White.copy(alpha = 0.60f), fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1)
                Text(
                    call.caller,
                    color = Color.White,
                    fontSize = 15.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val declineInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .pressScale(declineInteraction, reduced = reduced, targetScale = 0.92f)
                    .clip(CircleShape)
                    .background(OledColors.Red)
                    .clickable(interactionSource = declineInteraction, indication = null) {
                        onHaptic(HapticFeedbackConstants.REJECT)
                        safeSendPendingIntent(context, call.declineIntent)
                        onDismiss()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.CallEnd, "Decline", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            val answerInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .pressScale(answerInteraction, reduced = reduced, targetScale = 0.92f)
                    .clip(CircleShape)
                    .background(OledColors.Green)
                    .clickable(interactionSource = answerInteraction, indication = null) {
                        onHaptic(HapticFeedbackConstants.CONFIRM)
                        safeSendPendingIntent(context, call.answerIntent)
                        if (call.answerIntent == null) onDismiss()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Call, "Answer", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
internal fun ActiveCallCompact(call: IslandActivity.Call, reduced: Boolean) {
    val startMs = remember(call.startEpochMs) {
        if (call.startEpochMs > 0L) call.startEpochMs else System.currentTimeMillis()
    }
    var nowMs by remember(startMs) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startMs) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val elapsedMs = (nowMs - startMs).coerceAtLeast(0L)
    // Split strictly across the camera cutout (handset left, tabular timer right) to clear One UI's Now Bar
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(Icons.Rounded.Call, null, tint = OledColors.Green, modifier = Modifier.size(14.dp))
        Spacer(Modifier.weight(1f))
        Text(
            formatMs(elapsedMs),
            color = OledColors.Green,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
internal fun ActiveCallExpanded(
    call: IslandActivity.Call,
    reduced: Boolean = false,
    onHaptic: (Int) -> Unit,
    onCollapse: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val startMs = remember(call.startEpochMs) {
        if (call.startEpochMs > 0L) call.startEpochMs else System.currentTimeMillis()
    }
    var nowMs by remember(startMs) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startMs) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val elapsedMs = (nowMs - startMs).coerceAtLeast(0L)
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
                    safeSendPendingIntent(context, call.contentIntent)
                    onCollapse()
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CallerAvatar(call, size = 40.dp)
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    call.caller,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    formatMs(elapsedMs),
                    color = OledColors.Green,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }
        val endInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .height(32.dp)
                .pressScale(endInteraction, reduced = reduced, targetScale = 0.94f)
                .clip(RoundedCornerShape(16.dp))
                .background(OledColors.Red)
                .clickable(interactionSource = endInteraction, indication = null) {
                    onHaptic(HapticFeedbackConstants.REJECT)
                    safeSendPendingIntent(context, call.declineIntent)
                    onDismiss()
                }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Rounded.CallEnd, "End Call", tint = Color.White, modifier = Modifier.size(16.dp))
            Text("End Call", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}


@Composable
internal fun OtpCardView(
    otp: IslandActivity.Otp,
    isLocked: Boolean,
    reduced: Boolean = false,
    onHaptic: (Int) -> Unit,
    onCopyCelebrate: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var copied by remember(otp.code) { mutableStateOf(false) }
    val copySwell = remember { Animatable(1f) }
    var visibleChars by remember(otp.code) { mutableStateOf(if (reduced) 99 else 0) }

    LaunchedEffect(otp.code, reduced) {
        if (reduced) {
            visibleChars = 99
            return@LaunchedEffect
        }
        visibleChars = 0
        for (i in 1..12) {
            visibleChars = i
            delay(25L)
        }
    }

    LaunchedEffect(copied) {
        if (copied) {
            if (!reduced) {
                copySwell.animateTo(1.035f, tween(90, easing = UislandMotion.EaseOutStrong))
                copySwell.animateTo(1f, UislandMotion.MicroTapSpring)
            }
            delay(850L)
            onDismiss()
        }
    }

    val displayCode = when {
        isLocked -> "•".repeat(otp.code.length.coerceIn(4, 6))
        otp.code.length == 6 -> "${otp.code.substring(0, 3)} ${otp.code.substring(3)}"
        otp.code.length == 8 -> "${otp.code.substring(0, 4)} ${otp.code.substring(4)}"
        else -> otp.code
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = copySwell.value
                scaleY = copySwell.value
            }
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!isLocked && otp.appIcon != null && !otp.appIcon.isRecycled) {
                Image(
                    bitmap = otp.appIcon.asImageBitmap(),
                    contentDescription = otp.appName,
                    modifier = Modifier.size(38.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(OledColors.AccentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (isLocked) Icons.Rounded.Lock else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = OledColors.Accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    if (isLocked) "Locked" else otp.appName,
                    color = OledColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(1.5.dp)) {
                    displayCode.forEachIndexed { idx, ch ->
                        val shown = idx < visibleChars
                        val alpha by animateFloatAsState(
                            targetValue = if (shown) 1f else 0f,
                            animationSpec = tween(if (reduced) 0 else 160, easing = UislandMotion.EaseOutStrong),
                            label = "otpCharA_$idx",
                        )
                        val offsetY by animateFloatAsState(
                            targetValue = if (shown) 0f else 8f,
                            animationSpec = tween(if (reduced) 0 else 180, easing = UislandMotion.EaseOutStrong),
                            label = "otpCharY_$idx",
                        )
                        Text(
                            ch.toString(),
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.graphicsLayer {
                                this.alpha = alpha
                                translationY = offsetY.dp.toPx()
                            },
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }
        }

        if (!isLocked) {
            val copyInteraction = remember { MutableInteractionSource() }
            val btnBg by animateColorAsState(
                targetValue = if (copied) OledColors.Green else Color(0xFF38BDF8),
                animationSpec = tween(if (reduced) UislandMotion.DURATION_REDUCED else UislandMotion.DURATION_COLOR),
                label = "otpBtnBg",
            )
            Box(
                modifier = Modifier
                    .height(34.dp)
                    .pressScale(copyInteraction, reduced = reduced, targetScale = 0.94f)
                    .clip(RoundedCornerShape(17.dp))
                    .background(btnBg)
                    .clickable(interactionSource = copyInteraction, indication = null) {
                        if (!copied) {
                            copyOtp(context, otp.code)
                            onHaptic(HapticFeedbackConstants.CONFIRM)
                            onCopyCelebrate()
                            copied = true
                        }
                    }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = copied,
                    transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(90)) },
                    label = "otpBtnContent",
                ) { isCopied ->
                    if (isCopied) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AnimatedCheckmark(color = Color.White, size = 16.dp, animate = !reduced)
                            Text("Copied", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Text("Copy", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
