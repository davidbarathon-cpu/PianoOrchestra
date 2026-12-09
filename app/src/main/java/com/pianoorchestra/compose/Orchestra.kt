package com.pianoorchestra.compose

import com.pianoorchestra.band.Chord
import kotlin.math.abs
import kotlin.random.Random

/**
 * L'orchestre riche du compositeur (repris de Riffmaker 5.63 / 6.60) :
 *  - les cordes legato aux refrains : une ligne haute et liée, qui passe d'accord en accord par le plus petit pas ;
 *  - les réponses : quand la mélodie respire, un instrument (cuivres, violon, cor, saxophone…) reprend le dessin
 *    de la phrase qui vient de finir, en écho, en miroir ou en montant, sur la pentatonique de l'accord
 *    (aucune note ne peut frotter) ;
 *  - le violoncelle : un contre-chant grave qui va à l'opposé de la mélodie (elle monte, il descend).
 */
object Orchestra {
    const val STRINGS = 6
    const val ANSWER = 7
    const val CELLO = 8

    /** Une mesure jouée : son début et ses accords (partagés à parts égales). */
    class Bar(val start: Double, val part: Int, val chords: List<Chord>)

    /** Une note de la mélodie, en secondes. */
    class Mel(val t: Double, val len: Double, val n: Int, val part: Int)

    class Out(val ch: Int, val t: Double, val n: Int, val v: Int, val len: Double, val part: Int)

    /** Qui répond à la mélodie, selon le style : (programme General MIDI, grave, aigu, nom). */
    class Responder(val program: Int, val low: Int, val high: Int, val fr: String)

    private val VIOLIN = Responder(40, 62, 86, "Violon")
    private val BRASS = Responder(61, 58, 77, "Cuivres")
    private val HORN = Responder(60, 53, 74, "Cor")
    private val SAX = Responder(65, 55, 79, "Saxophone")
    private val GUITAR = Responder(27, 57, 79, "Guitare")
    private val LEAD = Responder(29, 57, 81, "Guitare solo")
    private val ORGAN = Responder(18, 55, 79, "Orgue")
    private val FLUTE = Responder(73, 65, 89, "Flûte")

    fun responder(style: String, seed: Long, melodyProgram: Int): Responder {
        val options = when (style) {
            "ballade" -> listOf(VIOLIN, VIOLIN, GUITAR)
            "cinema" -> listOf(HORN, VIOLIN)
            "soul", "funk" -> listOf(BRASS, BRASS, SAX)
            "jazz", "blues" -> listOf(SAX, BRASS)
            "rock" -> listOf(LEAD, LEAD, ORGAN)
            "reggae" -> listOf(ORGAN, BRASS)
            "valse" -> listOf(VIOLIN, FLUTE)
            "bossa" -> listOf(SAX, GUITAR, FLUTE)
            else -> listOf(BRASS, VIOLIN, GUITAR)
        }.filter { it.program != melodyProgram }.ifEmpty { listOf(VIOLIN) }
        return options[Random(seed * 613 + 5).nextInt(options.size)]
    }

    /** Les cordes et le violoncelle vont-ils avec ce style ? (pas dans le funk, le reggae, le jazz ni le blues). */
    fun bowed(style: String) = style !in setOf("funk", "reggae", "jazz", "blues")

    fun write(plan: Plan, bars: List<Bar>, mel: List<Mel>, beat: Double, beats: Int): List<Out> {
        val out = ArrayList<Out>()
        val parts = plan.parts
        if (bars.isEmpty()) return out
        val rnd = Random(plan.seed * 977 + 31)
        val firstVerse = parts.indexOfFirst { it.type == "couplet" }
        fun strong(pi: Int) = parts[pi].type == "refrain" || (parts[pi].type == "pont" && parts[pi].energy >= 2)
        fun melAt(t: Double) = mel.firstOrNull { t >= it.t - 0.01 && t < it.t + it.len }
        val barLen = beat * beats
        fun chordAt(t: Double): Chord {
            val b = bars.lastOrNull { it.start <= t + 1e-6 } ?: bars.first()
            val i = (((t - b.start) / barLen) * b.chords.size).toInt().coerceIn(0, b.chords.size - 1)
            return b.chords[i]
        }
        fun tones(c: Chord, lo: Int, hi: Int) = (lo..hi).filter { Math.floorMod(it - c.root, 12) in c.intervals.map { iv -> iv % 12 } }

        // 1. les cordes legato : aux refrains (et au pont s'il est porté), une ligne haute, liée, en octaves
        if (bowed(plan.style)) {
            var prev = 76
            for (b in bars) {
                if (!strong(b.part)) continue
                val seg = barLen / b.chords.size
                b.chords.forEachIndexed { i, c ->
                    val t = b.start + i * seg
                    val m = melAt(t)?.n
                    // la note de l'accord la plus proche, sans tomber sur la note de la mélodie (ni à l'unisson)
                    val cands = tones(c, 67, 84).filter { m == null || abs(it - m) >= 2 }.ifEmpty { tones(c, 67, 84) }
                    val n = cands.minByOrNull { abs(it - prev) * 2 + abs(it - 76) / 3 } ?: prev
                    prev = n
                    val e = parts[b.part].energy
                    out.add(Out(STRINGS, t, n, 54 + e * 6, seg + 0.06, b.part))       // un peu plus long : lié
                    out.add(Out(STRINGS, t, n - 12, 46 + e * 5, seg + 0.06, b.part))
                }
            }
        }

        // 2. le violoncelle : un contre-chant à l'opposé de la mélodie, deux notes par mesure (une en 3 temps)
        if (bowed(plan.style)) {
            var prev = 55
            for (b in bars) {
                val pi = b.part
                val p = parts[pi]
                val on = strong(pi) || (p.type == "couplet" && pi != firstVerse && p.energy >= 2)
                if (!on || !p.melody) continue
                val slots = if (beats == 3) 1 else 2
                val seg = barLen / slots
                for (k in 0 until slots) {
                    val t = b.start + k * seg
                    val c = chordAt(t)
                    // où va la mélodie pendant ce morceau de mesure ?
                    val inSeg = mel.filter { it.t >= t - 0.01 && it.t < t + seg }
                    val dir = if (inSeg.size >= 2) Integer.signum(inSeg.last().n - inSeg.first().n) else 0
                    val cands = tones(c, 45, 64)
                    val want = when {
                        dir > 0 -> cands.filter { it < prev }.maxOrNull()      // elle monte : il descend
                        dir < 0 -> cands.filter { it > prev }.minOrNull()      // elle descend : il monte
                        else -> null
                    } ?: cands.minByOrNull { abs(it - prev) + abs(it - 55) / 4 } ?: prev
                    // une note de passage quand le saut fait une tierce (sur le temps faible)
                    val scale = if (plan.minor) intArrayOf(0, 2, 3, 5, 7, 8, 10) else intArrayOf(0, 2, 4, 5, 7, 9, 11)
                    val gap = want - prev
                    val passing = if (abs(gap) in 3..4 && seg >= beat * 2) {
                        val mid = prev + gap / 2
                        (mid - 1..mid + 1).firstOrNull { it != prev && it != want && Math.floorMod(it - plan.key, 12) in scale }
                    } else null
                    val v = 58 + p.energy * 6
                    if (passing != null && melAt(t + seg - beat)?.n?.let { abs(it - passing) % 12 in 1..2 } != true) {
                        out.add(Out(CELLO, t, want, v, seg - beat + 0.03, pi))
                        out.add(Out(CELLO, t + seg - beat, passing, v - 8, beat + 0.03, pi))
                        prev = passing
                    } else {
                        out.add(Out(CELLO, t, want, v, seg + 0.03, pi))
                        prev = want
                    }
                }
            }
        }

        // 3. les réponses : quand la mélodie respire ou tient une note, à partir du 2e couplet et aux refrains
        val who = responder(plan.style, plan.seed, plan.melodyProgram)
        val manner = rnd.nextInt(3)                     // 0 écho, 1 miroir, 2 qui monte
        val sorted = mel.sortedBy { it.t }
        for (i in sorted.indices) {
            val a = sorted[i]
            val pi = a.part
            val p = parts[pi]
            val wanted = strong(pi) || (p.type == "couplet" && pi != firstVerse)
            if (!wanted) continue
            // la mélodie respire (un silence), ou tient une longue note : la réponse se glisse là
            val held = a.len >= beat * 1.9
            val end = if (held) a.t + beat * 0.5 else a.t + a.len
            val next = if (held) a.t + a.len else sorted.getOrNull(i + 1)?.takeIf { it.part == pi }?.t ?: (bars.lastOrNull { it.part == pi }?.let { it.start + barLen } ?: continue)
            val room = next - end
            if (room < beat * 1.4) continue
            // la phrase qui vient de finir : ses 3 ou 4 dernières notes, leur rythme et leur dessin
            val phrase = sorted.subList(maxOf(0, i - 3), i + 1).filter { it.part == pi && a.t - it.t < beat * 4 }
            if (phrase.size < 2) continue
            val start = end + beat * 0.25
            val span = phrase.last().t - phrase.first().t
            val fit = (room - beat * 0.5).coerceAtLeast(beat)
            val scaleT = if (span + phrase.last().len > fit) fit / (span + phrase.last().len) else 1.0
            val c = chordAt(start)
            val penta = if (c.isMinor) intArrayOf(0, 3, 5, 7, 10) else intArrayOf(0, 2, 4, 7, 9)
            val safe = (who.low..who.high).filter { Math.floorMod(it - c.root, 12) in penta && (!held || abs(it - a.n) !in 0..2) }
            val ref = phrase.first().n
            var anchor = safe.minByOrNull { abs(it - (ref + if (ref < who.low + 5) 12 else 0)) } ?: continue
            if (anchor > who.high - 7) anchor = safe.filter { it <= who.high - 7 }.maxOrNull() ?: anchor
            for ((k, x) in phrase.withIndex()) {
                val d = x.n - ref
                val target = when (manner) {
                    1 -> anchor - d
                    2 -> anchor + d + k * 2
                    else -> anchor + d
                }
                val n = safe.minByOrNull { abs(it - target) } ?: continue
                val t = start + (x.t - phrase.first().t) * scaleT
                if (t >= next - beat * 0.25) break
                val len = (x.len * scaleT).coerceAtMost(next - t - beat * 0.2).coerceAtLeast(0.08)
                out.add(Out(ANSWER, t, n, 70 + p.energy * 6 - (if (k == 0) 0 else 4), len, pi))
            }
        }
        return out
    }
}
