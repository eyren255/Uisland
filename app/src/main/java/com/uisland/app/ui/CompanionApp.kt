package com.uisland.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import com.uisland.app.ui.motion.AnimatedCheckmark
import com.uisland.app.ui.motion.UislandHaptics
import com.uisland.app.ui.motion.UislandMotion
import com.uisland.app.ui.motion.liquidGlass
import com.uisland.app.ui.motion.pressScale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.uisland.app.IslandAccessibilityService
import com.uisland.app.IslandActivity
import com.uisland.app.IslandConfig
import com.uisland.app.IslandNotificationListener
import com.uisland.app.IslandPrefs
import com.uisland.app.IslandStateHolder
import com.uisland.app.ui.theme.OledColors

@Composable
fun CompanionApp(prefs: IslandPrefs) {
    val config by prefs.config.collectAsState()
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var calJob by remember { mutableStateOf<Job?>(null) }
    var wakePulseJob by remember { mutableStateOf<Job?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    val reduced = UislandMotion.isReducedMotion(context, config.reducedMotion)
    val tabSlidePx = with(LocalDensity.current) { 24.dp.roundToPx() }
    val homeScroll = rememberScrollState()
    val customizeScroll = rememberScrollState()
    val settingsScroll = rememberScrollState()

    var accessibilityEnabled by remember { mutableStateOf(isAccessibilityEnabled(context)) }
    var notifEnabled by remember { mutableStateOf(isNotificationListenerEnabled(context)) }
    var batteryIgnored by remember { mutableStateOf(isBatteryOptimizationIgnored(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = isAccessibilityEnabled(context)
                notifEnabled = isNotificationListenerEnabled(context)
                batteryIgnored = isBatteryOptimizationIgnored(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledColors.Black)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        AnimatedContent(
            targetState = tab,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                if (reduced) {
                    fadeIn(tween(UislandMotion.DURATION_REDUCED)) togetherWith fadeOut(tween(100))
                } else {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(UislandMotion.DURATION_ENTER, easing = UislandMotion.EaseOutStrong)) { dir * tabSlidePx } +
                        fadeIn(tween(160, easing = UislandMotion.EaseOutStrong))) togetherWith
                        (slideOutHorizontally(tween(UislandMotion.DURATION_EXIT, easing = UislandMotion.EaseOutStrong)) { -dir * tabSlidePx } +
                            fadeOut(tween(100)))
                }
            },
            label = "tabContent",
        ) { currentTab ->
            val scrollState = when (currentTab) {
                0 -> homeScroll
                1 -> customizeScroll
                else -> settingsScroll
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .padding(bottom = 116.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (currentTab) {
                    0 -> HomeTab(
                        config = config,
                        reduced = reduced,
                        accessibilityEnabled = accessibilityEnabled,
                        notifEnabled = notifEnabled,
                        batteryIgnored = batteryIgnored,
                        onToggleEnabled = { v ->
                            prefs.update { it.copy(enabled = v) }
                            wakePulseJob?.cancel()
                            if (v) {
                                UislandHaptics.confirm(view, config.hapticsEnabled)
                                IslandStateHolder.setWakePulse(true)
                                wakePulseJob = scope.launch {
                                    delay(260)
                                    IslandStateHolder.setWakePulse(false)
                                }
                            } else {
                                IslandStateHolder.setWakePulse(false)
                            }
                        },
                        onDismissNowBar = { prefs.update { it.copy(nowBarTipDismissed = true) } },
                        onOpenAccessibility = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                        onOpenNotifAccess = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                        onRequestBattery = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                        Uri.parse("package:${context.packageName}"),
                                    ),
                                )
                            }
                        },
                        onOpenAppInfo = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        },
                    )
                    1 -> CustomizeTab(
                        config = config,
                        onResetAuto = {
                            UislandHaptics.tick(view, config.hapticsEnabled)
                            prefs.resetToAuto()
                        },
                        onCalibrateStart = {
                            calJob?.cancel()
                            IslandStateHolder.setCalibrating(true)
                        },
                        onCalibrateEnd = {
                            calJob?.cancel()
                            calJob = scope.launch {
                                delay(600)
                                IslandStateHolder.setCalibrating(false)
                            }
                        },
                        onUpdate = { transform -> prefs.update(transform) },
                    )
                    else -> SettingsTab(
                        config = config,
                        onToggleHaptics = { v ->
                            prefs.update { it.copy(hapticsEnabled = v) }
                            if (v) {
                                scope.launch {
                                    UislandHaptics.tick(view, true)
                                    delay(80)
                                    UislandHaptics.confirm(view, true)
                                }
                            }
                        },
                        onUpdate = { transform -> prefs.update(transform) },
                    )
                }
            }
        }

        // Black vertical gradient scrim so scrollable rows never visually collide with the floating dock
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(104.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xCC000000), Color.Black),
                    ),
                ),
        )

        BottomPillNav(
            selected = tab,
            hapticsEnabled = config.hapticsEnabled,
            reduced = reduced,
            onSelect = { tab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp, vertical = 16.dp),
        )
    }
}


@Composable
private fun BottomPillNav(
    selected: Int,
    hapticsEnabled: Boolean,
    reduced: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val items = listOf(
        Icons.Rounded.Home to "Home",
        Icons.Rounded.Tune to "Customize",
        Icons.Rounded.Settings to "Settings",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(radius = 32.dp, tint = Color(0xE60E1117))
            .padding(6.dp),
    ) {
        val tabWidth = maxWidth / items.size
        val indicatorX by animateDpAsState(
            targetValue = tabWidth * selected,
            animationSpec = if (reduced) tween(120) else UislandMotion.ExpandSpring,
            label = "navIndicatorX",
        )

        // Sliding glass pill indicator behind the active tab
        Box(
            modifier = Modifier
                .width(tabWidth)
                .height(42.dp)
                .graphicsLayer { translationX = indicatorX.toPx() }
                .clip(CircleShape)
                .background(OledColors.SurfaceElevated),
        )

        Row(modifier = Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, (icon, label) ->
                val active = selected == index
                val iconScale by animateFloatAsState(
                    targetValue = if (active && !reduced) 1.06f else if (reduced) 1f else 0.96f,
                    animationSpec = if (reduced) tween(0) else UislandMotion.MicroTapSpring,
                    label = "navIconScale_$index",
                )
                val iconTint by animateColorAsState(
                    targetValue = if (active) OledColors.Accent else OledColors.TextSecondary,
                    animationSpec = tween(if (reduced) 120 else 180),
                    label = "navIconTint_$index",
                )
                val navInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .width(tabWidth)
                        .height(42.dp)
                        .pressScale(navInteraction, reduced = reduced, targetScale = 0.96f)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = navInteraction,
                            indication = null,
                        ) {
                            if (!active) {
                                UislandHaptics.tick(view, hapticsEnabled)
                                onSelect(index)
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = iconTint,
                        modifier = Modifier
                            .size(19.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            },
                    )
                    AnimatedVisibility(
                        visible = active,
                        enter = if (reduced) fadeIn(tween(UislandMotion.DURATION_REDUCED))
                        else expandHorizontally(tween(160, easing = UislandMotion.EaseOutStrong)) + fadeIn(tween(140)),
                        exit = if (reduced) fadeOut(tween(100))
                        else shrinkHorizontally(tween(UislandMotion.DURATION_FAST, easing = UislandMotion.EaseOutStrong)) + fadeOut(tween(90)),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.width(6.dp))
                            Text(label, color = OledColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

private fun isAccessibilityEnabled(context: Context): Boolean {
    val component = ComponentName(context, IslandAccessibilityService::class.java)
    val full = component.flattenToString()
    val short = component.flattenToShortString()
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    return enabled.split(':').any { it.equals(full, ignoreCase = true) || it.equals(short, ignoreCase = true) }
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    val component = ComponentName(context, IslandNotificationListener::class.java)
    val full = component.flattenToString()
    val short = component.flattenToShortString()
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners",
    ) ?: return false
    return enabled.split(':').any { it.equals(full, ignoreCase = true) || it.equals(short, ignoreCase = true) }
}

private fun isBatteryOptimizationIgnored(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}
