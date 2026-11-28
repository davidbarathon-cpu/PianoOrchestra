package com.pianoorchestra

import com.pianoorchestra.band.ChordName
import com.pianoorchestra.player.Hands
import com.pianoorchestra.player.MidiWriter
import com.pianoorchestra.player.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandsTest {

    private fun notes(vararg n: Triple<Double, Int, Double>) = n.flatMap { (t, p, d) ->
        listOf(MidiWriter.Event(t, 0x90, p, 90), MidiWriter.Event(t + d, 0x80, p, 0))
    }.sortedBy { it.time }

    @Test
    fun splitsAOneTrackPiano() {
        // main droite : une mélodie autour de do 5 ; main gauche : accords graves, même un sol 3 (55) proche du milieu
        val right = (0 until 8).map { Triple(it * 0.5, listOf(72, 74, 76, 77, 79, 77, 76, 74)[it], 0.45) }
        val left = listOf(Triple(0.0, 48, 1.9), Triple(0.0, 55, 1.9), Triple(2.0, 53, 1.9), Triple(2.0, 57, 1.9))
        val midi = MidiWriter.write(listOf(MidiWriter.Track("Piano", 0, 0, notes(*(right + left).toTypedArray()))), "test")
        val song = Song.parse(midi, "test")
        val p = song.parts.first { it.noteCount > 0 }.index
        val rh = Hands.of(song, p, 1)
        val lh = Hands.of(song, p, 2)
        assertFalse(rh.twoTracks)
        for (e in song.events.filter { (it.status and 0xF0) == 0x90 && it.d2 > 0 }) {
            val isRight = e.d1 >= 60
            assertEquals("note ${e.d1}", isRight, rh.isUser(e.part, e.d1, e.time))
            assertEquals("note ${e.d1}", !isRight, lh.isUser(e.part, e.d1, e.time))
        }
        assertFalse(rh.isFullyUser(p))       // la tablette joue encore l'autre main sur cette piste
        assertTrue(Hands.of(song, p, 0).isFullyUser(p))
    }

    @Test
    fun usesTwoPianoTracksAsTheTwoHands() {
        val midi = MidiWriter.write(listOf(
            MidiWriter.Track("Piano main droite", 0, 0, notes(Triple(0.0, 72, 0.5), Triple(0.5, 76, 0.5))),
            MidiWriter.Track("Piano main gauche", 1, 0, notes(Triple(0.0, 48, 1.0), Triple(1.0, 43, 1.0))),
            MidiWriter.Track("Basse", 2, 33, notes(Triple(0.0, 36, 1.0))),
        ), "test")
        val song = Song.parse(midi, "test")
        val right = song.parts.first { "droite" in it.name }.index
        val left = song.parts.first { "gauche" in it.name }.index
        val bass = song.parts.first { it.name == "Basse" }.index
        val h = Hands.of(song, left, 1)                 // elle avait choisi la piste gauche, puis « main droite »
        assertTrue(h.twoTracks)
        assertTrue(h.isFullyUser(right))
        assertFalse(h.isFullyUser(left))
        assertFalse(h.isUser(bass, 36, 0.0))
        val both = Hands.of(song, right, 0)
        assertTrue(both.isFullyUser(right) && both.isFullyUser(left))
    }

    @Test
    fun theTabletPlaysTheOtherHand() {
        val sf = com.pianoorchestra.audio.SoundFont(java.io.File("src/main/assets/sounds.sf2").readBytes())
        val right = (0 until 8).map { Triple(it * 0.5, 72 + it % 3, 0.45) }
        val left = listOf(Triple(0.0, 48, 3.9), Triple(0.0, 55, 3.9))
        val song = Song.parse(MidiWriter.write(listOf(MidiWriter.Track("Piano", 0, 0, notes(*(right + left).toTypedArray()))), "t"), "t")
        val p = song.parts.first { it.noteCount > 0 }.index
        fun run(hand: Int, transpose: Int): Pair<Int, Set<Int>> {
            val synth = com.pianoorchestra.audio.Synth(sf, 48000)
            val player = com.pianoorchestra.player.SongPlayer()
            player.countIn = false
            player.load(song)
            player.advance(synth, 480, 48000)
            player.setHands(p, hand)
            player.setTranspose(transpose)
            player.play()
            val l = FloatArray(4800); val r = FloatArray(4800)
            repeat(12) { player.advance(synth, 4800, 48000); synth.render(l, r, 4800) }   // 1,2 seconde
            return synth.activeVoices() to player.guide.value
        }
        val (vBoth, gBoth) = run(0, 0)
        assertEquals(0, vBoth)                                  // les deux mains : la tablette se tait
        assertEquals(setOf(48, 55, 74), gBoth)                 // elle joue tout : le guide montre les deux mains
        val (vRight, gRight) = run(1, 2)
        assertTrue("la main gauche sonne", vRight > 0)           // main droite : la tablette joue la gauche
        assertTrue("guide transposé : $gRight", gRight.isNotEmpty() && gRight.all { it in 74..76 })
    }

    @Test
    fun transposesChordNames() {
        assertEquals("D", ChordName.transpose("C", 2))
        assertEquals("Bm7/D", ChordName.transpose("Am7/C", 2))
        assertEquals("A G", ChordName.transpose("C Bb", -3))
    }
}
