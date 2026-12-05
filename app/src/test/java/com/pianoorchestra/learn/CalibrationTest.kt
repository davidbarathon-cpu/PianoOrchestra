package com.pianoorchestra.learn

import com.pianoorchestra.player.Song
import org.junit.Assert.*
import org.junit.Test

class CalibrationTest {
    @Test fun leMorceauDeCalibrage() {
        val s = Song.parse(Calibration.midi(), "c")
        val piano = s.parts.first { it.name == "Piano" }
        assertEquals(Calibration.NOTES, piano.noteCount)
        assertTrue(s.parts.any { it.isDrums })
    }

    @Test fun laMedianeIgnoreLesAccidents() {
        val exp = (0 until 8).map { doubleArrayOf(it * 0.667, 60.0) }
        // 40 ms de retard, une note ratée très en retard, une note oubliée
        val played = exp.take(7).mapIndexed { i, e -> doubleArrayOf(e[0] + (if (i == 3) 0.45 else 0.04), 60.0) }
        assertEquals(0.04, Calibration.offset(exp, played)!!, 1e-9)
        assertNull(Calibration.offset(exp, played.take(3)))
    }
}
