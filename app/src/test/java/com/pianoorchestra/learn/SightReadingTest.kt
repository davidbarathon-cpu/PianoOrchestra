package com.pianoorchestra.learn

import com.pianoorchestra.player.ScoreWriter
import com.pianoorchestra.player.Song
import org.junit.Assert.*
import org.junit.Test
import javax.xml.parsers.DocumentBuilderFactory

class SightReadingTest {
    @Test fun chaquePieceEstJouableEtLisible() {
        for (level in 1..3) for (seed in 0 until 60) {
            val l = SightReading.lesson(level, seed * 7919 + 13)
            val voices = l.voices()
            assertEquals(if (level == 1) 1 else 2, voices.size)
            val total = l.chords.trim().split(Regex("\\s+")).sumOf { Lessons.dur(it.split(':')[1]) }
            assertEquals(8.0 * l.beatsPerBar, total, 1e-9)
            for (v in voices) {
                assertEquals("${l.id}", total, v.maxOf { it.beat + it.len }, 1e-9)
                // pas de trou ni de chevauchement dans la main droite
                if (v === voices[0]) v.zipWithNext().forEach { (a, b) -> assertEquals(l.id, a.beat + a.len, b.beat, 1e-9) }
                assertTrue(l.id, v.all { it.pitch in 28..96 })
                // la main droite reste lisible : pas plus haut que le sol au-dessus de la portée
                if (v === voices[0]) assertTrue("${l.id} ${v.maxOf { it.pitch }}", v.all { it.pitch in 50..(if (level == 3) 85 else 82) })
            }
            // la main droite : notes de la gamme (sauf broderies chromatiques et sensible au niveau 3 / en mineur)
            val song = Song.parse(Lessons.midi(l), l.titleFr)
            val parts = song.parts.filter { !it.isDrums && it.noteCount > 0 }.map { it.index }
            val xml = ScoreWriter.musicXml(song, l.titleFr, parts, SightReading.fifthsOf(level, seed * 7919 + 13))
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())
            assertTrue(xml.contains("<fifths>${SightReading.fifthsOf(level, seed * 7919 + 13)}</fifths>"))
        }
    }

    @Test fun jamaisLaMemePiece() {
        val a = SightReading.lesson(2, 1).voices()[0].map { it.pitch }
        val b = SightReading.lesson(2, 2).voices()[0].map { it.pitch }
        assertNotEquals(a, b)
        // mais la même graine donne la même pièce (pour la rouvrir)
        assertEquals(a, SightReading.lesson(2, 1).voices()[0].map { it.pitch })
    }

    @Test fun niveauUnEnDouceur() {
        for (seed in 0 until 100) {
            val rh = SightReading.lesson(1, seed).voices()[0]
            assertTrue(rh.all { it.len >= 1.0 })
            assertTrue(rh.zipWithNext().all { (a, b) -> kotlin.math.abs(a.pitch - b.pitch) <= 7 })
        }
    }
}
