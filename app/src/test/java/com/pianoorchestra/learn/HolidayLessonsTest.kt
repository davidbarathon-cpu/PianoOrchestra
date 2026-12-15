package com.pianoorchestra.learn

import org.junit.Assert.assertTrue
import org.junit.Test

class HolidayLessonsTest {
    @Test fun lesAirsDeFetesSonnentJuste() {
        for (l in HolidayLessons.list) {
            var t = 0.0
            val tl = l.chords.trim().split(Regex("\\s+")).map { tok ->
                val d = Lessons.dur(tok.substringAfter(':')); Triple(t, t + d, Lessons.chord(tok.substringBefore(':'))).also { t += d }
            }
            fun inChord(beat: Double, p: Int): Boolean? {
                val c = tl.first { beat >= it.first - 1e-9 && beat < it.second - 1e-9 }.third ?: return null
                return Math.floorMod(p - c.first, 12) in c.second.map { it % 12 }
            }
            val voices = l.voices()
            // la mélodie : sur les temps, l'essentiel de la durée tombe dans l'accord
            val mel = voices[0]
            val onBeat = mel.filter { it.beat % 1.0 < 1e-9 && inChord(it.beat, it.pitch) != null }
            val ok = onBeat.filter { inChord(it.beat, it.pitch) == true }.sumOf { it.len } / onBeat.sumOf { it.len }
            assertTrue("${l.id} : ${"%.2f".format(ok)} dans l'accord", ok >= 0.8)
            // la main gauche de l'arrangement : uniquement des notes de l'accord, dans le grave
            if (voices.size > 1) for (n in voices[1]) {
                assertTrue("${l.id} gauche ${n.beat}", inChord(n.beat, n.pitch) == true && n.pitch in 40..64)
            }
        }
    }
}
