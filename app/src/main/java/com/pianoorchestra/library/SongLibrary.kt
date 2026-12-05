package com.pianoorchestra.library

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.pianoorchestra.player.Song
import java.io.File

/**
 * La bibliothèque, entièrement sur la tablette (rien ne passe par internet) :
 * les morceaux fournis avec l'application et ceux que Bermet importe.
 */
class SongLibrary(private val context: Context) {

    class Entry(
        val id: String,
        val titleFr: String,
        val titleRu: String,
        val styleFr: String,
        val styleRu: String,
        val asset: String? = null,
        val file: File? = null,
    ) {
        val builtIn: Boolean get() = asset != null
        /** Partition (Guitar Pro, MusicXML) plutôt que fichier MIDI. */
        val isPdf: Boolean get() = (asset ?: file?.name ?: "").lowercase().endsWith(".pdf")
        /** Une chanson de répétition : son carnet (+ le son du groupe et la partition à côté). */
        val isCarnet: Boolean get() = (file?.name ?: "").lowercase().endsWith(Carnet.SUFFIX)
        val isScore: Boolean get() = (asset ?: file?.name ?: "").substringAfterLast('.').lowercase() in SCORE_EXT
        fun title(lang: String) = if (lang == "ru") titleRu else titleFr
        fun style(lang: String) = if (lang == "ru") styleRu else styleFr
    }

    private val dir = File(context.filesDir, "songs").apply { mkdirs() }
    val songsDir: File get() = dir

    val builtIn = listOf(
        Entry("01_ballade", "Ballade en do", "Баллада в до мажоре", "Ballade", "Баллада", asset = "songs/01_ballade.mid"),
        Entry("02_pop_rock", "Pop rock en sol", "Поп-рок в соль мажоре", "Pop rock", "Поп-рок", asset = "songs/02_pop_rock.mid"),
        Entry("03_acoustique", "Balade acoustique en ré", "Акустика в ре мажоре", "Acoustique", "Акустика", asset = "songs/03_acoustique.mid"),
        Entry("04_soul", "Soul en fa", "Соул в фа мажоре", "Soul", "Соул", asset = "songs/04_soul.mid"),
        Entry("05_blues", "Blues en la", "Блюз в ля мажоре", "Blues", "Блюз", asset = "songs/05_blues.mid"),
        Entry("06_cinematique", "Thème de film en la mineur", "Киномузыка в ля миноре", "Musique de film", "Киномузыка", asset = "songs/06_cinematique.mid"),
    )

    /** Les mêmes morceaux, en partition (Guitar Pro écrit par Riffmaker) : mélodie, guitare, basse, batterie. */
    val builtInScores = builtIn.map { e ->
        Entry(e.id + "_gp", e.titleFr, e.titleRu, "Partition · " + e.styleFr, "Ноты · " + e.styleRu,
            asset = e.asset!!.removeSuffix(".mid") + ".gp5")
    }

    fun imported(): List<Entry> =
        (dir.listFiles { f -> f.extension.lowercase() in MIDI_EXT + SCORE_EXT + "pdf" } ?: emptyArray())
            .sortedByDescending { it.lastModified() }
            .map { f ->
                val name = f.nameWithoutExtension.replace('_', ' ')
                val kind = if (f.extension.lowercase() == "pdf") "PDF" else if (f.extension.lowercase() in SCORE_EXT) {
                    if (f.extension.lowercase().startsWith("gp")) "Guitar Pro" else "MusicXML"
                } else "MIDI"
                Entry("file:" + f.name, name, name, kind, kind, file = f)
            }

    /** Les chansons de répétition envoyées par Riffmaker (un carnet chacune). */
    fun carnets(): List<Entry> =
        (dir.listFiles { f -> f.name.lowercase().endsWith(Carnet.SUFFIX) } ?: emptyArray())
            .sortedBy { it.name.lowercase() }
            .map { f ->
                val c = runCatching { Carnet.parse(f.readText()) }.getOrNull()
                val name = c?.title?.ifBlank { null } ?: f.name.dropLast(Carnet.SUFFIX.length)
                val list = c?.list?.ifBlank { null } ?: "Répétition"
                Entry("file:" + f.name, name, name, "$list · ${c?.sections?.size ?: 0} parties",
                    "${if (list == "Concert") "Концерт" else "Репетиция"} · ${c?.sections?.size ?: 0} частей", file = f)
            }

    fun carnet(e: Entry): Carnet? = e.file?.let { runCatching { Carnet.parse(it.readText()) }.getOrNull() }

    /** Un fichier rangé à côté du carnet (le son du groupe, la partition). */
    fun sibling(name: String?): File? = name?.let { File(dir, it).takeIf { f -> f.isFile } }

    fun entryFor(f: File?): Entry? = f?.let { file -> imported().firstOrNull { it.file == file } }

    /** Les leçons et les partitions écrites à la volée : ouvrables comme les autres, mais hors de « Mes morceaux ». */
    private val extra = java.util.concurrent.ConcurrentHashMap<String, Entry>()

    fun all(): List<Entry> = carnets() + imported() + builtIn + builtInScores + extra.values

    fun register(e: Entry) { extra[e.id] = e }

    /** Les leçons : leur fichier MIDI est écrit dans le cache au premier lancement. */
    fun registerLessons(cache: File) {
        val d = File(cache, "lessons").apply { mkdirs() }
        for (l in com.pianoorchestra.learn.Lessons.all) {
            val f = File(d, l.id + ".mid")
            runCatching { f.writeBytes(com.pianoorchestra.learn.Lessons.midi(l)) }
            register(Entry(l.entryId, l.titleFr, l.titleRu, "Cours", "Урок", file = f))
        }
    }

    /** Un déchiffrage tout neuf : son fichier MIDI et sa partition, prêts à ouvrir. Renvoie l'entrée de la partition. */
    fun registerSight(level: Int, seed: Int, lang: String, cache: File): Entry {
        val l = com.pianoorchestra.learn.SightReading.lesson(level, seed)
        val d = File(cache, "sight").apply { mkdirs() }
        val f = File(d, "${l.id}.mid")
        val bytes = com.pianoorchestra.learn.Lessons.midi(l)
        f.writeBytes(bytes)
        val e = Entry("sight:$level:$seed", l.titleFr, l.titleRu, "Déchiffrage", "Чтение с листа", file = f)
        register(e)
        return scoreOf(e, Song.parse(bytes, l.title(lang)), lang, cache, com.pianoorchestra.learn.SightReading.fifthsOf(level, seed))
    }

    /** La partition (MusicXML) d'un morceau MIDI, écrite dans le cache. */
    fun scoreOf(e: Entry, song: Song, lang: String, cache: File, fifths: Int? = null): Entry {
        val d = File(cache, "scores").apply { mkdirs() }
        val f = File(d, e.id.replace(Regex("[^A-Za-z0-9_.-]"), "_") + ".musicxml")
        val parts = song.parts.filter { !it.isDrums && it.noteCount > 0 && it.name != com.pianoorchestra.player.Simplify.REST_NAME }.map { it.index }
        f.writeText(com.pianoorchestra.player.ScoreWriter.musicXml(song, e.title(lang), parts, fifths))
        val entry = Entry("score:" + e.id, e.titleFr, e.titleRu, "Partition", "Ноты", file = f)
        register(entry)
        return entry
    }

    /** Le contenu brut d'un morceau (pour la partition). */
    fun bytes(e: Entry): ByteArray = when {
        e.asset != null -> context.assets.open(e.asset).use { it.readBytes() }
        e.file != null -> e.file.readBytes()
        else -> ByteArray(0)
    }

    fun load(e: Entry, lang: String): Song {
        val bytes = when {
            e.asset != null -> context.assets.open(e.asset).use { it.readBytes() }
            e.file != null -> e.file.readBytes()
            else -> error("vide")
        }
        val song = Song.parse(bytes, e.title(lang))
        // la grille d'accords de Riffmaker, si le plan accompagne le morceau
        val plan = when {
            e.asset != null -> runCatching { context.assets.open(e.asset.removeSuffix(".mid") + ".plan.json").use { it.readBytes() } }.getOrNull()
            e.file != null -> File(e.file.parentFile, e.file.nameWithoutExtension + ".plan.json").takeIf { it.exists() }?.readBytes()
            else -> null
        }
        if (plan != null) runCatching { song.attachPlan(String(plan, Charsets.UTF_8)) }
        return song
    }

    /** Range un fichier sous un nom lisible (« Titre », « Titre (2) »…). Renvoie le nom sans extension. */
    fun saveNamed(bytes: ByteArray, title: String, ext: String): String {
        val base = title.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80).ifBlank { "morceau" }
        var name = base
        var k = 2
        while (File(dir, "$name.$ext").exists()) { name = "$base ($k)"; k++ }
        File(dir, "$name.$ext").writeBytes(bytes)
        return name
    }

    /** Garde un enregistrement dans « Mes morceaux ». Renvoie son titre. */
    fun saveRecording(bytes: ByteArray, base: String): String {
        val stamp = java.text.SimpleDateFormat("d MMM HH'h'mm", java.util.Locale.FRANCE).format(java.util.Date())
        var name = "$base - $stamp".replace(Regex("[\\\\/:*?\"<>|]"), "_")
        var f = File(dir, "$name.mid")
        var k = 2
        while (f.exists()) { f = File(dir, "$name ($k).mid"); k++ }
        f.writeBytes(bytes)
        return f.nameWithoutExtension
    }

    /** Envoyer un morceau à une autre app (e-mail, Drive, Riffmaker…). */
    fun shareIntent(e: Entry): android.content.Intent? {
        val f = e.file ?: return null
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.files", f)
        return android.content.Intent(android.content.Intent.ACTION_SEND)
            .setType(when (f.extension.lowercase()) { "pdf" -> "application/pdf"; "mid", "midi" -> "audio/midi"; else -> "application/octet-stream" })
            .putExtra(android.content.Intent.EXTRA_STREAM, uri)
            .putExtra(android.content.Intent.EXTRA_SUBJECT, f.nameWithoutExtension)
            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    /** Le dernier fichier importé (pour l'ouvrir tout de suite). */
    @Volatile var lastImported: File? = null

    /** Copie un fichier (MIDI, MusicXML, Guitar Pro, PDF) choisi ou reçu dans la bibliothèque. Renvoie son titre, ou null. */
    fun import(uri: Uri): String? {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val display = displayName(uri) ?: "morceau"
        var ext = display.substringAfterLast('.', "").lowercase()
        var data = bytes
        // un MusicXML compressé (.mxl, ou un zip sans extension) : on en sort la partition
        val zip = bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        if (ext == "mxl" || (zip && ext !in setOf("gp", "gpx"))) {
            val xml = runCatching { Catalog.unzipMxl(bytes) }.getOrNull()
            // un zip sans partition MusicXML : c'est un Guitar Pro 7/8 (.gp)
            if (xml != null) { data = xml; ext = "musicxml" } else ext = "gp"
        } else if (ext !in SCORE_EXT && ext != "pdf" && bytes.size > 5 && String(bytes, 0, 5, Charsets.US_ASCII) == "%PDF-") {
            ext = "pdf"
        } else if (ext !in SCORE_EXT && ext != "pdf" && String(bytes, 0, minOf(bytes.size, 400), Charsets.UTF_8).contains("score-partwise")) {
            ext = "musicxml"
        } else if (ext !in SCORE_EXT && ext != "pdf" && bytes.size > 4 && String(bytes, 0, 4, Charsets.US_ASCII).let { it == "FICH" || it.startsWith("\u0018FI") }) {
            ext = "gp5"
        }
        if (ext !in SCORE_EXT && ext != "pdf") {
            // MIDI : on vérifie qu'il se lit
            try { Song.parse(bytes, "") } catch (_: Exception) { return null }
            ext = "mid"
        }
        var name = display.substringBeforeLast('.').replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80).ifBlank { "morceau" }
        var f = File(dir, "$name.$ext")
        var k = 2
        while (f.exists()) { f = File(dir, "$name ($k).$ext"); k++ }
        f.writeBytes(data)
        lastImported = f
        return f.nameWithoutExtension
    }

    fun delete(e: Entry) {
        if (e.isCarnet) carnet(e)?.let { c -> sibling(c.audioFile)?.delete() }     // le son du groupe part avec
        e.file?.delete()
    }

    private fun displayName(uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (_: Exception) { uri.lastPathSegment }

    companion object {
        val MIDI_EXT = setOf("mid", "midi", "kar")
        val SCORE_EXT = setOf("gp", "gp3", "gp4", "gp5", "gpx", "xml", "musicxml", "mxl")
    }
}
