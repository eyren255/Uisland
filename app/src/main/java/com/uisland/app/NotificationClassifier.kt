package com.uisland.app

/** Pure Kotlin notification classification rules — testable directly on JVM without Android framework. */
object NotificationClassifier {
    val OTP_REGEX = Regex(
        pattern = "(?i)(?:code|otp|verification|verify|passcode|pin|login|2fa|security)[^0-9]{0,24}\\b(\\d{4,8})\\b",
    )

    val TRANSFER_KEYWORDS = listOf(
        "download", "upload", "install", "transfer", "updating", "saving", "copying", "exporting", "syncing",
    )

    fun extractOtp(title: String, text: String): String? =
        OTP_REGEX.find("$title $text")?.groupValues?.getOrNull(1)

    /** Parses Samsung One UI 7/8 OngoingActivity secondaryInfo like "59 m / 7:23 pm" or "1 h 5 m". */
    fun parseRemainingToEndMs(secondaryInfo: String, baseEpochMs: Long): Long {
        val leftPart = secondaryInfo.substringBefore('/').trim()
        val h = Regex("(\\d+)\\s*h", RegexOption.IGNORE_CASE).find(leftPart)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val m = Regex("(\\d+)\\s*m", RegexOption.IGNORE_CASE).find(leftPart)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val s = Regex("(\\d+)\\s*s", RegexOption.IGNORE_CASE).find(leftPart)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val deltaMs = (h * 3600L + m * 60L + s) * 1000L
        return if (deltaMs > 0L) baseEpochMs + deltaMs else 0L
    }

    fun isGeminiNotification(packageName: String, channelId: String, title: String, text: String): Boolean =
        packageName == "com.google.android.apps.bard" ||
            (packageName == "com.google.android.googlequicksearchbox" &&
                (channelId == "convmode_notification_channel_id" ||
                    channelId.contains("convmode", ignoreCase = true) ||
                    channelId.contains("gemini", ignoreCase = true) ||
                    title.contains("gemini", ignoreCase = true) ||
                    text.contains("gemini", ignoreCase = true)))

    fun isClockNotification(packageName: String, channelId: String, showChronometer: Boolean): Boolean {
        val isClockApp = packageName.contains("clock", ignoreCase = true) ||
            packageName.contains("deskclock", ignoreCase = true)
        val isTimerChannel = channelId == "notification_channel_timer" ||
            channelId == "notification_channel_stopwatch" ||
            channelId.contains("timer", ignoreCase = true) ||
            channelId.contains("stopwatch", ignoreCase = true)
        return isClockApp && (showChronometer || isTimerChannel)
    }

    fun isTransferProgress(
        progress: Int,
        progressMax: Int,
        indeterminate: Boolean,
        channelId: String,
        title: String,
        text: String,
    ): Boolean {
        val hasProgress = progressMax > 0 && progress in 0..progressMax
        if (hasProgress) return true
        if (!indeterminate) return false
        return TRANSFER_KEYWORDS.any {
            title.contains(it, ignoreCase = true) ||
                text.contains(it, ignoreCase = true) ||
                channelId.contains(it, ignoreCase = true)
        }
    }

    fun shouldMarkRemovedDownloadComplete(progress: Int, progressMax: Int, indeterminate: Boolean): Boolean =
        !indeterminate && progressMax > 0 && progress >= (progressMax * 0.85f).toInt()
}
