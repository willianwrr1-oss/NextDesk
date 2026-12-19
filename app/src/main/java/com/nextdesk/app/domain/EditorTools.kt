package com.nextdesk.app.domain

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Pedaço de traço que sobrou depois da borracha parcial. */
class StrokePiece(val points: FloatArray, val pressure: FloatArray?)

object StrokeEraser {
    /**
     * Apaga as partes do traço que passam a menos de [radius] de algum ponto de [trail] (x, y, x, y...).
     * Devolve os pedaços que sobram (cada um com pelo menos 2 pontos); lista vazia se tudo foi apagado,
     * ou o próprio traço inteiro se nada foi tocado.
     */
    fun cut(points: FloatArray, pressure: FloatArray?, trail: FloatArray, radius: Float): List<StrokePiece> {
        val n = points.size / 2
        if (n == 0 || trail.isEmpty()) return listOf(StrokePiece(points, pressure))
        val hasP = pressure != null && pressure.size == n
        // Densifica para que um segmento longo não "pule" o círculo da borracha.
        val step = max(radius * 0.5f, 1f)
        val xs = ArrayList<Float>(); val ys = ArrayList<Float>(); val ps = ArrayList<Float>()
        fun add(x: Float, y: Float, p: Float) { xs.add(x); ys.add(y); ps.add(p) }
        add(points[0], points[1], if (hasP) pressure!![0] else 1f)
        for (i in 0 until n - 1) {
            val x0 = points[i * 2]; val y0 = points[i * 2 + 1]
            val x1 = points[i * 2 + 2]; val y1 = points[i * 2 + 3]
            val p0 = if (hasP) pressure!![i] else 1f
            val p1 = if (hasP) pressure!![i + 1] else 1f
            val parts = max(1, (hypot(x1 - x0, y1 - y0) / step).toInt())
            for (s in 1..parts) {
                val t = s / parts.toFloat()
                add(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, p0 + (p1 - p0) * t)
            }
        }
        val r2 = radius * radius
        val m = xs.size
        val erased = BooleanArray(m)
        var touched = false
        for (i in 0 until m) {
            var k = 0
            while (k + 1 < trail.size) {
                val dx = xs[i] - trail[k]; val dy = ys[i] - trail[k + 1]
                if (dx * dx + dy * dy <= r2) { erased[i] = true; touched = true; break }
                k += 2
            }
        }
        if (!touched) return listOf(StrokePiece(points, pressure))
        val out = ArrayList<StrokePiece>()
        var i = 0
        while (i < m) {
            if (erased[i]) { i++; continue }
            var j = i
            while (j < m && !erased[j]) j++
            if (j - i >= 2) {
                val pts = FloatArray((j - i) * 2) { q -> if (q % 2 == 0) xs[i + q / 2] else ys[i + q / 2] }
                val pr = if (hasP) FloatArray(j - i) { q -> ps[i + q] } else null
                out.add(StrokePiece(pts, pr))
            }
            i = j
        }
        return out
    }
}

object Ruler {
    /** Prende o fim da linha em múltiplos de [stepDeg] graus em relação ao início. */
    fun snapEnd(x0: Float, y0: Float, x1: Float, y1: Float, stepDeg: Float = 15f): Pair<Float, Float> {
        val len = hypot(x1 - x0, y1 - y0)
        if (len < 1e-3f) return x1 to y1
        val step = Math.toRadians(stepDeg.toDouble())
        val a = (atan2((y1 - y0).toDouble(), (x1 - x0).toDouble()) / step).roundToInt() * step
        return (x0 + len * cos(a).toFloat()) to (y0 + len * sin(a).toFloat())
    }
}

/** Forma que a caneta desenhou à mão, reconhecida e pronta para virar [ShapeElement]. */
data class RecognizedShape(val kind: ShapeKind, val x0: Float, val y0: Float, val x1: Float, val y1: Float)

object ShapeRecognizer {
    fun recognize(p: FloatArray): RecognizedShape? {
        val n = p.size / 2
        if (n < 5) return null
        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        var path = 0f
        for (i in 0 until n) {
            minX = min(minX, p[i * 2]); maxX = max(maxX, p[i * 2])
            minY = min(minY, p[i * 2 + 1]); maxY = max(maxY, p[i * 2 + 1])
            if (i > 0) path += hypot(p[i * 2] - p[i * 2 - 2], p[i * 2 + 1] - p[i * 2 - 1])
        }
        val bw = maxX - minX; val bh = maxY - minY
        val diag = hypot(bw, bh)
        if (path < 30f || diag < 24f) return null

        val sx = p[0]; val sy = p[1]; val ex = p[n * 2 - 2]; val ey = p[n * 2 - 1]
        val chord = hypot(ex - sx, ey - sy)

        // Linha reta: todos os pontos perto da corda e o traço quase do tamanho dela.
        if (chord > 30f && path < chord * 1.25f) {
            var worst = 0f
            for (i in 0 until n) {
                val d = abs((ex - sx) * (sy - p[i * 2 + 1]) - (sx - p[i * 2]) * (ey - sy)) / chord
                worst = max(worst, d)
            }
            if (worst <= chord * 0.06f) return RecognizedShape(ShapeKind.LINE, sx, sy, ex, ey)
        }

        // Formas fechadas: o fim volta perto do começo e as duas dimensões têm tamanho.
        if (chord > diag * 0.3f || min(bw, bh) < 20f) return null
        val cx = (minX + maxX) / 2f; val cy = (minY + maxY) / 2f
        val near = min(bw, bh) * 0.10f
        var onEdge = 0
        var onEllipse = 0
        for (i in 0 until n) {
            val x = p[i * 2]; val y = p[i * 2 + 1]
            val d = min(min(abs(x - minX), abs(x - maxX)), min(abs(y - minY), abs(y - maxY)))
            if (d <= near) onEdge++
            val nx = (x - cx) / (bw / 2f); val ny = (y - cy) / (bh / 2f)
            val rr = kotlin.math.sqrt(nx * nx + ny * ny)
            if (abs(rr - 1f) <= 0.2f) onEllipse++
        }
        if (onEdge >= n * 0.85f) return RecognizedShape(ShapeKind.RECT, minX, minY, maxX, maxY)
        if (onEllipse >= n * 0.85f) return RecognizedShape(ShapeKind.ELLIPSE, minX, minY, maxX, maxY)
        return null
    }
}

object Scribble {
    /**
     * Rabisco de apagar: pelo menos 6 passadas de cima a baixo e de baixo a cima (3 idas e vindas),
     * cada uma com no mínimo [minSweep] de altura e parecidas entre si. Letras e ondas pequenas não contam.
     */
    fun isScribble(p: FloatArray, minSweep: Float = 10f): Boolean {
        val n = p.size / 2
        if (n < 8) return false
        val sweeps = ArrayList<Float>()
        var dir = 0
        var start = p[1]
        var extreme = p[1]
        for (i in 1 until n) {
            val y = p[i * 2 + 1]
            when (dir) {
                0 -> if (abs(y - extreme) >= minSweep) { dir = if (y > extreme) 1 else -1; start = extreme; extreme = y }
                1 -> if (y > extreme) extreme = y else if (extreme - y >= minSweep) {
                    sweeps.add(extreme - start); start = extreme; extreme = y; dir = -1
                }
                else -> if (y < extreme) extreme = y else if (y - extreme >= minSweep) {
                    sweeps.add(start - extreme); start = extreme; extreme = y; dir = 1
                }
            }
        }
        if (dir != 0 && abs(extreme - start) >= minSweep) sweeps.add(abs(extreme - start))
        if (sweeps.size < 6) return false
        val top = sweeps.max()
        if (sweeps.count { it >= top * 0.5f } < 6) return false
        // Rabisco é apertado: a largura total fica pequena perto das passadas (letras como "mmm" avançam mais).
        var minX = p[0]; var maxX = p[0]
        for (i in 0 until n) { minX = min(minX, p[i * 2]); maxX = max(maxX, p[i * 2]) }
        return (maxX - minX) <= sweeps.average().toFloat() * sweeps.size * 0.5f
    }
}
