package com.uisland.app

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PillPersonality(
    val label: String,
    val desc: String,
    val expandDamping: Float,
    val expandStiffness: Float,
    val collapseDamping: Float,
    val collapseStiffness: Float,
    val rimTop: Float,
    val rimBot: Float,
    val albumTint: Float,
    val skipNudgeDp: Float,
    val mergeRecoilDp: Float,
    val liquidNeck: Boolean,
    val glints: Boolean,
    val hapticsQuiet: Boolean,
) {
    OBSIDIAN(
        label = "Obsidian",
        desc = "Balanced flagship springs, liquid neck & subtle album rim tint.",
        expandDamping = 0.78f,
        expandStiffness = 420f,
        collapseDamping = 0.90f,
        collapseStiffness = 540f,
        rimTop = 0.16f,
        rimBot = 0.04f,
        albumTint = 0.20f,
        skipNudgeDp = 5f,
        mergeRecoilDp = 3f,
        liquidNeck = true,
        glints = true,
        hapticsQuiet = false,
    ),
    LIQUID(
        label = "Liquid",
        desc = "Playful bouncy pour-down, stronger droplet recoil & glass glints.",
        expandDamping = 0.62f,
        expandStiffness = 340f,
        collapseDamping = 0.82f,
        collapseStiffness = 480f,
        rimTop = 0.18f,
        rimBot = 0.045f,
        albumTint = 0.28f,
        skipNudgeDp = 9f,
        mergeRecoilDp = 5.5f,
        liquidNeck = true,
        glints = true,
        hapticsQuiet = false,
    ),
    PRECISION(
        label = "Precision",
        desc = "Crisp fast springs, stealth hairline & quiet haptics (calls & OTP).",
        expandDamping = 0.94f,
        expandStiffness = 560f,
        collapseDamping = 0.96f,
        collapseStiffness = 620f,
        rimTop = 0.08f,
        rimBot = 0.02f,
        albumTint = 0f,
        skipNudgeDp = 1.5f,
        mergeRecoilDp = 1f,
        liquidNeck = false,
        glints = false,
        hapticsQuiet = true,
    ),
}

data class IslandConfig(
    val enabled: Boolean = true,
    val offsetX: Int = 0,
    val offsetY: Int = 8,
    val pillWidth: Int = 148,
    val pillHeight: Int = 32,
    val autoX: Int = 0,
    val autoY: Int = 8,
    val autoWidth: Int = 148,
    val autoHeight: Int = 32,
    val cutoutSeeded: Boolean = false,
    val personality: PillPersonality = PillPersonality.OBSIDIAN,
    val showMusic: Boolean = true,
    val showLyrics: Boolean = true,
    val showCalls: Boolean = true,
    val showCharging: Boolean = true,
    val showTimers: Boolean = true,
    val showGemini: Boolean = true,
    val showNotifications: Boolean = true,
    val showDownloads: Boolean = true,
    val notifDismissSec: Int = 4,
    val mutedPackages: Set<String> = DEFAULT_MUTED_PACKAGES,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val nowBarTipDismissed: Boolean = false,
) {
    companion object {
        val DEFAULT_MUTED_PACKAGES = setOf(
            "com.samsung.android.app.smartcapture",
            "android",
            "com.android.systemui",
        )
    }
}

class IslandPrefs private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("uisland_prefs", Context.MODE_PRIVATE)

    companion object {
        @Volatile
        private var instance: IslandPrefs? = null

        fun getInstance(context: Context): IslandPrefs =
            instance ?: synchronized(this) {
                instance ?: IslandPrefs(context.applicationContext).also { instance = it }
            }
    }

    private val _config = MutableStateFlow(load())
    val config: StateFlow<IslandConfig> = _config.asStateFlow()

    private fun load(): IslandConfig = IslandConfig(
        enabled = prefs.getBoolean("enabled", true),
        offsetX = prefs.getInt("offsetX", 0),
        offsetY = prefs.getInt("offsetY", 8),
        pillWidth = prefs.getInt("pillWidth", 148),
        pillHeight = prefs.getInt("pillHeight", 32),
        autoX = prefs.getInt("autoX", 0),
        autoY = prefs.getInt("autoY", 8),
        autoWidth = prefs.getInt("autoWidth", 148),
        autoHeight = prefs.getInt("autoHeight", 32),
        cutoutSeeded = prefs.getBoolean("cutoutSeeded", false),
        personality = prefs.getString("personality", null)
            ?.let { name -> runCatching { PillPersonality.valueOf(name) }.getOrNull() }
            ?: PillPersonality.OBSIDIAN,
        showMusic = prefs.getBoolean("showMusic", true),
        showLyrics = prefs.getBoolean("showLyrics", true),
        showCalls = prefs.getBoolean("showCalls", true),
        showCharging = prefs.getBoolean("showCharging", true),
        showTimers = prefs.getBoolean("showTimers", true),
        showGemini = prefs.getBoolean("showGemini", true),
        showNotifications = prefs.getBoolean("showNotifications", true),
        showDownloads = prefs.getBoolean("showDownloads", true),
        notifDismissSec = prefs.getInt("notifDismissSec", 4).coerceIn(2, 8),
        mutedPackages = prefs.getStringSet("mutedPackages", IslandConfig.DEFAULT_MUTED_PACKAGES)?.toSet()
            ?: IslandConfig.DEFAULT_MUTED_PACKAGES,
        hapticsEnabled = prefs.getBoolean("hapticsEnabled", true),
        reducedMotion = prefs.getBoolean("reducedMotion", false),
        nowBarTipDismissed = prefs.getBoolean("nowBarTipDismissed", false),
    )

    fun update(transform: (IslandConfig) -> IslandConfig) {
        val next = transform(_config.value)
        _config.value = next
        prefs.edit()
            .putBoolean("enabled", next.enabled)
            .putInt("offsetX", next.offsetX)
            .putInt("offsetY", next.offsetY)
            .putInt("pillWidth", next.pillWidth)
            .putInt("pillHeight", next.pillHeight)
            .putInt("autoX", next.autoX)
            .putInt("autoY", next.autoY)
            .putInt("autoWidth", next.autoWidth)
            .putInt("autoHeight", next.autoHeight)
            .putBoolean("cutoutSeeded", next.cutoutSeeded)
            .putString("personality", next.personality.name)
            .putBoolean("showMusic", next.showMusic)
            .putBoolean("showLyrics", next.showLyrics)
            .putBoolean("showCalls", next.showCalls)
            .putBoolean("showCharging", next.showCharging)
            .putBoolean("showTimers", next.showTimers)
            .putBoolean("showGemini", next.showGemini)
            .putBoolean("showNotifications", next.showNotifications)
            .putBoolean("showDownloads", next.showDownloads)
            .putInt("notifDismissSec", next.notifDismissSec.coerceIn(2, 8))
            .putStringSet("mutedPackages", next.mutedPackages.toSet())
            .putBoolean("hapticsEnabled", next.hapticsEnabled)
            .putBoolean("reducedMotion", next.reducedMotion)
            .putBoolean("nowBarTipDismissed", next.nowBarTipDismissed)
            .apply()
    }

    fun mutePackage(pkg: String) {
        if (pkg.isBlank()) return
        update { it.copy(mutedPackages = it.mutedPackages + pkg) }
    }

    fun resetMutedPackages() {
        update { it.copy(mutedPackages = IslandConfig.DEFAULT_MUTED_PACKAGES) }
    }

    fun resetToAuto() {
        update {
            it.copy(
                offsetX = it.autoX,
                offsetY = it.autoY,
                pillWidth = it.autoWidth,
                pillHeight = it.autoHeight,
            )
        }
    }
}
