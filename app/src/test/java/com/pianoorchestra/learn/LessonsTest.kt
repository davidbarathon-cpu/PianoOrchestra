package com.pianoorchestra.learn

import com.pianoorchestra.player.ScoreWriter
import com.pianoorchestra.player.Song
import org.junit.Assert.*
import org.junit.Test
import javax.xml.parsers.DocumentBuilderFactory

class LessonsTest {
    @Test fun chaqueLeconTombeJuste() {
        assertTrue(Lessons.all.size >= 40)
        assertEquals(Lessons.all.size, Lessons.all.map { it.id }.toSet().size)
        for (l in Lessons.all) {
            val chords = l.chords.trim().split(Regex("\\s+")).sumOf { Lessons.dur(it.split(':')[1]) }
            val voices = l.voices()
            val len = voices.maxOf { v -> v.maxOf { it.beat + it.len } }
            assertEquals("${l.id} : la partie et les accords ont la même longueur", chords, len, 1e-6)
            assertEquals("${l.id} : mesures entières", 0.0, len % l.beatsPerBar, 1e-6)
            for (notes in voices) {
                assertTrue("${l.id} : rien ne dépasse", notes.all { it.beat + it.len <= len + 1e-6 })
                assertTrue("${l.id} : notes jouables", notes.all { it.pitch in 21..108 && it.len > 0 })
            }
            val song = Song.parse(Lessons.midi(l), l.titleFr)
            val piano = song.parts.filter { it.name.startsWith("Piano") }.maxBy { it.noteCount }
            assertTrue(l.id, piano.noteCount >= 8)
            assertTrue(song.parts.filter { !it.name.startsWith("Piano") }.all { it.program >= 8 || it.isDrums })
            // deux mains : deux pistes reconnues comme les deux mains d'un même piano
            if (l.voices().size >= 2) assertTrue(l.id, com.pianoorchestra.player.Hands.of(song, piano.index, 0).twoTracks)
            assertTrue(l.textRu.isNotBlank() && l.titleRu.isNotBlank())
        }
    }

    @Test fun laPartitionDesMorceauxFournis() {
        val dir = java.io.File("src/main/assets/songs")
        val files = dir.listFiles { f -> f.extension == "mid" }!!
        assertTrue(files.isNotEmpty())
        for (f in files) {
            val song = Song.parse(f.readBytes(), f.name)
            val parts = song.parts.filter { !it.isDrums && it.noteCount > 0 }.map { it.index }
            val xml = ScoreWriter.musicXml(song, f.name, parts)
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())
            assertTrue(doc.getElementsByTagName("part").length in 1..parts.size)
            val perBar = song.beatsPerBar * 4
            val measures = doc.getElementsByTagName("measure")
            for (i in 0 until measures.length) {
                val m = measures.item(i) as org.w3c.dom.Element
                var sum = 0
                val kids = m.childNodes
                for (k in 0 until kids.length) {
                    val c = kids.item(k) as? org.w3c.dom.Element ?: continue
                    when (c.tagName) {
                        "note" -> if (c.getElementsByTagName("chord").length == 0)
                            sum += c.getElementsByTagName("duration").item(0).textContent.toInt()
                        "backup" -> { assertEquals(perBar, sum); sum = 0 }
                    }
                }
                assertEquals("${f.name} mesure ${i + 1}", perBar, sum)
            }
        }
    }

    @Test fun bachSurDeuxPortees() {
        val l = Lessons.byId("A23")!!
        val song = Song.parse(Lessons.midi(l), l.titleFr)
        val parts = song.parts.filter { !it.isDrums && it.noteCount > 0 }.map { it.index }
        val xml = ScoreWriter.musicXml(song, l.titleFr, parts)
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())
        assertEquals(1, doc.getElementsByTagName("part").length)
        val m1 = xml.substring(xml.indexOf("<measure number=\"1\""), xml.indexOf("<measure number=\"2\""))
        // do et mi tenus à la main gauche (portée 2), le dessin à la main droite (portée 1)
        assertTrue(Regex("<step>C</step><octave>4</octave></pitch><duration>8</duration>.{0,80}<staff>2</staff>").containsMatchIn(m1))
        assertTrue(Regex("<step>G</step><octave>4</octave></pitch><duration>1</duration>.{0,80}<staff>1</staff>").containsMatchIn(m1))
    }

    @Test fun notation() {
        assertEquals(60, Lessons.pitch("C4"))
        assertEquals(66, Lessons.pitch("F#4"))
        assertEquals(70, Lessons.pitch("Bb4"))
        val n = Lessons.parse("C4+E4:2 R:1 G4:0.5")
        assertEquals(3, n.size)
        assertEquals(3.0, n[2].beat, 1e-9)
    }

    @Test fun laPartitionDUneLeconSeLit() {
        for (l in Lessons.all) {
            val song = Song.parse(Lessons.midi(l), l.titleFr)
            val parts = song.parts.filter { !it.isDrums && it.noteCount > 0 }.map { it.index }
            val xml = ScoreWriter.musicXml(song, l.titleFr, parts)
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())
            val measures = doc.getElementsByTagName("measure")
            assertTrue(measures.length > 0)
            // chaque mesure de chaque portée fait exactement beatsPerBar temps
            for (i in 0 until measures.length) {
                val m = measures.item(i) as org.w3c.dom.Element
                var sum = 0
                var best = 0
                val kids = m.childNodes
                for (k in 0 until kids.length) {
                    val c = kids.item(k) as? org.w3c.dom.Element ?: continue
                    when (c.tagName) {
                        "note" -> if (c.getElementsByTagName("chord").length == 0)
                            sum += c.getElementsByTagName("duration").item(0).textContent.toInt()
                        "backup" -> { best = maxOf(best, sum); assertEquals("${l.id} mesure", l.beatsPerBar * 4, sum); sum = 0 }
                    }
                }
                assertEquals("${l.id} mesure ${i + 1}", l.beatsPerBar * 4, sum)
            }
        }
    }
}
