package com.pianoorchestra

import com.pianoorchestra.audio.SoundFont
import com.pianoorchestra.audio.Synth
import com.pianoorchestra.band.Band
import com.pianoorchestra.band.Style
import com.pianoorchestra.compose.Arranger
import com.pianoorchestra.compose.Composer
import com.pianoorchestra.player.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StylesTest {
    private val sf by lazy { SoundFont(File("src/main/assets/sounds.sf2").readBytes()) }

    @Test
    fun everyStyleIsWellFormed() {
        assertTrue("au moins 19 styles", Style.ALL.size >= 19)
        assertEquals(Style.ALL.size, Style.IDS.toSet().size)
        for (s in Style.ALL) {
            assertTrue(s.id, s.family in Style.FAMILIES)
            assertTrue("${s.id} : plusieurs façons de jouer", s.drums.size >= 2)
            for (g in s.drums) for ((inst, pat) in g) assertEquals("${s.id} batterie $inst", s.steps, pat.length)
            for (b in s.bass) for ((st, deg, _) in b) assertTrue("${s.id} basse $st$deg", st in 0 until s.steps && deg in "R2356 78AC")
            for (c in s.comp) for ((st, _) in c) assertTrue("${s.id} accompagnement $st", st in 0 until s.steps)
            for ((st, _) in s.layer) assertTrue("${s.id} cuivres $st", st in 0 until s.steps)
            assertTrue(s.loud.all { it in s.drums.indices })
        }
    }

    @Test
    fun theBandPlaysEveryStyleAndVaries() {
        for (s in Style.ALL) {
            val synth = Synth(sf, 22050)
            val band = Band()
            synth.sequencer = band
            band.setStyle(s.id)
            band.setAutoVary(false)
            val l = FloatArray(512); val r = FloatArray(512)
            synth.render(l, r, 512)
            for (x in listOf(45, 48, 52)) band.onLive(0x90, x, 80)       // la mineur : le groupe démarre
            var peak = 0f
            val barFrames = (22050 * 60.0 / s.bpm * s.beats).toInt()
            var done = 0
            while (done < barFrames * 10) {
                synth.render(l, r, 512); done += 512
                for (v in l) peak = maxOf(peak, kotlin.math.abs(v))
                if (done in barFrames * 3 until barFrames * 3 + 512) band.variation()
            }
            assertTrue("${s.id} joue", band.state.value.running && peak > 0.01f)
            assertTrue("${s.id} ne sature pas : $peak", peak < 1.5f)
            assertTrue("${s.id} a changé de façon de jouer", band.state.value.variation != 0 || s.drums.size == 1)
            band.stop(); synth.render(l, r, 512)
        }
    }

    @Test
    fun theComposerWritesEveryStyle() {
        for (s in Style.ALL) {
            val plan = Composer.compose(Composer.Request("", s.id, 9, true, null), 5)
            assertEquals(s.id, plan.style)
            val res = Arranger.render(plan)
            val song = Song.parse(res.midi, plan.title)
            assertTrue("${s.id} : pistes ${song.parts.size}", song.parts.size >= 4)
            assertTrue(res.seconds > 30)
        }
        // et il les comprend en français comme en russe
        for ((q, id) in listOf("un blues en mi" to "blues", "фанк в ре миноре" to "funk", "une valse musette" to "musette", "регги" to "reggae",
                "un tango triste" to "tango", "une salsa" to "latin", "musique de film épique" to "cinema", "госпел" to "gospel", "du disco" to "disco"))
            assertEquals(q, id, Composer.read(q).style)
    }
}
