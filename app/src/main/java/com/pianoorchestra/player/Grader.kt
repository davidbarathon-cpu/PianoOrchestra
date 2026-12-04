package com.pianoorchestra.player

import kotlin.math.abs
import kotlin.math.roundToInt

/** Un passage difficile : de la mesure [firstBar] à [lastBar] (comptées depuis 1), de [start] à [end] secondes. */
class Spot(val firstBar: Int, val lastBar: Int, val start: Double, val end: Double)

/**
 * Le bilan d'un passage joué (repris de Flowkey : on sait tout de suite où on en est).
 * [accuracy] en %, [stars] de 0 à 3, et les mesures où ça a coincé.
 */
class Report(
    val accuracy: Int,
    val stars: Int,
    val expected: Int,
    val correct: Int,
    val wrong: Int,
    val missed: Int,
    val hesitations: Int,
    val weak: List<Spot>,
    val start: Double,
    val end: Double,
    val tempo: Double,
    val waitMode: Boolean,
    val hand: Int,
    val seconds: Double,
    /** Toutes les mesures jouées sans faute (comptées depuis 1), pour effacer les passages réussis. */
    val cleanBars: Set<Int> = emptySet(),
)

/**
 * Compare ce qu'elle a joué ([played] : temps dans le morceau, hauteur) à ce qu'il fallait jouer
 * ([expected]). [waits] : les arrêts du mode attente (temps dans le morceau, durée réelle en secondes).
 */
object Grader {

    fun grade(
        song: Song, expected: List<DoubleArray>, played: List<DoubleArray>, waits: List<DoubleArray>,
        start: Double, end: Double, tempo: Double, waitMode: Boolean, hand: Int, seconds: Double,
    ): Report? {
        if (expected.size < 6 || played.size < 3) return null          // elle écoutait seulement
        val exp = expected.sortedBy { it[0] }
        val used = BooleanArray(played.size)
        val byPitch = HashMap<Int, MutableList<Int>>()
        played.forEachIndexed { i, p -> byPitch.getOrPut(p[1].toInt()) { ArrayList() }.add(i) }

        val bars = song.barAt(end.coerceAtLeast(start)) + 2
        val expInBar = IntArray(bars)
        val errInBar = IntArray(bars)
        var correct = 0
        var missed = 0
        for (e in exp) {
            val beat = song.beatSecondsAt(e[0])
            val tol = (0.45 * beat).coerceIn(0.15, 0.5)
            val early = if (waitMode) maxOf(tol, 0.8 * tempo) else tol
            val bar = song.barAt(e[0]).coerceIn(0, bars - 1)
            expInBar[bar]++
            var best = -1
            var bestErr = Double.MAX_VALUE
            for (i in byPitch[e[1].toInt()] ?: emptyList()) {
                if (used[i]) continue
                val dt = played[i][0] - e[0]
                if (dt < -early || dt > tol) continue
                if (abs(dt) < bestErr) { bestErr = abs(dt); best = i }
            }
            if (best >= 0) { used[best] = true; correct++ } else { missed++; errInBar[bar]++ }
        }
        var wrong = 0
        played.forEachIndexed { i, p ->
            if (!used[i] && p[0] >= start - 0.3 && p[0] <= end + 0.3) {
                wrong++
                errInBar[song.barAt(p[0]).coerceIn(0, bars - 1)]++
            }
        }
        var hes = 0
        for (w in waits) if (w[1] > 1.0) {
            hes++
            errInBar[song.barAt(w[0]).coerceIn(0, bars - 1)]++
        }

        val acc = (100.0 * correct / (exp.size + wrong * 0.5)).roundToInt().coerceIn(0, 100)
        var stars = when { acc >= 95 -> 3; acc >= 85 -> 2; acc >= 65 -> 1; else -> 0 }
        if (hes > exp.size / 10 + 1) stars = (stars - 1).coerceAtLeast(0)
        // trois étoiles : au vrai tempo, sans que l'orchestre l'attende
        if (waitMode || tempo < 0.95) stars = stars.coerceAtMost(2)

        // les mesures qui coincent, regroupées en passages de deux mesures au moins
        val firstBar = song.barAt(start)
        val lastBar = song.barAt((end - 0.01).coerceAtLeast(start))
        val weakBar = BooleanArray(bars) { b -> b in firstBar..lastBar && (errInBar[b] >= 2 || (errInBar[b] >= 1 && errInBar[b] * 3 >= expInBar[b])) }
        val groups = ArrayList<IntRange>()
        var b = firstBar
        while (b <= lastBar) {
            if (weakBar[b]) {
                var e = b
                while (e + 1 <= lastBar && weakBar[e + 1]) e++
                groups.add(b..e)
                b = e + 1
            } else b++
        }
        val spots = groups.sortedByDescending { g -> g.sumOf { errInBar[it] } }.take(3).sortedBy { it.first }.map { g ->
            val e = if (g.last == g.first && g.last + 1 <= lastBar) g.last + 1 else g.last
            Spot(g.first + 1, e + 1, song.barStart(g.first), minOf(song.barStart(e + 1), song.duration))
        }
        val clean = (firstBar..lastBar).filter { expInBar[it] > 0 && errInBar[it] == 0 }.map { it + 1 }.toSet()
        return Report(acc, stars, exp.size, correct, wrong, missed, hes, spots, start, end, tempo, waitMode, hand, seconds, clean)
    }
}
