package com.pianoorchestra.library

import com.pianoorchestra.player.Json
import com.pianoorchestra.player.Report
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Les progrès de Bermet : étoiles et séances de chaque morceau, passages à revoir, temps joué par jour.
 * Rangés dans le dossier des morceaux (« progres.lists.json ») : la sauvegarde .zip les emporte avec le reste.
 */
class Progress(private val dir: File) {

    class Session(val time: Long, val accuracy: Int, val stars: Int, val tempo: Double, val seconds: Double)

    /** Un passage à revoir : mesures [firstBar]..[lastBar], raté [misses] fois, réussi [ok] fois depuis. */
    class Point(val firstBar: Int, val lastBar: Int, val start: Double, val end: Double,
                var misses: Int, var ok: Int, var seen: Long)

    class Piece(var title: String) {
        var stars = 0
        var accuracy = 0
        var plays = 0
        var last = 0L
        val sessions = ArrayList<Session>()
        val points = ArrayList<Point>()
    }

    /** Un enregistrement de Bermet et son bilan (s'il y en a un). */
    class Take(val id: String, val title: String, val time: Long, val accuracy: Int, val stars: Int, val songId: String)

    private val file get() = File(dir, FILE)
    private val takes = ArrayList<Take>()
    private val pieces = LinkedHashMap<String, Piece>()
    private val days = LinkedHashMap<String, Double>()
    var version = 0
        private set

    init { load() }

    @Synchronized fun stars(id: String): Int = pieces[id]?.stars ?: 0
    @Synchronized fun piece(id: String): Piece? = pieces[id]
    @Synchronized fun played(id: String): Boolean = (pieces[id]?.plays ?: 0) > 0

    /** Tous les passages à revoir, les plus ratés et les plus récents d'abord. */
    @Synchronized fun toReview(): List<Pair<String, Point>> =
        pieces.flatMap { (id, p) -> p.points.map { id to it } }
            .sortedWith(compareByDescending<Pair<String, Point>> { it.second.misses }.thenByDescending { it.second.seen })

    @Synchronized fun title(id: String): String? = pieces[id]?.title

    /** Les morceaux joués, les plus récents d'abord (sans les déchiffrages, comptés à part). */
    @Synchronized fun playedPieces(): List<Pair<String, Piece>> =
        pieces.entries.filter { it.value.plays > 0 }.map { it.key to it.value }.sortedByDescending { it.second.last }

    /** Les minutes jouées par semaine (du lundi au dimanche), les [n] dernières, la plus ancienne d'abord. */
    @Synchronized fun weeks(n: Int, now: Long = System.currentTimeMillis()): List<Pair<Long, Int>> {
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = now
        cal.firstDayOfWeek = java.util.Calendar.MONDAY
        cal.set(java.util.Calendar.HOUR_OF_DAY, 12)
        while (cal.get(java.util.Calendar.DAY_OF_WEEK) != java.util.Calendar.MONDAY) cal.add(java.util.Calendar.DAY_OF_MONTH, -1)
        val out = ArrayList<Pair<Long, Int>>()
        cal.add(java.util.Calendar.DAY_OF_MONTH, -7 * (n - 1))
        repeat(n) {
            val start = cal.timeInMillis
            var sec = 0.0
            repeat(7) { sec += days[day(cal.timeInMillis)] ?: 0.0; cal.add(java.util.Calendar.DAY_OF_MONTH, 1) }
            out.add(start to (sec / 60).toInt())
        }
        return out
    }

    /** Minutes jouées en tout. */
    @Synchronized fun totalMinutes(): Int = (days.values.sum() / 60).toInt()

    /** Toutes les étoiles gagnées (la meilleure de chaque morceau). */
    @Synchronized fun totalStars(): Int = pieces.values.sumOf { it.stars }

    /** Ses enregistrements, les plus récents d'abord. */
    @Synchronized fun takes(): List<Take> = takes.sortedByDescending { it.time }

    /** Garde le bilan d'un enregistrement. */
    @Synchronized fun attachTake(t: Take) {
        takes.removeAll { it.id == t.id }
        takes.add(t)
        while (takes.size > 200) takes.remove(takes.minByOrNull { it.time }!!)
        save()
    }

    @Synchronized fun forgetTake(id: String) { if (takes.removeAll { it.id == id }) save() }

    /** Minutes jouées aujourd'hui. */
    @Synchronized fun minutesToday(now: Long = System.currentTimeMillis()): Int = ((days[day(now)] ?: 0.0) / 60).toInt()

    /** Jours d'affilée où elle a joué (aujourd'hui compris s'il a déjà joué, sinon jusqu'à hier). */
    @Synchronized fun streak(now: Long = System.currentTimeMillis()): Int {
        var n = 0
        var t = now
        if ((days[day(t)] ?: 0.0) <= 0) t -= DAY
        while ((days[day(t)] ?: 0.0) > 0) { n++; t -= DAY }
        return n
    }

    /** Ajoute un bilan : meilleures étoiles, séance, passages ratés et passages enfin réussis. */
    @Synchronized fun record(id: String, title: String, r: Report, now: Long = System.currentTimeMillis()) {
        val p = pieces.getOrPut(id) { Piece(title) }
        p.title = title
        p.plays++
        p.last = maxOf(p.last, now)
        p.stars = maxOf(p.stars, r.stars)
        p.accuracy = maxOf(p.accuracy, r.accuracy)
        p.sessions.add(Session(now, r.accuracy, r.stars, r.tempo, r.seconds))
        while (p.sessions.size > 30) p.sessions.removeAt(0)
        // passages réussis : deux fois sans faute et ils disparaissent
        val it = p.points.iterator()
        while (it.hasNext()) {
            val pt = it.next()
            val covered = (pt.firstBar..pt.lastBar).all { b -> b in r.cleanBars }
            if (covered) { pt.ok++; if (pt.ok >= 2) it.remove() }
        }
        // passages ratés : ajoutés, ou comptés une fois de plus s'ils chevauchent un passage connu
        for (s in r.weak) {
            val same = p.points.firstOrNull { s.firstBar <= it.lastBar && s.lastBar >= it.firstBar }
            if (same != null) {
                p.points.remove(same)
                p.points.add(Point(minOf(same.firstBar, s.firstBar), maxOf(same.lastBar, s.lastBar),
                    minOf(same.start, s.start), maxOf(same.end, s.end), same.misses + 1, 0, now))
            } else p.points.add(Point(s.firstBar, s.lastBar, s.start, s.end, 1, 0, now))
        }
        while (p.points.size > 6) p.points.remove(p.points.minByOrNull { it.seen }!!)
        days[day(now)] = (days[day(now)] ?: 0.0) + r.seconds
        save()
    }

    /** Oublier un passage (elle le juge acquis). */
    @Synchronized fun dismiss(id: String, pt: Point) { pieces[id]?.points?.remove(pt); save() }

    @Synchronized fun reload() { load(); version++ }

    private fun day(t: Long) = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(t))

    private fun load() {
        pieces.clear(); days.clear(); takes.clear()
        val m = runCatching { Json.parse(file.readText()) as? Map<*, *> }.getOrNull() ?: return
        (m["morceaux"] as? Map<*, *>)?.forEach { (k, v) ->
            val id = k as? String ?: return@forEach
            val o = v as? Map<*, *> ?: return@forEach
            val p = Piece(o["titre"] as? String ?: id)
            p.stars = (o["etoiles"] as? Double)?.toInt() ?: 0
            p.accuracy = (o["precision"] as? Double)?.toInt() ?: 0
            p.plays = (o["fois"] as? Double)?.toInt() ?: 0
            p.last = (o["dernier"] as? Double)?.toLong() ?: 0
            (o["seances"] as? List<*>)?.forEach { x ->
                val s = x as? Map<*, *> ?: return@forEach
                p.sessions.add(Session((s["t"] as? Double)?.toLong() ?: 0, (s["p"] as? Double)?.toInt() ?: 0,
                    (s["e"] as? Double)?.toInt() ?: 0, s["v"] as? Double ?: 1.0, s["d"] as? Double ?: 0.0))
            }
            (o["passages"] as? List<*>)?.forEach { x ->
                val s = x as? Map<*, *> ?: return@forEach
                p.points.add(Point((s["a"] as? Double)?.toInt() ?: 1, (s["b"] as? Double)?.toInt() ?: 1,
                    s["s"] as? Double ?: 0.0, s["f"] as? Double ?: 0.0, (s["n"] as? Double)?.toInt() ?: 1,
                    (s["ok"] as? Double)?.toInt() ?: 0, (s["t"] as? Double)?.toLong() ?: 0))
            }
            pieces[id] = p
        }
        (m["jours"] as? Map<*, *>)?.forEach { (k, v) -> if (k is String && v is Double) days[k] = v }
        (m["prises"] as? List<*>)?.forEach { x ->
            val t = x as? Map<*, *> ?: return@forEach
            takes.add(Take(t["id"] as? String ?: return@forEach, t["titre"] as? String ?: "", (t["t"] as? Double)?.toLong() ?: 0,
                (t["p"] as? Double)?.toInt() ?: 0, (t["e"] as? Double)?.toInt() ?: 0, t["morceau"] as? String ?: ""))
        }
    }

    private fun save() {
        version++
        val text = buildString {
            append("{\"format\":\"piano-orchestra-progres\",\"version\":1,\n\"morceaux\":{")
            append(pieces.entries.joinToString(",\n") { (id, p) ->
                "${q(id)}:{\"titre\":${q(p.title)},\"etoiles\":${p.stars},\"precision\":${p.accuracy},\"fois\":${p.plays},\"dernier\":${p.last}," +
                    "\"seances\":[" + p.sessions.joinToString(",") { "{\"t\":${it.time},\"p\":${it.accuracy},\"e\":${it.stars},\"v\":${num(it.tempo)},\"d\":${num(it.seconds)}}" } + "]," +
                    "\"passages\":[" + p.points.joinToString(",") { "{\"a\":${it.firstBar},\"b\":${it.lastBar},\"s\":${num(it.start)},\"f\":${num(it.end)},\"n\":${it.misses},\"ok\":${it.ok},\"t\":${it.seen}}" } + "]}"
            })
            append("},\n\"jours\":{")
            append(days.entries.toList().takeLast(400).joinToString(",") { "${q(it.key)}:${num(it.value)}" })
            append("},\n\"prises\":[")
            append(takes.joinToString(",") { "{\"id\":${q(it.id)},\"titre\":${q(it.title)},\"t\":${it.time},\"p\":${it.accuracy},\"e\":${it.stars},\"morceau\":${q(it.songId)}}" })
            append("]}\n")
        }
        val tmp = File(dir, ".$FILE.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file)) { file.writeText(text); tmp.delete() }
    }

    private fun num(d: Double) = String.format(Locale.ROOT, "%.3f", d)

    private fun q(s: String) = buildString {
        append('"')
        for (ch in s) when {
            ch == '"' -> append("\\\"")
            ch == '\\' -> append("\\\\")
            ch < ' ' -> append(String.format("\\u%04x", ch.code))
            else -> append(ch)
        }
        append('"')
    }

    companion object {
        /** Finit par « .lists.json » comme les listes : l'échange et la sauvegarde le traitent pareil. */
        const val FILE = "progres.lists.json"
        private const val DAY = 86_400_000L
    }
}
