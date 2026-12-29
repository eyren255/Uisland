package com.uisland.app.ui.motion

import android.content.Context
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uisland.app.PillPersonality
import kotlin.math.abs

object UislandMotion {
    val EaseOutStrong = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    val EaseInOutStrong = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)

    const val DURATION_FAST = 120
    const val DURATION_ENTER = 180
    const val DURATION_EXIT = 140
    const val DURATION_COLOR = 260
    const val DURATION_REDUCED = 120

    const val SWIPE_DISMISS_PX = 60f
    const val SWIPE_CYCLE_PX = 70f
    const val SWIPE_SHADE_PX = 70f
    const val SWIPE_VELOCITY_PX_PER_MS = 0.11f

    val ExpandSpring = spring<Dp>(dampingRatio = 0.82f, stiffness = 480f)
    val CollapseSpring = spring<Dp>(dampingRatio = 0.92f, stiffness = 580f)
    val ExpandSpringFloat = spring<Float>(dampingRatio = 0.82f, stiffness = 480f)
    val CollapseSpringFloat = spring<Float>(dampingRatio = 0.92f, stiffness = 580f)
    val ExpandSpringIntSize = spring<IntSize>(dampingRatio = 0.82f, stiffness = 480f)
    val MicroTapSpring = spring<Float>(dampingRatio = 0.78f, stiffness = 700f)
    val SplitBubbleSpring = spring<Dp>(dampingRatio = 0.75f, stiffness = 420f)

    fun expandSpringDp(p: PillPersonality) = spring<Dp>(p.expandDamping, p.expandStiffness)
    fun collapseSpringDp(p: PillPersonality) = spring<Dp>(p.collapseDamping, p.collapseStiffness)
    fun expandSpringFloat(p: PillPersonality) = spring<Float>(p.expandDamping, p.expandStiffness)
    fun collapseSpringFloat(p: PillPersonality) = spring<Float>(p.collapseDamping, p.collapseStiffness)

    /** Volume-preserving squash & stretch for compact pill over-drag. */
    fun rubberBandSquish(dx: Float, dy: Float): Pair<Float, Float> {
        val hx = (abs(dx) / 900f).coerceAtMost(0.05f)
        val vy = (abs(dy) / 900f).coerceAtMost(0.05f)
        return (1f + hx - vy * 0.6f).coerceIn(0.95f, 1.05f) to
            (1f + vy - hx * 0.8f).coerceIn(0.94f, 1.06f)
    }

    /** Smooth rising friction past [threshold] instead of a hard clamp wall. */
    fun rubberBandUp(totalY: Float, threshold: Float = SWIPE_DISMISS_PX, maxExtra: Float = 44f): Float {
        if (totalY >= 0f) return (totalY * 0.2f).coerceAtMost(18f)
        val dist = abs(totalY)
        if (dist <= threshold) return -dist
        val excess = dist - threshold
        val damped = (excess * maxExtra) / (excess + maxExtra * 1.8f)
        return -(threshold + damped)
    }

    fun isReducedMotion(context: Context, userPref: Boolean): Boolean {
        if (userPref) return true
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }.getOrDefault(1f)
        return scale == 0f
    }
}

fun Modifier.pressScale(
    interactionSource: InteractionSource,
    reduced: Boolean,
    targetScale: Float = 0.95f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) targetScale else 1f,
        animationSpec = if (reduced) tween(0) else UislandMotion.MicroTapSpring,
        label = "pressScaleMod",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

object UislandHaptics {
    fun tick(view: View?, enabled: Boolean) {
        if (enabled) view?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun confirm(view: View?, enabled: Boolean) {
        if (enabled) view?.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }

    fun reject(view: View?, enabled: Boolean) {
        if (enabled) view?.performHapticFeedback(HapticFeedbackConstants.REJECT)
    }

    fun gestureActivate(view: View?, enabled: Boolean) {
        if (enabled) view?.performHapticFeedback(HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE)
    }
}

/** One-shot 45-degree specular glass glint sweep (420ms, LTPO-safe: idle after completion). */
@Composable
fun GlintSweepOverlay(
    triggerKey: Int,
    color: Color = Color.White.copy(alpha = 0.52f),
    enabled: Boolean = true,
) {
    if (!enabled || triggerKey <= 0) return
    val progress = remember(triggerKey) { Animatable(0f) }
    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(420, easing = UislandMotion.EaseOutStrong))
    }
    val p = progress.value
    if (p <= 0f || p >= 1f) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val bandW = size.width * 0.34f
                val x = -bandW + (size.width + bandW * 2.2f) * p
                rotate(degrees = 20f, pivot = Offset(x, size.height / 2f)) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, color, Color.Transparent),
                            startX = x - bandW / 2f,
                            endX = x + bandW / 2f,
                        ),
                        topLeft = Offset(x - bandW / 2f, -size.height * 0.6f),
                        size = androidx.compose.ui.geometry.Size(bandW, size.height * 2.2f),
                    )
                }
            },
    )
}

/** One-shot 340ms specular ring pulse around the camera cutout when the liquid neck snaps/merges. */
@Composable
fun CameraSnapRing(
    triggerKey: Int,
    centerYDp: Dp,
    enabled: Boolean = true,
) {
    if (!enabled || triggerKey <= 0) return
    val progress = remember(triggerKey) { Animatable(0f) }
    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(340, easing = UislandMotion.EaseOutStrong))
    }
    val p = progress.value
    if (p <= 0f || p >= 1f) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val scale = 0.78f + (1.75f - 0.78f) * p
                val alpha = 0.85f * (1f - p)
                drawCircle(
                    color = Color.White.copy(alpha = alpha),
                    radius = 10.dp.toPx() * scale,
                    center = Offset(size.width / 2f, centerYDp.toPx()),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            },
    )
}

fun Modifier.hairlineRimBorder(alpha: Float, radius: Dp): Modifier {
    val brush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.16f * alpha),
            Color.White.copy(alpha = 0.04f * alpha),
        ),
    )
    return this.border(width = 0.75.dp, brush = brush, shape = RoundedCornerShape(radius))
}

/** Liquid Glass surface inspired by iOS 26+: translucent dark fill + specular top-to-bottom rim. */
fun Modifier.liquidGlass(
    radius: Dp,
    tint: Color = Color(0xCC0C0E12),
    rimAlpha: Float = 1f,
): Modifier {
    val shape = RoundedCornerShape(radius)
    val rim = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.22f * rimAlpha),
            Color.White.copy(alpha = 0.06f * rimAlpha),
            Color.White.copy(alpha = 0.03f * rimAlpha),
        ),
    )
    return this
        .clip(shape)
        .background(tint)
        .border(width = 0.75.dp, brush = rim, shape = shape)
}

@Composable
fun AnimatedCheckmark(
    color: Color,
    size: Dp = 20.dp,
    strokeWidth: Dp = 2.2.dp,
    animate: Boolean = true,
) {
    val progress = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(animate) {
        if (animate) {
            progress.animateTo(1f, animationSpec = tween(durationMillis = 240))
        } else {
            progress.snapTo(1f)
        }
    }
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.2f, h * 0.52f)
            lineTo(w * 0.42f, h * 0.74f)
            lineTo(w * 0.82f, h * 0.28f)
        }
        val dst = Path()
        PathMeasure().apply {
            setPath(path, false)
            getSegment(0f, length * progress.value, dst, true)
        }
        drawPath(
            path = dst,
            color = color,
            style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun OdometerNumberText(
    value: Int,
    suffix: String = "",
    color: Color,
    fontSize: TextUnit = 12.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    reduced: Boolean = false,
) {
    Row {
        value.toString().forEachIndexed { idx, ch ->
            AnimatedContent(
                targetState = ch,
                transitionSpec = {
                    if (reduced) {
                        fadeIn(tween(UislandMotion.DURATION_REDUCED)) togetherWith fadeOut(tween(100))
                    } else {
                        (slideInVertically(tween(UislandMotion.DURATION_ENTER, easing = UislandMotion.EaseOutStrong)) { it } +
                            fadeIn(tween(UislandMotion.DURATION_FAST))) togetherWith
                            (slideOutVertically(tween(UislandMotion.DURATION_EXIT, easing = UislandMotion.EaseOutStrong)) { -it } +
                                fadeOut(tween(100)))
                    }
                },
                label = "digit_$idx",
            ) { digit ->
                Text(digit.toString(), color = color, fontSize = fontSize, fontWeight = fontWeight)
            }
        }
        if (suffix.isNotEmpty()) {
            Text(suffix, color = color, fontSize = fontSize, fontWeight = fontWeight)
        }
    }
}
