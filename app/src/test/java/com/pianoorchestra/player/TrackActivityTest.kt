package com.pianoorchestra.player

import org.junit.Assert.*
import org.junit.Test

class TrackActivityTest {
    @Test fun litLesNotesQuiSonnent() {
        val parts = listOf(Part(0, "Lead Vocal", 0, 0, 2), Part(1, "", 9, 0, 1))
        val ev = listOf(
            SongEvent(1.0, 0, 0x90, 60, 100), SongEvent(3.0, 0, 0x80, 60, 0),
            SongEvent(2.0, 1, 0x99, 36, 100), SongEvent(2.05, 1, 0x89, 36, 0),
            SongEvent(5.0, 0, 0x90, 62, 100), SongEvent(5.5, 0, 0x90, 62, 0),
        ).sortedBy { it.time }
        val song = Song(parts, ev, 6.0, listOf(0.0 to 0.5), 4, "t")
        val a = TrackActivity(song)
        assertFalse(a.isActive(0, 0.5))
        assertTrue(a.isActive(0, 2.5))      // note tenue
        assertFalse(a.isActive(0, 4.0))
        assertTrue(a.isActive(1, 2.2))      // coup bref : reste allumé un instant
        assertFalse(a.isActive(1, 2.6))
        assertTrue(a.isActive(0, 5.2))
        assertFalse(a.isActive(5, 1.0))
    }

    @Test fun nomsDePistes() {
        assertEquals("Lead Vocal", cleanTrackName(" Lead Vocal "))
        assertNull(cleanTrackName("Track 3"))
        assertNull(cleanTrackName("Untitled"))
        assertNull(cleanTrackName("12"))
        assertNull(cleanTrackName(""))
        assertEquals("Piano RH", cleanTrackName("Piano RH"))
    }
}
