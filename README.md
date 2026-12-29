<div align="center">

<img src="docs/assets/hero-banner.png" alt="Uisland — Liquid Dynamic Island for Samsung One UI" width="100%" />

<br />

<p>
  <a href="https://github.com/eyren255/Uisland/releases/tag/v0.4.0"><img src="https://img.shields.io/badge/release-v0.4.0-0B121A?style=flat-square&labelColor=06080B&color=38BDF8" alt="Release v0.4.0" /></a>
  <img src="https://img.shields.io/badge/status-beta-0B121A?style=flat-square&labelColor=06080B&color=38BDF8" alt="Beta" />
  <img src="https://img.shields.io/badge/Android-13%2B%20(API%2033%2B)-0B121A?style=flat-square&labelColor=06080B&color=7DD3FC" alt="Android 13+ (API 33+)" />
  <img src="https://img.shields.io/badge/One%20UI-7%20%2F%208-0B121A?style=flat-square&labelColor=06080B&color=38BDF8" alt="Samsung One UI 7/8" />
  <img src="https://img.shields.io/badge/Kotlin-2.0.21-0B121A?style=flat-square&labelColor=06080B&color=7DD3FC" alt="Kotlin 2.0.21" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-BOM%202024.09-0B121A?style=flat-square&labelColor=06080B&color=38BDF8" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/120Hz-LTPO--Safe-0B121A?style=flat-square&labelColor=06080B&color=22C55E" alt="120Hz LTPO-Safe" />
</p>

<p>
  <a href="#showcase">Showcase</a> &nbsp;&middot;&nbsp;
  <a href="#personalities">Personalities</a> &nbsp;&middot;&nbsp;
  <a href="#activities--gestures">Activities &amp; Gestures</a> &nbsp;&middot;&nbsp;
  <a href="#install--one-ui-setup">One UI Setup</a> &nbsp;&middot;&nbsp;
  <a href="#architecture">Architecture</a> &nbsp;&middot;&nbsp;
  <a href="#build--test">Build</a>
</p>

<p>
  A native pure-<code>#000000</code> OLED Dynamic Island overlay engineered for <strong>Samsung One UI 7/8</strong>.<br />
  Built with Kotlin, Jetpack Compose, <code>AccessibilityService</code> (<code>TYPE_ACCESSIBILITY_OVERLAY</code>), <code>NotificationListenerService</code>, and <code>MediaSessionManager</code>.
</p>

</div>

---

## Showcase

### Liquid Pour-Down & Live Synced Lyrics

Expanded cards and full banners (`Incoming Call`, `OTP`) pour smoothly below One UI's status bar (`screen y = 44dp`) with a cubic Bezier liquid droplet neck and `340ms` camera snap ring — leaving the clock, Now Bar, punch-hole camera, 5G, Wi-Fi, and battery completely unobstructed.

<div align="center">
  <img src="docs/assets/live-lyrics-preview.jpg" alt="Uisland Liquid Pour-Down Music card with live synced lyrics" width="540" />
</div>

<br />

### All Pill States — Captured Live on Galaxy (`SM_S731B`, `1080×2340`)

<div align="center">
  <img src="docs/assets/pourdown-showcase.jpg" alt="Uisland v0.4.0 live states sheet on Samsung One UI" width="100%" />
</div>

---

## Personalities

Switch motion temperament, rim intensity, droplet physics, and haptic restraint live from **Customize → Pill Personality**:

| Profile | Expand Spring | Collapse Spring | Hairline Rim (Top → Bottom) | Album Tint | Liquid Neck & Glints | Haptics |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Obsidian** *(default)* | `damping 0.78` · `stiffness 420` | `damping 0.90` · `stiffness 540` | `0.16 → 0.04` | `0.20` | Enabled | Full |
| **Liquid** | `damping 0.62` · `stiffness 340` | `damping 0.82` · `stiffness 480` | `0.18 → 0.045` | `0.28` | Enabled *(stronger recoil)* | Full |
| **Precision** | `damping 0.94` · `stiffness 560` | `damping 0.96` · `stiffness 620` | `0.08 → 0.02` | `0.00` | Disabled | Quiet *(Calls & OTP only)* |

---

## Activities & Gestures

### Supported Live Activities

| Activity | Priority | Highlights |
| :--- | :---: | :--- |
| **Calls** | `100` | `CallStyle` Incoming banner (`Decline` / `Answer`) & Active Call timer card (`tnum` duration + `End Call`) |
| **1-Tap OTP** | `80` | Keyword-anchored 4–8 digit regex, staggered digit reveal, `Copy` marked `EXTRA_IS_SENSITIVE` on API 33+, redacted when locked |
| **Gemini Live** | `70` | Aurora-rimmed compact & expanded voice card with direct `End` action |
| **Timers** | `60` | Samsung One UI 7/8 Clock `secondaryInfo` parsing, tabular countdown digits, final-10s heartbeat, `0:00` micro-shake |
| **Notifications** | `50` | Inline `RemoteInput` reply, app mute, One UI floating Pop-Up View launch, lockscreen text redaction |
| **Charging** | `40` | Plug-in battery percentage pill with odometer transitions |
| **Downloads** | `30` | `18dp` `#29B6F6` compact ring, bar shimmer, notification-backed action chips, green `Complete` checkmark with auto-dismiss |
| **Music** | `20` | Real-time `elapsedRealtime()` scrubber, album-art backdrop glow & top-rim tint, compact 5-bar waveform, LRCLIB synced lyrics, track-skip recoil |

### Gesture Controls

| Gesture | Behavior |
| :--- | :--- |
| **Tap** | Toggle compact pill ↔ expanded card |
| **Long-press** | Expand active pill |
| **Swipe up** | Discard pill-only for compact pills and expanded `Notification` / `OTP` / `Charging` (keeps item in shade); collapse `Music` / `Call` / `Timer` / `Gemini` |
| **Swipe left / right** | Cycle between concurrent activities (e.g., Music + Timer or Download) |
| **Drag down** | Trigger One UI notification shade (`GLOBAL_ACTION_NOTIFICATIONS`) so the pill is never a dead zone |

### One UI & LTPO Safeguards

- **Zero idle frame waste:** Steps `LifecycleRegistry` down to `CREATED` and sets the overlay `View.GONE` when idle, paused, screen-off, immersive, or in landscape — letting Galaxy LTPO panels drop cleanly to 1Hz–10Hz.
- **Lockscreen privacy:** Checks `KeyguardManager.isKeyguardLocked` to redact sensitive text and block inline reply / OTP copy while locked.
- **No `WindowManager` jump glitches:** Tight resting bounds around the punch-hole cutout with `PRIVATE_FLAG_NO_MOVE_ANIMATION` and synchronized `windowShiftXDp` shifting.
- **Reliable screen-wake recovery:** Registers both `ACTION_SCREEN_ON` and `ACTION_SCREEN_OFF`, seeds `PowerManager.isInteractive`, and self-heals on accessibility events.
- **Auto cutout calibration:** Reads `WindowInsets.displayCutout.boundingRectTop` on first launch with live fine-tuning sliders and **Reset to Auto** in the companion app.
- **No microphone privacy dot:** Audio waveform uses pure `Canvas` motion — never requests `RECORD_AUDIO` or `Visualizer`.

---

## Install & One UI Setup

Download the latest APK from **[Releases → v0.4.0](https://github.com/eyren255/Uisland/releases/tag/v0.4.0)** and sideload on a Samsung device running **Android 13+ (One UI 5.1–8)**.

<details>
<summary><strong>Step-by-step Samsung One UI setup checklist</strong></summary>

1. **Allow Restricted Settings (Android 14+):** Open **App Info → Uisland → ⋮ (top right) → Allow restricted settings** so Accessibility can be toggled on for sideloaded APKs.
2. **Accessibility Overlay:** Enable **Uisland** under **Settings → Accessibility → Installed apps**.
3. **Notification Access:** Grant **Uisland** access under **Settings → Security and privacy → More security settings → Notification access** (required for media sessions, calls, timers, OTP, downloads, and replies).
4. **Unrestricted Battery:** Set **Uisland** to **Unrestricted** to prevent Samsung Device Care from putting the overlay service into Sleeping / Deep Sleeping apps.
5. **Now Bar Coexistence *(optional)*:** To avoid duplicate media pills in the status bar, toggle off media live notifications under **Settings → Lock screen and AOD → Now bar → Live notifications**.

</details>

> [!NOTE]
> Live synced lyrics query [LRCLIB](https://lrclib.net) over `INTERNET` (bounded 32-track in-memory cache). Turn **Live Lyrics** off anytime under **Customize**.

---

## Architecture

Pure Kotlin decision logic (`OverlayGeometry`, `NotificationClassifier`, `LyricsEngine`) is isolated from Android services and Compose UI so layout math, classification regexes, and LRC parsing are fast to test on the JVM.

```mermaid
flowchart LR
    NLS["IslandNotificationListener<br/>(NLS + MediaSessionManager)"] --> NC["NotificationClassifier"]
    NLS --> LE["LyricsEngine<br/>(LRCLIB + LRC parser)"]
    NC --> SH["IslandStateHolder<br/>(StateFlows)"]
    LE --> SH
    SH --> OG["OverlayGeometry<br/>(Cutout & Pour-Down math)"]
    SH --> AS["IslandAccessibilityService<br/>(WindowManager + Wake/LTPO)"]
    OG --> AS
    AS --> OV["IslandOverlay<br/>(Media / Call / OTP /<br/>Download / Noti / System)"]
```

<details>
<summary><strong>Source layout</strong></summary>

```text
app/src/main/java/com/uisland/app/
├── IslandAccessibilityService.kt   # TYPE_ACCESSIBILITY_OVERLAY lifecycle, wake & cutout bounds
├── IslandNotificationListener.kt   # Media, Calls, Timers, Downloads, OTP, Gemini, Reply capture
├── IslandState.kt                  # Sealed IslandActivity hierarchy & action models
├── IslandStateHolder.kt            # Centralized StateFlow bus
├── IslandPrefs.kt                  # SharedPreferences & PillPersonality profiles
├── OverlayGeometry.kt              # Pure Kotlin cutout/banner/pour-down geometry
├── NotificationClassifier.kt       # Pure Kotlin OTP, Timer, Download & Gemini detection
├── LyricsEngine.kt                 # Pure Kotlin LRC parser, title cleaner & LRCLIB client
├── MainActivity.kt                 # Splash & companion host
└── ui/
    ├── motion/UislandMotion.kt     # Springs, easing, hairline rim, glint, haptics & odometer
    ├── theme/Theme.kt              # Pure #000000 OLED palette
    ├── IslandOverlay.kt            # Shell morph, liquid neck, gestures & state transitions
    ├── IslandPlatformActions.kt    # RemoteInput reply, Pop-Up launch, sensitive clipboard
    ├── MediaCards.kt               # Music compact/expanded, live clock, waveform & lyrics
    ├── CallOtpCards.kt             # Incoming/Active call banners & 1-Tap OTP card
    ├── DownloadCards.kt            # Download ring, shimmer bar & complete state
    ├── NotiSystemCards.kt          # Notification, Timer, Gemini Live & Charging cards
    ├── CompanionApp.kt             # Floating OLED dock & navigation shell
    ├── HomeTab.kt                  # Master toggle, setup cards & live previews
    ├── CustomizeSettingsTabs.kt    # Personality chips, calibration sliders, toggles & settings
    └── CompanionPrimitives.kt      # Shared glass cards, switches & sheet helpers
```

</details>

---

## Build & Test

Requires **Android SDK 34**, **JDK 17+**, and **Gradle 8.9**.

```bash
gradle testDebugUnitTest assembleDebug
```

| Test Suite | Coverage |
| :--- | :--- |
| `OverlayGeometryTest` | Cutout alignment, split-bubble offsets, Liquid Pour-Down height & dynamic lyrics sizing |
| `NotificationClassifierTest` | OTP regex (false-positive guards), One UI timer parsing, downloads & Gemini detection |
| `LyricsEngineTest` | LRC timestamp parsing, binary-search active line lookup & track title cleanup |
