package com.pianoorchestra.player

/** Quelles pistes jouent à un instant donné (pour allumer leur numéro dans la liste des pistes). */
class TrackActivity(song: Song, private val window: Double = 0.35) {
    private val starts: Array<DoubleArray>
    private val ends: Array<DoubleArray>

    init {
        val n = song.parts.size
        val on = Array(n) { ArrayList<Double>() }
        val off = Array(n) { ArrayList<Double>() }
        val open = HashMap<Int, ArrayDeque<Double>>()
        for (e in song.events) {
            if (e.part !in 0 until n) continue
            val k = e.status and 0xF0
            val key = e.part * 128 + e.d1
            if (k == 0x90 && e.d2 > 0) open.getOrPut(key) { ArrayDeque() }.addLast(e.time)
            else if (k == 0x80 || (k == 0x90 && e.d2 == 0)) {
                val s = open[key]?.removeFirstOrNull() ?: continue
                on[e.part].add(s); off[e.part].add(e.time)
            }
        }
        for ((key, q) in open) for (s in q) { on[key / 128].add(s); off[key / 128].add(s + window) }
        starts = Array(n) { i -> val idx = on[i].indices.sortedBy { on[i][it] }; DoubleArray(idx.size) { on[i][idx[it]] } }
        ends = Array(n) { i -> val idx = on[i].indices.sortedBy { on[i][it] }; DoubleArray(idx.size) { off[i][idx[it]] } }
    }

    /** La piste [part] fait-elle entendre une note à [time] ? (une note brève reste allumée [window] s) */
    fun isActive(part: Int, time: Double): Boolean {
        val st = starts.getOrNull(part) ?: return false
        val en = ends[part]
        // la dernière note commencée avant time, et quelques précédentes (accords, notes tenues)
        var lo = 0; var hi = st.size
        while (lo < hi) { val m = (lo + hi) / 2; if (st[m] <= time) lo = m + 1 else hi = m }
        var i = lo - 1
        var look = 0
        while (i >= 0 && look < 16) {
            if (maxOf(en[i], st[i] + window) >= time) return true
            i--; look++
        }
        return false
    }
}

/** Un nom de piste lisible, ou null s'il est vide ou sans intérêt (« Track 3 », « Untitled »…). */
fun cleanTrackName(raw: String): String? {
    val t = raw.replace(Regex("[\\u0000-\\u001f]"), "").trim()
    if (t.isEmpty()) return null
    if (Regex("(?i)^(track|piste|spur|traccia|pista|untitled|sans titre|tr)\\s*\\d*$").matches(t)) return null
    if (Regex("^\\d+$").matches(t)) return null
    return t.take(40)
}
