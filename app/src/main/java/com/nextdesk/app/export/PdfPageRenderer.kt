package com.nextdesk.app.export

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import com.nextdesk.app.domain.BrushGeometry
import com.nextdesk.app.domain.BrushType
import com.nextdesk.app.domain.ChecklistElement
import com.nextdesk.app.domain.DateElement
import com.nextdesk.app.domain.EditorElement
import com.nextdesk.app.domain.HeaderFooterElement
import com.nextdesk.app.domain.HeaderFooterKind
import com.nextdesk.app.domain.ImageElement
import com.nextdesk.app.domain.ShapeElement
import com.nextdesk.app.domain.ShapeKind
import com.nextdesk.app.domain.SignatureElement
import com.nextdesk.app.domain.StrokeElement
import com.nextdesk.app.domain.TableElement
import com.nextdesk.app.domain.TextElement
import com.nextdesk.app.domain.displayText
import com.nextdesk.app.domain.resolveHeaderFooter
import java.io.File
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Dados de uma página prontos para desenhar. */
class PdfPageData(
    val width: Float, val height: Float,
    val background: String,
    val elements: List<EditorElement>,
    /** Posição e total da página dentro do caderno (para {pagina} e {total} dos cabeçalhos do editor). */
    val numberInNotebook: Int, val totalInNotebook: Int,
)

/**
 * Desenha uma página do caderno num [Canvas] do Android (PdfDocument), em vetor.
 * Espelha o desenho do editor: o canvas já deve estar na escala e na posição da folha.
 */
class PdfPageRenderer(private val imageFile: (String) -> File, private val today: String) {

    fun render(canvas: Canvas, data: PdfPageData, includeBackground: Boolean, scale: Float) {
        canvas.save()
        canvas.clipRect(0f, 0f, data.width, data.height)
        canvas.drawColor(WHITE)
        if (includeBackground) drawBackground(canvas, data.background, data.width, data.height)
        data.elements.forEach { drawElement(canvas, it, data, scale) }
        canvas.restore()
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; this.color = color }

    private fun stroke(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; this.color = color; strokeWidth = width
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

    private fun drawBackground(canvas: Canvas, background: String, w: Float, h: Float) {
        when (background) {
            "RULED" -> {
                val p = stroke(0xFFC7D0E8.toInt(), 0.8f)
                var y = 64f
                while (y < h - 20f) { canvas.drawLine(24f, y, w - 24f, y, p); y += 26f }
            }
            "GRID" -> {
                val p = stroke(0xFFC7D0E8.toInt(), 0.5f)
                var x = 20f
                while (x < w) { canvas.drawLine(x, 0f, x, h, p); x += 20f }
                var y = 20f
                while (y < h) { canvas.drawLine(0f, y, w, y, p); y += 20f }
            }
            "DOTTED" -> {
                val p = fill(0xFF9AA7C7.toInt())
                var y = 28f
                while (y < h) {
                    var x = 28f
                    while (x < w) { canvas.drawCircle(x, y, 0.9f, p); x += 20f }
                    y += 20f
                }
            }
        }
    }

    private fun drawElement(canvas: Canvas, e: EditorElement, data: PdfPageData, scale: Float) {
        when (e) {
            is StrokeElement -> drawStroke(canvas, e)
            is TextElement -> drawText(canvas, e.text, e.x, e.y, e.fontSize, e.color)
            is ShapeElement -> drawShape(canvas, e)
            is ImageElement -> drawImage(canvas, e, scale)
            is TableElement -> drawTable(canvas, e)
            is ChecklistElement -> drawChecklist(canvas, e)
            is SignatureElement -> drawSignature(canvas, e)
            is DateElement -> drawText(canvas, e.displayText(), e.x, e.y, e.fontSize, e.color)
            is HeaderFooterElement -> {
                val text = resolveHeaderFooter(e.text, data.numberInNotebook, data.totalInNotebook, today)
                val paint = textPaint(e.fontSize, e.color, false)
                val layout = layoutFor(text, paint)
                val y = if (e.kind == HeaderFooterKind.HEADER) 22f else data.height - 22f - layout.height
                canvas.save()
                canvas.translate((data.width - layout.width) / 2f, y)
                layout.draw(canvas)
                canvas.restore()
            }
        }
    }

    private fun drawStroke(canvas: Canvas, e: StrokeElement) {
        val p = e.points
        if (p.size < 2) return
        val alpha = ((e.color ushr 24) * e.brush.alpha).toInt().coerceIn(0, 255)
        val color = (e.color and 0x00FFFFFF) or (alpha shl 24)
        val w = e.width * e.brush.widthFactor
        if (p.size <= 2 || (p.size == 4 && p[0] == p[2] && p[1] == p[3])) {
            canvas.drawCircle(p[0], p[1], w / 2f, fill(color))
            return
        }
        when {
            e.brush == BrushType.SPRAY -> {
                val d = BrushGeometry.sprayDots(p, w / 2f)
                val paint = fill(color)
                var k = 0
                while (k + 2 < d.size) { canvas.drawCircle(d[k], d[k + 1], d[k + 2], paint); k += 3 }
            }
            e.brush == BrushType.NEON || e.brush == BrushType.CRAYON -> {
                val path = Path()
                path.moveTo(p[0], p[1])
                var i = 2
                while (i < p.size - 2) {
                    path.quadTo(p[i], p[i + 1], (p[i] + p[i + 2]) / 2f, (p[i + 1] + p[i + 3]) / 2f)
                    i += 2
                }
                path.lineTo(p[p.size - 2], p[p.size - 1])
                if (e.brush == BrushType.CRAYON) {
                    val paint = stroke(color, w)
                    paint.strokeCap = Paint.Cap.BUTT
                    paint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(w * 0.7f, w * 0.3f), 0f)
                    canvas.drawPath(path, paint)
                } else {
                    val base = e.color and 0x00FFFFFF
                    val a = e.color ushr 24
                    fun lighter(ch: Int) = ch + ((255 - ch) * 0.7f).toInt()
                    val core = (a shl 24) or (lighter(base shr 16 and 0xFF) shl 16) or (lighter(base shr 8 and 0xFF) shl 8) or lighter(base and 0xFF)
                    canvas.drawPath(path, stroke((((a * 0.22f).toInt()) shl 24) or base, w * 2.6f))
                    canvas.drawPath(path, stroke((((a * 0.5f).toInt()) shl 24) or base, w * 1.6f))
                    canvas.drawPath(path, stroke(core, w * 0.7f))
                }
            }
            e.brush == BrushType.CALLIGRAPHY -> {
                val q = BrushGeometry.nibQuads(p, w)
                val shape = Path()
                var o = 0
                while (o + 7 < q.size) {
                    shape.moveTo(q[o], q[o + 1]); shape.lineTo(q[o + 2], q[o + 3])
                    shape.lineTo(q[o + 4], q[o + 5]); shape.lineTo(q[o + 6], q[o + 7]); shape.close()
                    o += 8
                }
                canvas.drawPath(shape, fill(color))
            }
            e.brush.uniform -> {
                val path = Path()
                path.moveTo(p[0], p[1])
                var i = 2
                while (i < p.size - 2) {
                    path.quadTo(p[i], p[i + 1], (p[i] + p[i + 2]) / 2f, (p[i + 1] + p[i + 3]) / 2f)
                    i += 2
                }
                path.lineTo(p[p.size - 2], p[p.size - 1])
                canvas.drawPath(path, stroke(color, w))
            }
            else -> {
                val widths = BrushGeometry.widths(e.brush, p, e.pressure, e.width)
                val o = BrushGeometry.outline(p, widths)
                val shape = Path()
                shape.moveTo(o[0], o[1])
                var k = 2
                while (k < o.size) { shape.lineTo(o[k], o[k + 1]); k += 2 }
                shape.close()
                val paint = fill(color)
                canvas.drawPath(shape, paint)
                canvas.drawCircle(p[0], p[1], widths.first() / 2f, paint)
                canvas.drawCircle(p[p.size - 2], p[p.size - 1], widths.last() / 2f, paint)
            }
        }
    }

    private fun drawShape(canvas: Canvas, e: ShapeElement) {
        val rect = RectF(e.x, e.y, e.x + e.w, e.y + e.h)
        val line = stroke(e.color, e.strokeWidth)
        when (e.kind) {
            ShapeKind.RECT -> {
                if (e.fill != 0) canvas.drawRect(rect, fill(e.fill))
                canvas.drawRect(rect, line)
            }
            ShapeKind.ELLIPSE -> {
                if (e.fill != 0) canvas.drawOval(rect, fill(e.fill))
                canvas.drawOval(rect, line)
            }
            ShapeKind.LINE -> canvas.drawLine(e.x, e.y, e.x + e.w, e.y + e.h, line)
            ShapeKind.ARROW -> {
                val tipX = e.x + e.w
                val tipY = e.y + e.h
                canvas.drawLine(e.x, e.y, tipX, tipY, line)
                val angle = atan2(e.h, e.w)
                val len = max(10f, e.strokeWidth * 4f)
                for (turn in floatArrayOf(2.6f, -2.6f)) {
                    canvas.drawLine(tipX, tipY, tipX + len * cos(angle + turn), tipY + len * sin(angle + turn), line)
                }
            }
        }
    }

    private fun drawImage(canvas: Canvas, e: ImageElement, scale: Float) {
        val dest = RectF(e.x, e.y, e.x + e.w, e.y + e.h)
        val bitmap = decode(imageFile(e.file), (e.w * scale * 2f).toInt())
        if (bitmap == null) {
            canvas.drawRect(dest, fill(0xFFE2E8F0.toInt()))
            return
        }
        canvas.drawBitmap(bitmap, null, dest, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        bitmap.recycle()
    }

    /** Lê a imagem já reduzida para, no máximo, o dobro do tamanho em que vai aparecer. */
    private fun decode(file: File, targetWidth: Int): Bitmap? = runCatching {
        if (!file.exists()) return@runCatching null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0) return@runCatching null
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply {
            inSampleSize = PdfLayout.sampleFor(bounds.outWidth, targetWidth)
        })
    }.getOrNull()

    private fun drawTable(canvas: Canvas, e: TableElement) {
        val grid = stroke(0xFF64748B.toInt(), 0.8f).apply { strokeCap = Paint.Cap.BUTT; strokeJoin = Paint.Join.MITER }
        var y = e.y
        for (r in 0 until e.rows) {
            var x = e.x
            for (c in 0 until e.columns) {
                val w = e.colWidths[c]
                val h = e.rowHeights[r]
                val header = r == 0 && e.headerRow
                if (header) canvas.drawRect(x, y, x + w, y + h, fill(e.headerColor))
                canvas.drawRect(x, y, x + w, y + h, grid)
                val text = e.cell(r, c)
                if (text.isNotEmpty()) {
                    canvas.save()
                    canvas.clipRect(x + 1f, y + 1f, x + w - 1f, y + h - 1f)
                    canvas.translate(x + 3f, y + 2f)
                    layoutFor(text, textPaint(e.fontSize, 0xFF111827.toInt(), header)).draw(canvas)
                    canvas.restore()
                }
                x += w
            }
            y += e.rowHeights[r]
        }
    }

    private fun drawChecklist(canvas: Canvas, e: ChecklistElement) {
        val box = e.fontSize * 0.9f
        e.items.forEachIndexed { i, item ->
            val top = e.y + i * e.rowHeight
            val by = top + (e.rowHeight - box) / 2f
            val ink = stroke(e.color, 1.4f).apply { strokeCap = Paint.Cap.BUTT }
            canvas.drawRect(e.x, by, e.x + box, by + box, ink)
            if (item.done) {
                val tick = stroke(e.color, 1.8f)
                canvas.drawLine(e.x + box * 0.2f, by + box * 0.55f, e.x + box * 0.42f, by + box * 0.78f, tick)
                canvas.drawLine(e.x + box * 0.42f, by + box * 0.78f, e.x + box * 0.82f, by + box * 0.22f, tick)
            }
            val paint = textPaint(e.fontSize, if (item.done) 0xFF94A3B8.toInt() else e.color, false)
            if (item.done) paint.isStrikeThruText = true
            canvas.save()
            canvas.clipRect(e.x + box + 8f, top, e.x + e.w, top + e.rowHeight)
            canvas.translate(e.x + box + 8f, top + e.fontSize * 0.25f)
            layoutFor(item.text.lineSequence().firstOrNull().orEmpty(), paint).draw(canvas)
            canvas.restore()
        }
    }

    private fun drawSignature(canvas: Canvas, e: SignatureElement) {
        val width = (e.w / 90f).coerceIn(1.2f, 4f)
        e.strokes.forEach { s ->
            if (s.size < 2) return@forEach
            if (s.size < 4) {
                canvas.drawCircle(e.x + s[0] * e.w, e.y + s[1] * e.h, width / 2f, fill(e.color))
            } else {
                val path = Path()
                path.moveTo(e.x + s[0] * e.w, e.y + s[1] * e.h)
                var i = 2
                while (i + 1 < s.size) { path.lineTo(e.x + s[i] * e.w, e.y + s[i + 1] * e.h); i += 2 }
                canvas.drawPath(path, stroke(e.color, width))
            }
        }
    }

    private fun drawText(canvas: Canvas, text: String, x: Float, y: Float, size: Float, color: Int) {
        if (text.isEmpty()) return
        canvas.save()
        canvas.translate(x, y)
        layoutFor(text, textPaint(size, color, false)).draw(canvas)
        canvas.restore()
    }

    companion object {
        private const val WHITE = 0xFFFFFFFF.toInt()

        fun textPaint(size: Float, color: Int, bold: Boolean) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

        /** Texto sem quebra automática de linha, como no editor; só as quebras digitadas valem. */
        fun layoutFor(text: String, paint: TextPaint): StaticLayout {
            val width = text.split('\n').maxOf { paint.measureText(it) }
            val w = ceil(width).toInt().coerceAtLeast(1) + 1
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, w).build()
        }
    }
}
