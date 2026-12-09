package com.pianoorchestra.band

import com.pianoorchestra.player.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class RiffStyleTest {
    private val dir = File("src/main/assets/riffstyles")
    private fun load(id: String) = RiffStyle.parse(id, File(dir, "$id.json").readText())

    /** Comme style_vivant.jouer_partie de Riffmaker : (piste, début, durée, force, hauteur). */
    private fun play(st: RiffStyle, part: String, chords: List<Chord>, bars: Int): List<List<Int>> {
        val p = st.parts[part]!!
        val out = ArrayList<List<Int>>()
        for (k in 0 until bars) {
            val (notes, off) = st.barOf(p, k)
            val c = chords[minOf(k, chords.size - 1)]
            var i = 0
            while (i < notes.size) {
                val d = notes[i + 1]
                if (d >= off && d < off + st.ticksPerBar) {
                    val tr = st.tracks[notes[i]]
                    val h = RiffStyle.realize(notes[i + 4], notes[i + 5], notes[i + 6], c, tr.low, tr.high)
                    out.add(listOf(notes[i], k * st.ticksPerBar + d - off, notes[i + 2], notes[i + 3], h))
                }
                i += RiffStyle.NOTE
            }
        }
        return out
    }

    @Test fun commeRiffmaker() {
        val ref = Json.parse(File("src/test/resources/riff_ref.json").readText()) as List<*>
        val chords = listOf("Am", "F", "C", "G7", "Bb", "E", "Dm7", "Cmaj7").map { ChordName.parse(it)!!.first }
        var same = 0
        var total = 0
        for (r in ref) {
            val o = r as Map<*, *>
            val st = load(o["id"] as String)
            val mine = play(st, o["part"] as String, chords, 8).map { it.toString() }.sorted()
            val theirs = (o["notes"] as List<*>).map { n -> (n as List<*>).map { (it as Double).toInt() }.toString() }.sorted()
            assertEquals("${o["id"]} ${o["part"]} : nombre de notes", theirs.size, mine.size)
            total += theirs.size
            same += mine.zip(theirs).count { it.first == it.second }
        }
        // les mêmes notes que Riffmaker (à quelques renversements près sur les accords de septième)
        println("riff ref $same / $total"); assertTrue("$same / $total", same * 100 >= total * 97)
    }

    @Test fun unStyleEnvoyeParRiffmaker() {
        // le fichier tel que Riffmaker le range (profils/styles) devient le même style que celui de l'app
        val raw = File("src/test/resources/riffmaker_style_ballade.json").readText()
        val (compact, name, tempo) = RiffStyle.fromRiffmaker(raw)!!
        assertTrue(name.startsWith("Ballade"))
        assertTrue(tempo in 40..240)
        val mine = RiffStyle.parse("x", compact)
        val ref = load("ballade_2")
        assertEquals(ref.ticksPerBar, mine.ticksPerBar)
        assertEquals(ref.tracks.map { it.name }, mine.tracks.map { it.name })
        for (p in RiffStyle.PARTS) {
            val a = ref.parts[p] ?: continue
            val b = mine.parts[p]!!
            assertEquals(p, a.bars, b.bars)
            assertArrayEquals(p, a.motif, b.motif)
            assertArrayEquals(p, a.brk ?: IntArray(0), b.brk ?: IntArray(0))
        }
        assertNull(RiffStyle.fromRiffmaker("{\"titre\":\"un plan\"}"))
        assertNull(RiffStyle.fromRiffmaker("pas du json"))
    }

    @Test fun lesCentQuatreVingtDouzeStyles() {
        val index = RiffEntry.parseIndex(File(dir, "index.json").readText())
        assertEquals(192, index.size)
        assertEquals(48, index.map { it.genre }.toSet().size)
        assertTrue(index.all { it.family in RiffEntry.FAMILIES && it.variant in 1..4 && it.nameRu.isNotBlank() })
        val chords = listOf("Am", "F", "C", "G", "E7", "Dm").map { ChordName.parse(it)!!.first }
        var inChord = 0
        var pitched = 0
        for (e in index) {
            val st = load(e.id)
            assertTrue(e.id, st.parts.containsKey("A") && st.parts.containsKey("fin"))
            assertTrue(e.id, st.tracks.any { it.kind == RiffStyle.Kind.DRUMS })
            for (part in RiffStyle.PARTS) {
                val p = st.parts[part] ?: continue
                val notes = play(st, part, chords, p.bars * 2)
                for (n in notes) {
                    val tr = st.tracks[n[0]]
                    if (tr.kind == RiffStyle.Kind.DRUMS) continue
                    assertTrue("${e.id} $part ${tr.name} ${n[4]}", n[4] in (tr.low - 12)..(tr.high + 12))
                    pitched++
                    val c = chords[minOf(n[1] / st.ticksPerBar, chords.size - 1)]
                    if (Math.floorMod(n[4] - c.root, 12) in c.intervals.map { it % 12 }) inChord++
                }
            }
        }
        // comme Riffmaker sur le PSR : la grande majorité des notes dans l'accord joué
        println("in chord $inChord / $pitched"); assertTrue("$inChord / $pitched", inChord * 100 >= pitched * 85)
    }
}
