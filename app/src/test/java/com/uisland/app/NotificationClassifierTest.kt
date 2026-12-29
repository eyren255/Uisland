package com.uisland.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationClassifierTest {
    @Test
    fun `extractOtp matches keyword anchored codes and ignores prices or phone numbers`() {
        assertEquals("482910", NotificationClassifier.extractOtp("Bank", "Your verification code is 482910."))
        assertEquals("7319", NotificationClassifier.extractOtp("Login OTP", "Use 7319 to sign in"))
        assertNull(NotificationClassifier.extractOtp("Receipt", "Total paid: 482910 USD"))
        assertNull(NotificationClassifier.extractOtp("Alice", "Call me at 0912345678"))
    }

    @Test
    fun `parseRemainingToEndMs parses Samsung One UI ongoing secondaryInfo`() {
        val base = 1_000_000L
        assertEquals(base + 59 * 60_000L, NotificationClassifier.parseRemainingToEndMs("59 m / 7:23 pm", base))
        assertEquals(base + (3600 + 5 * 60 + 12) * 1000L, NotificationClassifier.parseRemainingToEndMs("1 h 5 m 12 s", base))
        assertEquals(0L, NotificationClassifier.parseRemainingToEndMs("paused", base))
    }

    @Test
    fun `isGeminiNotification catches bard and quicksearchbox convmode channel`() {
        assertTrue(NotificationClassifier.isGeminiNotification("com.google.android.apps.bard", "any", "", ""))
        assertTrue(NotificationClassifier.isGeminiNotification("com.google.android.googlequicksearchbox", "convmode_notification_channel_id", "", ""))
        assertFalse(NotificationClassifier.isGeminiNotification("com.google.android.googlequicksearchbox", "weather", "Rain", "Today"))
    }

    @Test
    fun `isClockNotification requires clock package and timer channel or chronometer`() {
        assertTrue(NotificationClassifier.isClockNotification("com.sec.android.app.clockpackage", "notification_channel_timer", false))
        assertTrue(NotificationClassifier.isClockNotification("com.google.android.deskclock", "other", true))
        assertFalse(NotificationClassifier.isClockNotification("com.example.chat", "notification_channel_timer", true))
    }

    @Test
    fun `isTransferProgress accepts determinate bars and keyworded indeterminate only`() {
        assertTrue(NotificationClassifier.isTransferProgress(42, 100, false, "dl", "file.apk", ""))
        assertTrue(NotificationClassifier.isTransferProgress(0, 0, true, "downloads", "Updating app", ""))
        assertFalse(NotificationClassifier.isTransferProgress(0, 0, true, "sync", "Loading feed", ""))
        assertFalse(NotificationClassifier.isTransferProgress(120, 100, false, "dl", "Invalid", ""))
    }

    @Test
    fun `shouldMarkRemovedDownloadComplete only triggers at 85 percent or higher`() {
        assertTrue(NotificationClassifier.shouldMarkRemovedDownloadComplete(85, 100, false))
        assertTrue(NotificationClassifier.shouldMarkRemovedDownloadComplete(100, 100, false))
        assertFalse(NotificationClassifier.shouldMarkRemovedDownloadComplete(50, 100, false))
        assertFalse(NotificationClassifier.shouldMarkRemovedDownloadComplete(95, 100, true))
    }
}
