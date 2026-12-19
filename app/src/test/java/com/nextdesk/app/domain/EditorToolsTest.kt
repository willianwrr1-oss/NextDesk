package com.nextdesk.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class EditorToolsTest {
    private fun line(n: Int, x1: Float) = FloatArray(n * 2) { i -> if (i % 2 == 0) x1 * (i / 2) / (n - 1) else 0f }

    @Test fun eraserCutsMiddleOfLine() {
        val pieces = StrokeEraser.cut(line(11, 100f), null, floatArrayOf(50f, 0f), 6f)
        assertEquals(2, pieces.size)
        assertTrue(pieces[0].points.last() >= 0f)
        assertTrue(pieces[0].points[pieces[0].points.size - 2] < 50f)
        assertTrue(pieces[1].points[0] > 50f)
    }

    @Test fun eraserMissLeavesStrokeUntouched() {
        val p = line(11, 100f)
        val pieces = StrokeEraser.cut(p, null, floatArrayOf(50f, 80f), 6f)
        assertEquals(1, pieces.size)
        assertTrue(pieces[0].points === p)
    }

    @Test fun eraserCanRemoveEverythingAndKeepsPressureSize() {
        assertEquals(0, StrokeEraser.cut(line(3, 10f), null, floatArrayOf(5f, 0f), 50f).size)
        val pc = StrokeEraser.cut(line(11, 100f), FloatArray(11) { 0.5f }, floatArrayOf(50f, 0f), 6f)
        pc.forEach { assertEquals(it.points.size / 2, it.pressure!!.size) }
    }

    @Test fun rulerSnapsToFifteenDegrees() {
        val (x, y) = Ruler.snapEnd(0f, 0f, 100f, 4f)
        assertEquals(100f, x, 1f); assertEquals(0f, y, 1f)
        val (a, b) = Ruler.snapEnd(0f, 0f, 70f, 72f)
        assertEquals(a, b, 3f)
    }

    @Test fun recognizesLine() {
        val r = ShapeRecognizer.recognize(FloatArray(40) { i -> if (i % 2 == 0) 5f * (i / 2) else 0.5f * (i % 4) })
        assertEquals(ShapeKind.LINE, r?.kind)
    }

    @Test fun recognizesCircleAsEllipse() {
        val pts = FloatArray(80) { i -> val t = (i / 2) / 39f * 6.2831855f; if (i % 2 == 0) 100f + 50f * cos(t) else 100f + 50f * sin(t) }
        assertEquals(ShapeKind.ELLIPSE, ShapeRecognizer.recognize(pts)?.kind)
    }

    @Test fun recognizesRectangle() {
        val corners = listOf(0f to 0f, 100f to 0f, 100f to 60f, 0f to 60f, 0f to 0f)
        val out = ArrayList<Float>()
        for (c in 0 until 4) for (s in 0 until 10) {
            val t = s / 10f
            out.add(corners[c].first + (corners[c + 1].first - corners[c].first) * t)
            out.add(corners[c].second + (corners[c + 1].second - corners[c].second) * t)
        }
        out.add(0f); out.add(0f)
        val r = ShapeRecognizer.recognize(out.toFloatArray())
        assertEquals(ShapeKind.RECT, r?.kind)
        assertNotNull(r)
    }

    @Test fun scribbleIsNotAShape() {
        val pts = FloatArray(60) { i -> if (i % 2 == 0) (i / 2) * 3f else if ((i / 2) % 2 == 0) 0f else 40f }
        assertNull(ShapeRecognizer.recognize(pts))
        assertNull(ShapeRecognizer.recognize(floatArrayOf(0f, 0f, 1f, 1f)))
    }
}

class ScribbleTest {
    private fun zigzag(sweeps: Int, amp: Float): FloatArray {
        val out = ArrayList<Float>()
        for (s in 0..sweeps) for (k in 0 until 5) {
            val t = k / 5f
            val y = if (s % 2 == 0) amp * t else amp * (1 - t)
            out.add(s * 8f + k * 1.6f); out.add(y)
        }
        return out.toFloatArray()
    }

    @Test fun threeZigzagsAreAScribble() { assertTrue(Scribble.isScribble(zigzag(7, 30f))) }
    @Test fun twoZigzagsAreNot() { assertTrue(!Scribble.isScribble(zigzag(3, 30f))) }
    @Test fun smallHandwritingWaveIsNot() { assertTrue(!Scribble.isScribble(zigzag(9, 6f))) }
    @Test fun straightLineIsNot() { assertTrue(!Scribble.isScribble(FloatArray(40) { i -> if (i % 2 == 0) i * 3f else 5f })) }
}
