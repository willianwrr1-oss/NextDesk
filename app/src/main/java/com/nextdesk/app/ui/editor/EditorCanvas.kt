package com.nextdesk.app.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.nextdesk.app.domain.ChecklistElement
import com.nextdesk.app.domain.DateElement
import com.nextdesk.app.domain.EditorElement
import com.nextdesk.app.domain.ElementBox
import com.nextdesk.app.domain.HeaderFooterElement
import com.nextdesk.app.domain.HeaderFooterKind
import com.nextdesk.app.domain.ImageElement
import com.nextdesk.app.domain.ShapeElement
import com.nextdesk.app.domain.ShapeKind
import com.nextdesk.app.domain.SignatureElement
import com.nextdesk.app.domain.BrushGeometry
import com.nextdesk.app.domain.BrushType
import com.nextdesk.app.domain.Ruler
import com.nextdesk.app.domain.ShapeRecognizer
import com.nextdesk.app.domain.StrokeElement
import com.nextdesk.app.domain.TableElement
import com.nextdesk.app.domain.TextElement
import com.nextdesk.app.domain.Scribble
import com.nextdesk.app.domain.displayText
import com.nextdesk.app.domain.fixedBox
import com.nextdesk.app.domain.makeShape
import com.nextdesk.app.domain.resized
import com.nextdesk.app.domain.resolveHeaderFooter
import com.nextdesk.app.domain.todayBr
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Estado de zoom e posição, compartilhado com a barra de ferramentas (botão "ajustar"). */
class EditorViewport {
    var scale by mutableFloatStateOf(1f)
    var offset by mutableStateOf(Offset.Zero)
    var canvas by mutableStateOf(IntSize.Zero)
    var fitScale by mutableFloatStateOf(1f)
    var initializedFor by mutableStateOf<Pair<Float, Float>?>(null)

    fun fit(pageW: Float, pageH: Float) {
        if (canvas.width == 0 || canvas.height == 0) return
        fitScale = (canvas.width / pageW).coerceAtLeast(0.05f)
        scale = fitScale
        offset = Offset(0f, 16f)
        initializedFor = pageW to pageH
        pw = pageW; ph = pageH
    }

    private var pw = 0f
    private var ph = 0f

    /** Mantém a página centralizada na largura quando ela cabe e sem sair da tela quando é maior. */
    private fun clampOffset(o: Offset): Offset {
        if (pw <= 0f || canvas.width == 0) return o
        val w = pw * scale
        val h = ph * scale
        val x = if (w <= canvas.width) (canvas.width - w) / 2f else o.x.coerceIn(canvas.width - w, 0f)
        val y = if (h <= canvas.height) 16f.coerceAtMost((canvas.height - h) / 2f).coerceAtLeast(0f) else o.y.coerceIn(canvas.height - h - 16f, 16f)
        return Offset(x, y)
    }

    fun transform(zoom: Float, pan: Offset, centroid: Offset) {
        val newScale = (scale * zoom).coerceIn(fitScale, fitScale * 8f)
        val k = newScale / scale
        scale = newScale
        offset = clampOffset((offset - centroid) * k + centroid + pan)
    }

    fun toPage(p: Offset): Offset = (p - offset) / scale

    /** Centro da área visível, em coordenadas da página (onde entram os elementos inseridos). */
    fun centerOnPage(): Pair<Float, Float> {
        val p = toPage(Offset(canvas.width / 2f, canvas.height / 2f))
        return p.x to p.y
    }
}

private fun buildPath(p: FloatArray): Path {
    val path = Path()
    if (p.size < 4) return path
    path.moveTo(p[0], p[1])
    var i = 2
    while (i < p.size - 2) {
        path.quadraticBezierTo(p[i], p[i + 1], (p[i] + p[i + 2]) / 2f, (p[i + 1] + p[i + 3]) / 2f)
        i += 2
    }
    path.lineTo(p[p.size - 2], p[p.size - 1])
    return path
}

private fun distToSegment(p: Offset, ax: Float, ay: Float, bx: Float, by: Float): Float {
    val dx = bx - ax
    val dy = by - ay
    val len2 = dx * dx + dy * dy
    val t = if (len2 == 0f) 0f else (((p.x - ax) * dx + (p.y - ay) * dy) / len2).coerceIn(0f, 1f)
    val cx = ax + t * dx
    val cy = ay + t * dy
    return Offset(p.x - cx, p.y - cy).getDistance()
}

private fun StrokeElement.hits(p: Offset, radius: Float): Boolean {
    val r = radius + pad
    if (points.size == 2) return Offset(p.x - points[0], p.y - points[1]).getDistance() <= r
    var i = 0
    while (i < points.size - 2) {
        if (distToSegment(p, points[i], points[i + 1], points[i + 2], points[i + 3]) <= r) return true
        i += 2
    }
    return false
}

private fun ShapeElement.hits(p: Offset, slop: Float): Boolean {
    val reach = slop + strokeWidth / 2f
    return when (kind) {
        ShapeKind.LINE, ShapeKind.ARROW -> distToSegment(p, x, y, x + w, y + h) <= reach
        ShapeKind.RECT -> {
            val outer = Rect(x - reach, y - reach, x + w + reach, y + h + reach)
            val inner = Rect(x + reach, y + reach, x + w - reach, y + h - reach)
            outer.contains(p) && (fill != 0 || !inner.contains(p))
        }
        ShapeKind.ELLIPSE -> {
            val cx = x + w / 2f
            val cy = y + h / 2f
            val rx = w / 2f
            val ry = h / 2f
            fun norm(ax: Float, ay: Float): Float {
                val dx = (p.x - cx) / ax
                val dy = (p.y - cy) / ay
                return dx * dx + dy * dy
            }
            val outer = norm(rx + reach, ry + reach) <= 1f
            val inner = rx - reach > 0f && ry - reach > 0f && norm(rx - reach, ry - reach) < 1f
            outer && (fill != 0 || !inner)
        }
    }
}

@Composable
fun EditorCanvas(
    viewModel: EditorViewModel,
    viewport: EditorViewport,
    pageW: Float,
    pageH: Float,
    background: String,
    pageNumber: Int,
    pageTotal: Int,
    onTextTap: (page: Offset, existing: TextElement?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val elements by viewModel.elements.collectAsStateWithLifecycleCompat()
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val live = remember { mutableStateListOf<Offset>() }
    val livePressure = remember { mutableStateListOf<Float>() }
    val erasing = remember { mutableStateListOf<Long>() }
    val eraseTrail = remember { mutableStateListOf<Offset>() }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    var resizePreview by remember { mutableStateOf<EditorElement?>(null) }
    var shapeStart by remember { mutableStateOf<Offset?>(null) }
    var shapeEnd by remember { mutableStateOf<Offset?>(null) }
    val pathCache = remember { HashMap<StrokeElement, Path>() }
    val images = remember { mutableStateMapOf<String, ImageBitmap>() }
    val gridPoints = remember(background, pageW, pageH) { backgroundPoints(background, pageW, pageH) }
    val today = remember { todayBr() }

    LaunchedEffect(elements) {
        val strokes = elements.filterIsInstance<StrokeElement>().toSet()
        pathCache.keys.retainAll(strokes)
        elements.filterIsInstance<ImageElement>().map { it.file }.distinct().forEach { name ->
            if (name !in images) viewModel.imageStore.load(name)?.let { images[name] = it }
        }
    }

    fun textBounds(e: TextElement): Rect {
        val r = textMeasurer.measure(e.text, textStyle(e.fontSize, e.color, density))
        return Rect(e.x, e.y, e.x + r.size.width, e.y + r.size.height)
    }

    fun boundsOf(e: EditorElement): Rect? = when (e) {
        is TextElement -> textBounds(e)
        is DateElement -> {
            val r = textMeasurer.measure(e.displayText(), textStyle(e.fontSize, e.color, density))
            Rect(e.x, e.y, e.x + r.size.width, e.y + r.size.height)
        }
        is HeaderFooterElement -> null
        else -> e.fixedBox()?.let { Rect(it.l, it.t, it.l + it.w, it.t + it.h) }
    }

    fun elementHit(e: EditorElement, p: Offset, slop: Float): Boolean = when (e) {
        is StrokeElement -> e.hits(p, slop)
        is ShapeElement -> e.hits(p, slop)
        is HeaderFooterElement -> false
        else -> boundsOf(e)?.inflate(slop)?.contains(p) ?: false
    }

    fun hitTest(p: Offset, slop: Float): EditorElement? = elements.asReversed().firstOrNull { elementHit(it, p, slop) }

    LaunchedEffect(viewport.canvas, pageW, pageH) {
        val ideal = viewport.canvas.width / pageW
        if (viewport.initializedFor != pageW to pageH || (viewport.canvas.width > 0 && kotlin.math.abs(viewport.fitScale - ideal) > ideal * 0.005f)) viewport.fit(pageW, pageH)
    }

    val tool = viewModel.tool
    // Rejeição de palma: toque durante/logo após a caneta (ou com ela perto da tela) é ignorado.
    val lastStylus = remember { longArrayOf(0L) }
    Canvas(
        modifier
            .fillMaxSize()
            .onSizeChanged { viewport.canvas = it }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val now = System.currentTimeMillis()
                        if (ev.changes.any { it.type == PointerType.Stylus && (it.pressed || it.previousPressed || ev.type == PointerEventType.Move || ev.type == PointerEventType.Enter) }) lastStylus[0] = now
                    }
                }
            }
            .pointerInput(tool, viewModel.penOnly) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (down.type == PointerType.Touch && System.currentTimeMillis() - lastStylus[0] < 700L) {
                        // palma encostando com a caneta perto: ignora o gesto inteiro
                        down.consume()
                        do { val e = awaitPointerEvent(); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed })
                        return@awaitEachGesture
                    }
                    val interact = down.type == PointerType.Stylus || down.type == PointerType.Mouse || !viewModel.penOnly
                    // Botão lateral da caneta (S Pen) apaga enquanto estiver apertado.
                    val penButton = viewModel.spenEraser && down.type == PointerType.Stylus && currentEvent.buttons.isSecondaryPressed
                    val drawing = !penButton && interact && (tool == EditorTool.PEN || tool == EditorTool.MARKER)
                    val erasingTool = interact && (tool == EditorTool.ERASER || (penButton && (tool == EditorTool.PEN || tool == EditorTool.MARKER)))
                    val shaping = interact && tool == EditorTool.SHAPE
                    val selecting = interact && tool == EditorTool.SELECT
                    var dragId: Long? = null
                    var resizing: EditorElement? = null
                    var resizeBox: Rect? = null
                    var multi = false
                    var moved = false
                    val startPos = down.position
                    val startPage = viewport.toPage(down.position)

                    fun eraseAt(screen: Offset) {
                        val p = viewport.toPage(screen)
                        val r = viewModel.eraserRadius / viewport.scale * 2f
                        if (viewModel.eraserPartial) { eraseTrail.add(p); return }
                        elements.forEach { e -> if (e.id !in erasing && elementHit(e, p, r)) erasing.add(e.id) }
                    }

                    if (drawing) { live.clear(); livePressure.clear(); live.add(startPage); livePressure.add(down.pressure) }
                    if (erasingTool) eraseAt(down.position)
                    if (shaping) { shapeStart = startPage; shapeEnd = startPage }
                    if (selecting) {
                        val sel = elements.firstOrNull { it.id == viewModel.selectedId }
                        val box = sel?.let { boundsOf(it) }
                        val handle = if (box != null) Offset(box.right + 4f, box.bottom + 4f) else null
                        if (sel != null && box != null && handle != null && (startPage - handle).getDistance() <= 22f / viewport.scale) {
                            resizing = sel
                            resizeBox = box
                        } else {
                            val hit = hitTest(startPage, 10f / viewport.scale)
                            viewModel.selectedId = hit?.id
                            dragId = hit?.id
                        }
                    }

                    do {
                        val event = awaitPointerEvent()
                        if (down.type == PointerType.Stylus) {
                            // dedo/palma enquanto a caneta está na tela não vira zoom nem rolagem
                            event.changes.forEach { if (it.type == PointerType.Touch) it.consume() }
                        }
                        val pressed = if (down.type == PointerType.Stylus) 1 else event.changes.count { it.pressed }
                        if (pressed >= 2) {
                            if (!multi) {
                                multi = true
                                live.clear(); livePressure.clear(); erasing.clear(); eraseTrail.clear(); dragDelta = Offset.Zero
                                resizePreview = null; shapeStart = null; shapeEnd = null
                            }
                            viewport.transform(event.calculateZoom(), event.calculatePan(), event.calculateCentroid())
                            event.changes.forEach { it.consume() }
                        } else if (!multi) {
                            val c = event.changes.firstOrNull { it.id == down.id }
                            if (c != null) {
                                if ((c.position - startPos).getDistance() > 10f) moved = true
                                val rb = resizeBox
                                val rs = resizing
                                when {
                                    drawing -> { live.add(viewport.toPage(c.position)); livePressure.add(c.pressure); c.consume() }
                                    erasingTool -> { eraseAt(c.position); c.consume() }
                                    shaping -> { shapeEnd = viewport.toPage(c.position); c.consume() }
                                    selecting && rs != null && rb != null -> {
                                        val q = viewport.toPage(c.position)
                                        resizePreview = resized(
                                            rs, ElementBox(rb.left, rb.top, rb.width, rb.height),
                                            max(q.x - rb.left, 8f), max(q.y - rb.top, 8f),
                                        )
                                        c.consume()
                                    }
                                    selecting && dragId != null -> { dragDelta += c.positionChange() / viewport.scale; c.consume() }
                                    else -> { viewport.transform(1f, c.positionChange(), c.position); c.consume() }
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (!multi) {
                        val id = dragId
                        when {
                            drawing && live.isNotEmpty() -> {
                                val raw = FloatArray(live.size * 2)
                                live.forEachIndexed { i, o -> raw[i * 2] = o.x; raw[i * 2 + 1] = o.y }
                                val arr = if (viewModel.ruler && raw.size >= 4) {
                                    val (ex, ey) = Ruler.snapEnd(raw[0], raw[1], raw[raw.size - 2], raw[raw.size - 1], viewModel.rulerSnap)
                                    floatArrayOf(raw[0], raw[1], ex, ey)
                                } else BrushGeometry.stabilize(raw, viewModel.stabilizer)
                                val scribbled = !viewModel.ruler && Scribble.isScribble(arr, 14f)
                                if (scribbled) {
                                    var x0 = Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
                                    for (i in 0 until arr.size / 2) { x0 = min(x0, arr[i * 2]); x1 = max(x1, arr[i * 2]); y0 = min(y0, arr[i * 2 + 1]); y1 = max(y1, arr[i * 2 + 1]) }
                                    val area = Rect(x0 - 8f, y0 - 8f, x1 + 8f, y1 + 8f)
                                    val slop = 10f / viewport.scale
                                    val hits = elements.filter { e ->
                                        when (e) {
                                            is HeaderFooterElement -> false
                                            is StrokeElement -> (0 until arr.size / 2).any { i -> e.hits(Offset(arr[i * 2], arr[i * 2 + 1]), slop) } ||
                                                (0 until e.points.size / 2).all { i -> area.contains(Offset(e.points[i * 2], e.points[i * 2 + 1])) }
                                            else -> {
                                                val b = boundsOf(e)
                                                b != null && area.contains(b.center)
                                            }
                                        }
                                    }.map { it.id }.toSet()
                                    if (hits.isNotEmpty()) viewModel.remove(hits)
                                    live.clear(); livePressure.clear()
                                } else {
                                val shape = if (viewModel.autoShape && !viewModel.ruler && tool == EditorTool.PEN) ShapeRecognizer.recognize(arr) else null
                                if (shape != null) viewModel.addShape(shape.kind, shape.x0, shape.y0, shape.x1, shape.y1)
                                else viewModel.addStroke(arr, tool == EditorTool.MARKER, if (down.type == PointerType.Stylus) livePressure.toFloatArray() else null)
                                }
                            }
                            erasingTool -> {
                                if (viewModel.eraserPartial) {
                                    val trail = FloatArray(eraseTrail.size * 2)
                                    eraseTrail.forEachIndexed { i, o -> trail[i * 2] = o.x; trail[i * 2 + 1] = o.y }
                                    viewModel.eraseParts(trail, viewModel.eraserRadius / viewport.scale * 2f)
                                } else viewModel.remove(erasing.toSet())
                            }
                            shaping -> {
                                val a = shapeStart
                                val b = shapeEnd
                                if (a != null && b != null) viewModel.addShape(viewModel.shapeKind, a.x, a.y, b.x, b.y)
                            }
                            selecting && resizePreview != null -> resizePreview?.let { viewModel.replaceElement(it) }
                            selecting && id != null -> {
                                if (moved) {
                                    viewModel.moveBy(id, dragDelta.x, dragDelta.y)
                                } else {
                                    val list = elements.firstOrNull { it.id == id } as? ChecklistElement
                                    if (list != null) {
                                        val box = Rect(list.x - 6f, list.y, list.x + list.fontSize * 1.9f, list.y + list.items.size * list.rowHeight)
                                        if (box.contains(startPage)) {
                                            viewModel.toggleChecklistItem(id, ((startPage.y - list.y) / list.rowHeight).toInt())
                                        }
                                    }
                                }
                            }
                            interact && tool == EditorTool.TEXT && !moved -> {
                                val existing = hitTest(startPage, 6f / viewport.scale) as? TextElement
                                onTextTap(startPage, existing)
                            }
                        }
                    }
                    live.clear(); livePressure.clear(); erasing.clear(); eraseTrail.clear(); dragDelta = Offset.Zero
                    resizePreview = null; shapeStart = null; shapeEnd = null
                }
            },
    ) {
        withTransform({
            translate(viewport.offset.x, viewport.offset.y)
            scale(viewport.scale, viewport.scale, Offset.Zero)
        }) {
            drawRect(Color(0x22000000), topLeft = Offset(3f, 3f), size = Size(pageW, pageH))
            drawRect(Color.White, size = Size(pageW, pageH))
            drawBackground(background, pageW, pageH, gridPoints)

            elements.forEach { original ->
                if (original.id in erasing) return@forEach
                val preview = resizePreview
                val e = if (preview != null && preview.id == original.id) preview else original
                val shift = if (e.id == viewModel.selectedId) dragDelta else Offset.Zero
                withTransform({ translate(shift.x, shift.y) }) {
                    when (e) {
                        is StrokeElement -> drawStrokeElement(e, if (e === original) pathCache else null)
                        is TextElement -> drawText(textMeasurer, e.text, Offset(e.x, e.y), textStyle(e.fontSize, e.color, density))
                        is ShapeElement -> drawShape(e)
                        is ImageElement -> drawImageElement(e, images[e.file])
                        is TableElement -> drawTable(e, textMeasurer, density)
                        is ChecklistElement -> drawChecklist(e, textMeasurer, density)
                        is SignatureElement -> drawSignature(e)
                        is DateElement -> drawText(textMeasurer, e.displayText(), Offset(e.x, e.y), textStyle(e.fontSize, e.color, density))
                        is HeaderFooterElement -> {
                            val text = resolveHeaderFooter(e.text, pageNumber, pageTotal, today)
                            val style = textStyle(e.fontSize, e.color, density)
                            val size = textMeasurer.measure(text, style).size
                            val y = if (e.kind == HeaderFooterKind.HEADER) 22f else pageH - 22f - size.height
                            drawText(textMeasurer, text, Offset((pageW - size.width) / 2f, y), style)
                        }
                    }
                }
            }

            if (eraseTrail.isNotEmpty()) {
                val er = viewModel.eraserRadius / viewport.scale * 2f
                eraseTrail.forEach { drawCircle(Color(0x33808080), er, it) }
            }

            if (live.isNotEmpty()) {
                val rawLive = FloatArray(live.size * 2)
                live.forEachIndexed { i, o -> rawLive[i * 2] = o.x; rawLive[i * 2 + 1] = o.y }
                val arr = if (viewModel.ruler && rawLive.size >= 4) {
                    val (ex, ey) = Ruler.snapEnd(rawLive[0], rawLive[1], rawLive[rawLive.size - 2], rawLive[rawLive.size - 1], viewModel.rulerSnap)
                    floatArrayOf(rawLive[0], rawLive[1], ex, ey)
                } else BrushGeometry.stabilize(rawLive, viewModel.stabilizer)
                val marker = tool == EditorTool.MARKER
                val pr = if (livePressure.size == live.size) livePressure.toFloatArray() else null
                drawStrokeShape(
                    arr, if (marker) viewModel.markerColor else viewModel.penColor,
                    if (marker) viewModel.markerWidth else viewModel.penWidth,
                    if (marker) BrushType.HIGHLIGHTER else viewModel.brush, pr, buildPath(arr),
                )
            }

            val a = shapeStart
            val b = shapeEnd
            if (a != null && b != null) {
                drawShape(makeShape(-1, viewModel.shapeKind, a.x, a.y, b.x, b.y, viewModel.penColor, viewModel.shapeFilled, viewModel.penWidth))
            }

            val selectedOriginal = elements.firstOrNull { it.id == viewModel.selectedId }
            val selected = resizePreview?.takeIf { it.id == selectedOriginal?.id } ?: selectedOriginal
            if (selected != null && selected.id !in erasing) {
                val r = boundsOf(selected)?.inflate(4f)?.translate(dragDelta)
                if (r != null) {
                    drawRect(
                        Color(0xFF2F4BD0), topLeft = r.topLeft, size = r.size,
                        style = Stroke(width = 1.5f / viewport.scale, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))),
                    )
                    drawCircle(Color.White, radius = 8f / viewport.scale, center = r.bottomRight)
                    drawCircle(Color(0xFF2F4BD0), radius = 6f / viewport.scale, center = r.bottomRight)
                }
            }
        }
    }
}

private fun textStyle(fontSize: Float, color: Int, density: Density) = with(density) {
    TextStyle(color = Color(color), fontSize = fontSize.toSp())
}

private fun DrawScope.drawStrokeElement(e: StrokeElement, cache: HashMap<StrokeElement, Path>?) {
    val path = if (cache != null) cache.getOrPut(e) { buildPath(e.points) } else buildPath(e.points)
    drawStrokeShape(e.points, e.color, e.width, e.brush, e.pressure, path)
}

private fun DrawScope.drawStrokeShape(
    points: FloatArray, color: Int, width: Float, brush: BrushType, pressure: FloatArray?, path: Path,
) {
    val c = Color(color).let { it.copy(alpha = it.alpha * brush.alpha) }
    val w = width * brush.widthFactor
    if (points.size <= 2 || (points.size == 4 && points[0] == points[2] && points[1] == points[3])) {
        drawCircle(c, radius = w / 2f, center = Offset(points[0], points[1]), style = Fill)
        return
    }
    when {
        brush == BrushType.SPRAY -> {
            val d = BrushGeometry.sprayDots(points, w / 2f)
            var k = 0
            while (k + 2 < d.size) { drawCircle(c, d[k + 2], Offset(d[k], d[k + 1])); k += 3 }
        }
        brush == BrushType.NEON -> {
            val core = Color(
                red = c.red + (1f - c.red) * 0.7f, green = c.green + (1f - c.green) * 0.7f,
                blue = c.blue + (1f - c.blue) * 0.7f, alpha = c.alpha,
            )
            drawPath(path, c.copy(alpha = c.alpha * 0.22f), style = Stroke(width = w * 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, c.copy(alpha = c.alpha * 0.5f), style = Stroke(width = w * 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, core, style = Stroke(width = w * 0.7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        brush == BrushType.CRAYON -> drawPath(
            path, c,
            style = Stroke(
                width = w, cap = StrokeCap.Butt, join = StrokeJoin.Round,
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(w * 0.7f, w * 0.3f)),
            ),
        )
        brush == BrushType.CALLIGRAPHY -> {
            val q = BrushGeometry.nibQuads(points, w)
            val shape = Path()
            var o = 0
            while (o + 7 < q.size) {
                shape.moveTo(q[o], q[o + 1])
                shape.lineTo(q[o + 2], q[o + 3]); shape.lineTo(q[o + 4], q[o + 5]); shape.lineTo(q[o + 6], q[o + 7])
                shape.close()
                o += 8
            }
            drawPath(shape, c, style = Fill)
        }
        brush.uniform ->
            drawPath(path, c, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        else -> {
            val widths = BrushGeometry.widths(brush, points, pressure, width)
            val o = BrushGeometry.outline(points, widths)
            val shape = Path()
            if (o.size >= 4) {
                shape.moveTo(o[0], o[1])
                var k = 2
                while (k < o.size) { shape.lineTo(o[k], o[k + 1]); k += 2 }
                shape.close()
            }
            drawPath(shape, c, style = Fill)
            drawCircle(c, widths.first() / 2f, Offset(points[0], points[1]))
            drawCircle(c, widths.last() / 2f, Offset(points[points.size - 2], points[points.size - 1]))
        }
    }
}

private fun DrawScope.drawShape(e: ShapeElement) {
    val color = Color(e.color)
    val style = Stroke(width = e.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val topLeft = Offset(e.x, e.y)
    val size = Size(e.w, e.h)
    when (e.kind) {
        ShapeKind.RECT -> {
            if (e.fill != 0) drawRect(Color(e.fill), topLeft, size)
            drawRect(color, topLeft, size, style = style)
        }
        ShapeKind.ELLIPSE -> {
            if (e.fill != 0) drawOval(Color(e.fill), topLeft, size)
            drawOval(color, topLeft, size, style = style)
        }
        ShapeKind.LINE -> drawLine(color, topLeft, Offset(e.x + e.w, e.y + e.h), strokeWidth = e.strokeWidth, cap = StrokeCap.Round)
        ShapeKind.ARROW -> {
            val tip = Offset(e.x + e.w, e.y + e.h)
            drawLine(color, topLeft, tip, strokeWidth = e.strokeWidth, cap = StrokeCap.Round)
            val angle = atan2(e.h, e.w)
            val len = max(10f, e.strokeWidth * 4f)
            listOf(2.6f, -2.6f).forEach { turn ->
                drawLine(
                    color, tip, Offset(tip.x + len * cos(angle + turn), tip.y + len * sin(angle + turn)),
                    strokeWidth = e.strokeWidth, cap = StrokeCap.Round,
                )
            }
        }
    }
}

private fun DrawScope.drawImageElement(e: ImageElement, bitmap: ImageBitmap?) {
    if (bitmap == null) {
        drawRect(Color(0xFFE2E8F0), Offset(e.x, e.y), Size(e.w, e.h))
        return
    }
    withTransform({
        translate(e.x, e.y)
        scale(e.w / bitmap.width, e.h / bitmap.height, Offset.Zero)
    }) { drawImage(bitmap) }
}

private fun DrawScope.drawTable(e: TableElement, measurer: TextMeasurer, density: Density) {
    val lines = Color(0xFF64748B)
    var y = e.y
    for (r in 0 until e.rows) {
        var x = e.x
        for (c in 0 until e.columns) {
            val w = e.colWidths[c]
            val h = e.rowHeights[r]
            val header = r == 0 && e.headerRow
            if (header) drawRect(Color(e.headerColor), Offset(x, y), Size(w, h))
            drawRect(lines, Offset(x, y), Size(w, h), style = Stroke(width = 0.8f))
            val text = e.cell(r, c)
            if (text.isNotEmpty()) {
                val style = with(density) {
                    TextStyle(color = Color(0xFF111827), fontSize = e.fontSize.toSp(), fontWeight = if (header) FontWeight.Bold else null)
                }
                drawText(
                    measurer, text, Offset(x + 3f, y + 2f), style,
                    overflow = TextOverflow.Clip, size = Size((w - 6f).coerceAtLeast(1f), (h - 4f).coerceAtLeast(1f)),
                )
            }
            x += w
        }
        y += e.rowHeights[r]
    }
}

private fun DrawScope.drawChecklist(e: ChecklistElement, measurer: TextMeasurer, density: Density) {
    val ink = Color(e.color)
    val box = e.fontSize * 0.9f
    e.items.forEachIndexed { i, item ->
        val top = e.y + i * e.rowHeight
        val bx = e.x
        val by = top + (e.rowHeight - box) / 2f
        drawRect(ink, Offset(bx, by), Size(box, box), style = Stroke(width = 1.4f))
        if (item.done) {
            drawLine(ink, Offset(bx + box * 0.2f, by + box * 0.55f), Offset(bx + box * 0.42f, by + box * 0.78f), strokeWidth = 1.8f, cap = StrokeCap.Round)
            drawLine(ink, Offset(bx + box * 0.42f, by + box * 0.78f), Offset(bx + box * 0.82f, by + box * 0.22f), strokeWidth = 1.8f, cap = StrokeCap.Round)
        }
        val style = with(density) {
            TextStyle(
                color = if (item.done) Color(0xFF94A3B8) else ink, fontSize = e.fontSize.toSp(),
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
            )
        }
        drawText(
            measurer, item.text, Offset(e.x + box + 8f, top + e.fontSize * 0.25f), style,
            overflow = TextOverflow.Clip, maxLines = 1,
            size = Size((e.w - box - 8f).coerceAtLeast(1f), e.rowHeight),
        )
    }
}

private fun DrawScope.drawSignature(e: SignatureElement) {
    val ink = Color(e.color)
    val width = (e.w / 90f).coerceIn(1.2f, 4f)
    e.strokes.forEach { s ->
        if (s.size < 2) return@forEach
        if (s.size < 4) {
            drawCircle(ink, width / 2f, Offset(e.x + s[0] * e.w, e.y + s[1] * e.h))
        } else {
            val path = Path()
            path.moveTo(e.x + s[0] * e.w, e.y + s[1] * e.h)
            var i = 2
            while (i + 1 < s.size) { path.lineTo(e.x + s[i] * e.w, e.y + s[i + 1] * e.h); i += 2 }
            drawPath(path, ink, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Pontos (pontilhado) ou linhas do fundo da página, calculados uma vez por página. */
private fun backgroundPoints(background: String, w: Float, h: Float): List<Offset> {
    if (background != "DOTTED") return emptyList()
    val list = ArrayList<Offset>()
    var y = 28f
    while (y < h) {
        var x = 28f
        while (x < w) { list.add(Offset(x, y)); x += 20f }
        y += 20f
    }
    return list
}

private fun DrawScope.drawBackground(
    background: String, w: Float, h: Float, dots: List<Offset>,
) {
    val line = Color(0xFFC7D0E8)
    when (background) {
        "RULED" -> {
            var y = 64f
            while (y < h - 20f) { drawLine(line, Offset(24f, y), Offset(w - 24f, y), strokeWidth = 0.8f); y += 26f }
        }
        "GRID" -> {
            var x = 20f
            while (x < w) { drawLine(line, Offset(x, 0f), Offset(x, h), strokeWidth = 0.5f); x += 20f }
            var y = 20f
            while (y < h) { drawLine(line, Offset(0f, y), Offset(w, y), strokeWidth = 0.5f); y += 20f }
        }
        "DOTTED" -> drawPoints(dots, PointMode.Points, Color(0xFF9AA7C7), strokeWidth = 1.8f, cap = StrokeCap.Round)
    }
}
