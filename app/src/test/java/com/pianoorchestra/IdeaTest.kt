package com.pianoorchestra

import com.pianoorchestra.compose.Idea
import com.pianoorchestra.compose.IdeaComposer
import com.pianoorchestra.compose.Plan
import org.junit.Assert.assertEquals
import org.junit.Test

class IdeaTest {
    private fun idea(vararg chords: String, melody: List<Plan.Note> = emptyList()) = Idea("pop", 100, 4, chords.toList(), melody)

    @Test
    fun findsTheKey() {
        assertEquals(9 to true, IdeaComposer.keyOf(idea("Am", "F", "C", "G", "Am")))
        assertEquals(7 to false, IdeaComposer.keyOf(idea("G", "D", "Em", "C")))
        assertEquals(2 to true, IdeaComposer.keyOf(idea("Dm", "Gm", "A7", "Dm")))
        assertEquals(5 to false, IdeaComposer.keyOf(idea("F", "Bb", "C", "F")))
    }

    @Test
    fun keepsHerBarsAndMelody() {
        val mel = listOf(Plan.Note(0, 0.0, 1.0, 76), Plan.Note(1, 2.0, 2.0, 74), Plan.Note(2, 0.0, 4.0, 72))
        val i = idea("C", "G", "Am", melody = mel)
        val (chords, notes) = IdeaComposer.verse(i)
        assertEquals(listOf("C", "G", "Am", "C"), chords)              // 3 mesures → 4, en reprenant le début
        assertEquals(4, notes.size)                                    // la 1re note revient à la 4e mesure
        val plan = IdeaComposer.compose(i, 11, "ru")
        plan.parts.filter { it.type == "couplet" }.forEach { assertEquals(notes, it.notes) }
        assertEquals(listOf("C", "G", "Am", "C"), plan.parts.first { it.type == "intro" }.chords)
    }

    @Test
    fun melodyFromHerRightHand() {
        // une note de main gauche (48) et deux notes ensemble à droite : on garde celle du dessus
        val i = Idea.fromTake("pop", 120, 4, listOf("C", "F"),
            listOf(Triple(0.0, 0.5, 48), Triple(0.01, 0.48, 76), Triple(0.0, 0.5, 72), Triple(2.26, 0.9, 77)), 60)
        assertEquals(listOf(Plan.Note(0, 0.0, 1.0, 76), Plan.Note(1, 0.5, 1.75, 77)), i.melody)
    }
}

class KeepMelodyTest {
    @Test
    fun keepsTheMelodyAndChangesTheRest() {
        val p = com.pianoorchestra.compose.Composer.compose(com.pianoorchestra.compose.Composer.read("une ballade en ré"), 5)
        val before = com.pianoorchestra.compose.Arranger.melodies(p)
        val q = com.pianoorchestra.compose.Composer.modify(p, "garde la mélodie, en bossa", seed = 99)!!
        assertEquals("bossa", q.style)
        assertEquals(before, com.pianoorchestra.compose.Arranger.melodies(q))         // note pour note
        assertEquals(p.parts.map { it.chords }, q.parts.map { it.chords })
        val r = com.pianoorchestra.compose.Composer.modify(p, "оставь мелодию, смени аккомпанемент", seed = 7)!!
        assertEquals(before, com.pianoorchestra.compose.Arranger.melodies(r))
        org.junit.Assert.assertNotEquals(p.seed, r.seed)
        // une valse (3 temps) ne peut pas garder une mélodie à 4 temps : le style ne change pas
        assertEquals("ballade", com.pianoorchestra.compose.Composer.modify(p, "garde la mélodie, en valse")!!.style)
    }
}
