package com.uisland.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsEngineTest {
    @Test
    fun `parseLrc parses centiseconds milliseconds multi-tags and ignores metadata`() {
        val raw = """
            [ar:Beach Bunny]
            [ti:Entropy]
            [00:12.50]Second line
            [00:05.125][01:02.0]Repeated line
            [00:08.00]
        """.trimIndent()

        val lines = LyricsEngine.parseLrc(raw)
        assertEquals(3, lines.size)
        assertEquals(LyricLine(5_125L, "Repeated line"), lines[0])
        assertEquals(LyricLine(12_500L, "Second line"), lines[1])
        assertEquals(LyricLine(62_000L, "Repeated line"), lines[2])
    }

    @Test
    fun `activeLineIndex tracks exact playback boundary`() {
        val lines = listOf(
            LyricLine(5_000L, "First"),
            LyricLine(10_000L, "Second"),
            LyricLine(15_000L, "Third"),
        )
        assertEquals(-1, LyricsEngine.activeLineIndex(lines, 0L))
        assertEquals(-1, LyricsEngine.activeLineIndex(lines, 4_999L))
        assertEquals(0, LyricsEngine.activeLineIndex(lines, 5_000L))
        assertEquals(0, LyricsEngine.activeLineIndex(lines, 9_999L))
        assertEquals(1, LyricsEngine.activeLineIndex(lines, 10_000L))
        assertEquals(2, LyricsEngine.activeLineIndex(lines, 99_000L))
        assertTrue(LyricsEngine.activeLineIndex(emptyList(), 1_000L) == -1)
    }

    @Test
    fun `cleanTrackTitle removes noisy youtube and simpmusic suffixes`() {
        assertEquals("Midnight", LyricsEngine.cleanTrackTitle("Midnight (Official Video) [HD]"))
        assertEquals("Way Thwar Lal", LyricsEngine.cleanTrackTitle("Way Thwar Lal 720P HD | Channel Name"))
    }
}
