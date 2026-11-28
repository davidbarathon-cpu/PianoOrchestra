package com.pianoorchestra.compose

import com.pianoorchestra.band.ChordName

/**
 * Une idée jouée par Bermet en jeu libre (repris de « la suite de ton idée » de Riffmaker) : ses accords,
 * mesure par mesure, et sa mélodie (la main droite), calées sur le tempo du groupe.
 * La tablette en fait un morceau complet : son idée devient le couplet, gardé note pour note.
 */
class Idea(
    val style: String,
    val tempo: Int,
    val beats: Int,
    /** Un accord (ou deux : « C G ») par mesure. */
    val chords: List<String>,
    /** Sa mélodie : mesure depuis 0, temps, durée, hauteur. */
    val melody: List<Plan.Note>,
) {
    val bars: Int get() = chords.size

    companion object {
        /**
         * Depuis les notes jouées (secondes depuis le début de la première mesure) : seules les notes de la
         * main droite (au-dessus de [split]) font la mélodie, calées à la double croche.
         */
        fun fromTake(style: String, tempo: Int, beats: Int, chords: List<String>,
                     notes: List<Triple<Double, Double, Int>>, split: Int): Idea {
            val beat = 60.0 / tempo
            val mel = notes.filter { it.third >= split }.map { (t, len, p) ->
                val b = Math.round(t / beat * 4) / 4.0
                Plan.Note((b / beats).toInt(), b % beats, (Math.round(len / beat * 4) / 4.0).coerceAtLeast(0.25), p)
            }.filter { it.bar < chords.size }
                .distinctBy { Triple(it.bar, it.beat, it.pitch) }
                .sortedWith(compareBy({ it.bar }, { it.beat }))
            // une mélodie, pas des accords : à chaque instant on garde la note du dessus
            val top = mel.groupBy { it.bar to it.beat }.values.map { g -> g.maxBy { it.pitch } }
            return Idea(style, tempo, beats, chords, top)
        }
    }
}

object IdeaComposer {

    private val MAJOR = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    private val MINOR = intArrayOf(0, 2, 3, 5, 7, 8, 10)

    /** La tonalité de l'idée : celle où ses accords sont chez eux (le premier et le dernier comptent double). */
    fun keyOf(idea: Idea): Pair<Int, Boolean> {
        val chords = idea.chords.flatMap { it.split(' ') }.filter { it.isNotBlank() }.mapNotNull { ChordName.parse(it)?.first }
        if (chords.isEmpty()) {
            val pcs = idea.melody.map { Math.floorMod(it.pitch, 12) }
            return (0 until 24).maxBy { k -> val sc = if (k >= 12) MINOR else MAJOR; pcs.count { Math.floorMod(it - k % 12, 12) in sc } }
                .let { it % 12 to (it >= 12) }
        }
        var best = 0 to false
        var bestScore = Double.NEGATIVE_INFINITY
        for (k in 0 until 12) for (minor in listOf(false, true)) {
            val sc = if (minor) MINOR else MAJOR
            var score = 0.0
            chords.forEachIndexed { i, c ->
                val deg = sc.indexOf(Math.floorMod(c.root - k, 12))
                if (deg < 0) { score -= 2; return@forEachIndexed }
                // la qualité attendue sur ce degré (en mineur, le V peut être majeur)
                val third = sc[(deg + 2) % 7] - sc[deg]
                val wantMinor = Math.floorMod(third, 12) == 3
                score += if (c.isMinor == wantMinor || (minor && deg == 4 && !c.isMinor)) 2.0 else 0.5
                if (deg == 0) score += if (i == 0 || i == chords.size - 1) 3.0 else 1.0
            }
            for (n in idea.melody) if (Math.floorMod(n.pitch - k, 12) in sc) score += 0.15
            if (score > bestScore) { bestScore = score; best = k to minor }
        }
        return best
    }

    /** Ses mesures, ramenées à 4, 8, 12 ou 16 (on répète si c'est court, on coupe si c'est trop long). */
    fun verse(idea: Idea): Pair<List<String>, List<Plan.Note>> {
        val n = idea.bars.coerceAtLeast(1)
        val target = when { n <= 4 -> 4; n <= 8 -> 8; n <= 12 -> 12; else -> 16 }
        val chords = List(target) { idea.chords[it % n].ifBlank { idea.chords.firstOrNull { c -> c.isNotBlank() } ?: "" } }
        val notes = ArrayList<Plan.Note>()
        var offset = 0
        while (offset < target) {
            for (x in idea.melody) if (x.bar < n && x.bar + offset < target) notes.add(x.copy(bar = x.bar + offset))
            offset += n
        }
        return chords to notes
    }

    /**
     * Le morceau complet autour de son idée, sans internet : le compositeur écrit le reste dans sa tonalité, son
     * style et son tempo ; ses couplets sont son idée, l'intro reprend ses derniers accords.
     */
    fun compose(idea: Idea, seed: Long, lang: String): Plan {
        val (key, minor) = keyOf(idea)
        val base = Composer.compose(Composer.Request(if (lang == "ru") "моя идея" else "mon idée", idea.style, key, minor, idea.tempo), seed)
        return keep(base, idea).copy(request = if (lang == "ru") "Продолжение моей идеи" else "La suite de mon idée")
    }

    /** Remet son idée, à l'identique, dans un plan (le nôtre ou celui de l'IA en ligne). */
    fun keep(plan: Plan, idea: Idea): Plan {
        val (chords, notes) = verse(idea)
        val hasMelody = notes.isNotEmpty()
        val parts = plan.parts.map { p ->
            when (p.type) {
                "couplet" -> p.copy(bars = chords.size, chords = chords, notes = if (hasMelody) notes else p.notes, melody = true)
                "intro" -> p.copy(bars = 4, chords = chords.takeLast(4), notes = null, melody = false)
                else -> p
            }
        }
        return plan.copy(parts = parts, style = idea.style, tempo = idea.tempo)
    }

    /** Son idée en JSON, pour la donner à l'IA en ligne. */
    fun toJson(idea: Idea): String {
        val (key, minor) = keyOf(idea)
        val (chords, notes) = verse(idea)
        val p = Plan("Idée", idea.style, idea.tempo, key, minor,
            listOf(Plan.Part("couplet", "Couplet", chords.size, chords, 2, notes = notes.ifEmpty { null })))
        return p.toJson()
    }
}
