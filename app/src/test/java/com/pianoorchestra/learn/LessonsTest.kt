package com.pianoorchestra.learn

import com.pianoorchestra.player.ScoreWriter
import com.pianoorchestra.player.Song
import org.junit.Assert.*
import org.junit.Test
import javax.xml.parsers.DocumentBuilderFactory

class LessonsTest {
    @Test fun chaqueLeconTombeJuste() {
        assertEquals(16, Lessons.all.size)
        for (l in Lessons.all) {
            val chords = l.chords.trim().split(Regex("\\s+")).sumOf { it.split(':')[1].toDouble() }
            for (v in l.piano) {
                val notes = Lessons.parse(v)
                val len = notes.maxOf { it.beat + it.len }
                assertEquals("${l.id} : la partie et les accords ont la même longueur", chords, len, 1e-6)
                assertEquals("${l.id} : mesures entières", 0.0, len % l.beatsPerBar, 1e-6)
            }
            val song = Song.parse(Lessons.midi(l), l.titleFr)
            val piano = song.parts.first { it.name == "Piano" }
            assertTrue(l.id, piano.noteCount >= 8)
            assertTrue(song.parts.filter { it.index != piano.index }.all { it.program >= 8 || it.isDrums })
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
            assertEquals(parts.size, doc.getElementsByTagName("part").length)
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
                        "backup" -> { best = maxOf(best, sum); assertEquals("${l.id} mesure", 16, sum); sum = 0 }
                    }
                }
                assertEquals("${l.id} mesure ${i + 1}", 16, sum)
            }
        }
    }
}
