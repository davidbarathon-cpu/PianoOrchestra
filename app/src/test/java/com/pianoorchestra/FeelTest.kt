package com.pianoorchestra

import com.pianoorchestra.compose.Feel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeelTest {

    private fun n(ch: Int, t: Double, p: Int, v: Int = 80, len: Double = 0.4, energy: Int = 2, beat: Double = 0.0, part: Int = 0) =
        Feel.N(ch, t, p, v, len, energy, beat, part)

    @Test
    fun musiciansStayCloseToTheBeat() {
        val notes = ArrayList<Feel.N>()
        for (i in 0 until 64) {
            val t = i * 0.5
            notes.add(n(Feel.DRUMS, t, 38, beat = (i % 4) * 1.0))
            notes.add(n(Feel.BASS, t, 40, beat = (i % 4) * 1.0))
            notes.add(n(Feel.MEL, t, 72 + i % 3, beat = (i % 4) * 1.0))
        }
        val before = notes.map { it.t }
        val out = Feel.apply(notes, "ballade", 3)
        val shifts = out.indices.map { (out[it].t - before[it]) * 1000 }
        assertTrue("décalages en ms : ${shifts.min()}..${shifts.max()}", shifts.all { it in -15.0..25.0 })
        assertTrue("pas tout au même endroit", shifts.toSet().size > 10)
        // la caisse claire de la ballade est derrière le temps, en moyenne
        assertTrue(out.filter { it.ch == Feel.DRUMS }.map { it.t - Math.round(it.t * 2) / 2.0 }.average() > 0.002)
        // les notes répétées ne sont jamais toutes à la même force
        assertTrue(out.filter { it.ch == Feel.BASS }.map { it.v }.toSet().size > 3)
    }

    @Test
    fun guitarStrumsAndPadSings() {
        val down = listOf(40, 47, 52, 56).map { n(Feel.GTR, 1.0, it, beat = 0.0) }
        val up = listOf(40, 47, 52, 56).map { n(Feel.GTR, 1.25, it, beat = 0.5) }
        val pad = listOf(n(Feel.PAD, 0.0, 60, len = 1.8), n(Feel.PAD, 2.0, 62, len = 1.8))
        val out = Feel.apply((down + up + pad).toMutableList(), "pop", 1)
        val d = out.filter { it.ch == Feel.GTR && it.t < 1.2 }.sortedBy { it.t }.map { it.n }
        assertEquals(listOf(40, 47, 52, 56), d)                          // aller : du grave à l'aigu
        val u = out.filter { it.ch == Feel.GTR && it.t >= 1.2 }.sortedBy { it.t }.map { it.n }
        assertEquals(listOf(56, 52, 47), u)                              // retour : de l'aigu au grave, sans la corde grave
        val p = out.filter { it.ch == Feel.PAD }.sortedBy { it.t }
        assertTrue("legato", p[0].t + p[0].len > p[1].t)
        // la même note dans deux accords de suite : la première se termine avant que la seconde commence
        val same = Feel.apply(mutableListOf(n(Feel.PAD, 0.0, 67, len = 1.8), n(Feel.PAD, 2.0, 67, len = 1.8)), "pop", 2).sortedBy { it.t }
        assertTrue(same[0].t + same[0].len < same[1].t)
    }
}
