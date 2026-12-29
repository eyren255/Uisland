package com.uisland.app

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.AudioRecordingConfiguration
import android.media.MediaRecorder
import android.os.BatteryManager
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.uisland.app.ui.IslandOverlay
import com.uisland.app.ui.theme.UislandTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class IslandAccessibilityService :
    AccessibilityService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var dismissJob: Job? = null
    private var shrinkJob: Job? = null
    private var outroTimeoutJob: Job? = null
    private var geminiClearJob: Job? = null
    private val outroActive = MutableStateFlow(false)
    private val keepExpandedWindow = MutableStateFlow(false)
    private val windowShiftXDp = MutableStateFlow(0f)
    private val screenOn = MutableStateFlow(true)
    private val statusBarHidden = MutableStateFlow(false)
    private val landscapeFlow = MutableStateFlow(false)
    private lateinit var windowManager: WindowManager
    private lateinit var keyguardManager: KeyguardManager
    private lateinit var powerManager: PowerManager
    private lateinit var audioManager: AudioManager
    private lateinit var inputMethodManager: InputMethodManager
    private lateinit var prefs: IslandPrefs
    private var overlayView: ComposeView? = null
    private lateinit var layoutParams: WindowManager.LayoutParams
    private var assistantAudioActive = false
    private var voiceRecActive = false

    private fun isImeActive(): Boolean {
        val imeVisible = runCatching {
            windowManager.currentWindowMetrics.windowInsets.isVisible(WindowInsets.Type.ime())
        }.getOrDefault(false)
        val acceptingText = ::inputMethodManager.isInitialized && inputMethodManager.isAcceptingText
        return imeVisible || acceptingText
    }

    private fun updateGeminiFromAudio() {
        if (!::prefs.isInitialized || !prefs.config.value.enabled || !prefs.config.value.showGemini) return
        if (IslandStateHolder.activity.value is IslandActivity.Call) return
        // Suppress mic-only VOICE_RECOGNITION when keyboard voice typing is open (prevents false-positive Gemini pills)
        val effectiveVoice = voiceRecActive && !isImeActive()
        if (assistantAudioActive || effectiveVoice) {
            geminiClearJob?.cancel()
            IslandStateHolder.setActivity(
                IslandActivity.Gemini(
                    status = if (effectiveVoice) "Listening..." else "Gemini Live",
                ),
            )
        } else {
            geminiClearJob?.cancel()
            geminiClearJob = scope.launch {
                delay(2500L)
                IslandStateHolder.clearIf { it is IslandActivity.Gemini }
            }
        }
    }

    private val audioPlaybackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>) {
            assistantAudioActive = configs.any {
                it.audioAttributes.usage == AudioAttributes.USAGE_ASSISTANT
            }
            updateGeminiFromAudio()
        }
    }

    private val audioRecordingCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>) {
            voiceRecActive = configs.any {
                it.clientAudioSource == MediaRecorder.AudioSource.VOICE_RECOGNITION
            }
            updateGeminiFromAudio()
        }
    }

    private val chargingReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenOn.value = false
                    IslandStateHolder.setLocked(true)
                    IslandStateHolder.setExpanded(false)
                    IslandStateHolder.setReplyMode(false)
                    if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                    }
                    return
                }
                Intent.ACTION_SCREEN_ON -> {
                    // Must listen to ACTION_SCREEN_ON too — ACTION_USER_PRESENT never fires on lock screen / Smart Lock / no keyguard
                    screenOn.value = true
                    if (::keyguardManager.isInitialized) {
                        IslandStateHolder.setLocked(keyguardManager.isKeyguardLocked)
                    }
                    return
                }
                Intent.ACTION_USER_PRESENT -> {
                    screenOn.value = true
                    IslandStateHolder.setLocked(false)
                    return
                }
                Intent.ACTION_POWER_CONNECTED -> {
                    if (!prefs.config.value.showCharging || !prefs.config.value.enabled) return
                    val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
                    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                    val pct = (level * 100) / scale.coerceAtLeast(1)
                    IslandStateHolder.setActivity(IslandActivity.Charging(pct))
                    dismissJob?.cancel()
                    dismissJob = scope.launch {
                        delay(3500)
                        IslandStateHolder.removeByKey("charging")
                    }
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    dismissJob?.cancel()
                    IslandStateHolder.removeByKey("charging")
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (lifecycleRegistry.currentState == Lifecycle.State.INITIALIZED) {
            savedStateController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        prefs = IslandPrefs.getInstance(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        keyguardManager = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        powerManager = getSystemService(POWER_SERVICE) as PowerManager
        audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        inputMethodManager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        screenOn.value = powerManager.isInteractive
        IslandStateHolder.setLocked(keyguardManager.isKeyguardLocked)
        runCatching {
            NotificationListenerService.requestRebind(
                ComponentName(this, IslandNotificationListener::class.java),
            )
        }
        runCatching {
            audioManager.registerAudioPlaybackCallback(audioPlaybackCallback, null)
            audioManager.registerAudioRecordingCallback(audioRecordingCallback, null)
            assistantAudioActive = audioManager.activePlaybackConfigurations.any {
                it.audioAttributes.usage == AudioAttributes.USAGE_ASSISTANT
            }
            voiceRecActive = audioManager.activeRecordingConfigurations.any {
                it.clientAudioSource == MediaRecorder.AudioSource.VOICE_RECOGNITION
            }
            if (assistantAudioActive || voiceRecActive) updateGeminiFromAudio()
        }
        landscapeFlow.value = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        seedCutoutBounds(force = false)
        overlayView?.let { runCatching { windowManager.removeView(it) } }

        layoutParams = WindowManager.LayoutParams(
            dp(360),
            dp(190),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            windowAnimations = 0
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        disableMoveAnimation(layoutParams)

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@IslandAccessibilityService)
            setViewTreeViewModelStoreOwner(this@IslandAccessibilityService)
            setViewTreeSavedStateRegistryOwner(this@IslandAccessibilityService)
            // Note: small TYPE_ACCESSIBILITY_OVERLAY windows receive empty/hidden statusBar insets on One UI,
            // so don't gate visibility on onApplyWindowInsets (statusBarHidden stays false until fullscreen is detected reliably).
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE &&
                    (IslandStateHolder.expanded.value || IslandStateHolder.replyMode.value)
                ) {
                    IslandStateHolder.setExpanded(false)
                }
                false
            }
            setContent {
                val cfg by prefs.config.collectAsState()
                val activity by IslandStateHolder.activity.collectAsState()
                val secondary by IslandStateHolder.secondaryActivity.collectAsState()
                val expanded by IslandStateHolder.expanded.collectAsState()
                val replyMode by IslandStateHolder.replyMode.collectAsState()
                val locked by IslandStateHolder.isLocked.collectAsState()
                val calibrating by IslandStateHolder.calibrating.collectAsState()
                val wakePulse by IslandStateHolder.wakePulse.collectAsState()
                val animatingOut by outroActive.collectAsState()
                val immersive by statusBarHidden.collectAsState()
                val isLandscape by landscapeFlow.collectAsState()
                val winShiftX by windowShiftXDp.collectAsState()
                val shouldRender = cfg.enabled && !isLandscape && !immersive && (activity !is IslandActivity.Idle || calibrating || wakePulse || animatingOut)
                if (shouldRender) {
                    UislandTheme {
                        androidx.compose.foundation.layout.Box(
                            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                            contentAlignment = androidx.compose.ui.Alignment.TopCenter,
                        ) {
                            IslandOverlay(
                                activity = activity,
                                secondaryActivity = secondary,
                                expanded = expanded,
                                replyMode = replyMode,
                                isLocked = locked,
                                calibrating = calibrating,
                                wakePulse = wakePulse,
                                windowShiftXDp = winShiftX,
                                config = cfg,
                                onToggleExpand = {
                                    haptic(cfg, HapticFeedbackConstants.CLOCK_TICK)
                                    IslandStateHolder.toggleExpanded()
                                },
                                onCollapse = {
                                    haptic(cfg, HapticFeedbackConstants.CLOCK_TICK)
                                    IslandStateHolder.setExpanded(false)
                                },
                                onCycle = { forward ->
                                    haptic(cfg, HapticFeedbackConstants.CLOCK_TICK)
                                    IslandStateHolder.cycleActivity(forward)
                                },
                                onSwapSecondary = {
                                    haptic(cfg, HapticFeedbackConstants.CLOCK_TICK)
                                    IslandStateHolder.swapPrimarySecondary()
                                },
                                onOpenShade = {
                                    haptic(cfg, HapticFeedbackConstants.CLOCK_TICK)
                                    performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
                                },
                                onHaptic = { constant -> haptic(cfg, constant) },
                                onDismiss = {
                                    haptic(cfg, HapticFeedbackConstants.REJECT)
                                    IslandStateHolder.dismissCurrent()
                                },
                                onOutroFinished = {
                                    outroActive.value = false
                                },
                            )
                        }
                    }
                }
            }
        }

        overlayView = view
        runCatching { windowManager.addView(view, layoutParams) }

        var hadVisible = false
        var wasExpanded = false
        var lastW = -1
        var lastH = -1
        var lastX = Int.MIN_VALUE
        var lastY = Int.MIN_VALUE
        var lastFlags = -1
        var lastVis = -1
        scope.launch {
            combine(
                prefs.config,
                IslandStateHolder.activity,
                IslandStateHolder.secondaryActivity,
                IslandStateHolder.expanded,
                IslandStateHolder.replyMode,
                IslandStateHolder.calibrating,
                IslandStateHolder.wakePulse,
                outroActive,
                keepExpandedWindow,
                screenOn,
                statusBarHidden,
                landscapeFlow,
            ) { arr ->
                val cfg = arr[0] as IslandConfig
                val act = arr[1] as IslandActivity
                val sec = arr[2] as IslandActivity?
                val exp = arr[3] as Boolean
                val reply = arr[4] as Boolean
                val cal = arr[5] as Boolean
                val wake = arr[6] as Boolean
                val outro = arr[7] as Boolean
                val keepWide = arr[8] as Boolean
                val isScreenOn = arr[9] as Boolean || (::powerManager.isInitialized && powerManager.isInteractive)
                val isImmersive = arr[10] as Boolean
                val isLandscape = arr[11] as Boolean

                val activeNow = cfg.enabled && !isLandscape && !isImmersive && isScreenOn && (act !is IslandActivity.Idle || cal || wake)
                if (activeNow) {
                    hadVisible = true
                    outroTimeoutJob?.cancel()
                    if (outro) outroActive.value = false
                } else if (hadVisible && cfg.enabled && !isLandscape && !isImmersive && isScreenOn) {
                    hadVisible = false
                    outroActive.value = true
                    outroTimeoutJob?.cancel()
                    outroTimeoutJob = scope.launch {
                        delay(350L)
                        outroActive.value = false
                    }
                }

                // Wait until the collapse spring fully settles before shrinking the OS window (prevents SurfaceFlinger jitter)
                if (exp || reply) {
                    shrinkJob?.cancel()
                    if (!keepWide) keepExpandedWindow.value = true
                } else if (wasExpanded && keepWide) {
                    shrinkJob?.cancel()
                    shrinkJob = scope.launch {
                        delay(560L)
                        keepExpandedWindow.value = false
                    }
                }
                wasExpanded = exp || reply

                val screenWidthDp = (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt()
                val geo = OverlayGeometry.compute(
                    kind = OverlayGeometry.kindOf(act),
                    hasSecondary = sec != null,
                    hasDownloadActions = act is IslandActivity.Download && act.actions.isNotEmpty() && !act.isComplete,
                    hasLyrics = cfg.showLyrics && act is IslandActivity.Music && act.syncedLyrics.isNotEmpty(),
                    screenWidthDp = screenWidthDp,
                    config = cfg,
                    expanded = exp,
                    replyMode = reply,
                    calibrating = cal,
                    wakePulse = wake,
                    keepWide = keepWide,
                    outroActive = outroActive.value,
                )

                val windowVisible = activeNow || outroActive.value
                val targetW = dp(geo.windowWidthDp)
                val targetH = dp(geo.windowHeightDp)
                // Keep primary pill centered on camera cutout while secondary bubble extends rightward (clears One UI Now Bar)
                val targetX = dpF(cfg.offsetX + geo.windowShiftXDp)
                val targetY = dp(cfg.offsetY)
                val targetVis = if (windowVisible) View.VISIBLE else View.GONE

                if (windowShiftXDp.value != geo.windowShiftXDp) {
                    windowShiftXDp.value = geo.windowShiftXDp
                }

                var targetFlags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                // Scope FLAG_WATCH_OUTSIDE_TOUCH strictly to expanded/replying to avoid waking service on every tap
                if (exp || reply) targetFlags = targetFlags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                if (!reply) targetFlags = targetFlags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                if (!activeNow) targetFlags = targetFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE

                // Step LifecycleRegistry down to CREATED when View.GONE so Compose Recomposer idles for 1Hz LTPO
                if (windowVisible && lifecycleRegistry.currentState == Lifecycle.State.CREATED) {
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
                } else if (!windowVisible && lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                }

                overlayView?.let { v ->
                    if (targetVis != lastVis) {
                        v.visibility = targetVis
                        lastVis = targetVis
                    }
                    if (targetW != lastW || targetH != lastH || targetX != lastX || targetY != lastY || targetFlags != lastFlags) {
                        layoutParams.width = targetW
                        layoutParams.height = targetH
                        layoutParams.x = targetX
                        layoutParams.y = targetY
                        layoutParams.flags = targetFlags
                        lastW = targetW
                        lastH = targetH
                        lastX = targetX
                        lastY = targetY
                        lastFlags = targetFlags
                        disableMoveAnimation(layoutParams)
                        runCatching { windowManager.updateViewLayout(v, layoutParams) }
                    }
                }
            }.collect {}
        }

        ContextCompat.registerReceiver(
            this,
            chargingReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        seedCutoutBounds(force = false)
        // Drive visibility through landscapeFlow so lastVis & LifecycleRegistry never desync
        landscapeFlow.value = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (::powerManager.isInitialized && powerManager.isInteractive && !screenOn.value) {
            screenOn.value = true
        }
        if (::keyguardManager.isInitialized) {
            IslandStateHolder.setLocked(keyguardManager.isKeyguardLocked)
        }
    }

    override fun onInterrupt() = Unit

    private fun seedCutoutBounds(force: Boolean) {
        val cfg = prefs.config.value
        if (cfg.cutoutSeeded && !force) return
        val metrics = windowManager.currentWindowMetrics
        val cutout = metrics.windowInsets.displayCutout ?: return
        val rect = cutout.boundingRectTop
        if (rect.isEmpty) return

        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val screenCenterX = metrics.bounds.centerX()
        val autoX = ((rect.centerX() - screenCenterX) / density).toInt()
        val autoY = (rect.top / density).toInt().coerceAtLeast(4)
        val autoW = ((rect.width() / density).toInt() + 72).coerceIn(96, 220)
        val autoH = (rect.height() / density).toInt().coerceIn(28, 48)

        prefs.update {
            it.copy(
                autoX = autoX,
                autoY = autoY,
                autoWidth = autoW,
                autoHeight = autoH,
                offsetX = autoX,
                offsetY = autoY,
                pillWidth = autoW,
                pillHeight = autoH,
                cutoutSeeded = true,
            )
        }
    }

    private fun haptic(cfg: IslandConfig, constant: Int) {
        if (!cfg.hapticsEnabled) return
        if (cfg.personality.hapticsQuiet) {
            val top = IslandStateHolder.activity.value
            if (top !is IslandActivity.Call && top !is IslandActivity.Otp) return
        }
        overlayView?.performHapticFeedback(constant)
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(chargingReceiver) }
        if (::audioManager.isInitialized) {
            runCatching { audioManager.unregisterAudioPlaybackCallback(audioPlaybackCallback) }
            runCatching { audioManager.unregisterAudioRecordingCallback(audioRecordingCallback) }
        }
        overlayView?.let { runCatching { windowManager.removeView(it) } }
        overlayView = null
        dismissJob?.cancel()
        shrinkJob?.cancel()
        outroTimeoutJob?.cancel()
        geminiClearJob?.cancel()
        scope.cancel()
        store.clear()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    private fun disableMoveAnimation(params: WindowManager.LayoutParams) {
        // PRIVATE_FLAG_NO_MOVE_ANIMATION prevents WindowManager's 1-frame slide jump on resize
        runCatching {
            val field = WindowManager.LayoutParams::class.java.getField("privateFlags")
            field.setInt(params, field.getInt(params) or 0x00000040)
        }
    }

    private fun dp(value: Int): Int = dpF(value.toFloat())

    private fun dpF(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics,
    ).toInt()
}
