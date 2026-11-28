package com.pianoorchestra.player

/**
 * Travailler une seule main : qui joue quoi.
 *
 * [hand] : 0 les deux mains, 1 la main droite, 2 la main gauche. L'orchestre (le piano de la tablette) joue
 * l'autre main. Si le piano du morceau est écrit sur deux pistes (souvent « main droite » / « main gauche »),
 * chaque piste est une main ; sinon les notes sont partagées autour du do du milieu, en suivant la musique :
 * la frontière se place dans le trou entre les deux mains, accord par accord.
 */
class Hands private constructor(
    val userPart: Int,
    val hand: Int,
    /** Les deux pistes des mains quand le piano est écrit sur deux pistes, sinon -1. */
    val rightPart: Int,
    val leftPart: Int,
    /** Pour un piano sur une seule piste : la frontière (note la plus basse de la main droite) à chaque instant. */
    private val splitTimes: DoubleArray,
    private val splitNotes: IntArray,
) {
    val twoTracks: Boolean get() = rightPart >= 0 && leftPart >= 0

    /** Cette note de cette partie, c'est Bermet qui la joue ? */
    fun isUser(part: Int, pitch: Int, time: Double): Boolean {
        if (userPart < 0) return false
        if (twoTracks) return when (hand) {
            1 -> part == rightPart
            2 -> part == leftPart
            else -> part == rightPart || part == leftPart
        }
        if (part != userPart) return false
        if (hand == 0) return true
        val right = pitch >= splitAt(time)
        return if (hand == 1) right else !right
    }

    /** Toute cette partie est jouée par Bermet (la tablette la tait complètement). */
    fun isFullyUser(part: Int): Boolean {
        if (userPart < 0) return false
        if (twoTracks) return when (hand) {
            1 -> part == rightPart
            2 -> part == leftPart
            else -> part == rightPart || part == leftPart
        }
        return part == userPart && hand == 0
    }

    /** Les pistes qui contiennent au moins une note de Bermet. */
    fun touches(part: Int): Boolean = if (twoTracks) isFullyUser(part) else part == userPart

    private fun splitAt(time: Double): Int {
        if (splitTimes.isEmpty()) return 60
        var lo = 0
        var hi = splitTimes.size - 1
        if (time < splitTimes[0]) return splitNotes[0]
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (splitTimes[mid] <= time + 1e-6) lo = mid else hi = mid - 1
        }
        return splitNotes[lo]
    }

    companion object {
        val NONE = Hands(-1, 0, -1, -1, DoubleArray(0), IntArray(0))

        private val RIGHT_NAMES = listOf("droite", "right", " rh", "r.h", "treble", "main d", "правая", "md")
        private val LEFT_NAMES = listOf("gauche", "left", " lh", "l.h", "bass", "main g", "левая", "mg")

        fun of(song: Song, userPart: Int, hand: Int): Hands {
            if (userPart !in song.parts.indices) return NONE
            val user = song.parts[userPart]
            val avg = averagePitch(song)
            // le piano écrit sur deux pistes ?
            if (!user.isDrums && user.program < 8) {
                val others = song.parts.filter { it.index != userPart && !it.isDrums && it.program < 8 && it.noteCount > 0 }
                val named = others.firstOrNull { o ->
                    val a = " " + user.name.lowercase(); val b = " " + o.name.lowercase()
                    (RIGHT_NAMES.any { it in a } && LEFT_NAMES.any { it in b }) || (LEFT_NAMES.any { it in a } && RIGHT_NAMES.any { it in b })
                }
                val partner = named ?: others.singleOrNull()?.takeIf { o ->
                    // deux pistes de piano au même nombre de notes à peu près, l'une au-dessus de l'autre
                    kotlin.math.abs(avg[o.index] - avg[userPart]) >= 7 && o.noteCount * 4 >= user.noteCount && user.noteCount * 4 >= o.noteCount
                }
                if (partner != null) {
                    val (r, l) = if (avg[userPart] >= avg[partner.index]) userPart to partner.index else partner.index to userPart
                    return Hands(userPart, hand, r, l, DoubleArray(0), IntArray(0))
                }
            }
            if (hand == 0) return Hands(userPart, 0, -1, -1, DoubleArray(0), IntArray(0))
            // une seule piste : la frontière dans le plus grand trou de chaque accord, lissée
            val times = ArrayList<Double>()
            val splits = ArrayList<Int>()
            val ev = song.events
            var k = 0
            var prev = 60
            while (k < ev.size) {
                val e = ev[k]
                if (e.part != userPart || (e.status and 0xF0) != 0x90 || e.d2 == 0) { k++; continue }
                val group = ArrayList<Int>()
                var j = k
                while (j < ev.size && ev[j].time < e.time + 0.06) {
                    val g = ev[j]
                    if (g.part == userPart && (g.status and 0xF0) == 0x90 && g.d2 > 0) group.add(g.d1)
                    j++
                }
                group.sort()
                var split = prev
                if (group.size >= 2) {
                    var bestGap = 0
                    for (i in 1 until group.size) {
                        val gap = group[i] - group[i - 1]
                        val mid = (group[i] + group[i - 1] + 1) / 2
                        // un trou d'au moins une quinte, pas trop loin du milieu du clavier
                        if (gap >= 7 && gap > bestGap && mid in 48..72) { bestGap = gap; split = group[i] }
                    }
                    if (bestGap == 0) split = if (group.first() >= 60) minOf(prev, group.first()) else if (group.last() < 60) maxOf(prev, group.last() + 1) else 60
                } else {
                    // une note seule garde la frontière d'avant
                    split = prev
                }
                split = split.coerceIn(48, 72)
                if (split != prev || times.isEmpty()) { times.add(e.time); splits.add(split) }
                prev = split
                k = j
            }
            return Hands(userPart, hand, -1, -1, times.toDoubleArray(), splits.toIntArray())
        }

        private fun averagePitch(song: Song): DoubleArray {
            val sum = DoubleArray(song.parts.size)
            val n = IntArray(song.parts.size)
            for (e in song.events) if ((e.status and 0xF0) == 0x90 && e.d2 > 0 && e.part in sum.indices) { sum[e.part] += e.d1.toDouble(); n[e.part]++ }
            return DoubleArray(sum.size) { if (n[it] > 0) sum[it] / n[it] else 60.0 }
        }
    }
}
