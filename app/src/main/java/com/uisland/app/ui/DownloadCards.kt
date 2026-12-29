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
internal fun DownloadProgressRing(
    dl: IslandActivity.Download,
    size: Dp,
    strokeWidth: Dp,
    iconSize: Dp,
    reduced: Boolean = false,
) {
    val targetFrac = if (dl.isComplete) 1f else if (dl.max > 0) (dl.progress.toFloat() / dl.max.toFloat()).coerceIn(0f, 1f) else 0f
    val animFrac by animateFloatAsState(
        targetValue = targetFrac,
        animationSpec = tween(if (reduced) 0 else 220),
        label = "dlRingFrac",
    )
    val ringColor by animateColorAsState(
        targetValue = if (dl.isComplete) OledColors.Green else OledColors.Accent,
        animationSpec = tween(if (reduced) 120 else 260),
        label = "dlRingColor",
    )
    // Only spin an infinite transition while genuinely indeterminate and motion is allowed (LTPO safety)
    val spinDeg = if (dl.indeterminate && !dl.isComplete && !reduced) {
        val inf = rememberInfiniteTransition(label = "dlSpin")
        val deg by inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
            label = "dlSpinDeg",
        )
        deg
    } else {
        -90f
    }

    Box(
        modifier = Modifier
            .size(size)
            .drawBehind {
                val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    style = stroke,
                )
                if (dl.indeterminate && !dl.isComplete) {
                    drawArc(
                        color = ringColor,
                        startAngle = spinDeg,
                        sweepAngle = 95f,
                        useCenter = false,
                        style = stroke,
                    )
                } else if (animFrac > 0.005f) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animFrac,
                        useCenter = false,
                        style = stroke,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (dl.isComplete) {
            AnimatedCheckmark(color = OledColors.Green, size = iconSize, animate = !reduced)
        }
    }
}

@Composable
internal fun DownloadCompact(dl: IslandActivity.Download, reduced: Boolean) {
    val pct = if (dl.max > 0) ((dl.progress * 100L) / dl.max.coerceAtLeast(1)).toInt().coerceIn(0, 100) else 0
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        DownloadProgressRing(
            dl = dl,
            size = 18.dp,
            strokeWidth = 2.dp,
            iconSize = 11.dp,
            reduced = reduced,
        )
        Spacer(Modifier.weight(1f))
        if (dl.isComplete) {
            Text(
                "Done",
                color = OledColors.Green,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        } else {
            Text(
                if (dl.indeterminate) "..." else "$pct%",
                color = Color(0xFF29B6F6),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
    }
}

@Composable
internal fun DownloadExpanded(
    dl: IslandActivity.Download,
    reduced: Boolean = false,
    glintsEnabled: Boolean = true,
    onCollapse: () -> Unit,
) {
    val context = LocalContext.current
    val targetFrac = if (dl.isComplete) 1f else if (dl.max > 0) (dl.progress.toFloat() / dl.max.toFloat()).coerceIn(0f, 1f) else 0f
    val animFrac by animateFloatAsState(
        targetValue = targetFrac,
        animationSpec = tween(if (reduced) 0 else 220),
        label = "dlBarFrac",
    )
    val accent by animateColorAsState(
        targetValue = if (dl.isComplete) OledColors.Green else Color(0xFF29B6F6),
        animationSpec = tween(if (reduced) 120 else 260),
        label = "dlBarColor",
    )
    val pct = if (dl.max > 0) ((dl.progress * 100L) / dl.max.coerceAtLeast(1)).toInt().coerceIn(0, 100) else 0
    val shimmerPos = if (!dl.isComplete && !reduced && glintsEnabled) {
        val inf = rememberInfiniteTransition(label = "dlBarShimmer")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
            label = "dlBarShimmerPos",
        )
        p
    } else {
        -1f
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 38dp ring badge: progress arc wrapping download glyph (or green check on complete)
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                DownloadProgressRing(
                    dl = dl,
                    size = 38.dp,
                    strokeWidth = 2.5.dp,
                    iconSize = 18.dp,
                    reduced = reduced,
                )
                if (!dl.isComplete) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        if (dl.contentIntent != null) {
                            launchPopup(context, dl.contentIntent)
                            onCollapse()
                        }
                    },
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    dl.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    dl.subtitle.ifBlank { if (dl.isComplete) "Complete" else if (dl.indeterminate) "Downloading…" else "$pct% downloaded" },
                    color = if (dl.isComplete) OledColors.Green else Color.White.copy(alpha = 0.60f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
            if (dl.isComplete && dl.contentIntent != null) {
                MicroActionChip(label = "Open", onClick = {
                    launchPopup(context, dl.contentIntent)
                    onCollapse()
                })
            } else if (!dl.isComplete && dl.actions.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dl.actions.take(2).forEach { action ->
                        MicroActionChip(label = action.label, onClick = {
                            safeSendPendingIntent(context, action.pendingIntent)
                        })
                    }
                }
            } else if (!dl.isComplete) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .border(0.5.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (dl.indeterminate) "•••" else "$pct%",
                        color = accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .drawBehind {
                    val r = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.10f),
                        size = size,
                        cornerRadius = r,
                    )
                    if (dl.indeterminate && !dl.isComplete) {
                        val pos = if (shimmerPos >= 0f) shimmerPos else 0.33f
                        val segW = size.width * 0.34f
                        val x = -segW + (size.width + segW) * pos
                        val clampedStart = x.coerceIn(0f, size.width)
                        val clampedEnd = (x + segW).coerceIn(0f, size.width)
                        if (clampedEnd > clampedStart) {
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color(0xFF0284C7), accent, Color(0xFF7DD3FC)),
                                    startX = clampedStart,
                                    endX = clampedEnd,
                                ),
                                topLeft = Offset(clampedStart, 0f),
                                size = Size(clampedEnd - clampedStart, size.height),
                                cornerRadius = r,
                            )
                        }
                    } else {
                        val fillW = size.width * animFrac
                        if (fillW > 1f) {
                            val barBrush = if (dl.isComplete) {
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xFF16A34A), OledColors.Green),
                                    startX = 0f,
                                    endX = fillW,
                                )
                            } else {
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xFF0284C7), accent, Color(0xFF7DD3FC)),
                                    startX = 0f,
                                    endX = fillW,
                                )
                            }
                            drawRoundRect(
                                brush = barBrush,
                                size = Size(fillW, size.height),
                                cornerRadius = r,
                            )
                        }
                        if (shimmerPos >= 0f && fillW > 12f) {
                            val sw = (fillW * 0.42f).coerceAtLeast(24f)
                            val sx = -sw + (fillW + sw * 1.4f) * shimmerPos
                            val start = sx.coerceIn(0f, fillW)
                            val end = (sx + sw).coerceIn(0f, fillW)
                            if (end > start) {
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.50f), Color.Transparent),
                                        startX = sx,
                                        endX = sx + sw,
                                    ),
                                    topLeft = Offset(start, 0f),
                                    size = Size(end - start, size.height),
                                    cornerRadius = r,
                                )
                            }
                        }
                    }
                },
        )
    }
}

@Composable
internal fun MicroActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(0.5.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        }
        Text(
            label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
