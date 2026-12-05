package com.pianoorchestra.learn

import com.pianoorchestra.player.MidiWriter

/**
 * Le calibrage : la tablette joue un clic à chaque temps ; après quatre clics d'annonce, Bermet joue
 * un do à chaque clic, huit fois. L'écart moyen entre ses notes et les clics, c'est le décalage du piano
 * (le câble, le traitement du piano, et l'oreille) : le bilan en tient compte ensuite.
 */
object Calibration {
    const val BPM = 90
    const val COUNT_IN = 4
    const val NOTES = 8

    fun midi(): ByteArray {
        val spb = 60.0 / BPM
        val piano = ArrayList<MidiWriter.Event>()
        val clicks = ArrayList<MidiWriter.Event>()
        for (b in 0 until COUNT_IN + NOTES) {
            val t = b * spb
            clicks.add(MidiWriter.Event(t, 0x99, if (b % 4 == 0) 76 else 77, if (b < COUNT_IN) 110 else 90))
            clicks.add(MidiWriter.Event(t + 0.05, 0x89, if (b % 4 == 0) 76 else 77, 0))
            if (b >= COUNT_IN) {
                piano.add(MidiWriter.Event(t, 0x90, 60, 80))
                piano.add(MidiWriter.Event(t + spb * 0.8, 0x80, 60, 0))
            }
        }
        return MidiWriter.write(listOf(MidiWriter.Track("Piano", 0, 0, piano), MidiWriter.Track("Clic", 9, 0, clicks)), "Calibrage", BPM.toDouble(), 4)
    }

    /**
     * Le décalage (secondes) : la médiane des écarts entre chaque note attendue et la note jouée la plus proche
     * (à moins d'une demi-seconde). null s'il y a moins de cinq notes exploitables.
     */
    fun offset(expected: List<DoubleArray>, played: List<DoubleArray>): Double? {
        val d = expected.mapNotNull { e -> played.map { it[0] - e[0] }.filter { kotlin.math.abs(it) < 0.5 }.minByOrNull { kotlin.math.abs(it) } }
        if (d.size < 5) return null
        val s = d.sorted()
        return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
    }
}
