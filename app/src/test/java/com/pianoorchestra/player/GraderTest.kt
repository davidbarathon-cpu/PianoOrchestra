package com.pianoorchestra.player

import com.pianoorchestra.learn.Lessons
import com.pianoorchestra.library.Progress
import org.junit.Assert.*
import org.junit.Test

class GraderTest {
    private val lesson = Lessons.byId("L03")!!
    private val song = Song.parse(Lessons.midi(lesson), "t")
    private val piano = song.parts.first { it.name == "Piano" }.index
    private val expected = song.events.filter { it.part == piano && (it.status and 0xF0) == 0x90 && it.d2 > 0 }
        .map { doubleArrayOf(it.time, it.d1.toDouble()) }

    @Test fun sansFauteTroisEtoiles() {
        val r = Grader.grade(song, expected, expected.map { doubleArrayOf(it[0] + 0.02, it[1]) }, emptyList(),
            0.0, song.duration, 1.0, false, 0, 30.0)!!
        assertEquals(100, r.accuracy)
        assertEquals(3, r.stars)
        assertTrue(r.weak.isEmpty())
        // avec l'attente, deux étoiles au plus
        assertEquals(2, Grader.grade(song, expected, expected, emptyList(), 0.0, song.duration, 1.0, true, 0, 30.0)!!.stars)
    }

    @Test fun lesFautesSontRetrouvees() {
        // mesure 3 (index 2) ratée : fausses notes à la place
        val bar3 = song.barStart(2)..song.barStart(3)
        val played = expected.map { if (it[0] in bar3) doubleArrayOf(it[0], it[1] + 1) else it }
        val r = Grader.grade(song, expected, played, emptyList(), 0.0, song.duration, 1.0, false, 0, 30.0)!!
        assertTrue(r.accuracy < 90)
        assertEquals(1, r.weak.size)
        assertEquals(3, r.weak[0].firstBar)
        assertEquals(4, r.weak[0].lastBar)
        assertFalse(3 in r.cleanBars)
        assertTrue(1 in r.cleanBars)

        // la progression retient le passage, puis l'oublie après deux passages réussis
        val dir = kotlin.io.path.createTempDirectory().toFile()
        val pr = Progress(dir)
        pr.record("lesson:L03", "Au clair", r, 1_000_000L)
        assertEquals(1, pr.toReview().size)
        assertEquals(r.stars, pr.stars("lesson:L03"))
        val good = Grader.grade(song, expected, expected, emptyList(), 0.0, song.duration, 1.0, false, 0, 30.0)!!
        pr.record("lesson:L03", "Au clair", good, 2_000_000L)
        assertEquals(1, Progress(dir).toReview().size)       // relu depuis le fichier
        pr.record("lesson:L03", "Au clair", good, 3_000_000L)
        assertEquals(0, pr.toReview().size)
        assertEquals(3, Progress(dir).stars("lesson:L03"))
        assertTrue(Progress(dir).minutesToday() >= 0)
    }

    @Test fun progresParSemaineEtEnregistrements() {
        val dir = kotlin.io.path.createTempDirectory().toFile()
        val pr = Progress(dir)
        val good = Grader.grade(song, expected, expected, emptyList(), 0.0, song.duration, 1.0, false, 0, 600.0)!!
        val day = 86_400_000L
        val now = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").parse("2026-12-10 12:00")!!.time   // un jeudi
        pr.record("a", "A", good, now)                 // cette semaine : 10 min
        pr.record("a", "A", good, now - 8 * day)       // la semaine d'avant
        pr.record("b", "B", good, now - 3 * day)       // lundi de cette semaine : 10 min de plus
        val w = pr.weeks(4, now)
        assertEquals(4, w.size)
        assertEquals(20, w[3].second)
        assertEquals(10, w[2].second)
        assertEquals(0, w[0].second)
        assertEquals(30, pr.totalMinutes())
        assertEquals(listOf("a", "b"), pr.playedPieces().map { it.first })
        pr.attachTake(Progress.Take("file:x.mid", "Prise", now, 93, 2, "a"))
        val again = Progress(dir)
        assertEquals(93, again.takes().single().accuracy)
        assertEquals(6, again.totalStars())
    }

    @Test fun ecouterSeulementNeDonnePasDeBilan() {
        assertNull(Grader.grade(song, expected, emptyList(), emptyList(), 0.0, song.duration, 1.0, false, 0, 30.0))
    }

    @Test fun versionFacile() {
        val l = Lessons.byId("L09")!!
        val s = Song.parse(Lessons.midi(l), "t")
        val p = s.parts.first { it.name == "Piano" }.index
        assertTrue(Simplify.hasChords(s, p))
        val easy = Simplify.simplify(s, p, 2)
        val onsMelody = easy.events.count { it.part == p && (it.status and 0xF0) == 0x90 && it.d2 > 0 }
        val onsAll = s.events.count { it.part == p && (it.status and 0xF0) == 0x90 && it.d2 > 0 }
        assertEquals(onsAll / 3, onsMelody)
        assertEquals(s.parts.size + 1, easy.parts.size)
        // aucune note perdue : le reste est joué par la tablette
        assertEquals(s.events.size, easy.events.size)
        assertFalse(Simplify.hasChords(Song.parse(Lessons.midi(Lessons.byId("L03")!!), "t"), 0))
    }
}
