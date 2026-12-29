# Uisland

Dynamic Island overlay built for **Samsung One UI 7/8 (Android 13+ / API 33+)** using Kotlin, Jetpack Compose, `AccessibilityService` (`TYPE_ACCESSIBILITY_OVERLAY`), `NotificationListenerService`, and `MediaSessionManager`.

## Features
- **Liquid Pour-Down expanded geometry:** Expanded cards and full banners (`Incoming Call`, `OTP`) pour smoothly below One UI's status bar (`screen y = 44dp`) with a Bezier liquid droplet neck and `340ms` camera snap ring — keeping the clock, Now Bar, camera cutout, 5G, Wi-Fi, and battery unobstructed.
- **3 Pill Personalities:** `Obsidian` (default), `Liquid`, and `Precision` profiles controlling spring physics, hairline rim alpha, album-tint blend, liquid neck, glass glints, recoil magnitudes, and quiet haptics.
- **Activities:** Music (album-art glow, album-tinted compact waveform, live synced lyrics via LRCLIB, tactile scrubber, track-skip recoil), Calls (`CallStyle` Incoming + Active), 1-Tap OTP (staggered digits + sensitive clipboard copy), Notifications (inline `RemoteInput` reply, mute, Pop-Up View launch, swipe-up to discard), Download Progress (ring, bar shimmer, `Complete` checkmark), Timers (Samsung One UI 7/8 Clock `secondaryInfo` parsing, final-10s heartbeat, `0:00` micro-shake), Gemini Live, and Charging.
- **LTPO 1Hz-safe & One UI ready:** Zero idle animation loops, `LifecycleRegistry` stepped down to `CREATED` when `View.GONE`, `ACTION_SCREEN_ON`/`OFF` + `PowerManager.isInteractive` wake guard, lockscreen redaction, landscape auto-hide, and tight resting `WindowManager` bounds with `PRIVATE_FLAG_NO_MOVE_ANIMATION`.

## Build & Test
Requires **Android SDK 34** and **JDK 17+**.

```bash
gradle testDebugUnitTest assembleDebug
```

Unit tests cover pure Kotlin modules: `OverlayGeometry`, `NotificationClassifier`, and `LyricsEngine`.
