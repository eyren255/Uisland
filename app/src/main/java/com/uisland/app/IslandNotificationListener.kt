package com.uisland.app

import android.app.KeyguardManager
import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class IslandNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var prefs: IslandPrefs
    private lateinit var keyguardManager: KeyguardManager
    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private var lastTrackKey: String? = null
    private var lastArtGenId: Int = -1
    private var cachedAccentColor: Int? = null
    private var lastLyricsTrackKey: String? = null
    private var cachedLyrics: List<LyricLine> = emptyList()
    private var lyricsJob: Job? = null
    private var lastOtpCode: String? = null
    private var lastOtpTimeMs: Long = 0L
    private val activeDownloads = mutableMapOf<String, IslandActivity.Download>()
    private val downloadFinishJobs = mutableMapOf<String, Job>()

    private val iconCache = LruCache<String, Bitmap>(28)

    private val mediaCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = pushMusic()
        override fun onMetadataChanged(metadata: MediaMetadata?) = pushMusic()
        override fun onSessionDestroyed() {
            activeController = null
            IslandStateHolder.clearIf { it is IslandActivity.Music }
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindController(pickBestController(controllers))
    }

    private fun pickBestController(controllers: List<MediaController>?): MediaController? =
        controllers?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: controllers?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_BUFFERING }
            ?: controllers?.firstOrNull()

    override fun onListenerConnected() {
        super.onListenerConnected()
        prefs = IslandPrefs.getInstance(this)
        keyguardManager = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        mediaSessionManager = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
        val component = ComponentName(this, IslandNotificationListener::class.java)
        runCatching {
            mediaSessionManager?.addOnActiveSessionsChangedListener(sessionsListener, component)
            bindController(pickBestController(mediaSessionManager?.getActiveSessions(component)))
        }
        runCatching {
            activeNotifications?.forEach { onNotificationPosted(it) }
        }
    }

    private fun bindController(controller: MediaController?) {
        runCatching { activeController?.unregisterCallback(mediaCallback) }
        activeController = controller
        runCatching { controller?.registerCallback(mediaCallback) }
        pushMusic()
    }

    private fun pushMusic() {
        if (!::prefs.isInitialized || !prefs.config.value.enabled || !prefs.config.value.showMusic) return
        val controller = activeController ?: run {
            IslandStateHolder.clearIf { it is IslandActivity.Music }
            return
        }
        val state = controller.playbackState?.state
        if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_PAUSED || state == PlaybackState.STATE_BUFFERING) {
            val meta = controller.metadata
            val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: return
            val artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
            val art = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
            val playing = state == PlaybackState.STATE_PLAYING
            val playbackState = controller.playbackState
            val posMs = playbackState?.position?.coerceAtLeast(0L) ?: 0L
            val posUpdateMs = playbackState?.lastPositionUpdateTime ?: 0L
            val speed = (playbackState?.playbackSpeed ?: 1f).let { if (it > 0f) it else 1f }
            val durMs = meta.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
            val trackKey = "$title|$artist"
            val artGenId = if (art != null && !art.isRecycled) art.generationId else -1

            if (trackKey != lastTrackKey || (art != null && !art.isRecycled && (cachedAccentColor == null || artGenId != lastArtGenId))) {
                lastTrackKey = trackKey
                if (art != null && !art.isRecycled) {
                    lastArtGenId = artGenId
                    extractAccentAsync(trackKey, artGenId, art, title)
                } else {
                    lastArtGenId = -1
                    cachedAccentColor = null
                }
            }

            if (prefs.config.value.showLyrics && trackKey != lastLyricsTrackKey) {
                lastLyricsTrackKey = trackKey
                cachedLyrics = emptyList()
                fetchLyricsAsync(trackKey, title, artist, (durMs / 1000L).toInt())
            } else if (!prefs.config.value.showLyrics && cachedLyrics.isNotEmpty()) {
                lastLyricsTrackKey = null
                cachedLyrics = emptyList()
                lyricsJob?.cancel()
            }

            IslandStateHolder.upsertActivity(
                IslandActivity.Music(
                    title = title,
                    artist = artist,
                    isPlaying = playing,
                    art = art?.takeUnless { it.isRecycled },
                    accentColor = cachedAccentColor,
                    positionMs = posMs,
                    durationMs = durMs,
                    positionUpdateTimeMs = posUpdateMs,
                    playbackSpeed = speed,
                    syncedLyrics = if (prefs.config.value.showLyrics) cachedLyrics else emptyList(),
                    onPlayPause = {
                        runCatching {
                            if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
                                controller.transportControls.pause()
                            } else {
                                controller.transportControls.play()
                            }
                        }
                    },
                    onNext = { runCatching { controller.transportControls.skipToNext() } },
                    onPrev = { runCatching { controller.transportControls.skipToPrevious() } },
                    onSeekTo = { ms -> runCatching { controller.transportControls.seekTo(ms) } },
                    openIntent = runCatching { controller.sessionActivity }.getOrNull(),
                    packageName = controller.packageName,
                ),
            )
        } else {
            IslandStateHolder.clearIf { it is IslandActivity.Music }
        }
    }

    private fun extractAccentAsync(
        trackKey: String,
        artGenId: Int,
        art: Bitmap,
        title: String,
    ) {
        scope.launch {
            val color = withContext(Dispatchers.Default) {
                if (art.isRecycled) return@withContext null
                runCatching {
                    val palette = Palette.from(art).generate()
                    palette.getVibrantColor(
                        palette.getLightVibrantColor(
                            palette.getMutedColor(palette.getDominantColor(0)),
                        ),
                    )
                }.getOrNull()?.takeIf { it != 0 }
            }
            if (trackKey == lastTrackKey && artGenId == lastArtGenId && color != null) {
                cachedAccentColor = color
                IslandStateHolder.updateMusicAccent(title, color)
            }
        }
    }

    private fun fetchLyricsAsync(
        trackKey: String,
        title: String,
        artist: String,
        durationSec: Int,
    ) {
        lyricsJob?.cancel()
        lyricsJob = scope.launch {
            val lines = withContext(Dispatchers.IO) {
                runCatching { LyricsEngine.fetchSyncedLyrics(title, artist, durationSec) }.getOrDefault(emptyList())
            }
            if (trackKey == lastLyricsTrackKey && prefs.config.value.showLyrics) {
                cachedLyrics = lines
                IslandStateHolder.updateMusicLyrics(title, lines)
            }
        }
    }

    private fun cachedAppIcon(pkg: String): Bitmap? {
        iconCache.get(pkg)?.let { return it }
        return runCatching {
            packageManager.getApplicationIcon(pkg).toBitmap(64, 64).also { iconCache.put(pkg, it) }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun extractCallIntent(notif: Notification, extraKey: String, vararg keywords: String): PendingIntent? {
        val fromExtra = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notif.extras?.getParcelable(extraKey, PendingIntent::class.java)
        } else {
            notif.extras?.getParcelable(extraKey)
        }
        if (fromExtra != null) return fromExtra
        return notif.actions?.firstOrNull { act ->
            val l = act.title?.toString().orEmpty()
            keywords.any { l.contains(it, ignoreCase = true) }
        }?.actionIntent
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!::prefs.isInitialized || !prefs.config.value.enabled) return
        val pkg = sbn.packageName
        if (pkg == packageName) return
        val notif = sbn.notification ?: return
        // Skip Android group summary shells to prevent duplicate pops / double OTP chips
        if ((notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        val extras = notif.extras ?: return
        val ch = notif.channelId.orEmpty()
        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val rawText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

        // 1. Gemini Live channel backup detection (exact One UI channel: convmode_notification_channel_id)
        if (NotificationClassifier.isGeminiNotification(pkg, ch, rawTitle, rawText) && prefs.config.value.showGemini) {
            val endIntent = notif.actions?.firstOrNull { act ->
                val l = act.title?.toString().orEmpty()
                l.contains("end", ignoreCase = true) ||
                    l.contains("stop", ignoreCase = true) ||
                    l.contains("close", ignoreCase = true) ||
                    l.contains("exit", ignoreCase = true) ||
                    l.contains("hang", ignoreCase = true)
            }?.actionIntent
            val status = rawTitle.ifBlank { rawText }.ifBlank { "Gemini Live" }
            IslandStateHolder.setActivity(
                IslandActivity.Gemini(
                    status = status,
                    contentIntent = notif.contentIntent,
                    endIntent = endIntent,
                ),
            )
            return
        }

        // 2. Samsung Clock (One UI 7/8 OngoingActivity) & Google Clock timer / stopwatch
        val showChrono = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        if (NotificationClassifier.isClockNotification(pkg, ch, showChrono) && prefs.config.value.showTimers) {
            val isCountDown = if (ch.contains("stopwatch", ignoreCase = true)) {
                false
            } else {
                extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, true)
            }
            val now = System.currentTimeMillis()
            val postedWhen = notif.`when`.takeIf { it > 0L } ?: now
            val secondaryInfo = extras.getCharSequence("android.ongoingActivityNoti.secondaryInfo")?.toString().orEmpty()
            val targetMs = when {
                showChrono && isCountDown && postedWhen > now -> postedWhen
                showChrono && !isCountDown -> postedWhen
                isCountDown && secondaryInfo.isNotBlank() -> NotificationClassifier.parseRemainingToEndMs(secondaryInfo, postedWhen)
                !isCountDown -> postedWhen
                else -> return
            }
            val isPaused = notif.actions?.any { it.title?.toString()?.contains("resume", ignoreCase = true) == true } == true
            if (isPaused || (isCountDown && targetMs <= now)) return
            val label = rawTitle.takeIf { it.isNotBlank() } ?: if (isCountDown) "Timer" else "Stopwatch"
            val timerActions = notif.actions
                ?.filter { it.remoteInputs.isNullOrEmpty() && it.actionIntent != null && !it.title.isNullOrBlank() }
                ?.take(2)
                ?.map { DownloadAction(it.title.toString(), it.actionIntent) }
                .orEmpty()
            IslandStateHolder.setActivity(
                IslandActivity.Timer(
                    label = label,
                    targetEpochMs = targetMs,
                    isCountDown = isCountDown,
                    contentIntent = notif.contentIntent,
                    actions = timerActions,
                    key = sbn.key,
                ),
            )
            return
        }

        // 2b. Call detection BEFORE isOngoing check so both Incoming AND Active Calls show up!
        if (notif.category == Notification.CATEGORY_CALL && prefs.config.value.showCalls) {
            val answer = extractCallIntent(notif, "android.answerIntent", "answer", "accept")
            val decline = extractCallIntent(notif, "android.declineIntent", "decline", "reject")
                ?: extractCallIntent(notif, "android.hangUpIntent", "hang", "end")
            val isOngoingCall = answer == null && (sbn.isOngoing || showChrono)
            val avatar = runCatching {
                notif.getLargeIcon()?.loadDrawable(this)?.toBitmap(96, 96)
            }.getOrNull()
            val startMs = notif.`when`.takeIf { it > 0L } ?: System.currentTimeMillis()
            IslandStateHolder.setActivity(
                IslandActivity.Call(
                    caller = rawTitle.ifBlank { "Incoming Call" },
                    subtitle = rawText.ifBlank { if (isOngoingCall) "Active Call" else "Incoming Call" },
                    avatar = avatar,
                    isOngoingCall = isOngoingCall,
                    startEpochMs = startMs,
                    answerIntent = answer,
                    declineIntent = decline,
                    contentIntent = notif.contentIntent,
                    key = sbn.key,
                ),
            )
            return
        }

        // 2c. Download / transfer / install progress notifications (usually FLAG_ONGOING_EVENT)
        val isMediaNotif = extras.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
            notif.category == Notification.CATEGORY_TRANSPORT ||
            pkg == activeController?.packageName
        if (!isMediaNotif && pkg !in prefs.config.value.mutedPackages && prefs.config.value.showDownloads) {
            val progMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
            val progVal = extras.getInt(Notification.EXTRA_PROGRESS, 0).coerceAtLeast(0)
            val progIndet = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
            val hasProgress = progMax > 0 && progVal <= progMax
            if (NotificationClassifier.isTransferProgress(progVal, progMax, progIndet, ch, rawTitle, rawText)) {
                val appName = runCatching {
                    packageManager.getApplicationLabel(
                        packageManager.getApplicationInfo(pkg, 0),
                    ).toString()
                }.getOrDefault(pkg)
                val pct = if (hasProgress) ((progVal * 100L) / progMax.coerceAtLeast(1)).toInt().coerceIn(0, 100) else 0
                val isDone = hasProgress && progVal >= progMax
                val subtitle = when {
                    isDone -> "Complete"
                    progIndet -> rawText.ifBlank { appName }
                    rawText.isNotBlank() -> "$pct% · $rawText"
                    else -> "$pct% · $appName"
                }
                val actions = notif.actions
                    ?.filter { it.remoteInputs.isNullOrEmpty() && it.actionIntent != null && !it.title.isNullOrBlank() }
                    ?.take(2)
                    ?.map { DownloadAction(it.title.toString(), it.actionIntent) }
                    .orEmpty()
                val dl = IslandActivity.Download(
                    title = rawTitle.ifBlank { appName },
                    subtitle = subtitle,
                    appName = appName,
                    packageName = pkg,
                    appIcon = cachedAppIcon(pkg),
                    progress = if (hasProgress) progVal else 0,
                    max = if (hasProgress) progMax else 100,
                    indeterminate = progIndet && !hasProgress,
                    isComplete = isDone,
                    contentIntent = notif.contentIntent,
                    actions = actions,
                    key = sbn.key,
                )
                if (isDone) {
                    markDownloadComplete(sbn.key, dl)
                } else {
                    downloadFinishJobs.remove(sbn.key)?.cancel()
                    val alreadyTracked = activeDownloads.containsKey(sbn.key)
                    activeDownloads[sbn.key] = dl
                    // Update in-place so rapid progress ticks never steal focus back if user swapped to Music
                    if (alreadyTracked) {
                        IslandStateHolder.upsertActivity(dl)
                    } else {
                        IslandStateHolder.setActivity(dl)
                    }
                }
                return
            }
        }

        if (sbn.isOngoing) return
        if (isMediaNotif) {
            return
        }

        val locked = if (::keyguardManager.isInitialized) keyguardManager.isKeyguardLocked else false
        IslandStateHolder.setLocked(locked)

        if (!prefs.config.value.showNotifications || pkg in prefs.config.value.mutedPackages || (rawTitle.isBlank() && rawText.isBlank())) return
        val appName = runCatching {
            packageManager.getApplicationLabel(
                packageManager.getApplicationInfo(pkg, 0),
            ).toString()
        }.getOrDefault(pkg)

        // 4. 1-Tap OTP detection (unlocked only, deduplicated within 15s)
        if (!locked) {
            val otpMatch = NotificationClassifier.extractOtp(rawTitle, rawText)
            val now = System.currentTimeMillis()
            if (otpMatch != null && (otpMatch != lastOtpCode || now - lastOtpTimeMs > 15_000L)) {
                lastOtpCode = otpMatch
                lastOtpTimeMs = now
                val otpKey = "otp:$otpMatch"
                IslandStateHolder.setActivity(
                    IslandActivity.Otp(
                        code = otpMatch,
                        appName = appName,
                        appIcon = cachedAppIcon(pkg),
                        key = otpKey,
                    ),
                )
                scope.launch {
                    delay(12_000L)
                    IslandStateHolder.removeByKey(otpKey)
                }
                return
            }
        }

        val replyAction = notif.actions?.firstOrNull { !it.remoteInputs.isNullOrEmpty() }?.let { act ->
            val ri = act.remoteInputs?.firstOrNull()
            val pi = act.actionIntent
            if (ri != null && pi != null) {
                ReplyAction(remoteInput = ri, pendingIntent = pi, label = act.title?.toString() ?: "Reply")
            } else {
                null
            }
        }

        val notifKey = sbn.key
        IslandStateHolder.setActivity(
            IslandActivity.Notification(
                appName = appName,
                title = rawTitle,
                text = rawText,
                packageName = pkg,
                appIcon = cachedAppIcon(pkg),
                contentIntent = notif.contentIntent,
                replyAction = replyAction,
                key = notifKey,
            ),
        )
        // Auto-expand on arrival when unlocked so user reads full banner, then fold to cutout-safe pill before dismissing
        if (!locked) {
            IslandStateHolder.setExpanded(true)
        }
        val dismissMs = prefs.config.value.notifDismissSec.coerceIn(2, 8) * 1000L
        scope.launch {
            delay(dismissMs)
            if (!IslandStateHolder.replyMode.value && IslandStateHolder.activity.value.key == notifKey) {
                IslandStateHolder.setExpanded(false)
                delay(1800L)
                // Don't kill the notification if the user manually re-expanded it to read or act
                if (
                    !IslandStateHolder.replyMode.value &&
                    !IslandStateHolder.expanded.value &&
                    IslandStateHolder.activity.value.key == notifKey
                ) {
                    IslandStateHolder.removeByKey(notifKey)
                }
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (sbn.notification?.category == Notification.CATEGORY_CALL) {
            IslandStateHolder.removeByKey(sbn.key)
            IslandStateHolder.clearIf { it is IslandActivity.Call }
        } else if (pkg.contains("clock", ignoreCase = true) || pkg.contains("deskclock", ignoreCase = true)) {
            IslandStateHolder.removeByKey(sbn.key)
        } else if (pkg == "com.google.android.apps.bard" ||
            (pkg == "com.google.android.googlequicksearchbox" &&
                (sbn.notification?.channelId == "convmode_notification_channel_id" ||
                    sbn.notification?.channelId?.contains("gemini", ignoreCase = true) == true))
        ) {
            IslandStateHolder.clearIf { it is IslandActivity.Gemini }
        } else if (pkg == activeController?.packageName &&
            activeController?.playbackState?.state == PlaybackState.STATE_PAUSED &&
            (sbn.notification?.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true ||
                sbn.notification?.category == Notification.CATEGORY_TRANSPORT)
        ) {
            IslandStateHolder.clearIf { it is IslandActivity.Music }
        } else {
            val prevDl = activeDownloads.remove(sbn.key)
            if (prevDl != null) {
                if (!prevDl.isComplete && NotificationClassifier.shouldMarkRemovedDownloadComplete(prevDl.progress, prevDl.max, prevDl.indeterminate)) {
                    markDownloadComplete(sbn.key, prevDl)
                } else if (!prevDl.isComplete) {
                    downloadFinishJobs.remove(sbn.key)?.cancel()
                    IslandStateHolder.removeByKey(sbn.key)
                }
            }
        }
    }

    private fun markDownloadComplete(key: String, dl: IslandActivity.Download) {
        val done = dl.copy(
            progress = dl.max.coerceAtLeast(1),
            indeterminate = false,
            isComplete = true,
            subtitle = "Complete",
            actions = emptyList(),
        )
        activeDownloads[key] = done
        IslandStateHolder.upsertActivity(done)
        downloadFinishJobs.remove(key)?.cancel()
        downloadFinishJobs[key] = scope.launch {
            delay(2500L)
            activeDownloads.remove(key)
            downloadFinishJobs.remove(key)
            IslandStateHolder.removeByKey(key)
        }
    }

    override fun onListenerDisconnected() {
        runCatching { activeController?.unregisterCallback(mediaCallback) }
        activeController = null
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        activeDownloads.clear()
        downloadFinishJobs.clear()
        lyricsJob?.cancel()
        lyricsJob = null
        scope.coroutineContext.cancelChildren()
        super.onListenerDisconnected()
    }
}
