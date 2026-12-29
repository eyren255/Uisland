package com.uisland.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayGeometryTest {
    private val defaultConfig = IslandConfig(
        offsetX = 0,
        offsetY = 8,
        pillWidth = 136,
        pillHeight = 37,
        autoX = 0,
        autoY = 8,
        autoWidth = 136,
        autoHeight = 29,
        cutoutSeeded = true,
    )

    @Test
    fun `incoming call blooms from real punch hole height not banner height`() {
        val snap = OverlayGeometry.compute(
            kind = OverlayGeometry.ActivityKind.INCOMING_CALL,
            hasSecondary = false,
            screenWidthDp = 384,
            config = defaultConfig,
            expanded = false,
            replyMode = false,
            calibrating = false,
            wakePulse = false,
            keepWide = false,
            outroActive = false,
        )
        assertTrue(snap.isFullBanner)
        assertEquals(37, snap.circleDiameterDp)
        // Poured-down card floats at screen y=44dp (offsetY=8 + pourDown=36) with zero topSafePad bloat
        assertEquals(44, defaultConfig.offsetY + snap.pourDownOffsetYDp)
        assertEquals(72, snap.compactHeightDp)
        assertTrue(snap.useWideWindow)
        assertEquals(0f, snap.windowShiftXDp, 0.001f)
    }

    @Test
    fun `secondary bubble shifts window right by exact half bubble plus gap when tight`() {
        val snap = OverlayGeometry.compute(
            kind = OverlayGeometry.ActivityKind.MUSIC,
            hasSecondary = true,
            screenWidthDp = 384,
            config = defaultConfig,
            expanded = false,
            replyMode = false,
            calibrating = false,
            wakePulse = false,
            keepWide = false,
            outroActive = false,
        )
        assertTrue(snap.hasBubble)
        assertFalse(snap.useWideWindow)
        // bubbleSize = (37 - 9).coerceIn(26, 30) = 28, gap = 4 -> shift = 16.0f, compactW = 130
        assertEquals(28, snap.bubbleSizeDp)
        assertEquals(4, snap.bubbleGapDp)
        assertEquals(16f, snap.windowShiftXDp, 0.001f)
        assertEquals(130 + 28 + 4 + 16, snap.windowWidthDp)
    }

    @Test
    fun `collapsing wide window keeps shift zero until keepWide clears`() {
        val snap = OverlayGeometry.compute(
            kind = OverlayGeometry.ActivityKind.MUSIC,
            hasSecondary = true,
            screenWidthDp = 384,
            config = defaultConfig,
            expanded = false,
            replyMode = false,
            calibrating = false,
            wakePulse = false,
            keepWide = true,
            outroActive = false,
        )
        assertTrue(snap.useWideWindow)
        assertFalse(snap.hasBubble)
        assertEquals(0f, snap.windowShiftXDp, 0.001f)
    }

    @Test
    fun `download expanded height grows when action buttons exist`() {
        val plain = OverlayGeometry.compute(
            kind = OverlayGeometry.ActivityKind.DOWNLOAD,
            hasSecondary = false,
            hasDownloadActions = false,
            screenWidthDp = 384,
            config = defaultConfig,
            expanded = true,
            replyMode = false,
            calibrating = false,
            wakePulse = false,
            keepWide = true,
            outroActive = false,
        )
        val withActions = OverlayGeometry.compute(
            kind = OverlayGeometry.ActivityKind.DOWNLOAD,
            hasSecondary = false,
            hasDownloadActions = true,
            screenWidthDp = 384,
            config = defaultConfig,
            expanded = true,
            replyMode = false,
            calibrating = false,
            wakePulse = false,
            keepWide = true,
            outroActive = false,
        )
        assertEquals(8, withActions.expandedHeightDp - plain.expandedHeightDp)
    }

    @Test
    fun `music expanded height grows cleanly only when synced lyrics are present`() {
        val noLyrics = OverlayGeometry.compute(
            kind = OverlayGeometry.ActivityKind.MUSIC,
            hasSecondary = false,
            hasLyrics = false,
            screenWidthDp = 384,
            config = defaultConfig,
            expanded = true,
            replyMode = false,
            calibrating = false,
            wakePulse = false,
            keepWide = true,
            outroActive = false,
        )
        val withLyrics = OverlayGeometry.compute(
            kind = OverlayGeometry.ActivityKind.MUSIC,
            hasSecondary = false,
            hasLyrics = true,
            screenWidthDp = 384,
            config = defaultConfig,
            expanded = true,
            replyMode = false,
            calibrating = false,
            wakePulse = false,
            keepWide = true,
            outroActive = false,
        )
        assertEquals(148, noLyrics.expandedHeightDp)
        assertEquals(176, withLyrics.expandedHeightDp)
    }
}
