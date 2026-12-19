package com.nextdesk.app.domain

import com.nextdesk.app.core.AppFormats
import com.nextdesk.app.database.entity.PageElement
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import java.time.Instant
import java.time.ZoneOffset

/** Elementos editáveis de uma página. Coordenadas em pontos de página (A4 = 595 x 842). */
sealed class EditorElement {
    abstract val id: Long
}

class StrokeElement(
    override val id: Long,
    /** x0, y0, x1, y1, ... */
    val points: FloatArray,
    val color: Int,
    val width: Float,
    val highlighter: Boolean,
    /** Pincel do traço; traços antigos sem pincel usam esferográfica (ou marca-texto). */
    val brush: BrushType = if (highlighter) BrushType.HIGHLIGHTER else BrushType.BALLPOINT,
    /** Pressão da caneta (0 a 1) em cada ponto, ou nulo quando não houve pressão. */
    val pressure: FloatArray? = null,
) : EditorElement() {
    /** Meia largura máxima do traço, para caixa de seleção e borda. */
    val pad: Float get() = width * brush.extent / 2f
}

data class TextElement(
    override val id: Long, val x: Float, val y: Float,
    val text: String, val fontSize: Float, val color: Int,
) : EditorElement()

enum class ShapeKind { RECT, ELLIPSE, LINE, ARROW }

/** Para LINE e ARROW, [w] e [h] podem ser negativos (a linha vai de (x,y) até (x+w,y+h)). */
data class ShapeElement(
    override val id: Long, val kind: ShapeKind,
    val x: Float, val y: Float, val w: Float, val h: Float,
    val color: Int, val fill: Int, val strokeWidth: Float,
) : EditorElement()

/** [file] é o nome do arquivo dentro da pasta de imagens do app. */
data class ImageElement(
    override val id: Long, val file: String,
    val x: Float, val y: Float, val w: Float, val h: Float,
) : EditorElement()

data class TableElement(
    override val id: Long, val x: Float, val y: Float,
    val colWidths: List<Float>, val rowHeights: List<Float>,
    /** Células por linha, em ordem: cells[linha * colunas + coluna]. */
    val cells: List<String>,
    val headerRow: Boolean, val headerColor: Int, val fontSize: Float,
) : EditorElement() {
    val columns get() = colWidths.size
    val rows get() = rowHeights.size
    fun cell(row: Int, col: Int): String = cells.getOrElse(row * columns + col) { "" }
}

data class ChecklistItem(val text: String, val done: Boolean)

data class ChecklistElement(
    override val id: Long, val x: Float, val y: Float, val w: Float,
    val items: List<ChecklistItem>, val fontSize: Float, val color: Int,
) : EditorElement() {
    val rowHeight get() = fontSize * 1.7f
}

/** Assinatura: traços em coordenadas de 0 a 1 dentro da caixa [w] x [h]. */
class SignatureElement(
    override val id: Long, val x: Float, val y: Float, val w: Float, val h: Float,
    val strokes: List<FloatArray>, val color: Int,
) : EditorElement()

data class DateElement(
    override val id: Long, val x: Float, val y: Float,
    val millis: Long, val label: String, val fontSize: Float, val color: Int,
) : EditorElement()

enum class HeaderFooterKind { HEADER, FOOTER }

/** Cabeçalho ou rodapé: texto centralizado; aceita {pagina}, {total} e {data}. */
data class HeaderFooterElement(
    override val id: Long, val kind: HeaderFooterKind,
    val text: String, val fontSize: Float, val color: Int,
) : EditorElement()

data class ElementBox(val l: Float, val t: Float, val w: Float, val h: Float)

/** Data no formato escolhido nas Configurações (padrão dd/MM/yyyy). O seletor de datas do Material trabalha em UTC, então UTC aqui também. */
fun formatDateBr(millis: Long): String = AppFormats.date().format(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC))

/** Data de hoje no fuso do aparelho, em dd/MM/yyyy (usada em {data} de cabeçalho e rodapé). */
fun todayBr(): String = AppFormats.date().format(java.time.LocalDate.now())

/** Forma arrastada de (x0,y0) a (x1,y1): retângulo e elipse ficam normalizados; linha e seta mantêm o sentido. */
fun makeShape(
    id: Long, kind: ShapeKind, x0: Float, y0: Float, x1: Float, y1: Float,
    color: Int, filled: Boolean, strokeWidth: Float,
): ShapeElement {
    val linear = kind == ShapeKind.LINE || kind == ShapeKind.ARROW
    return if (linear) {
        ShapeElement(id, kind, x0, y0, x1 - x0, y1 - y0, color, 0, strokeWidth)
    } else {
        val fill = if (filled) (color and 0x00FFFFFF) or 0x40000000 else 0
        ShapeElement(id, kind, min(x0, x1), min(y0, y1), abs(x1 - x0), abs(y1 - y0), color, fill, strokeWidth)
    }
}

fun DateElement.displayText(): String = (if (label.isBlank()) "" else "$label ") + formatDateBr(millis)

fun resolveHeaderFooter(text: String, pageNumber: Int, total: Int, today: String): String =
    text.replace("{pagina}", pageNumber.toString()).replace("{total}", total.toString()).replace("{data}", today)

fun newTable(id: Long, x: Float, y: Float, rows: Int, cols: Int, width: Float = 400f): TableElement = TableElement(
    id, x, y,
    colWidths = List(cols) { width / cols },
    rowHeights = List(rows) { 28f },
    cells = List(rows * cols) { "" },
    headerRow = true, headerColor = 0xFFE8EDFF.toInt(), fontSize = 12f,
)

/** Caixa de elementos que não dependem de medir texto; nulo para os que dependem. */
fun EditorElement.fixedBox(): ElementBox? = when (this) {
    is StrokeElement -> {
        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        var i = 0
        while (i < points.size) {
            minX = min(minX, points[i]); maxX = max(maxX, points[i])
            minY = min(minY, points[i + 1]); maxY = max(maxY, points[i + 1])
            i += 2
        }
        val pad = pad
        ElementBox(minX - pad, minY - pad, maxX - minX + 2 * pad, maxY - minY + 2 * pad)
    }
    is ShapeElement -> ElementBox(min(x, x + w), min(y, y + h), abs(w), abs(h))
    is ImageElement -> ElementBox(x, y, w, h)
    is TableElement -> ElementBox(x, y, colWidths.sum(), rowHeights.sum())
    is ChecklistElement -> ElementBox(x, y, w, items.size * rowHeight)
    is SignatureElement -> ElementBox(x, y, w, h)
    is TextElement, is DateElement, is HeaderFooterElement -> null
}

fun EditorElement.withId(newId: Long): EditorElement = when (this) {
    is StrokeElement -> StrokeElement(newId, points.copyOf(), color, width, highlighter, brush, pressure?.copyOf())
    is TextElement -> copy(id = newId)
    is ShapeElement -> copy(id = newId)
    is ImageElement -> copy(id = newId)
    is TableElement -> copy(id = newId)
    is ChecklistElement -> copy(id = newId)
    is SignatureElement -> SignatureElement(newId, x, y, w, h, strokes, color)
    is DateElement -> copy(id = newId)
    is HeaderFooterElement -> copy(id = newId)
}

fun translated(e: EditorElement, dx: Float, dy: Float): EditorElement = when (e) {
    is StrokeElement -> StrokeElement(
        e.id, FloatArray(e.points.size) { i -> e.points[i] + if (i % 2 == 0) dx else dy },
        e.color, e.width, e.highlighter, e.brush, e.pressure,
    )
    is TextElement -> e.copy(x = e.x + dx, y = e.y + dy)
    is ShapeElement -> e.copy(x = e.x + dx, y = e.y + dy)
    is ImageElement -> e.copy(x = e.x + dx, y = e.y + dy)
    is TableElement -> e.copy(x = e.x + dx, y = e.y + dy)
    is ChecklistElement -> e.copy(x = e.x + dx, y = e.y + dy)
    is SignatureElement -> SignatureElement(e.id, e.x + dx, e.y + dy, e.w, e.h, e.strokes, e.color)
    is DateElement -> e.copy(x = e.x + dx, y = e.y + dy)
    is HeaderFooterElement -> e
}

/** Novo elemento com a caixa redimensionada; [old] é a caixa atual (já medida, se for texto). */
fun resized(e: EditorElement, old: ElementBox, newW: Float, newH: Float): EditorElement {
    val w = max(newW, 8f)
    val h = max(newH, 8f)
    val ratio = if (old.w > 0f) w / old.w else 1f
    return when (e) {
        is TextElement -> e.copy(fontSize = (e.fontSize * ratio).coerceIn(6f, 200f))
        is DateElement -> e.copy(fontSize = (e.fontSize * ratio).coerceIn(6f, 200f))
        is StrokeElement -> {
            val pivotX = old.l + e.pad
            val pivotY = old.t + e.pad
            StrokeElement(
                e.id,
                FloatArray(e.points.size) { i ->
                    if (i % 2 == 0) pivotX + (e.points[i] - pivotX) * ratio else pivotY + (e.points[i] - pivotY) * ratio
                },
                e.color, e.width, e.highlighter, e.brush, e.pressure,
            )
        }
        is ShapeElement -> e.copy(w = if (e.w < 0) -w else w, h = if (e.h < 0) -h else h)
        is ImageElement -> e.copy(w = w, h = if (e.w > 0f) w * e.h / e.w else h)
        is SignatureElement -> SignatureElement(e.id, e.x, e.y, w, if (e.w > 0f) w * e.h / e.w else h, e.strokes, e.color)
        is TableElement -> {
            val sy = if (old.h > 0f) h / old.h else 1f
            e.copy(
                colWidths = e.colWidths.map { max(it * ratio, 16f) },
                rowHeights = e.rowHeights.map { max(it * sy, 14f) },
                fontSize = (e.fontSize * ratio).coerceIn(6f, 60f),
            )
        }
        is ChecklistElement -> e.copy(w = max(w, 120f))
        is HeaderFooterElement -> e
    }
}

object ElementCodec {
    const val TYPE_STROKE = "STROKE"
    const val TYPE_TEXT = "TEXT"
    const val TYPE_SHAPE = "SHAPE"
    const val TYPE_IMAGE = "IMAGE"
    const val TYPE_TABLE = "TABLE"
    const val TYPE_CHECKLIST = "CHECKLIST"
    const val TYPE_SIGNATURE = "SIGNATURE"
    const val TYPE_DATE = "DATE_FIELD"
    const val TYPE_HEADER = "HEADER"
    const val TYPE_FOOTER = "FOOTER"

    private fun floats(values: List<Float>) = JSONArray().also { arr -> values.forEach { arr.put(Math.round(it * 10f) / 10.0) } }
    private fun floatArray(arr: JSONArray) = FloatArray(arr.length()) { arr.getDouble(it).toFloat() }

    fun toEntity(element: EditorElement, pageId: Long, zIndex: Int): PageElement {
        val base = PageElement(pageId = pageId, type = "", zIndex = zIndex)
        return when (element) {
            is StrokeElement -> base.copy(type = TYPE_STROKE, payload = JSONObject().apply {
                put("c", element.color); put("w", element.width.toDouble()); put("h", element.highlighter)
                put("p", floats(element.points.toList()))
                if (element.brush != BrushType.fromKey(null, element.highlighter)) put("b", element.brush.key)
                element.pressure?.let { pr -> put("pr", JSONArray().also { arr -> pr.forEach { v -> arr.put(Math.round(v * 100f) / 100.0) } }) }
            }.toString())
            is TextElement -> base.copy(type = TYPE_TEXT, x = element.x, y = element.y, payload = JSONObject().apply {
                put("t", element.text); put("s", element.fontSize.toDouble()); put("c", element.color)
            }.toString())
            is ShapeElement -> base.copy(
                type = TYPE_SHAPE, x = element.x, y = element.y, width = element.w, height = element.h,
                payload = JSONObject().apply {
                    put("k", element.kind.name); put("c", element.color); put("f", element.fill); put("sw", element.strokeWidth.toDouble())
                }.toString(),
            )
            is ImageElement -> base.copy(
                type = TYPE_IMAGE, x = element.x, y = element.y, width = element.w, height = element.h,
                payload = JSONObject().apply { put("f", element.file) }.toString(),
            )
            is TableElement -> base.copy(type = TYPE_TABLE, x = element.x, y = element.y, payload = JSONObject().apply {
                put("cw", floats(element.colWidths)); put("rh", floats(element.rowHeights))
                put("cells", JSONArray().also { a -> element.cells.forEach { a.put(it) } })
                put("hdr", element.headerRow); put("hc", element.headerColor); put("fs", element.fontSize.toDouble())
            }.toString())
            is ChecklistElement -> base.copy(
                type = TYPE_CHECKLIST, x = element.x, y = element.y, width = element.w,
                payload = JSONObject().apply {
                    put("fs", element.fontSize.toDouble()); put("c", element.color)
                    put("items", JSONArray().also { a ->
                        element.items.forEach { a.put(JSONObject().put("t", it.text).put("d", it.done)) }
                    })
                }.toString(),
            )
            is SignatureElement -> base.copy(
                type = TYPE_SIGNATURE, x = element.x, y = element.y, width = element.w, height = element.h,
                payload = JSONObject().apply {
                    put("c", element.color)
                    put("s", JSONArray().also { a -> element.strokes.forEach { a.put(floats(it.toList())) } })
                }.toString(),
            )
            is DateElement -> base.copy(type = TYPE_DATE, x = element.x, y = element.y, payload = JSONObject().apply {
                put("m", element.millis); put("l", element.label); put("fs", element.fontSize.toDouble()); put("c", element.color)
            }.toString())
            is HeaderFooterElement -> base.copy(
                type = if (element.kind == HeaderFooterKind.HEADER) TYPE_HEADER else TYPE_FOOTER,
                payload = JSONObject().apply {
                    put("t", element.text); put("fs", element.fontSize.toDouble()); put("c", element.color)
                }.toString(),
            )
        }
    }

    /** Devolve nulo para tipos que esta versão não conhece (ficam preservados no banco). */
    fun fromEntity(entity: PageElement, id: Long): EditorElement? = runCatching {
        val j = JSONObject(entity.payload)
        when (entity.type) {
            TYPE_STROKE -> {
                val pts = floatArray(j.getJSONArray("p"))
                val hl = j.optBoolean("h", false)
                StrokeElement(
                    id, pts, j.getInt("c"), j.getDouble("w").toFloat(), hl,
                    BrushType.fromKey(j.optString("b", ""), hl),
                    BrushGeometry.cleanPressure(j.optJSONArray("pr")?.let { floatArray(it) }, pts.size / 2),
                )
            }
            TYPE_TEXT -> TextElement(id, entity.x, entity.y, j.getString("t"), j.getDouble("s").toFloat(), j.getInt("c"))
            TYPE_SHAPE -> ShapeElement(
                id, ShapeKind.valueOf(j.getString("k")), entity.x, entity.y, entity.width, entity.height,
                j.getInt("c"), j.getInt("f"), j.getDouble("sw").toFloat(),
            )
            TYPE_IMAGE -> ImageElement(id, j.getString("f"), entity.x, entity.y, entity.width, entity.height)
            TYPE_TABLE -> {
                val cells = j.getJSONArray("cells")
                TableElement(
                    id, entity.x, entity.y,
                    floatArray(j.getJSONArray("cw")).toList(), floatArray(j.getJSONArray("rh")).toList(),
                    List(cells.length()) { cells.getString(it) },
                    j.optBoolean("hdr", true), j.optInt("hc", 0xFFE8EDFF.toInt()), j.optDouble("fs", 12.0).toFloat(),
                )
            }
            TYPE_CHECKLIST -> {
                val items = j.getJSONArray("items")
                ChecklistElement(
                    id, entity.x, entity.y, entity.width,
                    List(items.length()) { ChecklistItem(items.getJSONObject(it).getString("t"), items.getJSONObject(it).getBoolean("d")) },
                    j.getDouble("fs").toFloat(), j.getInt("c"),
                )
            }
            TYPE_SIGNATURE -> {
                val s = j.getJSONArray("s")
                SignatureElement(id, entity.x, entity.y, entity.width, entity.height, List(s.length()) { floatArray(s.getJSONArray(it)) }, j.getInt("c"))
            }
            TYPE_DATE -> DateElement(id, entity.x, entity.y, j.getLong("m"), j.optString("l", ""), j.getDouble("fs").toFloat(), j.getInt("c"))
            TYPE_HEADER, TYPE_FOOTER -> HeaderFooterElement(
                id, if (entity.type == TYPE_HEADER) HeaderFooterKind.HEADER else HeaderFooterKind.FOOTER,
                j.getString("t"), j.getDouble("fs").toFloat(), j.getInt("c"),
            )
            else -> null
        }
    }.getOrNull()
}
