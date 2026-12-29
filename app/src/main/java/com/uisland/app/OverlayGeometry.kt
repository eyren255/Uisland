package com.uisland.app

/** Single source of truth for Liquid Pour-Down pill & OS window geometry shared by service and overlay. */
object OverlayGeometry {
    const val BUBBLE_GAP_DP = 4
    const val EXPANDED_CARD_MAX_WIDTH_DP = 384
    const val WIDE_WINDOW_MAX_WIDTH_DP = 396
    const val POUR_DOWN_SCREEN_Y_DP = 44
    const val STATUS_BAR_GAP_BUFFER_DP = 18

    enum class ActivityKind {
        IDLE,
        MUSIC,
        CHARGING,
        DOWNLOAD,
        NOTIFICATION,
        TIMER,
        GEMINI,
        OTP,
        INCOMING_CALL,
        ONGOING_CALL,
    }

    data class Snapshot(
        val compactWidthDp: Int,
        val compactHeightDp: Int,
        val expandedCardWidthDp: Int,
        val expandedHeightDp: Int,
        val pourDownOffsetYDp: Int,
        val cameraCenterInWindowDp: Float,
        val circleDiameterDp: Int,
        val bubbleSizeDp: Int,
        val bubbleGapDp: Int,
        val isFullBanner: Boolean,
        val useWideWindow: Boolean,
        val hasBubble: Boolean,
        val windowShiftXDp: Float,
        val windowWidthDp: Int,
        val windowHeightDp: Int,
    )

    fun kindOf(activity: IslandActivity): ActivityKind = when (activity) {
        is IslandActivity.Idle -> ActivityKind.IDLE
        is IslandActivity.Music -> ActivityKind.MUSIC
        is IslandActivity.Charging -> ActivityKind.CHARGING
        is IslandActivity.Download -> ActivityKind.DOWNLOAD
        is IslandActivity.Notification -> ActivityKind.NOTIFICATION
        is IslandActivity.Timer -> ActivityKind.TIMER
        is IslandActivity.Gemini -> ActivityKind.GEMINI
        is IslandActivity.Otp -> ActivityKind.OTP
        is IslandActivity.Call -> if (activity.isOngoingCall) ActivityKind.ONGOING_CALL else ActivityKind.INCOMING_CALL
    }

    fun compute(
        kind: ActivityKind,
        hasSecondary: Boolean,
        hasDownloadActions: Boolean = false,
        hasLyrics: Boolean = false,
        screenWidthDp: Int,
        config: IslandConfig,
        expanded: Boolean,
        replyMode: Boolean,
        calibrating: Boolean,
        wakePulse: Boolean,
        keepWide: Boolean,
        outroActive: Boolean,
    ): Snapshot {
        val wideWidthDp = (screenWidthDp - 12).coerceAtMost(WIDE_WINDOW_MAX_WIDTH_DP)
        val expandedCardWidthDp = (screenWidthDp - 16).coerceAtMost(EXPANDED_CARD_MAX_WIDTH_DP)
        // Pour down below One UI's ~38dp status bar so clock, camera lens, 5G, Wi-Fi & battery stay unobstructed
        val pourDownOffsetYDp = (POUR_DOWN_SCREEN_Y_DP - config.offsetY).coerceAtLeast(28)
        val cameraCenterInWindowDp = ((config.autoY + config.autoHeight / 2f) - config.offsetY).coerceAtLeast(8f)
        val isFullBanner = kind == ActivityKind.INCOMING_CALL || kind == ActivityKind.OTP
        val bubbleSizeDp = (config.pillHeight - 9).coerceIn(26, 30)

        val compactWidthDp = when {
            calibrating -> config.pillWidth
            wakePulse && kind == ActivityKind.IDLE -> config.pillWidth + 14
            isFullBanner -> expandedCardWidthDp
            kind == ActivityKind.ONGOING_CALL -> 138
            kind == ActivityKind.NOTIFICATION -> 116
            hasSecondary && !expanded && !calibrating -> when (kind) {
                ActivityKind.TIMER, ActivityKind.GEMINI -> 128
                ActivityKind.CHARGING, ActivityKind.DOWNLOAD -> 126
                else -> config.pillWidth.coerceAtMost(130)
            }
            kind == ActivityKind.TIMER -> (config.pillWidth + 14).coerceAtLeast(146)
            kind == ActivityKind.GEMINI -> (config.pillWidth + 8).coerceAtLeast(140)
            kind == ActivityKind.CHARGING || kind == ActivityKind.DOWNLOAD -> (config.pillWidth + 10).coerceAtLeast(142)
            else -> config.pillWidth
        }

        val compactHeightDp = when {
            calibrating -> config.pillHeight
            isFullBanner -> 72
            else -> config.pillHeight
        }

        // No wasted topSafePad inside poured-down cards — they float cleanly below the camera cutout
        val expandedHeightDp = when (kind) {
            ActivityKind.MUSIC -> if (hasLyrics) 176 else 148
            ActivityKind.NOTIFICATION -> if (replyMode) 136 else 118
            ActivityKind.INCOMING_CALL -> 72
            ActivityKind.ONGOING_CALL -> 72
            ActivityKind.TIMER -> 72
            ActivityKind.GEMINI -> 84
            ActivityKind.OTP -> 74
            ActivityKind.CHARGING -> 52
            ActivityKind.DOWNLOAD -> if (hasDownloadActions) 84 else 76
            ActivityKind.IDLE -> compactHeightDp
        }

        val useWideWindow = expanded || replyMode || keepWide || outroActive || wakePulse || isFullBanner
        val hasBubble = hasSecondary && !calibrating && !useWideWindow && !isFullBanner
        val bubbleSpace = if (hasBubble) bubbleSizeDp + BUBBLE_GAP_DP else 0
        val shiftXDp = if (hasBubble) bubbleSpace / 2f else 0f
        val tightW = compactWidthDp + bubbleSpace + 16
        val tightH = config.pillHeight + 12
        val tallestCardDp = maxOf(expandedHeightDp, compactHeightDp, 148)
        val wideH = pourDownOffsetYDp + tallestCardDp + STATUS_BAR_GAP_BUFFER_DP

        return Snapshot(
            compactWidthDp = compactWidthDp,
            compactHeightDp = compactHeightDp,
            expandedCardWidthDp = expandedCardWidthDp,
            expandedHeightDp = expandedHeightDp,
            pourDownOffsetYDp = pourDownOffsetYDp,
            cameraCenterInWindowDp = cameraCenterInWindowDp,
            circleDiameterDp = config.pillHeight,
            bubbleSizeDp = bubbleSizeDp,
            bubbleGapDp = BUBBLE_GAP_DP,
            isFullBanner = isFullBanner,
            useWideWindow = useWideWindow,
            hasBubble = hasBubble,
            windowShiftXDp = shiftXDp,
            windowWidthDp = if (useWideWindow) wideWidthDp else tightW,
            windowHeightDp = if (useWideWindow) wideH else tightH,
        )
    }
}
