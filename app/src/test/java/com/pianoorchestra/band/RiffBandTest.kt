package com.pianoorchestra.band

import com.pianoorchestra.audio.SoundFont
import com.pianoorchestra.audio.Synth
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Le groupe joue un style Riffmaker : intro, parties, break, fin, et aucune note coincée. */
class RiffBandTest {
    private val sf by lazy { SoundFont(File("src/main/assets/sounds.sf2").readBytes()) }

    @Test fun introPartiesBreakFin() {
        for (id in listOf("power_ballade_2", "metal_goth_3", "bossa_2", "jazz_swing_1", "blues_4")) {
            val synth = Synth(sf, 22050)
            val band = Band()
            band.riffLoader = { RiffStyle.parse(it, File("src/main/assets/riffstyles/$it.json").readText()) }
            band.riffTempo[id] = 100
            synth.sequencer = band
            // tout ce que joue le groupe, compté note par note
            val down = HashMap<Int, Int>()
            var ons = 0
            synth.external = { s, a, b ->
                val k = s and 0xF0
                val key = (s and 0x0F) * 128 + a
                if (k == 0x90 && b > 0) { ons++; down[key] = (down[key] ?: 0) + 1 }
                else if (k == 0x80 || k == 0x90) down[key] = maxOf(0, (down[key] ?: 0) - 1)
                else if (k == 0xB0 && a == 123) down.keys.filter { it / 128 == (s and 0x0F) }.forEach { down[it] = 0 }
            }
            val l = FloatArray(512); val r = FloatArray(512)
            band.setStyle("riff:$id")
            var guard = 0
            while (band.currentRiff == null && guard++ < 400) { synth.render(l, r, 512); Thread.sleep(5) }
            assertNotNull(id, band.currentRiff)
            assertEquals("riff:$id", band.state.value.style)
            band.riffPart("intro")
            band.startRecording()
            synth.render(l, r, 512)
            for (x in listOf(45, 48, 52)) band.onLive(0x90, x, 80)       // la mineur : le groupe démarre sur l'intro
            synth.render(l, r, 512)
            assertTrue(id, band.state.value.running)
            val hasIntro = band.currentRiff!!.parts.containsKey("intro")
            if (hasIntro) assertEquals(id, "intro", band.state.value.riffPart)
            val bar = (22050 * 60.0 / 100 * 4).toInt()
            fun bars(n: Double) { var d = 0; while (d < bar * n) { synth.render(l, r, 512); d += 512 } }
            bars(6.5)
            assertTrue("$id joue des notes", ons > 20)
            band.onLive(0x90, 41, 80); band.onLive(0x80, 45, 0)           // fa majeur
            band.riffPart("C")
            assertEquals("C", band.state.value.riffNext ?: "C")
            bars(1.0)
            assertEquals(id, "C", band.state.value.riffPart)
            band.riffPart("break")
            bars(2.0)
            band.ending()
            bars(8.0)
            assertFalse("$id s'arrête après la fin", band.state.value.running)
            // l'enregistrement devient un morceau découpé en parties, comme dans Riffmaker
            var plan: String? = null
            band.stopRecording { c -> plan = c?.planJson }
            synth.render(l, r, 512)
            var w = 0
            while (plan == null && w++ < 200) Thread.sleep(10)
            val p = plan!!
            if (hasIntro) assertTrue("$id intro : $p", p.contains("\"intro\""))
            assertTrue("$id refrain : $p", p.contains("\"refrain\""))
            assertTrue("$id fin : $p", p.contains("\"outro\""))
            synth.render(l, r, 512)
            assertTrue("$id : aucune note coincée ${down.filterValues { it > 0 }.keys}", down.values.all { it == 0 })
        }
    }

    /** Un nouvel accord : les notes tenues de l'accompagnement passent tout de suite dessus (pas à la prochaine attaque). */
    @Test fun lAccompagnementSuitLAccordToutDeSuite() {
        for (id in listOf("riff:power_ballade_2", "riff:bossa_2", "ballade", "pop")) {
            val synth = Synth(sf, 22050)
            val band = Band()
            band.riffLoader = { RiffStyle.parse(it, File("src/main/assets/riffstyles/$it.json").readText()) }
            synth.sequencer = band
            val down = HashMap<Int, Int>()
            synth.external = { st, a, b ->
                val k = st and 0xF0
                val key = (st and 0x0F) * 128 + a
                if (k == 0x90 && b > 0) down[key] = (down[key] ?: 0) + 1
                else if (k == 0x80 || k == 0x90) down[key] = maxOf(0, (down[key] ?: 0) - 1)
                else if (k == 0xB0 && a == 123) down.keys.filter { it / 128 == (st and 0x0F) }.forEach { down[it] = 0 }
            }
            val l = FloatArray(256); val r = FloatArray(256)
            band.setStyle(id)
            var guard = 0
            while (id.startsWith("riff:") && band.currentRiff == null && guard++ < 400) { synth.render(l, r, 256); Thread.sleep(5) }
            synth.render(l, r, 256)
            for (x in listOf(48, 52, 55)) band.onLive(0x90, x, 80)        // do majeur
            repeat(22050 * 3 / 256) { synth.render(l, r, 256) }
            for (x in listOf(48, 52, 55)) band.onLive(0x80, x, 0)
            for (x in listOf(50, 53, 57)) band.onLive(0x90, x, 80)        // ré mineur (aucune note commune), au milieu d'un temps
            repeat(12) { synth.render(l, r, 256) }                        // 0,14 s plus tard : ce qui tient encore a suivi
            val fa = setOf(2, 5, 9)
            val wrong = down.filter { (k, v) -> v > 0 && k / 128 != 9 && (k % 128) % 12 !in fa }.keys.map { "${it / 128}:${it % 128}" }
            assertTrue("$id : encore sur l'ancien accord $wrong", wrong.isEmpty())
            // et le bouton stop ne laisse rien sonner
            repeat(22050 * 2 / 256) { synth.render(l, r, 256) }
            band.startStop()
            repeat(4) { synth.render(l, r, 256) }
            assertTrue("$id : des notes restent après stop ${down.filterValues { it > 0 }.keys}", down.filter { (k, v) -> v > 0 && k / 128 != 9 }.isEmpty())
        }
    }
}
