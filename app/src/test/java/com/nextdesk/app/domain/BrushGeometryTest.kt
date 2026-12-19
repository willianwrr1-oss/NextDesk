package com.nextdesk.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrushGeometryTest {
    private val pts = floatArrayOf(0f, 0f, 10f, 0f, 20f, 5f, 30f, 5f)

    @Test fun uniformBrushKeepsWidth() {
        val w = BrushGeometry.widths(BrushType.BALLPOINT, pts, null, 3f)
        assertTrue(w.all { it == 3f })
        assertEquals(4, w.size)
    }

    @Test fun pressureMakesFountainThicker() {
        val soft = BrushGeometry.widths(BrushType.FOUNTAIN, pts, floatArrayOf(.1f, .1f, .1f, .1f), 3f)
        val hard = BrushGeometry.widths(BrushType.FOUNTAIN, pts, floatArrayOf(1f, 1f, 1f, 1f), 3f)
        assertTrue(hard.last() > soft.last())
    }

    @Test fun outlineHasTwoSidesPerPoint() {
        val w = BrushGeometry.widths(BrushType.BRUSH, pts, null, 3f)
        assertEquals(pts.size * 2, BrushGeometry.outline(pts, w).size)
    }

    @Test fun nibQuadsEightNumbersPerSegment() {
        assertEquals(3 * 8, BrushGeometry.nibQuads(pts, 6f).size)
    }

    @Test fun nibIsThinAlongItsAngleAndThickAcross() {
        val along = BrushGeometry.nibQuads(floatArrayOf(0f, 0f, 10f, -10f), 6f)
        val across = BrushGeometry.nibQuads(floatArrayOf(0f, 0f, 10f, 10f), 6f)
        fun area(q: FloatArray): Float {
            var s = 0f
            for (i in 0 until 4) { val j = (i + 1) % 4; s += q[i * 2] * q[j * 2 + 1] - q[j * 2] * q[i * 2 + 1] }
            return kotlin.math.abs(s) / 2f
        }
        assertTrue(area(across) > area(along) * 5f)
    }

    @Test fun cleanPressureDropsUselessData() {
        assertNull(BrushGeometry.cleanPressure(floatArrayOf(1f, 1f, 1f), 3))
        assertNull(BrushGeometry.cleanPressure(floatArrayOf(.5f, .6f), 3))
        assertEquals(3, BrushGeometry.cleanPressure(floatArrayOf(.2f, .5f, .9f), 3)?.size)
    }

    @Test fun unknownBrushKeyFallsBack() {
        assertEquals(BrushType.BALLPOINT, BrushType.fromKey("??"))
        assertEquals(BrushType.HIGHLIGHTER, BrushType.fromKey(null, true))
    }
}

class BrushExtrasTest {
    @Test fun sprayIsRepeatableAndBounded() {
        val p = floatArrayOf(0f, 0f, 40f, 0f)
        val a = BrushGeometry.sprayDots(p, 10f)
        val b = BrushGeometry.sprayDots(p, 10f)
        assertTrue(a.contentEquals(b))
        assertEquals(0, a.size % 3)
        var i = 0
        while (i < a.size) { assertTrue(a[i] in -11f..51f && a[i + 1] in -11f..11f); i += 3 }
    }

    @Test fun stabilizeKeepsEndsAndSmooths() {
        val p = floatArrayOf(0f, 0f, 10f, 10f, 20f, 0f, 30f, 10f, 40f, 0f)
        val s = BrushGeometry.stabilize(p, 0.8f)
        assertEquals(0f, s[0], 0f); assertEquals(40f, s[8], 0f)
        assertTrue(s[3] < 10f)
        assertTrue(BrushGeometry.stabilize(p, 0f) === p)
    }

    @Test fun hsvRoundTrip() {
        val c = ColorMath.hsvToArgb(210f, 0.6f, 0.8f, 0.5f)
        val h = ColorMath.argbToHsv(c)
        assertEquals(210f, h[0], 1.5f); assertEquals(0.6f, h[1], 0.02f); assertEquals(0.8f, h[2], 0.02f); assertEquals(0.5f, h[3], 0.01f)
    }

    @Test fun hexParsing() {
        assertEquals(0xFFFF0000.toInt(), ColorMath.parseHex("#f00"))
        assertEquals(0x80123456.toInt(), ColorMath.parseHex("123456", 0x80))
        assertNull(ColorMath.parseHex("zzz"))
        assertEquals("#FF0000", ColorMath.toHex(0xFFFF0000.toInt()))
    }

    @Test fun presetsRoundTripAndIgnoreGarbage() {
        val l = listOf(PenPreset(BrushType.NEON, 0xFF00FF00.toInt(), 3.5f), PenPreset(BrushType.CRAYON, 0xFF111111.toInt(), 6f))
        assertEquals(l, PenPreset.decode(PenPreset.encode(l)))
        assertEquals(0, PenPreset.decode("lixo;a:b").size)
        assertEquals(listOf(1, 2), PenPreset.decodeColors("1,x,2"))
    }
}
