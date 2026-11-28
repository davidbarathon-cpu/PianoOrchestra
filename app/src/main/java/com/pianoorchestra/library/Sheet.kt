package com.pianoorchestra.library

import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.pianoorchestra.player.Song
import com.pianoorchestra.ui.MusicText
import java.io.File

/**
 * La feuille de secours (reprise de Riffmaker) : une page « accords + indications » par morceau, en PDF,
 * à imprimer ou à garder sur papier si la tablette n'est pas là. Les parties dans l'ordre, quatre mesures par ligne.
 */
object Sheet {

    class Block(val name: String, val bars: List<String>, val notes: List<String> = emptyList())

    /** Depuis un carnet de répétition : ses parties, ses accords et ses indications. */
    fun fromCarnet(c: Carnet, lang: String): Pair<String, List<Block>> {
        val sub = listOfNotNull(c.key.takeIf { it.isNotBlank() }?.let { MusicText.chord(it, lang) },
            "${c.tempo.toInt()} BPM", c.signature.takeIf { it.isNotBlank() }).joinToString(" · ")
        return sub to c.sections.map { s ->
            Block(MusicText.section(s.name, lang), List(s.bars) { s.chords.getOrNull(it) ?: "" }, s.notes)
        }
    }

    /** Depuis un morceau avec sa grille (compositions, morceaux de Riffmaker) ; null s'il n'a pas d'accords. */
    fun fromSong(s: Song, lang: String): Pair<String, List<Block>>? {
        if (s.chords.isEmpty()) return null
        // les débuts de mesure, en suivant les changements de tempo
        val starts = ArrayList<Double>()
        var t = 0.0
        while (t < s.duration - 0.05 && starts.size < 400) { starts.add(t); t += s.beatSecondsAt(t) * s.beatsPerBar }
        fun barChord(b: Int): String {
            val a = starts[b]
            val end = starts.getOrNull(b + 1) ?: s.duration
            val first = s.chordAt(a + 0.02).first?.name ?: ""
            val mid = s.chordAt((a + end) / 2 + 0.02).first?.name ?: ""
            return if (mid.isNotBlank() && mid != first) "$first $mid" else first
        }
        val sections = s.sections.ifEmpty { listOf(Song.Section(s.name, 0.0, s.duration)) }
        val blocks = sections.map { sec ->
            val bars = starts.indices.filter { starts[it] >= sec.start - 0.05 && starts[it] < sec.end - 0.05 }
            Block(MusicText.section(sec.name, lang), bars.map(::barChord))
        }.filter { it.bars.isNotEmpty() }
        return "${s.bpm} BPM · ${s.beatsPerBar}/4" to blocks
    }

    /** Écrit le PDF (A4) dans [file]. */
    fun write(file: File, title: String, subtitle: String, blocks: List<Block>, lang: String, footer: String) {
        val doc = PdfDocument()
        val w = 595; val h = 842; val margin = 44f
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 24f; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); color = Color.rgb(30, 28, 60) }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f; color = Color.rgb(110, 108, 140) }
        val secP = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 14f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(30, 28, 60) }
        val chordP = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 15f; typeface = Typeface.DEFAULT_BOLD; color = Color.BLACK }
        val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 8f; color = Color.rgb(150, 150, 170) }
        val noteP = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC); color = Color.rgb(70, 70, 100) }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f; color = Color.rgb(190, 188, 210) }
        val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(201, 160, 82) }
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        fun newPage() {
            page?.let { p -> p.canvas.drawText("$footer · ${pageNo}", margin, h - 24f, numP); doc.finishPage(p) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create())
            y = margin
            if (pageNo == 1) {
                page!!.canvas.drawText(title, margin, y + 22f, titleP)
                y += 40f
                if (subtitle.isNotBlank()) { page!!.canvas.drawText(subtitle, margin, y, subP); y += 22f }
            } else {
                page!!.canvas.drawText(title, margin, y + 10f, subP)
                y += 26f
            }
        }
        newPage()
        val cellW = (w - 2 * margin) / 4
        val cellH = 34f
        var barNo = 1
        for (b in blocks) {
            val rows = (b.bars.size + 3) / 4
            val need = 30f + rows * cellH + b.notes.size * 15f
            if (y + minOf(need, 30f + cellH * 2) > h - 50f) newPage()
            val c = page!!.canvas
            c.drawRect(margin, y + 2f, margin + 4f, y + 18f, accent)
            c.drawText(b.name, margin + 12f, y + 15f, secP)
            c.drawText("(${b.bars.size})", margin + 18f + secP.measureText(b.name), y + 15f, subP)
            y += 26f
            for (r in 0 until rows) {
                if (y + cellH > h - 50f) newPage()
                val cv = page!!.canvas
                for (k in 0 until 4) {
                    val i = r * 4 + k
                    if (i >= b.bars.size) break
                    val x = margin + k * cellW
                    cv.drawRoundRect(RectF(x + 2f, y, x + cellW - 2f, y + cellH - 4f), 6f, 6f, line)
                    cv.drawText("${barNo + i}", x + 7f, y + 10f, numP)
                    val name = b.bars[i].split(' ').filter { it.isNotBlank() }.joinToString("  ") { MusicText.chord(it, lang) }.ifBlank { "%" }
                    var size = 15f
                    chordP.textSize = size
                    while (chordP.measureText(name) > cellW - 16f && size > 8f) { size -= 1f; chordP.textSize = size }
                    cv.drawText(name, x + 10f, y + 24f, chordP)
                }
                y += cellH
            }
            barNo += b.bars.size
            for (n in b.notes) {
                if (y + 15f > h - 50f) newPage()
                page!!.canvas.drawText("— $n", margin + 12f, y + 11f, noteP)
                y += 15f
            }
            y += 14f
        }
        page?.let { p -> p.canvas.drawText("$footer · ${pageNo}", margin, h - 24f, numP); doc.finishPage(p) }
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
    }
}
