package com.pianoorchestra.compose

import com.pianoorchestra.band.Style
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Des musiciens, pas des machines (repris de Riffmaker) : comment un vrai groupe joue les notes écrites.
 *
 * 1. Le placement, en millisecondes (le même « feel » à 70 comme à 180 BPM) :
 *    - chaque style a son groove (la caisse claire de la ballade un peu derrière le temps, le rock droit devant) ;
 *    - chaque partie a son élan : on pousse un peu dans les parties fortes, on se pose dans les calmes ;
 *    - chaque musicien dérive lentement, comme un humain, et se recale au début de chaque partie ;
 *      les notes d'un même accord bougent ensemble.
 * 2. L'articulation, instrument par instrument :
 *    - piano : accords égrenés dans les passages calmes, la note du dessus chantée, les voix du milieu plus douces ;
 *    - guitare : vrais coups de médiator, aller (grave → aigu) sur les temps, retour (aigu → grave, plus doux,
 *      sans la corde grave) sur les contretemps ;
 *    - nappe de cordes : legato, les notes se lient ;
 *    - basse : appuyée sur le premier temps ;
 *    - mélodie : des phrases qui montent vers leur sommet puis se posent, des notes répétées jamais identiques ;
 *    - batterie : temps forts appuyés, charleston qui respire.
 */
object Feel {

    /** Une note écrite, avant d'être jouée. [beat] = sa place dans la mesure, en temps ; [part] = l'index de la partie. */
    class N(val ch: Int, var t: Double, val n: Int, var v: Int, var len: Double, val energy: Int, val beat: Double, val part: Int)

    const val MEL = 0; const val PIANO = 1; const val BASS = 2; const val PAD = 3; const val GTR = 4; const val DRUMS = 9

    /** Le groove de chaque style, en ms : (caisse claire, charleston/ride, grosse caisse, basse, accompagnement). */
    private val GROOVE = mapOf(
        "pop" to doubleArrayOf(4.0, 0.0, -1.0, 2.0, 3.0),
        "ballade" to doubleArrayOf(9.0, 3.0, 0.0, 5.0, 6.0),
        "rock" to doubleArrayOf(0.0, -2.0, -2.0, -1.0, -2.0),
        "valse" to doubleArrayOf(3.0, 2.0, 0.0, 2.0, 4.0),
        "bossa" to doubleArrayOf(5.0, 2.0, 0.0, 4.0, 3.0),
        "jazz" to doubleArrayOf(8.0, -3.0, 0.0, -2.0, 6.0),
        "rockfm" to doubleArrayOf(0.0, -2.0, -2.0, -1.0, -2.0),
        "folk" to doubleArrayOf(5.0, 2.0, 0.0, 3.0, 4.0),
        "musette" to doubleArrayOf(2.0, 1.0, 0.0, 1.0, 2.0),
        "latin" to doubleArrayOf(2.0, 1.0, 0.0, 3.0, 1.0),
        "tango" to doubleArrayOf(0.0, 0.0, -1.0, 0.0, -1.0),
        "blues" to doubleArrayOf(9.0, -2.0, 0.0, 2.0, 6.0),
        "gospel" to doubleArrayOf(10.0, 3.0, 0.0, 5.0, 7.0),
        "soul" to doubleArrayOf(8.0, 3.0, 0.0, 5.0, 6.0),
        "funk" to doubleArrayOf(1.0, -1.0, -1.0, -2.0, -1.0),
        "reggae" to doubleArrayOf(10.0, 4.0, 2.0, 7.0, 9.0),
        "country" to doubleArrayOf(3.0, 0.0, 0.0, 1.0, 2.0),
        "disco" to doubleArrayOf(0.0, 0.0, 0.0, 0.0, 0.0),
        "cinema" to doubleArrayOf(4.0, 2.0, 0.0, 3.0, 5.0),
    )

    fun apply(notes: MutableList<N>, style: String, seed: Long, level: Double = 1.0): List<N> {
        if (level <= 0.0 || notes.isEmpty()) return notes
        val rnd = Random(seed * 7919 + 17)
        val g = GROOVE[style] ?: GROOVE.getValue("pop")
        val calmStyle = style == "ballade" || style == "valse"

        // les attaques : les notes d'un même musicien qui commencent ensemble
        val groups = notes.groupBy { it.ch * 10_000_000L + Math.round(it.t * 1000) }.values.sortedBy { it.first().t }

        // 1. le placement : dérive lente par musicien, recalée au début de chaque partie
        val drift = DoubleArray(16)
        val lastPart = IntArray(16) { -1 }
        for (grp in groups) {
            val f = grp.first()
            val ch = f.ch
            if (f.part != lastPart[ch]) { drift[ch] = 0.0; lastPart[ch] = f.part }
            drift[ch] = (drift[ch] * 0.85 + (rnd.nextDouble() * 2 - 1) * 2.2).coerceIn(-9.0, 9.0)
            val push = when (f.energy) { 3 -> -3.5; 1 -> 4.0; else -> 0.0 }
            val base = drift[ch] + push
            for (x in grp) {
                val style = when (ch) {
                    DRUMS -> when (x.n) {
                        Style.SNARE, Style.RIM, 40 -> g[0]
                        Style.HAT, Style.PEDAL_HAT, Style.OPEN_HAT, Style.RIDE -> g[1] + (rnd.nextDouble() * 2 - 1) * 2.5
                        Style.KICK -> g[2]
                        else -> 0.0
                    }
                    BASS -> g[3]
                    PIANO, GTR -> g[4]
                    PAD -> 6.0
                    else -> 0.0
                }
                // la mélodie reste près du temps (c'est elle qu'on suit), un peu plus libre dans les ballades
                val ms = if (ch == MEL) drift[ch] * (if (calmStyle) 0.8 else 0.5) else base + style
                x.t = (x.t + ms * level / 1000.0).coerceAtLeast(0.0)
            }
        }

        // 2. l'articulation, instrument par instrument
        val prevVel = IntArray(128)
        for (grp in groups) {
            val f = grp.first()
            val onBeat = f.beat % 1.0 < 0.01
            val downbeat = f.beat < 0.01
            val sorted = grp.sortedBy { it.n }
            when (f.ch) {
                PIANO -> if (sorted.size >= 3) {
                    // égrené du grave à l'aigu : franchement dans le calme, à peine sinon
                    val step = (if (f.energy <= 1) 0.018 else 0.005) * level
                    sorted.forEachIndexed { i, x ->
                        x.t += i * step
                        x.v += when (i) { sorted.size - 1 -> 7; 0 -> 2; else -> -6 }
                    }
                }
                GTR -> if (sorted.size >= 3) {
                    val step = (if (f.energy >= 3) 0.004 else 0.008) * level
                    if (onBeat) sorted.forEachIndexed { i, x -> x.t += i * step }
                    else {
                        // coup de retour : de l'aigu vers le grave, plus doux, sans la corde grave
                        sorted.reversed().forEachIndexed { i, x -> x.t += i * step; x.v -= 12 }
                        sorted.first().len = -1.0
                    }
                }
                BASS -> if (downbeat) grp.forEach { it.v += 7 }
                DRUMS -> grp.forEach { x ->
                    when (x.n) {
                        Style.HAT, Style.RIDE, Style.PEDAL_HAT -> x.v += if (onBeat) 4 else -6
                        Style.KICK -> if (downbeat) x.v += 6
                    }
                }
            }
            // jamais deux fois la même force : un peu de vie sur chaque note
            for (x in grp) {
                var v = x.v + ((rnd.nextDouble() * 2 - 1) * 5 * level).toInt()
                if (v == prevVel[x.n] && x.ch != DRUMS) v += if (rnd.nextBoolean()) 3 else -3
                prevVel[x.n] = v
                x.v = v.coerceIn(1, 127)
            }
        }
        val out = notes.filter { it.len > 0 }.toMutableList()

        // la nappe en legato : chaque accord se lie au suivant
        val pad = out.filter { it.ch == PAD }.sortedBy { it.t }
        val padStarts = pad.map { it.t }.distinct().sorted()
        for (x in pad) {
            val next = padStarts.firstOrNull { it > x.t + 0.05 } ?: continue
            if (next - (x.t + x.len) >= 0.6) continue
            // une note reprise par l'accord suivant s'arrête juste avant (sinon sa fin couperait la nouvelle)
            val repeated = pad.any { it.n == x.n && kotlin.math.abs(it.t - next) < 0.03 }
            x.len = if (repeated) (next - x.t - 0.01).coerceAtLeast(0.05) else next - x.t + 0.06
        }

        // la mélodie en phrases : on monte vers le sommet, on se pose à la fin, on respire entre deux phrases
        val mel = out.filter { it.ch == MEL }.sortedBy { it.t }
        var start = 0
        while (start < mel.size) {
            var end = start
            while (end + 1 < mel.size && mel[end + 1].t - (mel[end].t + mel[end].len) < 0.35) end++
            val phrase = mel.subList(start, end + 1)
            val top = phrase.maxOf { it.n }
            phrase.forEachIndexed { i, x ->
                val pos = if (phrase.size == 1) 0.5 else i.toDouble() / (phrase.size - 1)
                x.v += (sin(pos * PI) * 9 * level).toInt() + (if (x.n == top) 5 else 0) + (if (x.len > 0.6) 3 else 0)
                if (i == phrase.size - 1) x.v -= 4
                x.v = x.v.coerceIn(1, 127)
            }
            start = end + 1
        }
        return out
    }
}
