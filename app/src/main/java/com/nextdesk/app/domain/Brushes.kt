package com.nextdesk.app.domain

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pincéis do editor. [widthFactor] multiplica a espessura escolhida na barra; [alpha] é a opacidade;
 * [extent] é a maior largura possível em relação à espessura escolhida (para caixa de seleção e borda).
 * Os traços já gravados guardam a chave ([key]); chave desconhecida volta para esferográfica.
 */
enum class BrushType(val key: String, val widthFactor: Float, val alpha: Float, val extent: Float, val uniform: Boolean) {
    BALLPOINT("BALLPOINT", 1f, 1f, 1f, true),
    FOUNTAIN("FOUNTAIN", 1.4f, 1f, 1.9f, false),
    BRUSH("BRUSH", 2.2f, 1f, 3f, false),
    CALLIGRAPHY("CALLIGRAPHY", 3f, 1f, 3f, false),
    PENCIL("PENCIL", 1f, 0.8f, 1.3f, true),
    FELT("FELT", 3f, 0.85f, 3f, true),
    HIGHLIGHTER("HIGHLIGHTER", 1f, 0.35f, 1f, true),
    WATERCOLOR("WATERCOLOR", 4f, 0.3f, 4f, true),
    NEON("NEON", 1.2f, 1f, 3.5f, true),
    CRAYON("CRAYON", 2.5f, 0.9f, 2.5f, true),
    SPRAY("SPRAY", 6f, 1f, 6f, true);

    /** Pincéis que variam a largura pela pressão da caneta (ou pela velocidade, sem pressão). */
    val usesPressure: Boolean get() = this == FOUNTAIN || this == BRUSH

    companion object {
        /** Pincéis da caneta; o marca-texto tem ferramenta própria. */
        val penBrushes: List<BrushType> = listOf(BALLPOINT, FOUNTAIN, BRUSH, CALLIGRAPHY, PENCIL, FELT, WATERCOLOR, NEON, CRAYON, SPRAY)

        fun fromKey(key: String?, highlighter: Boolean = false): BrushType =
            entries.firstOrNull { it.key == key } ?: if (highlighter) HIGHLIGHTER else BALLPOINT
    }
}

/** Geometria dos pincéis, sem Android: serve ao desenho na tela e ao PDF. */
object BrushGeometry {
    /** Ângulo da pena chata na caligrafia: 45 graus, subindo para a direita (eixo y cresce para baixo). */
    const val NIB_ANGLE = -0.7853982f

    /** Largura de cada ponto, em pontos da página. Pincéis uniformes devolvem sempre a mesma largura. */
    fun widths(brush: BrushType, points: FloatArray, pressure: FloatArray?, base: Float): FloatArray {
        val n = points.size / 2
        val w = base * brush.widthFactor
        if (n == 0) return FloatArray(0)
        if (brush.uniform || brush == BrushType.CALLIGRAPHY) return FloatArray(n) { w }

        val usable = pressure != null && pressure.size == n
        val intensity = FloatArray(n)
        var smooth = 1f
        for (i in 0 until n) {
            val raw = if (usable) pressure!![i].coerceIn(0f, 1f)
            else {
                // Sem pressão: quanto mais rápido o traço, mais fino.
                val speed = if (i == 0) 0f else hypot(points[i * 2] - points[i * 2 - 2], points[i * 2 + 1] - points[i * 2 - 1])
                1f - (speed / (base * 6f).coerceAtLeast(1f)).coerceIn(0f, 1f) * 0.7f
            }
            smooth += (raw - smooth) * 0.35f
            intensity[i] = smooth
        }
        val out = FloatArray(n)
        for (i in 0 until n) {
            val p = intensity[i]
            val taper = if (brush == BrushType.BRUSH) minOf(1f, (i + 1) / 4f, (n - i) / 4f) * 0.75f + 0.25f else 1f
            out[i] = when (brush) {
                BrushType.FOUNTAIN -> w * (0.35f + 0.95f * p)
                else -> w * (0.15f + 1.2f * p) * taper
            }.coerceAtLeast(0.3f)
        }
        return out
    }

    /** Contorno preenchível de um traço de largura variável: lado esquerdo indo e lado direito voltando (pares x, y). */
    fun outline(points: FloatArray, widths: FloatArray): FloatArray {
        val n = points.size / 2
        if (n < 2 || widths.size != n) return FloatArray(0)
        val left = FloatArray(n * 2)
        val right = FloatArray(n * 2)
        var nx = 0f
        var ny = 1f
        for (i in 0 until n) {
            val a = maxOf(i - 1, 0)
            val b = minOf(i + 1, n - 1)
            val dx = points[b * 2] - points[a * 2]
            val dy = points[b * 2 + 1] - points[a * 2 + 1]
            val len = hypot(dx, dy)
            if (len > 1e-4f) { nx = -dy / len; ny = dx / len }
            val h = widths[i] / 2f
            left[i * 2] = points[i * 2] + nx * h
            left[i * 2 + 1] = points[i * 2 + 1] + ny * h
            right[i * 2] = points[i * 2] - nx * h
            right[i * 2 + 1] = points[i * 2 + 1] - ny * h
        }
        val out = FloatArray(n * 4)
        for (i in 0 until n) { out[i * 2] = left[i * 2]; out[i * 2 + 1] = left[i * 2 + 1] }
        for (i in 0 until n) {
            val j = n - 1 - i
            out[(n + i) * 2] = right[j * 2]
            out[(n + i) * 2 + 1] = right[j * 2 + 1]
        }
        return out
    }

    /**
     * Caligrafia com pena chata: cada trecho do traço vira um paralelogramo varrido pela pena de comprimento [nib]
     * (8 números por trecho). Traços na direção da pena ficam finos; na perpendicular, grossos.
     */
    fun nibQuads(points: FloatArray, nib: Float): FloatArray {
        val n = points.size / 2
        if (n < 2) return FloatArray(0)
        val hx = cos(NIB_ANGLE) * nib / 2f
        val hy = sin(NIB_ANGLE) * nib / 2f
        val out = FloatArray((n - 1) * 8)
        for (i in 0 until n - 1) {
            val x0 = points[i * 2]; val y0 = points[i * 2 + 1]
            val x1 = points[i * 2 + 2]; val y1 = points[i * 2 + 3]
            val o = i * 8
            out[o] = x0 - hx; out[o + 1] = y0 - hy
            out[o + 2] = x0 + hx; out[o + 3] = y0 + hy
            out[o + 4] = x1 + hx; out[o + 5] = y1 + hy
            out[o + 6] = x1 - hx; out[o + 7] = y1 - hy
        }
        return out
    }

    /** Pontos de spray (x, y, raio), espalhados de forma repetível ao redor do traço. */
    fun sprayDots(points: FloatArray, radius: Float): FloatArray {
        val n = points.size / 2
        if (n == 0) return FloatArray(0)
        val out = ArrayList<Float>()
        var seed = 12345L
        fun rnd(): Float { seed = (seed * 1103515245L + 12345L) and 0x7fffffffL; return seed / 2147483647f }
        val step = maxOf(radius * 0.5f, 1f)
        val dotR = maxOf(radius * 0.07f, 0.5f)
        fun burst(x: Float, y: Float) {
            for (k in 0 until 6) {
                if (out.size >= 18000) return
                val a = rnd() * 6.2831855f
                val d = kotlin.math.sqrt(rnd()) * radius
                out.add(x + cos(a) * d); out.add(y + sin(a) * d); out.add(dotR * (0.7f + rnd() * 0.6f))
            }
        }
        burst(points[0], points[1])
        for (i in 0 until n - 1) {
            val x0 = points[i * 2]; val y0 = points[i * 2 + 1]
            val x1 = points[i * 2 + 2]; val y1 = points[i * 2 + 3]
            val len = hypot(x1 - x0, y1 - y0)
            val steps = maxOf(1, (len / step).toInt())
            for (s in 1..steps) { val t = s / steps.toFloat(); burst(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t) }
        }
        return out.toFloatArray()
    }

    /** Estabilizador: suaviza o traço (0 = sem suavização, 1 = máxima). Mantém o primeiro e o último ponto. */
    fun stabilize(points: FloatArray, level: Float): FloatArray {
        val n = points.size / 2
        if (n < 3 || level <= 0.01f) return points
        val k = 1f - level.coerceIn(0f, 1f) * 0.85f
        val out = points.copyOf()
        var sx = points[0]; var sy = points[1]
        for (i in 1 until n - 1) {
            sx += (points[i * 2] - sx) * k
            sy += (points[i * 2 + 1] - sy) * k
            out[i * 2] = sx; out[i * 2 + 1] = sy
        }
        return out
    }

    /** Pressões válidas para gravar: nulo se não houver variação útil ou se o tamanho não bate com os pontos. */
    fun cleanPressure(pressure: FloatArray?, pointCount: Int): FloatArray? {
        if (pressure == null || pressure.size != pointCount || pointCount == 0) return null
        var lo = Float.MAX_VALUE
        var hi = -Float.MAX_VALUE
        for (p in pressure) { lo = minOf(lo, p); hi = maxOf(hi, p) }
        if (abs(hi - lo) < 0.02f && (hi >= 0.99f || hi <= 0.01f)) return null
        return FloatArray(pointCount) { pressure[it].coerceIn(0f, 1f) }
    }
}

/** Caneta salva: pincel, cor (ARGB) e espessura. */
data class PenPreset(val brush: BrushType, val color: Int, val width: Float) {
    companion object {
        fun encode(list: List<PenPreset>): String = list.joinToString(";") { "${it.brush.key}:${it.color}:${it.width}" }

        fun decode(text: String?): List<PenPreset> = text.orEmpty().split(";").mapNotNull { part ->
            val f = part.split(":")
            if (f.size != 3) return@mapNotNull null
            val c = f[1].toIntOrNull() ?: return@mapNotNull null
            val w = f[2].toFloatOrNull() ?: return@mapNotNull null
            PenPreset(BrushType.fromKey(f[0]), c, w.coerceIn(0.5f, 40f))
        }.take(8)

        fun encodeColors(list: List<Int>): String = list.joinToString(",")
        fun decodeColors(text: String?): List<Int> = text.orEmpty().split(",").mapNotNull { it.toIntOrNull() }.take(10)
    }
}

/** Conversões de cor sem Android: h em 0..360, s, v e a em 0..1. */
object ColorMath {
    fun hsvToArgb(h: Float, s: Float, v: Float, a: Float): Int {
        val hh = ((h % 360f) + 360f) % 360f / 60f
        val c = v * s
        val x = c * (1f - abs(hh % 2f - 1f))
        val m = v - c
        val (r, g, b) = when (hh.toInt()) {
            0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x)
        }
        fun ch(f: Float) = Math.round((f + m).coerceIn(0f, 1f) * 255f)
        return (Math.round(a.coerceIn(0f, 1f) * 255f) shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }

    /** Devolve h, s, v, a. */
    fun argbToHsv(argb: Int): FloatArray {
        val r = (argb shr 16 and 0xFF) / 255f
        val g = (argb shr 8 and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val a = (argb ushr 24) / 255f
        val mx = maxOf(r, g, b); val mn = minOf(r, g, b); val d = mx - mn
        val h = when {
            d == 0f -> 0f
            mx == r -> 60f * (((g - b) / d) % 6f)
            mx == g -> 60f * ((b - r) / d + 2f)
            else -> 60f * ((r - g) / d + 4f)
        }
        return floatArrayOf((h + 360f) % 360f, if (mx == 0f) 0f else d / mx, mx, a)
    }

    fun toHex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

    /** Aceita #RGB, #RRGGBB ou sem "#"; devolve nulo se inválido. O alfa vem de [alpha]. */
    fun parseHex(text: String, alpha: Int = 255): Int? {
        var t = text.trim().removePrefix("#")
        if (t.length == 3) t = t.map { "$it$it" }.joinToString("")
        if (t.length != 6) return null
        val v = t.toIntOrNull(16) ?: return null
        return (alpha.coerceIn(0, 255) shl 24) or v
    }
}
