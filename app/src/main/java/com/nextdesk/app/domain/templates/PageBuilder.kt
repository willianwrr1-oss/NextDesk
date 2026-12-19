package com.nextdesk.app.domain.templates

import com.nextdesk.app.domain.ChecklistElement
import com.nextdesk.app.domain.ChecklistItem
import com.nextdesk.app.domain.EditorElement
import com.nextdesk.app.domain.ShapeElement
import com.nextdesk.app.domain.ShapeKind
import com.nextdesk.app.domain.TableElement
import com.nextdesk.app.domain.TextElement
import com.nextdesk.app.domain.pageSizePoints

/** Monta páginas de template com os mesmos elementos que o editor usa. Coordenadas em pontos. */
class PageBuilder(private val paper: String, private val landscape: Boolean, private val background: String = "BLANK") {
    val width: Float = pageSizePoints(paper, landscape).first
    val height: Float = pageSizePoints(paper, landscape).second
    val margin = 24f
    val contentWidth get() = width - 2 * margin

    private val items = mutableListOf<EditorElement>()
    private var nextId = 1L

    companion object {
        const val INK = 0xFF111827.toInt()
        const val NAVY = 0xFF14215A.toInt()
        const val BLUE = 0xFF2F4BD0.toInt()
        const val MIST = 0xFFE8EDFF.toInt()
        const val GRAY = 0xFF64748B.toInt()
    }

    fun text(x: Float, y: Float, value: String, size: Float = 11f, color: Int = INK) {
        items += TextElement(nextId++, x, y, value, size, color)
    }

    fun rect(x: Float, y: Float, w: Float, h: Float, fill: Int = 0, color: Int = GRAY, stroke: Float = 1f) {
        items += ShapeElement(nextId++, ShapeKind.RECT, x, y, w, h, color, fill, stroke)
    }

    fun line(x0: Float, y0: Float, x1: Float, y1: Float, color: Int = GRAY, stroke: Float = 1f) {
        items += ShapeElement(nextId++, ShapeKind.LINE, x0, y0, x1 - x0, y1 - y0, color, 0, stroke)
    }

    fun arrow(x0: Float, y0: Float, x1: Float, y1: Float, color: Int = BLUE, stroke: Float = 1.5f) {
        items += ShapeElement(nextId++, ShapeKind.ARROW, x0, y0, x1 - x0, y1 - y0, color, 0, stroke)
    }

    /** Título da página com filete azul embaixo. */
    fun title(value: String) {
        text(margin, 18f, value, 20f, NAVY)
        line(margin, 48f, width - margin, 48f, BLUE, 1.5f)
    }

    /** Quadro com título e um filete, para áreas de escrita à mão. */
    fun card(x: Float, y: Float, w: Float, h: Float, heading: String, fill: Int = 0) {
        rect(x, y, w, h, fill, GRAY, 1f)
        text(x + 8f, y + 6f, heading, 11f, NAVY)
        line(x, y + 26f, x + w, y + 26f, GRAY, 0.6f)
    }

    /** Pesos viram larguras que somam [total]. */
    fun widths(weights: List<Float>, total: Float = contentWidth): List<Float> {
        val sum = weights.sum()
        return weights.map { it / sum * total }
    }

    /** Tabela com cabeçalho; [heights] opcional (primeiro valor é o do cabeçalho), senão [rowH] para todas. */
    fun table(
        x: Float, y: Float, weights: List<Float>, rows: List<List<String>>,
        rowH: Float = 22f, headerH: Float = rowH, fontSize: Float = 10f, header: Boolean = true,
        total: Float = contentWidth,
    ): Float {
        val cols = weights.size
        val cells = rows.flatMap { r -> List(cols) { c -> r.getOrElse(c) { "" } } }
        val heights = rows.indices.map { if (it == 0 && header) headerH else rowH }
        items += TableElement(nextId++, x, y, widths(weights, total), heights, cells, header, MIST, fontSize)
        return y + heights.sum()
    }

    /** Faixa de campos de identificação: rótulos em cima, espaço para escrever embaixo. Devolve o y final. */
    fun infoBar(y: Float, labels: List<String>, weights: List<Float> = labels.map { 1f }): Float =
        table(margin, y, weights, listOf(labels, labels.map { "" }), rowH = 26f, headerH = 18f, fontSize = 9f)

    fun checklist(x: Float, y: Float, w: Float, entries: List<String>, fontSize: Float = 13f) {
        items += ChecklistElement(nextId++, x, y, w, entries.map { ChecklistItem(it, false) }, fontSize, INK)
    }

    fun build() = TemplatePage(paper, landscape, background, items.toList())
}
