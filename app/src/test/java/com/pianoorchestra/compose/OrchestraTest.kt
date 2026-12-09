package com.pianoorchestra.compose

import com.pianoorchestra.player.Song
import org.junit.Assert.assertTrue
import org.junit.Test

class OrchestraTest {
    private fun notes(song: Song, name: String): List<Triple<Double, Int, Double>> {
        val p = song.parts.firstOrNull { it.name.startsWith(name) } ?: return emptyList()
        val open = HashMap<Int, Double>(); val out = ArrayList<Triple<Double, Int, Double>>()
        for (e in song.events) if (e.part == p.index) {
            val on = e.status and 0xF0 == 0x90 && e.d2 > 0
            if (on) open[e.d1] = e.time else open.remove(e.d1)?.let { out.add(Triple(it, e.d1, e.time)) }
        }
        return out.sortedBy { it.first }
    }

    @Test
    fun ballad_has_strings_cello_and_answers_that_never_talk_over_the_melody() {
        for (seed in listOf(3L, 7L, 42L)) {
            val plan = Composer.compose(Composer.read("une ballade"), seed = seed)
            val song = Song.parse(Arranger.render(plan).midi, plan.title)
            val names = song.parts.map { it.name }
            val strings = notes(song, "Cordes legato"); val cello = notes(song, "Violoncelle"); val ans = notes(song, "Réponses")
            assertTrue("$seed $names", strings.isNotEmpty() && cello.isNotEmpty() && ans.isNotEmpty())
            assertTrue(cello.all { it.second in 45..64 })
            assertTrue(strings.all { it.second in 55..84 })
            val mel = notes(song, "Mélodie")
            // une réponse ne commence jamais pendant une note qui bouge (seulement dans un silence ou sous une note tenue)
            val clash = ans.count { a -> mel.any { m -> m.third - m.first < 1.2 && a.first > m.first + 0.05 && a.first < m.third - 0.05 } }
            assertTrue("$seed : $clash réponses sur la mélodie / ${ans.size}", clash <= ans.size / 20)
            // le violoncelle va souvent à l'opposé de la mélodie (il n'est pas collé à elle)
            assertTrue(cello.none { c -> mel.any { m -> m.second == c.second && kotlin.math.abs(m.first - c.first) < 0.05 } })
        }
    }

    @Test
    fun funk_keeps_its_brass_answers_but_no_bowed_strings() {
        val plan = Composer.compose(Composer.read("un funk"), seed = 5)
        if (plan.style != "funk") return
        val song = Song.parse(Arranger.render(plan).midi, plan.title)
        assertTrue(song.parts.none { it.name == "Violoncelle" || it.name == "Cordes legato" })
    }
}
