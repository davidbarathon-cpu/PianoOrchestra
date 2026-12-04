package com.pianoorchestra.player

/**
 * La version facile d'une partie (comme les niveaux de Flowkey, mais pour n'importe quel fichier) :
 * 1 « facile » : à chaque attaque, la note du haut et la basse ; 2 « très facile » : la mélodie seule.
 * Les notes retirées ne disparaissent pas : la tablette les joue (une partie « le reste »), le morceau sonne pareil.
 */
object Simplify {

    /** Cette partie a-t-elle des accords (sinon la version facile ne change rien) ? */
    fun hasChords(song: Song, part: Int): Boolean {
        var onsets = 0
        var multi = 0
        var lastT = -1.0
        var inGroup = 0
        for (e in song.events) {
            if (e.part != part || (e.status and 0xF0) != 0x90 || e.d2 == 0) continue
            if (e.time - lastT > GROUP) {
                if (inGroup >= 2) multi++
                onsets++; inGroup = 1; lastT = e.time
            } else inGroup++
        }
        if (inGroup >= 2) multi++
        return onsets > 0 && multi * 100 / onsets >= 10
    }

    fun simplify(song: Song, part: Int, level: Int): Song {
        if (level <= 0 || part !in song.parts.indices) return song
        val p = song.parts[part]
        val rest = song.parts.size
        val ev = song.events
        // les attaques, regroupées : on choisit les notes gardées
        val keep = HashSet<Int>()                      // index des note-on gardés
        var i = 0
        while (i < ev.size) {
            val e = ev[i]
            if (e.part != part || (e.status and 0xF0) != 0x90 || e.d2 == 0) { i++; continue }
            val group = ArrayList<Int>()
            var j = i
            while (j < ev.size && ev[j].time < e.time + GROUP) {
                val g = ev[j]
                if (g.part == part && (g.status and 0xF0) == 0x90 && g.d2 > 0) group.add(j)
                j++
            }
            val top = group.maxByOrNull { ev[it].d1 }!!
            keep.add(top)
            if (level == 1) {
                val bottom = group.minByOrNull { ev[it].d1 }!!
                if (ev[top].d1 - ev[bottom].d1 >= 7) keep.add(bottom)
            }
            i = j
        }
        // chaque note-off suit sa note-on (dans l'ordre, par hauteur)
        val open = HashMap<Int, ArrayDeque<Boolean>>()
        val out = ArrayList<SongEvent>(ev.size)
        var kept = 0
        var moved = 0
        ev.forEachIndexed { k, e ->
            if (e.part != part) { out.add(e); return@forEachIndexed }
            val kind = e.status and 0xF0
            when {
                kind == 0x90 && e.d2 > 0 -> {
                    val stay = k in keep
                    open.getOrPut(e.d1) { ArrayDeque() }.addLast(stay)
                    if (stay) { out.add(e); kept++ } else { out.add(SongEvent(e.time, rest, e.status, e.d1, e.d2)); moved++ }
                }
                kind == 0x80 || kind == 0x90 -> {
                    val stay = open[e.d1]?.removeFirstOrNull() ?: true
                    out.add(if (stay) e else SongEvent(e.time, rest, e.status, e.d1, e.d2))
                }
                else -> out.add(e)
            }
        }
        if (moved == 0) return song
        val parts = song.parts.map { if (it.index == part) Part(it.index, it.name, it.channel, it.program, kept) else it } +
            Part(rest, REST_NAME, p.channel, p.program, moved)
        return song.copyWith(parts, out)
    }

    const val REST_NAME = "…"          // « … » : la tablette joue le reste de la partie
    private const val GROUP = 0.04
}
