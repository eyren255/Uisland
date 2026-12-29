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
internal fun HomeTab(
    config: IslandConfig,
    reduced: Boolean,
    accessibilityEnabled: Boolean,
    notifEnabled: Boolean,
    batteryIgnored: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onDismissNowBar: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenNotifAccess: () -> Unit,
    onRequestBattery: () -> Unit,
    onOpenAppInfo: () -> Unit,
) {
    Header("Uisland", "Dynamic Island for Samsung One UI", badge = "BETA")

    OledCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Island Overlay", color = OledColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (config.enabled) "Active around camera cutout" else "Paused",
                    color = OledColors.TextSecondary,
                    fontSize = 13.sp,
                )
            }
            OledSwitch(checked = config.enabled, onCheckedChange = onToggleEnabled)
        }
    }

    val context = LocalContext.current
    val previewScope = rememberCoroutineScope()
    var downloadPreviewJob by remember { mutableStateOf<Job?>(null) }
    if (!config.nowBarTipDismissed) {
        OledCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) } },
                verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Rounded.Info, null, tint = OledColors.Accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("One UI Now Bar Tip", color = OledColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Tap to open Settings > Lock screen and AOD > Now bar > Live notifications.",
                        color = OledColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                }
                IconButton(onClick = onDismissNowBar, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.Close, "Dismiss", tint = OledColors.TextSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }
    }

    val allGranted = accessibilityEnabled && notifEnabled && batteryIgnored
    var showSetupDetails by remember { mutableStateOf(false) }

    SectionLabel("REQUIRED SETUP")

    if (allGranted && !showSetupDetails) {
        OledCard {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { showSetupDetails = true },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("All permissions active", color = OledColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                AnimatedCheckmark(color = OledColors.Accent, size = 20.dp, animate = false)
            }
        }
    } else {
        PermissionCard(
            icon = Icons.Rounded.AccessibilityNew,
            title = "Accessibility Overlay",
            subtitle = if (accessibilityEnabled) "Connected" else "Draws over the status bar & cutout",
            granted = accessibilityEnabled,
            reduced = reduced,
            onClick = onOpenAccessibility,
        )

        PermissionCard(
            icon = Icons.Rounded.NotificationsActive,
            title = "Notification Access",
            subtitle = if (notifEnabled) "Connected" else "Reads music, calls, OTPs & replies",
            granted = notifEnabled,
            reduced = reduced,
            onClick = onOpenNotifAccess,
        )

        PermissionCard(
            icon = Icons.Rounded.BatteryChargingFull,
            title = "Unrestricted Battery",
            subtitle = if (batteryIgnored) "Unrestricted" else "Prevents Samsung Sleeping apps kill",
            granted = batteryIgnored,
            reduced = reduced,
            onClick = onRequestBattery,
        )
    }

    if (!accessibilityEnabled || !notifEnabled) {
        OledCard {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenAppInfo),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Sideloaded? Restricted Settings", color = OledColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Tap to open App Info > 3-dot menu > Allow restricted settings.", color = OledColors.TextSecondary, fontSize = 12.sp)
                }
            }
        }
    }

    SectionLabel("PREVIEW")

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PreviewButton("Music", Modifier.weight(1f), reduced) {
            val sampleLyrics = listOf(
                com.uisland.app.LyricLine(0L, "Dancing in the midnight glow"),
                com.uisland.app.LyricLine(3_000L, "Waiting for the lights to fall"),
                com.uisland.app.LyricLine(6_000L, "Every beat feels closer now"),
                com.uisland.app.LyricLine(9_000L, "Spinning through the city night"),
            )
            IslandStateHolder.setActivity(
                IslandActivity.Music(
                    title = "Entropy",
                    artist = "Beach Bunny",
                    isPlaying = true,
                    positionMs = 0L,
                    durationMs = 180_000L,
                    positionUpdateTimeMs = android.os.SystemClock.elapsedRealtime(),
                    syncedLyrics = if (config.showLyrics) sampleLyrics else emptyList(),
                ),
            )
            IslandStateHolder.setExpanded(false)
        }
        PreviewButton("Timer", Modifier.weight(1f), reduced) {
            IslandStateHolder.setActivity(
                IslandActivity.Timer("Timer", System.currentTimeMillis() + 5 * 60_000L, isCountDown = true),
            )
            IslandStateHolder.setExpanded(false)
        }
        PreviewButton("Gemini", Modifier.weight(1f), reduced) {
            IslandStateHolder.setActivity(IslandActivity.Gemini("Gemini Live"))
            IslandStateHolder.setExpanded(false)
        }
        PreviewButton("Idle", Modifier.weight(1f), reduced) {
            IslandStateHolder.setActivity(IslandActivity.Idle)
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PreviewButton("Incoming", Modifier.weight(1f), reduced) {
            IslandStateHolder.setActivity(
                IslandActivity.Call("Aga Orlova", "Incoming Call", isOngoingCall = false),
            )
            IslandStateHolder.setExpanded(false)
        }
        PreviewButton("Active Call", Modifier.weight(1f), reduced) {
            IslandStateHolder.setActivity(
                IslandActivity.Call(
                    caller = "Aga Orlova",
                    subtitle = "Active Call",
                    isOngoingCall = true,
                    startEpochMs = System.currentTimeMillis() - 8_000L,
                ),
            )
            IslandStateHolder.setExpanded(false)
        }
        PreviewButton("OTP", Modifier.weight(1f), reduced) {
            IslandStateHolder.setActivity(IslandActivity.Otp("482910", "Messages"))
            IslandStateHolder.setExpanded(false)
        }
        PreviewButton("Noti", Modifier.weight(1f), reduced) {
            IslandStateHolder.setActivity(
                IslandActivity.Notification(
                    appName = "Messages",
                    title = "Sarah Jenkins",
                    text = "Hey! Are we still on for coffee at 7?",
                    packageName = "com.example.preview",
                ),
            )
            IslandStateHolder.setExpanded(true)
        }
    }
    PreviewButton("Download Demo (0 → 100%)", Modifier.fillMaxWidth(), reduced) {
        downloadPreviewJob?.cancel()
        downloadPreviewJob = previewScope.launch {
            val key = "preview:download"
            for (pct in 0..100 step 4) {
                val mb = String.format(java.util.Locale.US, "%.1f", pct * 0.44)
                val dl = IslandActivity.Download(
                    title = "OneUI-Update.apk",
                    subtitle = "$pct% · $mb / 44.0 MB",
                    appName = "Chrome",
                    progress = pct,
                    max = 100,
                    key = key,
                )
                if (pct == 0) IslandStateHolder.setActivity(dl) else IslandStateHolder.upsertActivity(dl)
                delay(140L)
            }
            IslandStateHolder.upsertActivity(
                IslandActivity.Download(
                    title = "OneUI-Update.apk",
                    subtitle = "Complete",
                    appName = "Chrome",
                    progress = 100,
                    max = 100,
                    isComplete = true,
                    key = key,
                ),
            )
            delay(2500L)
            IslandStateHolder.removeByKey(key)
        }
    }
}
