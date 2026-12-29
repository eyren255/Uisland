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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.uisland.app.IslandActivity
import com.uisland.app.IslandConfig
import com.uisland.app.IslandPrefs
import com.uisland.app.IslandStateHolder
import com.uisland.app.OverlayGeometry
import com.uisland.app.ui.motion.AnimatedCheckmark
import com.uisland.app.ui.motion.CameraSnapRing
import com.uisland.app.ui.motion.GlintSweepOverlay
import com.uisland.app.ui.motion.OdometerNumberText
import com.uisland.app.ui.motion.UislandMotion
import com.uisland.app.ui.motion.pressScale
import com.uisland.app.ui.theme.OledColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun IslandOverlay(
    activity: IslandActivity,
    secondaryActivity: IslandActivity? = null,
    expanded: Boolean,
    replyMode: Boolean,
    isLocked: Boolean,
    calibrating: Boolean = false,
    wakePulse: Boolean = false,
    windowShiftXDp: Float = 0f,
    config: IslandConfig,
    onToggleExpand: () -> Unit,
    onCollapse: () -> Unit,
    onCycle: (forward: Boolean) -> Unit,
    onSwapSecondary: () -> Unit = {},
    onOpenShade: () -> Unit,
    onHaptic: (Int) -> Unit,
    onDismiss: () -> Unit,
    onOutroFinished: () -> Unit = {},
) {
    val context = LocalContext.current
    val reduced = UislandMotion.isReducedMotion(context, config.reducedMotion)
    val screenWidthDp = (context.resources.displayMetrics.widthPixels / context.resources.displayMetrics.density).toInt()

    // Track direction for crisp horizontal slide when swapping/cycling between activities
    var switchDir by remember { mutableStateOf(1) }

    // Smoothly fade in when first appearing, keep retained activity alive while shrinking into cutout
    var retainedActivity by remember { mutableStateOf(activity) }
    if (activity !is IslandActivity.Idle) {
        retainedActivity = activity
    }

    val isVisible = activity !is IslandActivity.Idle || calibrating || wakePulse
    val active = if (activity !is IslandActivity.Idle) activity else retainedActivity
    val showExpanded = expanded && activity !is IslandActivity.Idle && !calibrating

    // Track whether the pill has finished blooming so initial appearance animates out of the cutout
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(isVisible) {
        if (isVisible) {
            entered = true
        }
    }

    val activeTarget = isVisible && entered

    val geo = OverlayGeometry.compute(
        kind = OverlayGeometry.kindOf(active),
        hasSecondary = secondaryActivity != null,
        hasDownloadActions = active is IslandActivity.Download && active.actions.isNotEmpty() && !active.isComplete,
        hasLyrics = config.showLyrics && active is IslandActivity.Music && active.syncedLyrics.isNotEmpty(),
        screenWidthDp = screenWidthDp,
        config = config,
        expanded = showExpanded,
        replyMode = replyMode,
        calibrating = calibrating,
        wakePulse = wakePulse,
        keepWide = false,
        outroActive = !isVisible,
    )
    val personality = config.personality
    val expandedCardWidth = geo.expandedCardWidthDp.dp
    val pourDownOffsetY = geo.pourDownOffsetYDp.dp
    val cameraCenterY = geo.cameraCenterInWindowDp.dp
    val compactWidth = geo.compactWidthDp.dp
    val compactHeight = geo.compactHeightDp.dp
    val expandedHeight = geo.expandedHeightDp.dp
    val isPouredDown = activeTarget && (showExpanded || geo.isFullBanner)

    // Personality-driven springs (Obsidian / Liquid / Precision); bypassed under Reduced Motion
    val morphSpringDp = when {
        reduced -> tween<Dp>(UislandMotion.DURATION_REDUCED)
        calibrating -> tween<Dp>(0)
        isPouredDown -> UislandMotion.expandSpringDp(personality)
        else -> UislandMotion.collapseSpringDp(personality)
    }
    val morphSpringFloat = when {
        reduced -> tween<Float>(UislandMotion.DURATION_REDUCED)
        isPouredDown -> UislandMotion.expandSpringFloat(personality)
        else -> UislandMotion.collapseSpringFloat(personality)
    }

    // Hidden target is the real punch-hole circle (pillHeight x pillHeight) so even full banners bloom from the lens
    val circleDiameter = geo.circleDiameterDp.dp
    val targetWidth = when {
        !activeTarget -> circleDiameter
        showExpanded -> expandedCardWidth
        else -> compactWidth
    }
    val targetHeight = when {
        !activeTarget -> circleDiameter
        showExpanded -> expandedHeight
        else -> compactHeight
    }
    val targetRadius = when {
        !activeTarget -> circleDiameter / 2f
        showExpanded || geo.isFullBanner -> 32.dp
        else -> (compactHeight / 2f).coerceAtMost(20.dp)
    }

    val animatedWidth by animateDpAsState(targetWidth, morphSpringDp, label = "islandW")
    val animatedHeight by animateDpAsState(targetHeight, morphSpringDp, label = "islandH")
    val animatedRadius by animateDpAsState(targetRadius, morphSpringDp, label = "islandR")
    val animatedTopY by animateDpAsState(
        targetValue = if (isPouredDown) pourDownOffsetY else 0.dp,
        animationSpec = morphSpringDp,
        label = "islandTopY",
    )

    // Single normalized progress driving compact <-> expanded crossfade & fixed-layout reveal
    val expandProgress by animateFloatAsState(
        targetValue = if (showExpanded) 1f else 0f,
        animationSpec = morphSpringFloat,
        label = "expandProgress",
    )

    // One-shot Camera Snap Ring + 45° Obsidian Glass Glint triggers (100% LTPO 1Hz-safe)
    var snapPulseKey by remember { mutableIntStateOf(0) }
    var wasPoured by remember { mutableStateOf(false) }
    LaunchedEffect(isPouredDown) {
        if (isPouredDown != wasPoured) {
            wasPoured = isPouredDown
            if (personality.liquidNeck && !reduced) {
                snapPulseKey++
            }
        }
    }

    var glintKey by remember { mutableIntStateOf(0) }
    var glintColor by remember { mutableStateOf(Color.White.copy(alpha = 0.55f)) }
    val downloadDone = active is IslandActivity.Download && active.isComplete
    LaunchedEffect(wakePulse) {
        if (wakePulse && personality.glints && !reduced) {
            glintColor = Color.White.copy(alpha = 0.60f)
            glintKey++
        }
    }
    LaunchedEffect(active.key, downloadDone) {
        if (!personality.glints || reduced) return@LaunchedEffect
        when {
            active is IslandActivity.Otp -> {
                glintColor = Color(0xFF38BDF8).copy(alpha = 0.55f)
                glintKey++
            }
            active is IslandActivity.Charging -> {
                glintColor = OledColors.Green.copy(alpha = 0.55f)
                glintKey++
            }
            downloadDone -> {
                glintColor = OledColors.Green.copy(alpha = 0.58f)
                glintKey++
                onHaptic(HapticFeedbackConstants.CONFIRM)
            }
        }
    }

    // Smoothstep emergence alpha tied directly to pill width vs punch-hole circle
    val circleThreshold = (circleDiameter * 1.15f).coerceAtLeast(36.dp)
    val emergenceRaw = if (!activeTarget) {
        ((animatedWidth - circleDiameter) / (circleThreshold - circleDiameter).coerceAtLeast(4.dp)).coerceIn(0f, 1f)
    } else {
        ((animatedWidth - circleDiameter * 0.85f) / (circleThreshold - circleDiameter * 0.85f).coerceAtLeast(4.dp)).coerceIn(0f, 1f)
    }
    val shellAlpha = if (calibrating) 1f else (emergenceRaw * emergenceRaw * (3f - 2f * emergenceRaw))

    // Notify host once outro finishes so WindowManager sets View.GONE (LTPO 1Hz idle safety)
    LaunchedEffect(isVisible, animatedWidth, expandProgress, animatedTopY) {
        if (!isVisible && expandProgress < 0.02f && animatedWidth <= circleDiameter + 2.dp && animatedTopY <= 2.dp) {
            entered = false
            onOutroFinished()
        }
    }

    // Also guard against interrupted spring settling with a deterministic cap
    LaunchedEffect(isVisible) {
        if (!isVisible) {
            delay(460L)
            entered = false
            onOutroFinished()
        }
    }

    val uiScope = rememberCoroutineScope()
    var longPressJob by remember { mutableStateOf<Job?>(null) }
    var pressedScale by remember { mutableFloatStateOf(1f) }
    val scaleAnim by animateFloatAsState(
        targetValue = pressedScale,
        animationSpec = if (reduced) tween(0) else UislandMotion.MicroTapSpring,
        label = "pressScale",
    )

    // Dual-activity split bubble geometry: primary pill stays locked to cutout center + opposite droplet recoil
    val showSecondary = secondaryActivity != null && activeTarget && !showExpanded && !calibrating && !geo.isFullBanner
    var retainedSecondary by remember { mutableStateOf(secondaryActivity) }
    if (secondaryActivity != null) retainedSecondary = secondaryActivity

    val mergeRecoilX = remember { Animatable(0f) }
    var prevShowSecondary by remember { mutableStateOf(showSecondary) }
    LaunchedEffect(showSecondary) {
        if (showSecondary != prevShowSecondary) {
            prevShowSecondary = showSecondary
            if (!reduced) {
                val kick = if (showSecondary) -personality.mergeRecoilDp else personality.mergeRecoilDp
                mergeRecoilX.snapTo(kick)
                mergeRecoilX.animateTo(0f, UislandMotion.expandSpringFloat(personality))
            }
        }
    }

    val bubbleSize = geo.bubbleSizeDp.dp
    val bubbleGap = geo.bubbleGapDp.dp
    val splitShiftSpring = if (reduced) tween<Dp>(120) else UislandMotion.SplitBubbleSpring
    val mainShiftX = -windowShiftXDp.dp
    val bubbleRelX by animateDpAsState(
        targetValue = if (showSecondary) (compactWidth / 2f) + bubbleGap + (bubbleSize / 2f) else 0.dp,
        animationSpec = splitShiftSpring,
        label = "bubbleRelX",
    )
    val bubbleOffsetX = mainShiftX + bubbleRelX
    val bubbleAlpha by animateFloatAsState(
        targetValue = if (showSecondary) 1f else 0f,
        animationSpec = tween(if (showSecondary) 180 else 120),
        label = "bubbleAlpha",
    )
    val effectiveBubbleAlpha = bubbleAlpha * ((1f - expandProgress * 4f).coerceIn(0f, 1f)) * shellAlpha

    // Live follow-finger drag + volume-preserving rubber-band squish
    var isDragging by remember { mutableStateOf(false) }
    var rawDragX by remember { mutableFloatStateOf(0f) }
    var rawDragY by remember { mutableFloatStateOf(0f) }
    var touchPos by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(active.key, showExpanded) {
        isDragging = false
        rawDragX = 0f
        rawDragY = 0f
        touchPos = null
    }
    val settledDragX by animateFloatAsState(
        targetValue = if (isDragging) rawDragX else 0f,
        animationSpec = if (isDragging || reduced) tween(0) else UislandMotion.MicroTapSpring,
        label = "dragX",
    )
    val settledDragY by animateFloatAsState(
        targetValue = if (isDragging) rawDragY else 0f,
        animationSpec = if (isDragging || reduced) tween(0) else UislandMotion.MicroTapSpring,
        label = "dragY",
    )
    val (squishTargetX, squishTargetY) = if (isDragging && !reduced) {
        UislandMotion.rubberBandSquish(rawDragX * 3.5f, rawDragY)
    } else {
        1f to 1f
    }
    val squishX by animateFloatAsState(squishTargetX, if (isDragging || reduced) tween(0) else UislandMotion.MicroTapSpring, label = "squishX")
    val squishY by animateFloatAsState(squishTargetY, if (isDragging || reduced) tween(0) else UislandMotion.MicroTapSpring, label = "squishY")
    val dragFadeAlpha = if (settledDragY < 0f) (1f + settledDragY / 260f).coerceIn(0.5f, 1f) else 1f
    val canSwipeUpDiscard = !showExpanded ||
        active is IslandActivity.Notification ||
        active is IslandActivity.Otp ||
        active is IslandActivity.Charging

    // Content alphas derived cleanly from expandProgress — compact vanishes early, expanded reveals smoothly
    val compactAlpha = ((1f - expandProgress * 3.0f).coerceIn(0f, 1f)) * shellAlpha
    val expandedAlpha = ((expandProgress - 0.25f) / 0.75f).coerceIn(0f, 1f) * shellAlpha

    // Personality hairline rim + album-art top rim tint for expanded Music
    val musicAccent = if (active is IslandActivity.Music && personality.albumTint > 0f) {
        albumThemeColor(active.accentColor)
    } else {
        Color.White
    }
    val blendedTopRim by animateColorAsState(
        targetValue = if (active is IslandActivity.Music && showExpanded && personality.albumTint > 0f) {
            Color(ColorUtils.blendARGB(android.graphics.Color.WHITE, android.graphics.Color.argb(255, (musicAccent.red * 255).toInt(), (musicAccent.green * 255).toInt(), (musicAccent.blue * 255).toInt()), personality.albumTint))
        } else {
            Color.White
        },
        animationSpec = tween(350),
        label = "musicTopRim",
    )
    val rimTopAlpha = ((personality.rimTop * 0.5f) + (personality.rimTop * 0.5f) * expandedAlpha) * shellAlpha
    val rimBotAlpha = ((personality.rimBot * 0.5f) + (personality.rimBot * 0.5f) * expandedAlpha) * shellAlpha
    val rimBrush = if (active is IslandActivity.Gemini) {
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF5B9BFF).copy(alpha = 0.65f * shellAlpha),
                Color(0xFFA175FF).copy(alpha = 0.65f * shellAlpha),
                Color(0xFFF08A7E).copy(alpha = 0.65f * shellAlpha),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                blendedTopRim.copy(alpha = rimTopAlpha),
                Color.White.copy(alpha = rimBotAlpha),
            ),
        )
    }

    val shellShape = RoundedCornerShape(animatedRadius)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        // Liquid Pour-Down Bezier droplet neck connecting camera cutout to top edge of pouring card
        if (personality.liquidNeck && !reduced && shellAlpha > 0.05f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val camY = cameraCenterY.toPx()
                        val cardTopY = animatedTopY.toPx() + settledDragY
                        val gapPx = cardTopY - camY
                        val minGap = 2.dp.toPx()
                        val maxGap = (pourDownOffsetY.toPx() - camY).coerceAtLeast(18.dp.toPx()) + 4.dp.toPx()
                        if (gapPx in minGap..maxGap) {
                            val tNorm = ((gapPx - minGap) / (maxGap - minGap).coerceAtLeast(1f)).coerceIn(0f, 1f)
                            val cx = size.width / 2f + (mainShiftX.toPx() + mergeRecoilX.value.dp.toPx() + settledDragX) * 0.4f
                            val topHalfW = 10.dp.toPx() * (1f - tNorm * 0.45f)
                            val botHalfW = (animatedWidth.toPx() * 0.16f).coerceAtMost(26.dp.toPx() * (1f - tNorm * 0.35f))
                            val pinchHalfW = (8.5.dp.toPx() * (1f - tNorm * 0.88f)).coerceAtLeast(1.2.dp.toPx())
                            val midY = camY + gapPx * 0.52f
                            val attachY = cardTopY + 6.dp.toPx()
                            val neckPath = Path().apply {
                                moveTo(cx - topHalfW, camY)
                                cubicTo(cx - topHalfW, midY, cx - pinchHalfW, midY, cx - botHalfW, attachY)
                                lineTo(cx + botHalfW, attachY)
                                cubicTo(cx + pinchHalfW, midY, cx + topHalfW, midY, cx + topHalfW, camY)
                                close()
                            }
                            drawPath(neckPath, Color.Black.copy(alpha = (1f - tNorm * 0.25f) * shellAlpha))
                            val edgeAlpha = 0.22f * (1f - tNorm) * shellAlpha
                            val leftEdge = Path().apply {
                                moveTo(cx - topHalfW, camY)
                                cubicTo(cx - topHalfW, midY, cx - pinchHalfW, midY, cx - botHalfW, cardTopY + 2.dp.toPx())
                            }
                            val rightEdge = Path().apply {
                                moveTo(cx + topHalfW, camY)
                                cubicTo(cx + topHalfW, midY, cx + pinchHalfW, midY, cx + botHalfW, cardTopY + 2.dp.toPx())
                            }
                            drawPath(leftEdge, Color.White.copy(alpha = edgeAlpha), style = androidx.compose.ui.graphics.drawscope.Stroke(0.75.dp.toPx()))
                            drawPath(rightEdge, Color.White.copy(alpha = edgeAlpha), style = androidx.compose.ui.graphics.drawscope.Stroke(0.75.dp.toPx()))
                        }
                    },
            )
        }

        // One-shot 340ms specular snap ring pulsing around the camera cutout on liquid detach/merge
        CameraSnapRing(
            triggerKey = snapPulseKey,
            centerYDp = cameraCenterY,
            enabled = personality.liquidNeck && !reduced,
        )

        // Detached circular secondary activity bubble (rendered beneath main pill so it emerges cleanly)
        val sec = retainedSecondary
        if (sec != null && effectiveBubbleAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = bubbleOffsetX.toPx()
                        translationY = ((config.pillHeight - geo.bubbleSizeDp) / 2f).dp.toPx()
                        alpha = effectiveBubbleAlpha
                        val s = 0.75f + 0.25f * bubbleAlpha
                        scaleX = s
                        scaleY = s
                    }
                    .size(bubbleSize)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(0.75.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            switchDir = 1
                            if (!reduced) {
                                uiScope.launch {
                                    mergeRecoilX.snapTo(-personality.mergeRecoilDp)
                                    mergeRecoilX.animateTo(0f, UislandMotion.expandSpringFloat(personality))
                                }
                            }
                            onSwapSecondary()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = sec,
                    contentKey = { it.key },
                    transitionSpec = {
                        if (reduced) {
                            fadeIn(tween(UislandMotion.DURATION_REDUCED)) togetherWith fadeOut(tween(100))
                        } else {
                            (slideInHorizontally(tween(UislandMotion.DURATION_ENTER, easing = UislandMotion.EaseOutStrong)) { (it * 0.35f).toInt() * -switchDir } + fadeIn(tween(150))) togetherWith
                                (slideOutHorizontally(tween(UislandMotion.DURATION_EXIT, easing = UislandMotion.EaseOutStrong)) { (it * 0.35f).toInt() * switchDir } + fadeOut(tween(100)))
                        }
                    },
                    label = "secBubbleSwap",
                ) { currentSec ->
                    SecondaryBubbleContent(currentSec, isLocked, reduced)
                }
            }
        }

        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = mainShiftX.toPx() + mergeRecoilX.value.dp.toPx() + settledDragX
                    translationY = animatedTopY.toPx() + settledDragY
                    alpha = shellAlpha * dragFadeAlpha
                    scaleX = scaleAnim * squishX
                    scaleY = scaleAnim * squishY
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    shape = shellShape
                    clip = true
                }
                .width(animatedWidth)
                .height(animatedHeight)
            .background(Color.Black)
            .then(
                when {
                    calibrating -> Modifier.border(1.dp, OledColors.Accent, shellShape)
                    shellAlpha > 0.05f && active !is IslandActivity.Idle -> Modifier.border(0.75.dp, rimBrush, shellShape)
                    else -> Modifier
                },
            )
            // Passive magnetic pointer-tracking rim highlight (never consumes gestures/taps)
            .pointerInput(showExpanded) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull()
                        touchPos = if (change != null && change.pressed && showExpanded) change.position else null
                    }
                }
            }
            .pointerInput(active.key, showExpanded, canSwipeUpDiscard) {
                var totalX = 0f
                var totalY = 0f
                var crossedDiscard = false
                val velocityTracker = VelocityTracker()
                detectDragGestures(
                    onDragStart = {
                        totalX = 0f
                        totalY = 0f
                        crossedDiscard = false
                        velocityTracker.resetTracking()
                        isDragging = true
                        rawDragX = 0f
                        rawDragY = 0f
                    },
                    onDragCancel = {
                        isDragging = false
                        rawDragX = 0f
                        rawDragY = 0f
                        velocityTracker.resetTracking()
                    },
                    onDragEnd = {
                        val vel = velocityTracker.calculateVelocity()
                        val vxMs = vel.x / 1000f
                        val vyMs = vel.y / 1000f
                        isDragging = false
                        rawDragX = 0f
                        rawDragY = 0f
                        when {
                            totalY < -UislandMotion.SWIPE_DISMISS_PX || vyMs < -UislandMotion.SWIPE_VELOCITY_PX_PER_MS ->
                                if (canSwipeUpDiscard) onDismiss() else onCollapse()
                            totalY > UislandMotion.SWIPE_SHADE_PX || vyMs > UislandMotion.SWIPE_VELOCITY_PX_PER_MS ->
                                onOpenShade()
                            abs(totalX) > UislandMotion.SWIPE_CYCLE_PX || abs(vxMs) > UislandMotion.SWIPE_VELOCITY_PX_PER_MS -> {
                                val forward = if (abs(totalX) > 10f) totalX < 0f else vxMs < 0f
                                switchDir = if (forward) 1 else -1
                                onCycle(forward)
                            }
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        totalX += dragAmount.x
                        totalY += dragAmount.y
                        rawDragX = (totalX * 0.20f).coerceIn(-22f, 22f)
                        rawDragY = UislandMotion.rubberBandUp(totalY)
                        if (!crossedDiscard && totalY < -UislandMotion.SWIPE_DISMISS_PX) {
                            crossedDiscard = true
                            onHaptic(HapticFeedbackConstants.CLOCK_TICK)
                        } else if (crossedDiscard && totalY >= -48f) {
                            crossedDiscard = false
                        }
                    },
                )
            }
            .pointerInput(active, showExpanded, isLocked) {
                detectTapGestures(
                    onTap = {
                        if (active is IslandActivity.Otp) {
                            // Handled directly inside OtpCardView's Copy button with animated Copied checkmark
                        } else if (active !is IslandActivity.Idle) {
                            onToggleExpand()
                        }
                    },
                    onLongPress = {
                        if (active !is IslandActivity.Idle) {
                            onHaptic(HapticFeedbackConstants.CLOCK_TICK)
                            if (reduced) {
                                onToggleExpand()
                            } else {
                                longPressJob?.cancel()
                                longPressJob = uiScope.launch {
                                    pressedScale = 1.06f
                                    delay(80L)
                                    onToggleExpand()
                                    pressedScale = 1f
                                }
                            }
                        }
                    },
                )
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        // Layer 1: Rich Apple-Music-style blurred album-art glow + smooth dark scrim fading to OLED black
        if (active is IslandActivity.Music && active.art != null && expandProgress > 0.01f) {
            Image(
                bitmap = active.art.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 0.22f * expandProgress * shellAlpha }
                    .blur(18.dp),
                contentScale = ContentScale.Crop,
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = expandProgress * shellAlpha }
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x40000000),
                                Color(0x99000000),
                                Color(0xE0000000),
                            ),
                        ),
                    ),
            )
        }

        // Layer 2: Compact content (or poured-down full banner with clean symmetric 14dp padding)
        if (compactAlpha > 0.01f && active !is IslandActivity.Idle) {
            val isFullBanner = geo.isFullBanner
            Box(
                modifier = Modifier
                    .requiredWidth(compactWidth)
                    .height(compactHeight)
                    .graphicsLayer { alpha = compactAlpha }
                    .padding(
                        start = if (isFullBanner) 16.dp else 14.dp,
                        end = if (isFullBanner) 16.dp else 14.dp,
                        top = if (isFullBanner) 10.dp else 0.dp,
                        bottom = if (isFullBanner) 10.dp else 0.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = active,
                    contentKey = { it.key },
                    transitionSpec = {
                        if (reduced) {
                            fadeIn(tween(UislandMotion.DURATION_REDUCED)) togetherWith fadeOut(tween(100))
                        } else {
                            (slideInHorizontally(tween(UislandMotion.DURATION_ENTER, easing = UislandMotion.EaseOutStrong)) { (it * 0.25f).toInt() * switchDir } + fadeIn(tween(160))) togetherWith
                                (slideOutHorizontally(tween(UislandMotion.DURATION_EXIT, easing = UislandMotion.EaseOutStrong)) { -(it * 0.25f).toInt() * switchDir } + fadeOut(tween(100)))
                        }
                    },
                    label = "compactSwitch",
                ) { item ->
                    when (item) {
                        is IslandActivity.Music -> MusicCompact(item, reduced)
                        is IslandActivity.Call -> if (item.isOngoingCall) {
                            ActiveCallCompact(item, reduced)
                        } else {
                            IncomingCallBanner(item, reduced, onHaptic, onDismiss)
                        }
                        is IslandActivity.Charging -> ChargingView(item, reduced)
                        is IslandActivity.Download -> DownloadCompact(item, reduced)
                        is IslandActivity.Timer -> TimerCompact(item)
                        is IslandActivity.Gemini -> GeminiCompact(reduced)
                        is IslandActivity.Otp -> OtpCardView(
                            otp = item,
                            isLocked = isLocked,
                            reduced = reduced,
                            onHaptic = onHaptic,
                            onCopyCelebrate = {
                                if (personality.glints && !reduced) {
                                    glintColor = Color(0xFF38BDF8).copy(alpha = 0.60f)
                                    glintKey++
                                }
                            },
                            onDismiss = onDismiss,
                        )
                        is IslandActivity.Notification -> NotificationCompact(item, isLocked)
                        else -> Unit
                    }
                }
            }
        }

        // Layer 3: Expanded content floating cleanly BELOW One UI's status bar (zero topSafePad waste)
        if (expandedAlpha > 0.01f && active !is IslandActivity.Idle) {
            Box(
                modifier = Modifier
                    .requiredWidth(expandedCardWidth)
                    .requiredHeight(expandedHeight)
                    .graphicsLayer {
                        alpha = expandedAlpha
                        val s = 0.94f + 0.06f * expandedAlpha
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    }
                    .padding(top = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = active,
                    contentKey = { it.key },
                    transitionSpec = {
                        if (reduced) {
                            fadeIn(tween(UislandMotion.DURATION_REDUCED)) togetherWith fadeOut(tween(100))
                        } else {
                            (slideInHorizontally(tween(UislandMotion.DURATION_ENTER, easing = UislandMotion.EaseOutStrong)) { (it * 0.22f).toInt() * switchDir } + fadeIn(tween(160))) togetherWith
                                (slideOutHorizontally(tween(UislandMotion.DURATION_EXIT, easing = UislandMotion.EaseOutStrong)) { -(it * 0.22f).toInt() * switchDir } + fadeOut(tween(100)))
                        }
                    },
                    label = "expandedSwitch",
                ) { item ->
                    when (item) {
                        is IslandActivity.Music -> MusicExpanded(
                            music = item,
                            reduced = reduced,
                            showLyrics = config.showLyrics,
                            skipNudgeDp = personality.skipNudgeDp,
                            onHaptic = onHaptic,
                            onCollapse = onCollapse,
                        )
                        is IslandActivity.Call -> Box(Modifier.padding(horizontal = 16.dp)) {
                            if (item.isOngoingCall) {
                                ActiveCallExpanded(item, reduced, onHaptic, onCollapse, onDismiss)
                            } else {
                                IncomingCallBanner(item, reduced, onHaptic, onDismiss)
                            }
                        }
                        is IslandActivity.Charging -> Box(Modifier.padding(horizontal = 16.dp)) {
                            ChargingView(item, reduced)
                        }
                        is IslandActivity.Download -> Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            DownloadExpanded(
                                dl = item,
                                reduced = reduced,
                                glintsEnabled = personality.glints,
                                onCollapse = onCollapse,
                            )
                        }
                        is IslandActivity.Timer -> Box(Modifier.padding(horizontal = 16.dp)) {
                            TimerExpanded(item, reduced = reduced, onHaptic = onHaptic, onDismiss = onDismiss)
                        }
                        is IslandActivity.Gemini -> Box(Modifier.padding(horizontal = 16.dp)) {
                            GeminiExpanded(item, onHaptic = onHaptic, onCollapse = onCollapse, onDismiss = onDismiss)
                        }
                        is IslandActivity.Otp -> Box(Modifier.padding(horizontal = 16.dp)) {
                            OtpCardView(
                                otp = item,
                                isLocked = isLocked,
                                reduced = reduced,
                                onHaptic = onHaptic,
                                onCopyCelebrate = {
                                    if (personality.glints && !reduced) {
                                        glintColor = Color(0xFF38BDF8).copy(alpha = 0.60f)
                                        glintKey++
                                    }
                                },
                                onDismiss = onDismiss,
                            )
                        }
                        is IslandActivity.Notification -> Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp)) {
                            NotificationExpanded(
                                notif = item,
                                replyMode = replyMode,
                                isLocked = isLocked,
                                onHaptic = onHaptic,
                                onOpenPopup = { launchPopup(context, item.contentIntent) },
                                onDismiss = onDismiss,
                            )
                        }
                        else -> Unit
                    }
                }
            }
        }

        // Magnetic pointer-tracking rim radial glow (replaces Material ripple inside expanded cards)
        val tp = touchPos
        if (tp != null && showExpanded && !reduced) {
            val glowRadiusPx = with(LocalDensity.current) { 120.dp.toPx() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 0.9.dp,
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
                            center = tp,
                            radius = glowRadiusPx,
                        ),
                        shape = shellShape,
                    ),
            )
        }

        // One-shot 45-degree specular glass glint overlay (wake / OTP / charging / download 100%)
        GlintSweepOverlay(
            triggerKey = glintKey,
            color = glintColor,
            enabled = personality.glints && !reduced,
        )
    }
    }
}

@Composable
private fun SecondaryBubbleContent(activity: IslandActivity, isLocked: Boolean, reduced: Boolean) {
    when (activity) {
        is IslandActivity.Music -> {
            if (activity.art != null) {
                Image(
                    bitmap = activity.art.asImageBitmap(),
                    contentDescription = "Music",
                    modifier = Modifier.size(18.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(Icons.Rounded.MusicNote, null, tint = albumThemeColor(activity.accentColor), modifier = Modifier.size(14.dp))
            }
        }
        is IslandActivity.Timer -> Icon(Icons.Rounded.Timer, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(14.dp))
        is IslandActivity.Gemini -> Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFA175FF), modifier = Modifier.size(14.dp))
        is IslandActivity.Charging -> Icon(Icons.Rounded.BatteryChargingFull, null, tint = OledColors.Green, modifier = Modifier.size(14.dp))
        is IslandActivity.Download -> DownloadProgressRing(
            dl = activity,
            size = 18.dp,
            strokeWidth = 2.dp,
            iconSize = 10.dp,
            reduced = reduced,
        )
        is IslandActivity.Call -> Icon(Icons.Rounded.Call, null, tint = OledColors.Green, modifier = Modifier.size(16.dp))
        is IslandActivity.Otp -> Icon(if (isLocked) Icons.Rounded.Lock else Icons.Rounded.ContentCopy, null, tint = OledColors.Accent, modifier = Modifier.size(15.dp))
        is IslandActivity.Notification -> {
            if (activity.appIcon != null) {
                Image(
                    bitmap = activity.appIcon.asImageBitmap(),
                    contentDescription = activity.appName,
                    modifier = Modifier.size(20.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(Icons.Rounded.Notifications, null, tint = OledColors.Accent, modifier = Modifier.size(15.dp))
            }
        }
        IslandActivity.Idle -> Unit
    }
}

