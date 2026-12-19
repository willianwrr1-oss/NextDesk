package com.nextdesk.app.ui.templates

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.nextdesk.app.domain.ChecklistElement
import com.nextdesk.app.domain.EditorElement
import com.nextdesk.app.domain.ElementCodec
import com.nextdesk.app.domain.ShapeElement
import com.nextdesk.app.domain.ShapeKind
import com.nextdesk.app.domain.TableElement
import com.nextdesk.app.domain.TextElement
import com.nextdesk.app.domain.fixedBox
import com.nextdesk.app.domain.pageSizePoints
import com.nextdesk.app.domain.templates.TemplateStructure
import kotlin.math.min

/** Miniatura simplificada da página do template: tabelas, formas e blocos de texto. */
@Composable
fun TemplatePreview(structure: TemplateStructure, modifier: Modifier = Modifier) {
    val elements = remember(structure) {
        structure.rows.mapIndexedNotNull { i, row -> ElementCodec.fromEntity(row, i.toLong()) }
    }
    val (pageW, pageH) = pageSizePoints(structure.paperSize, structure.landscape)
    Canvas(modifier.fillMaxSize()) {
        val k = min(size.width / pageW, size.height / pageH)
        val ox = (size.width - pageW * k) / 2f
        val oy = (size.height - pageH * k) / 2f
        withTransform({
            translate(ox, oy)
            scale(k, k, Offset.Zero)
        }) {
            drawRect(Color.White, size = Size(pageW, pageH))
            drawRect(Color(0x33000000), size = Size(pageW, pageH), style = Stroke(width = 1f / k))
            drawPaper(structure.background, pageW, pageH, k)
            elements.forEach { drawSimplified(it, k) }
        }
    }
}

private fun DrawScope.drawPaper(background: String, w: Float, h: Float, k: Float) {
    val line = Color(0xFFC7D0E8)
    when (background) {
        "RULED" -> { var y = 64f; while (y < h - 20f) { drawLine(line, Offset(24f, y), Offset(w - 24f, y), 1f / k); y += 26f } }
        "GRID" -> {
            var x = 20f; while (x < w) { drawLine(line, Offset(x, 0f), Offset(x, h), 0.6f / k); x += 20f }
            var y = 20f; while (y < h) { drawLine(line, Offset(0f, y), Offset(w, y), 0.6f / k); y += 20f }
        }
        "DOTTED" -> {
            var y = 28f
            while (y < h) { var x = 28f; while (x < w) { drawCircle(Color(0xFF9AA7C7), 1.5f / k, Offset(x, y)); x += 40f }; y += 40f }
        }
    }
}

private fun DrawScope.drawSimplified(e: EditorElement, k: Float) {
    val thin = 1f / k
    when (e) {
        is TableElement -> {
            var y = e.y
            for (r in 0 until e.rows) {
                var x = e.x
                for (c in 0 until e.columns) {
                    val w = e.colWidths[c]
                    val h = e.rowHeights[r]
                    if (r == 0 && e.headerRow) drawRect(Color(e.headerColor), Offset(x, y), Size(w, h))
                    drawRect(Color(0xFF94A3B8), Offset(x, y), Size(w, h), style = Stroke(width = thin))
                    val text = e.cell(r, c)
                    if (text.isNotEmpty()) {
                        drawRect(Color(0xFF64748B), Offset(x + 3f, y + h / 2f - 1.5f), Size(min(w - 6f, text.length * e.fontSize * 0.45f).coerceAtLeast(2f), 3f))
                    }
                    x += w
                }
                y += e.rowHeights[r]
            }
        }
        is ShapeElement -> {
            val color = Color(e.color)
            when (e.kind) {
                ShapeKind.RECT -> {
                    if (e.fill != 0) drawRect(Color(e.fill), Offset(e.x, e.y), Size(e.w, e.h))
                    drawRect(color, Offset(e.x, e.y), Size(e.w, e.h), style = Stroke(width = maxOf(thin, e.strokeWidth)))
                }
                ShapeKind.ELLIPSE -> drawOval(color, Offset(e.x, e.y), Size(e.w, e.h), style = Stroke(width = maxOf(thin, e.strokeWidth)))
                else -> drawLine(color, Offset(e.x, e.y), Offset(e.x + e.w, e.y + e.h), maxOf(thin, e.strokeWidth))
            }
        }
        is TextElement -> drawRect(
            Color(e.color).copy(alpha = 0.55f), Offset(e.x, e.y + e.fontSize * 0.2f),
            Size((e.text.length * e.fontSize * 0.5f).coerceAtLeast(6f), e.fontSize * 0.6f),
        )
        is ChecklistElement -> e.items.forEachIndexed { i, _ ->
            val s = e.fontSize * 0.9f
            drawRect(Color(e.color), Offset(e.x, e.y + i * e.rowHeight + (e.rowHeight - s) / 2f), Size(s, s), style = Stroke(width = maxOf(thin, 1f)))
        }
        else -> e.fixedBox()?.let { drawRect(Color(0xFF94A3B8), Offset(it.l, it.t), Size(it.w, it.h), style = Stroke(width = thin)) }
    }
}
