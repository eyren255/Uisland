package com.uisland.app

import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.Bitmap

sealed interface IslandActivity {
    val key: String
    val priority: Int

    data object Idle : IslandActivity {
        override val key: String = "idle"
        override val priority: Int = 0
    }

    data class Music(
        val title: String,
        val artist: String,
        val isPlaying: Boolean,
        val art: Bitmap? = null,
        val accentColor: Int? = null,
        val positionMs: Long = 0L,
        val durationMs: Long = 0L,
        val positionUpdateTimeMs: Long = 0L,
        val playbackSpeed: Float = 1f,
        val syncedLyrics: List<LyricLine> = emptyList(),
        val onPlayPause: (() -> Unit)? = null,
        val onNext: (() -> Unit)? = null,
        val onPrev: (() -> Unit)? = null,
        val onSeekTo: ((Long) -> Unit)? = null,
        val openIntent: PendingIntent? = null,
        val packageName: String? = null,
    ) : IslandActivity {
        override val key: String = "music"
        override val priority: Int = 20
    }

    data class Charging(
        val percent: Int,
    ) : IslandActivity {
        override val key: String = "charging"
        override val priority: Int = 40
    }

    data class Download(
        val title: String,
        val subtitle: String = "",
        val appName: String = "",
        val packageName: String = "",
        val appIcon: Bitmap? = null,
        val progress: Int = 0,
        val max: Int = 100,
        val indeterminate: Boolean = false,
        val isComplete: Boolean = false,
        val contentIntent: PendingIntent? = null,
        val actions: List<DownloadAction> = emptyList(),
        override val key: String = "download",
    ) : IslandActivity {
        override val priority: Int = 30
    }

    data class Notification(
        val appName: String,
        val title: String,
        val text: String,
        val packageName: String = "",
        val appIcon: Bitmap? = null,
        val contentIntent: PendingIntent? = null,
        val replyAction: ReplyAction? = null,
        override val key: String = "notif:$appName",
    ) : IslandActivity {
        override val priority: Int = 50
    }

    data class Timer(
        val label: String,
        val targetEpochMs: Long,
        val isCountDown: Boolean = true,
        val contentIntent: PendingIntent? = null,
        val actions: List<DownloadAction> = emptyList(),
        override val key: String = "timer",
    ) : IslandActivity {
        override val priority: Int = 60
    }

    data class Gemini(
        val status: String = "Gemini Live",
        val contentIntent: PendingIntent? = null,
        val endIntent: PendingIntent? = null,
    ) : IslandActivity {
        override val key: String = "gemini"
        override val priority: Int = 70
    }

    data class Otp(
        val code: String,
        val appName: String,
        val appIcon: Bitmap? = null,
        override val key: String = "otp:$code",
    ) : IslandActivity {
        override val priority: Int = 80
    }

    data class Call(
        val caller: String,
        val subtitle: String,
        val avatar: Bitmap? = null,
        val isOngoingCall: Boolean = false,
        val startEpochMs: Long = 0L,
        val answerIntent: PendingIntent? = null,
        val declineIntent: PendingIntent? = null,
        val contentIntent: PendingIntent? = null,
        override val key: String = "call",
    ) : IslandActivity {
        override val priority: Int = 100
    }
}

data class ReplyAction(
    val remoteInput: RemoteInput,
    val pendingIntent: PendingIntent,
    val label: String = "Reply",
)

data class DownloadAction(
    val label: String,
    val pendingIntent: PendingIntent,
)
