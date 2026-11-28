package com.pianoorchestra.library

import com.pianoorchestra.player.Json
import java.io.File

/**
 * Les favoris et les listes de Bermet (« à travailler », « pour Noël »…), repris des favoris et setlists de Riffmaker.
 * Rangés dans le dossier des morceaux, dans « listes.lists.json » : la sauvegarde .zip et l'échange avec
 * l'ordinateur les emportent avec le reste. Un morceau est désigné par son identifiant dans la bibliothèque.
 */
class Lists(private val dir: File) {

    class Named(val name: String, val ids: MutableList<String>)

    private val file get() = File(dir, FILE)
    private val favorites = LinkedHashSet<String>()
    private val lists = ArrayList<Named>()
    /** Change à chaque modification (pour rafraîchir l'écran). */
    var version = 0
        private set

    init { load() }

    @Synchronized fun isFavorite(id: String) = id in favorites
    @Synchronized fun favorites(): List<String> = favorites.toList()
    @Synchronized fun toggleFavorite(id: String) { if (!favorites.remove(id)) favorites.add(id); save() }

    @Synchronized fun names(): List<String> = lists.map { it.name }
    @Synchronized fun ids(name: String): List<String> = lists.firstOrNull { it.name == name }?.ids?.toList() ?: emptyList()
    @Synchronized fun contains(name: String, id: String) = lists.firstOrNull { it.name == name }?.ids?.contains(id) == true
    @Synchronized fun listsOf(id: String): List<String> = lists.filter { id in it.ids }.map { it.name }

    /** Une nouvelle liste ; renvoie son nom (rendu unique : « Noël », « Noël 2 »…). */
    @Synchronized fun create(name: String): String {
        val base = name.trim().ifBlank { "Liste" }.take(40)
        var n = base
        var k = 2
        while (lists.any { it.name.equals(n, ignoreCase = true) }) n = "$base ${k++}"
        lists.add(Named(n, ArrayList()))
        save()
        return n
    }

    @Synchronized fun rename(old: String, new: String): String {
        val l = lists.firstOrNull { it.name == old } ?: return old
        val clean = new.trim().take(40)
        if (clean.isBlank() || lists.any { it !== l && it.name.equals(clean, ignoreCase = true) }) return old
        lists[lists.indexOf(l)] = Named(clean, l.ids)
        save()
        return clean
    }

    @Synchronized fun delete(name: String) { lists.removeAll { it.name == name }; save() }

    @Synchronized fun toggle(name: String, id: String) {
        val l = lists.firstOrNull { it.name == name } ?: return
        if (!l.ids.remove(id)) l.ids.add(id)
        save()
    }

    /** Monter ou descendre un morceau dans une liste (l'ordre du concert ou du travail). */
    @Synchronized fun move(name: String, id: String, by: Int) {
        val l = lists.firstOrNull { it.name == name } ?: return
        val i = l.ids.indexOf(id)
        val j = i + by
        if (i < 0 || j !in l.ids.indices) return
        l.ids.removeAt(i)
        l.ids.add(j, id)
        save()
    }

    /** Un morceau renommé ou supprimé : on suit le changement. */
    @Synchronized fun forget(id: String) {
        favorites.remove(id)
        for (l in lists) l.ids.remove(id)
        save()
    }

    @Synchronized fun reload() { load(); version++ }

    private fun load() {
        favorites.clear(); lists.clear()
        val m = runCatching { Json.parse(file.readText()) as? Map<*, *> }.getOrNull() ?: return
        (m["favoris"] as? List<*>)?.forEach { (it as? String)?.let(favorites::add) }
        (m["listes"] as? List<*>)?.forEach { x ->
            val o = x as? Map<*, *> ?: return@forEach
            val n = o["nom"] as? String ?: return@forEach
            lists.add(Named(n, (o["morceaux"] as? List<*>)?.mapNotNull { it as? String }?.toMutableList() ?: ArrayList()))
        }
    }

    private fun save() {
        version++
        val text = buildString {
            append("{\"format\":\"piano-orchestra-listes\",\"version\":1,\n\"favoris\":[")
            append(favorites.joinToString(",") { q(it) })
            append("],\n\"listes\":[")
            append(lists.joinToString(",\n") { l -> "{\"nom\":${q(l.name)},\"morceaux\":[${l.ids.joinToString(",") { q(it) }}]}" })
            append("]}\n")
        }
        val tmp = File(dir, ".$FILE.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file)) { file.writeText(text); tmp.delete() }
    }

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
        const val FILE = "listes.lists.json"
    }
}
