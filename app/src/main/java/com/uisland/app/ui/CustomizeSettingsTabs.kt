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
internal fun CustomizeTab(
    config: IslandConfig,
    onResetAuto: () -> Unit,
    onCalibrateStart: () -> Unit,
    onCalibrateEnd: () -> Unit,
    onUpdate: ((IslandConfig) -> IslandConfig) -> Unit,
) {
    Header("Customize", "Personality, punch-hole calibration & activities")

    SectionLabel("PILL PERSONALITY")

    val view = LocalView.current
    OledCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF050507))
                .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            com.uisland.app.PillPersonality.entries.forEach { profile ->
                val selected = config.personality == profile
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable {
                            if (!selected) {
                                UislandHaptics.tick(view, config.hapticsEnabled)
                                onUpdate { it.copy(personality = profile) }
                            }
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        profile.label,
                        color = if (selected) Color.White else OledColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(config.personality.desc, color = OledColors.TextSecondary, fontSize = 12.sp)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionLabel("CUTOUT POSITION")
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onResetAuto)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Rounded.RestartAlt, null, tint = OledColors.Accent, modifier = Modifier.size(16.dp))
            Text("Reset to Auto", color = OledColors.Accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }

    OledCard {
        SliderRow("Horizontal Offset", config.offsetX, -100..100, "dp", onCalibrateEnd) { v ->
            onCalibrateStart()
            onUpdate { it.copy(offsetX = v) }
        }
        SliderRow("Top Offset", config.offsetY, 0..60, "dp", onCalibrateEnd) { v ->
            onCalibrateStart()
            onUpdate { it.copy(offsetY = v) }
        }
        SliderRow("Pill Width", config.pillWidth, 80..220, "dp", onCalibrateEnd) { v ->
            onCalibrateStart()
            onUpdate { it.copy(pillWidth = v) }
        }
        SliderRow("Pill Height", config.pillHeight, 24..56, "dp", onCalibrateEnd) { v ->
            onCalibrateStart()
            onUpdate { it.copy(pillHeight = v) }
        }
    }

    SectionLabel("ACTIVITIES")

    OledCard {
        ToggleRow("Music Player", "Live media controls & album art", config.showMusic) { v ->
            onUpdate { it.copy(showMusic = v) }
            if (!v) IslandStateHolder.clearIf { it is IslandActivity.Music }
        }
        Spacer(Modifier.height(12.dp))
        ToggleRow("Live Lyrics", "Synced line under album art via LRCLIB", config.showLyrics) { v ->
            onUpdate { it.copy(showLyrics = v) }
            if (!v) {
                val cur = IslandStateHolder.activity.value
                if (cur is IslandActivity.Music) {
                    IslandStateHolder.updateMusicLyrics(cur.title, emptyList())
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        ToggleRow("Incoming Calls", "Caller banner with quick actions", config.showCalls) { v ->
            onUpdate { it.copy(showCalls = v) }
            if (!v) IslandStateHolder.clearIf { it is IslandActivity.Call }
        }
        Spacer(Modifier.height(12.dp))
        ToggleRow("Charging", "Battery percentage pill on plug-in", config.showCharging) { v ->
            onUpdate { it.copy(showCharging = v) }
            if (!v) IslandStateHolder.clearIf { it is IslandActivity.Charging }
        }
        Spacer(Modifier.height(12.dp))
        ToggleRow("Timers", "Live Samsung & Google Clock countdowns", config.showTimers) { v ->
            onUpdate { it.copy(showTimers = v) }
            if (!v) IslandStateHolder.clearIf { it is IslandActivity.Timer }
        }
        Spacer(Modifier.height(12.dp))
        ToggleRow("Gemini Live", "Aurora pill when Gemini voice is active", config.showGemini) { v ->
            onUpdate { it.copy(showGemini = v) }
            if (!v) IslandStateHolder.clearIf { it is IslandActivity.Gemini }
        }
        Spacer(Modifier.height(12.dp))
        ToggleRow("Notifications", "OTP, inline reply & pop-up launch", config.showNotifications) { v ->
            onUpdate { it.copy(showNotifications = v) }
            if (!v) IslandStateHolder.clearIf { it is IslandActivity.Notification || it is IslandActivity.Otp }
        }
        Spacer(Modifier.height(12.dp))
        ToggleRow("Downloads", "Progress ring for app & browser downloads", config.showDownloads) { v ->
            onUpdate { it.copy(showDownloads = v) }
            if (!v) IslandStateHolder.clearIf { it is IslandActivity.Download }
        }
        Spacer(Modifier.height(12.dp))
        SliderRow("Auto-Dismiss", config.notifDismissSec, 2..8, "s") { v ->
            onUpdate { it.copy(notifDismissSec = v) }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "${config.mutedPackages.size} muted apps",
                color = OledColors.TextSecondary,
                fontSize = 12.sp,
            )
            Text(
                "Reset defaults",
                color = OledColors.Accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onUpdate { it.copy(mutedPackages = IslandConfig.DEFAULT_MUTED_PACKAGES) } }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
internal fun SettingsTab(
    config: IslandConfig,
    onToggleHaptics: (Boolean) -> Unit,
    onUpdate: ((IslandConfig) -> IslandConfig) -> Unit,
) {
    Header("Settings", "Appearance & Preferences")

    SectionLabel("BACKGROUND THEME")

    OledCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Deep OLED Black", color = OledColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("True #000000 pixels turned off", color = OledColors.TextSecondary, fontSize = 12.sp)
            }
            AnimatedCheckmark(color = OledColors.Accent, size = 22.dp, animate = false)
        }
    }

    SectionLabel("FEEDBACK & MOTION")

    OledCard {
        ToggleRow("Haptics", "Samsung linear ticks for expand, copy & reply", config.hapticsEnabled, onToggleHaptics)
        Spacer(Modifier.height(12.dp))
        ToggleRow("Reduced Motion", "Replace springs with 120ms fades", config.reducedMotion) { v ->
            onUpdate { it.copy(reducedMotion = v) }
        }
    }

    SectionLabel("ABOUT")

    OledCard {
        val context = LocalContext.current
        val versionName = remember(context) {
            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
        }
        val isBeta = versionName.contains("beta", ignoreCase = true)
        val displayVersion = versionName.removeSuffix("-beta").ifBlank { "0.4.0" }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Uisland v$displayVersion", color = OledColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (isBeta) BetaBadge("BETA")
        }
        Spacer(Modifier.height(4.dp))
        Text("120Hz Liquid Obsidian One UI overlay", color = OledColors.TextSecondary, fontSize = 12.sp)
    }
}