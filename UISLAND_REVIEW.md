# Uisland — Full Architecture & Code Review Brief (for Gemini Neon)

**Uisland** is a native **Dynamic Island overlay app for Samsung One UI (Android 13+ / API 33+, tested on `SM_S731B`)**, built with **Kotlin + Jetpack Compose + Material 3**, zero root, and a pure `#000000` OLED / Liquid Glass aesthetic.

---

## 1. Tech Stack & Project Structure

- **Gradle / SDK**: Gradle 8.9, AGP 8.6.1, Kotlin 2.0.21, Compose Compiler plugin, `minSdk = 33`, `compileSdk = 34`, `targetSdk = 34`.
- **Dependencies**: Compose BOM `2024.09.03`, `material3`, `material-icons-extended`, `core-ktx`, `activity-compose`, `lifecycle-runtime-ktx/compose`, `lifecycle-viewmodel-compose`, `savedstate-ktx`, `androidx.palette:palette-ktx:1.0.0`.
- **Permissions**: `POST_NOTIFICATIONS`, `VIBRATE`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, plus user-enabled `AccessibilityService` (`TYPE_ACCESSIBILITY_OVERLAY`) and `NotificationListenerService`.

```text
d:\Uisland\app\src\main\
├── AndroidManifest.xml
├── res/
│   ├── drawable/
│   │   ├── ic_launcher_background.xml   # #0B0B0D solid
│   │   ├── ic_launcher_foreground.xml   # Exact white U-Cradle + dot from logo/final/uisland-icon-dark.svg
│   │   └── ic_launcher_monochrome.xml   # One UI themed monochrome icon
│   ├── mipmap-anydpi-v26/ic_launcher{,_round}.xml
│   ├── values/{strings,themes}.xml
│   └── xml/accessibility_service_config.xml
└── java/com/uisland/app/
    ├── MainActivity.kt                  # Hosts CompanionApp + 220ms native Android 13+ splash exit glide
    ├── IslandPrefs.kt                   # Singleton SharedPreferences + StateFlow<IslandConfig>
    ├── IslandState.kt                   # Sealed IslandActivity models + ReplyAction
    ├── IslandStateHolder.kt             # Queue-backed primary/secondary StateFlows + swap/cycle/upsert
    ├── IslandAccessibilityService.kt    # TYPE_ACCESSIBILITY_OVERLAY host, touch passthrough, cutout seeding, Gemini AudioManager callbacks
    ├── IslandNotificationListener.kt    # MediaSessionManager, Samsung Clock, Gemini channel, Call, OTP, RemoteInput, Palette
    └── ui/
        ├── theme/Theme.kt               # Pure #000000 OLED color tokens
        ├── motion/UislandMotion.kt      # Springs, UislandHaptics, liquidGlass, hairlineRimBorder, AnimatedCheckmark, OdometerNumberText
        ├── IslandOverlay.kt             # droidtools-style fixed-layout single-shell morph + dual-activity bubble
        └── CompanionApp.kt              # 3-tab OLED app (Home, Customize, Settings) + sliding glass dock
```

---

## 2. Core Architecture Decisions

### A. Overlay Window Lifecycle & Zero-Jitter Touch Passthrough (`IslandAccessibilityService.kt`)
- **Fixed canvas during motion, tight bounds at rest:**
  - While **expanded / animating / replying / outro**: `WindowManager.LayoutParams` is `360.dp × 190.dp` so the pill never triggers OS resize mid-morph.
  - While **resting compact** (after a `560ms` post-collapse settle delay): shrinks tightly to `(pillWidth + optionalBubble + 16.dp) × (pillHeight + 12.dp)` so every pixel outside the pill passes touches straight through to underlying apps.
  - **1-frame jump fix (`f_014.png`)**: Sets `windowAnimations = 0` and uses `PRIVATE_FLAG_NO_MOVE_ANIMATION` (`privateFlags |= 0x00000040`, via reflection in `runCatching`) — learned from `Velocity081/droidtools` — eliminating WindowManager's built-in resize slide animation.
  - **Diff guard**: Caches `lastW/H/X/Y/Flags/Vis` so `windowManager.updateViewLayout(...)` only runs when values actually change.
- **Zero-idle LTPO battery drain:** When `activity is Idle` (and `!calibrating && !wakePulse && !outroActive`), the overlay sets `FLAG_NOT_TOUCHABLE` and `View.GONE` so Galaxy LTPO panels can drop to 1–10Hz.
- **Tap outside to collapse:** Uses `FLAG_NOT_TOUCH_MODAL | FLAG_WATCH_OUTSIDE_TOUCH` + `OnTouchListener` on `MotionEvent.ACTION_OUTSIDE`.
- **Auto-seeded cutout bounds:** Reads `windowManager.currentWindowMetrics.windowInsets.displayCutout?.boundingRectTop` on first connect; defaults tuned for `SM_S731B` (`offsetY = 8`, `pillWidth = 148`, `pillHeight = 32`).
- **One UI safeguards:** Hides in landscape; checks `KeyguardManager.isKeyguardLocked` to redact notification text & block OTP copy / inline reply; implements `LifecycleOwner`, `ViewModelStoreOwner`, and `SavedStateRegistryOwner` cleanly with reconnect guards.

### B. `droidtools`-Style Single-Shell Animation (`IslandOverlay.kt`)
- **No `AnimatedContent` swap** (which previously caused album art to fly sideways).
- Single `TopCenter`-anchored clipped shell drives `animatedWidth`, `animatedHeight`, `animatedRadius`, and one normalized `expandProgress` (`0f → 1f`):
  - **Expand spring**: `dampingRatio = 0.82f, stiffness = 480f`
  - **Collapse spring**: `dampingRatio = 0.92f, stiffness = 580f`
  - **Split bubble spring**: `dampingRatio = 0.75f, stiffness = 420f`
  - **Micro tap spring**: `dampingRatio = 0.78f, stiffness = 700f`
- **Zero blur on morph** (removed dynamic transition blur per user feedback).
- **Fixed-layout inner layers**:
  - Compact content stays at `requiredWidth(compactWidth)` and fades out by ~33% open (`1f - expandProgress * 3f`).
  - Expanded content stays at `requiredWidth(340.dp)` and unfolds smoothly from `TransformOrigin(0.5f, 0f)` (`alpha = (expandProgress - 0.25f) / 0.75f`, `scale = 0.94f → 1f`).
- **Smooth cutout intro/outro**: Hidden target is a punch-hole circle (`compactHeight × compactHeight`) with smoothstep alpha; `IslandAccessibilityService` holds `outroActive = true` until the shell retracts before calling `View.GONE`.
- **Subtle OLED separation rim**: `0.75.dp` top-to-bottom vertical gradient border (`White @ 0.13f–0.22f → 0.02f`) on all active pills and the secondary bubble so they never vanish on `#000000` apps (Gemini uses a Google-aurora horizontal gradient `#4285F4 → #9B72CB → #D96570`).
- **Directional gestures:** Swipe up (collapse/dismiss current), swipe left/right (cycle/stow), drag down (notification shade via `GLOBAL_ACTION_NOTIFICATIONS`), long-press (scale `1.06f` + expand), tap secondary bubble (swap primary ↔ secondary).

### C. Activity State & Priority Queue (`IslandStateHolder.kt`)
- Queue holds multiple concurrent activities (`activity` = `queue[0]`, `secondaryActivity` = `queue[1]`).
- **`setActivity`**: promotes new/urgent events (`Call`, `Otp`, `Gemini`, `Timer`, `Notification`, `Charging`) to index `0`.
- **`upsertActivity`**: updates `Music` **in-place** without stealing focus from other active or user-swapped activities.
- **`dismissCurrent`**: removes only `queue[0]` (e.g., declining a call returns cleanly to Music instead of wiping the queue).
- **`updateMusicAccent`**: updates album-art color even when Music is tucked into the secondary bubble.
- **`swapPrimarySecondary`**: swaps `queue[0]` ↔ `queue[1]` when tapping the detached circular secondary bubble.

### D. Implemented Activities
1. **Music Player**: Compact shows circular album art + album-art-tinted 5-bar `Canvas` waveform (only in compact pill mode; paused/flat when not playing; HSL lightness lifted `>= 0.62f` for OLED visibility; `Palette` tracks `art.generationId` so late-arriving bitmaps always re-tint). Expanded shows edge-to-edge blurred album-art backdrop (`alpha = 0.24f`), tap art/title to open music app fullscreen, custom `4.dp` tap-and-drag-to-scrub seek bar with `m:ss / -m:ss` timestamps, prev/play-pause/next. Filters out `EXTRA_MEDIA_SESSION`, `CATEGORY_TRANSPORT`, and `activeController?.packageName` from generic notifications.
2. **Gemini Live & Listening**: Dual detection —
   - Real-time `AudioManager.registerAudioPlaybackCallback` (`USAGE_ASSISTANT`) + `AudioManager.registerAudioRecordingCallback` (`VOICE_RECOGNITION`) in `IslandAccessibilityService` (no `RECORD_AUDIO` permission required; discovered via `adb shell dumpsys audio` because Gemini Live's floating bar posts no notification).
   - Backup notification listener matching `com.google.android.apps.bard` and `com.google.android.googlequicksearchbox` channel **`convmode_notification_channel_id`**.
   - Holds `2.5s` between sentences to avoid flicker; never overrides an active `Call`.
3. **Samsung / Google Clock Timers & Stopwatches**: Intercepts ongoing notifications from `clock`/`deskclock` packages matching `EXTRA_SHOW_CHRONOMETER` or Samsung One UI channels **`notification_channel_timer`** / **`notification_channel_stopwatch`**. Live `m:ss` ticker runs only while visible.
4. **Incoming Call**: Answer/Decline quick buttons, `60.dp` height, safe `lineHeight` spacing.
5. **Charging**: `%` with `OdometerNumberText` vertical digit slide (`3.5s` auto-dismiss).
6. **1-Tap OTP / 2FA**: Keyword-anchored 4–8 digit regex; unlocked-only `Copy <CODE>` chip copying with `ClipDescription.EXTRA_IS_SENSITIVE = true`.
7. **Notifications**: Real `64×64` launcher app icon, inline `RemoteInput` reply (temporarily clears `FLAG_NOT_FOCUSABLE` for Samsung Keyboard), tap app icon to launch in **Samsung One UI Pop-Up View** (`ActivityOptions.setLaunchBounds` with fallback).

### E. Companion App (`CompanionApp.kt`)
- **Pure `#000000` OLED + `Modifier.liquidGlass(...)`** (`0.75.dp` top-to-bottom specular rim + translucent dark tint).
- **Floating sliding glass bottom dock** (`Home`, `Customize`, `Settings`) with `ExpandSpring` sliding indicator, icon scale bounce, and haptic tick.
- **Home**: Master toggle (triggers `WakePulse` + `CONFIRM` haptic), dismissible One UI Now Bar tip card, compacting `animateContentSize` permission cards with `AnimatedCheckmark` (Accessibility, Notification Listener, Unrestricted Battery, Restricted Settings helper), and `Music / Timer / Gemini / Idle` preview buttons.
- **Customize**: Live **Calibration Ghost Mode** (`1.dp` cyan outline while dragging X/Y/Width/Height sliders, auto-fades `600ms` after release), **Reset to Auto**, and 6 **Activity toggles** that immediately retract active pills when flipped OFF.
- **Settings**: OLED Black indicator, Haptics toggle (2-tap preview), Reduced Motion toggle (also reads `Settings.Global.ANIMATOR_DURATION_SCALE`).

---

## 3. Known Shortcuts, Risks & Open Gaps

1. **Private API reflection**: `disableMoveAnimation` sets `WindowManager.LayoutParams.privateFlags |= 0x00000040` via reflection (guarded in `runCatching`). Safe on One UI 6/7/8, may be restricted on future Android releases.
2. **Gemini detection false-positives**: `VOICE_RECOGNITION` could theoretically match another voice assistant or dictation app (e.g., voice typing) since `clientPackageName` isn't exposed without privileged permissions.
3. **Timer end-time parsing**: Samsung Clock may store its countdown base differently across versions when `EXTRA_SHOW_CHRONOMETER` is false; verify live countdown accuracy on-device.
4. **No unit tests yet**: OTP regex, `IslandStateHolder` queue priority/swap/upsert/dismiss, and `albumThemeColor` HSL clamping have no automated tests.
5. **No per-app notification blacklist / auto-dismiss slider** yet.
6. **No system pills yet** for charging wattage (`W`), ringer mode (`Ring / Vibrate / Silent`), or portrait immersive fullscreen auto-hide (e.g., YouTube/games).
7. **Inline reply & non-English Call action labels**: Call action matching (`"answer"`, `"decline"`, `"hang"`) is English-only; `PendingIntent.send()` lacks explicit Android 14 `MODE_BACKGROUND_ACTIVITY_START_ALLOWED` `ActivityOptions` on some paths.
8. **Notification `appIcon` bitmap allocation**: `toBitmap(64, 64)` runs on every notification post without a small LRU cache per package name.
9. **Static `screen_*.png` debug screenshots** exist inside `reference/` (safe to clean up before publishing).

---

## 4. Suggested Prompt to Paste into Gemini Neon

```text
Review the attached UISLAND_REVIEW.md architecture brief for **Uisland** (native Kotlin + Jetpack Compose Dynamic Island for Samsung One UI, Android 13+).

Please give me a prioritized, practical review covering:
1. **Bugs / Race conditions / Edge cases** you spot in our WindowManager lifecycle (fixed 360x190 vs tight rest bounds, PRIVATE_FLAG_NO_MOVE_ANIMATION, FLAG_WATCH_OUTSIDE_TOUCH), IslandStateHolder queue/upsert logic, AudioManager Gemini detection, and NotificationListenerService.
2. **Battery & 120Hz LTPO risks** — anything that could prevent Galaxy displays from dropping to 1Hz when idle or cause unnecessary recompositions/IPC.
3. **Samsung One UI 7/8 specifics** (Now Bar coexistence, Clock timer countdown extras, Sleeping apps, Android 14/15 BAL & restricted settings).
4. **Top 3 highest-impact polish features or refactors** to ship next for daily-driver quality (keep changes small and idiomatic — no over-engineering).

Be concise, direct, and prioritize real impact over theory.
```
