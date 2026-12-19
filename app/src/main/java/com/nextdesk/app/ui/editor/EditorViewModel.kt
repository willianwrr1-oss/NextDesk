package com.nextdesk.app.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nextdesk.app.data.repository.NotebookPageRepository
import com.nextdesk.app.data.repository.PageContentRepository
import com.nextdesk.app.core.settings.SettingsRepository
import com.nextdesk.app.data.repository.TemplateRepository
import com.nextdesk.app.domain.templates.TemplateStructure
import com.nextdesk.app.database.entity.NotebookPage
import com.nextdesk.app.database.entity.PageElement
import android.net.Uri
import com.nextdesk.app.core.images.ImageStore
import com.nextdesk.app.domain.ChecklistElement
import com.nextdesk.app.domain.ChecklistItem
import com.nextdesk.app.domain.DateElement
import com.nextdesk.app.domain.EditorElement
import com.nextdesk.app.domain.ElementCodec
import com.nextdesk.app.domain.HeaderFooterElement
import com.nextdesk.app.domain.HeaderFooterKind
import com.nextdesk.app.domain.ImageElement
import com.nextdesk.app.domain.ShapeElement
import com.nextdesk.app.domain.ShapeKind
import com.nextdesk.app.domain.SignatureElement
import com.nextdesk.app.domain.BrushGeometry
import com.nextdesk.app.domain.BrushType
import com.nextdesk.app.domain.PenPreset
import com.nextdesk.app.domain.StrokeEraser
import com.nextdesk.app.domain.StrokeElement
import com.nextdesk.app.domain.TableElement
import com.nextdesk.app.domain.TextElement
import com.nextdesk.app.domain.makeShape
import com.nextdesk.app.domain.newTable
import com.nextdesk.app.domain.translated
import com.nextdesk.app.domain.withId
import java.io.File
import kotlin.math.abs
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Área de transferência do editor, compartilhada entre páginas. */
object EditorClipboard { var items: List<EditorElement> = emptyList() }

enum class EditorTool { PEN, MARKER, ERASER, TEXT, SHAPE, SELECT }

class EditorViewModel(
    private val pageId: Long,
    private val content: PageContentRepository,
    private val pageRepository: NotebookPageRepository,
    private val appScope: CoroutineScope,
    val imageStore: ImageStore,
    private val templateRepository: TemplateRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    var tool by mutableStateOf(EditorTool.PEN)
    var penColor by mutableIntStateOf(0xFF111827.toInt())
    /** Pincel da caneta. */
    var brush by mutableStateOf(BrushType.BALLPOINT)
        private set
    /** Barra de ferramentas embaixo da página, em vez de em cima. */
    var toolbarBottom by mutableStateOf(false)
        private set
    /** Suavização do traço, de 0 a 1. */
    var stabilizer by mutableFloatStateOf(0.2f)
    val recentColors = mutableStateListOf<Int>()
    val presets = mutableStateListOf<PenPreset>()
    /** Borracha parcial: apaga só o pedaço do traço tocado. */
    var eraserPartial by mutableStateOf(false)
    /** Régua: o traço sai reto, preso a ângulos de 15 graus. */
    var ruler by mutableStateOf(false)
    var rulerSnap by mutableFloatStateOf(15f)
    /** Botão lateral da caneta apaga. */
    var spenEraser by mutableStateOf(true)
    /** Formas automáticas: linha, retângulo ou elipse desenhados à mão viram formas limpas. */
    var autoShape by mutableStateOf(false)
    var markerColor by mutableIntStateOf(0xFFFACC15.toInt())
    var penWidth by mutableFloatStateOf(2.5f)
    var markerWidth by mutableFloatStateOf(18f)
    var eraserRadius by mutableFloatStateOf(14f)
    /** Quando ligado, só a caneta desenha; o dedo move e dá zoom (rejeição de palma). */
    var penOnly by mutableStateOf(false)
    var shapeKind by mutableStateOf(ShapeKind.RECT)
    var shapeFilled by mutableStateOf(false)
    /** Avisa a tela quando uma imagem não pôde ser lida. */
    var imageError by mutableStateOf(false)
    var selectedId by mutableStateOf<Long?>(null)
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set
    var loaded by mutableStateOf(false)
        private set
    var siblings by mutableStateOf<List<Long>>(emptyList())
        private set
    var saving by mutableStateOf(false)
        private set

    private val _elements = MutableStateFlow<List<EditorElement>>(emptyList())
    val elements: StateFlow<List<EditorElement>> = _elements

    private val _page = MutableStateFlow<NotebookPage?>(null)
    val page: StateFlow<NotebookPage?> = _page

    private val undoStack = ArrayDeque<List<EditorElement>>()
    private val redoStack = ArrayDeque<List<EditorElement>>()
    private var nextId = 1L
    private var opaque: List<PageElement> = emptyList()
    private var dirty = false
    private var saveJob: Job? = null
    private val saveMutex = Mutex()
    private var lastWrite: Job? = null

    init {
        viewModelScope.launch {
            val prefs = settings.current()
            penWidth = prefs.penWidth
            penOnly = prefs.penOnly
            brush = BrushType.fromKey(prefs.penBrush)
            penColor = prefs.penColor
            stabilizer = prefs.stabilizer
            eraserPartial = prefs.eraserPartial
            eraserRadius = prefs.eraserRadius
            autoShape = prefs.autoShape
            rulerSnap = prefs.rulerSnap.toFloat()
            spenEraser = prefs.spenEraser
            recentColors.clear(); recentColors.addAll(PenPreset.decodeColors(prefs.recentColors))
            presets.clear(); presets.addAll(PenPreset.decode(prefs.penPresets))
            toolbarBottom = prefs.toolbarBottom
        }
        viewModelScope.launch {
            val data = content.load(pageId)
            if (data != null) {
                _page.value = data.page
                siblings = data.siblingIds
                val known = mutableListOf<EditorElement>()
                val unknown = mutableListOf<PageElement>()
                data.elements.forEach { entity ->
                    val element = ElementCodec.fromEntity(entity, nextId)
                    if (element != null) { known += element; nextId++ } else unknown += entity
                }
                opaque = unknown
                _elements.value = known
                loaded = true
            }
        }
    }

    val pageIndex: Int get() = siblings.indexOf(pageId)

    fun selectBrush(b: BrushType) {
        brush = b
        viewModelScope.launch { settings.update { it.copy(penBrush = b.key) } }
    }

    /** Escolhe a cor da caneta e guarda nas recentes. */
    fun pickColor(c: Int) {
        penColor = c
        recentColors.remove(c)
        recentColors.add(0, c)
        while (recentColors.size > 10) recentColors.removeAt(recentColors.lastIndex)
        val colors = PenPreset.encodeColors(recentColors.toList())
        viewModelScope.launch { settings.update { it.copy(penColor = c, recentColors = colors) } }
    }

    fun saveStabilizer() { val v = stabilizer; viewModelScope.launch { settings.update { it.copy(stabilizer = v) } } }

    fun saveCurrentPreset() {
        val p = PenPreset(brush, penColor, penWidth)
        if (p in presets) return
        presets.add(0, p)
        while (presets.size > 8) presets.removeAt(presets.lastIndex)
        persistPresets()
    }

    fun applyPreset(p: PenPreset) { tool = EditorTool.PEN; selectBrush(p.brush); pickColor(p.color); penWidth = p.width }

    fun removePreset(p: PenPreset) { presets.remove(p); persistPresets() }

    private fun persistPresets() {
        val text = PenPreset.encode(presets.toList())
        viewModelScope.launch { settings.update { it.copy(penPresets = text) } }
    }

    fun setPenOnlyMode(v: Boolean) {
        penOnly = v
        viewModelScope.launch { settings.update { it.copy(penOnly = v) } }
    }

    fun moveToolbar() {
        toolbarBottom = !toolbarBottom
        viewModelScope.launch { settings.update { it.copy(toolbarBottom = toolbarBottom) } }
    }

    // ---- edição ----

    fun addStroke(points: FloatArray, highlighter: Boolean, pressure: FloatArray? = null) {
        if (points.isEmpty()) return
        val stroke = StrokeElement(
            nextId++, points,
            color = if (highlighter) markerColor else penColor,
            width = if (highlighter) markerWidth else penWidth,
            highlighter = highlighter,
            brush = if (highlighter) BrushType.HIGHLIGHTER else brush,
            pressure = if (highlighter) null else BrushGeometry.cleanPressure(pressure, points.size / 2),
        )
        commit(_elements.value + stroke)
    }

    fun addText(x: Float, y: Float, text: String, fontSize: Float, color: Int) {
        if (text.isBlank()) return
        val element = TextElement(nextId++, x, y, text, fontSize, color)
        commit(_elements.value + element)
        selectedId = element.id
    }

    fun updateText(id: Long, text: String, fontSize: Float, color: Int) {
        if (text.isBlank()) { remove(setOf(id)); return }
        commit(_elements.value.map { if (it is TextElement && it.id == id) it.copy(text = text, fontSize = fontSize, color = color) else it })
    }

    fun moveBy(id: Long, dx: Float, dy: Float) {
        if (dx == 0f && dy == 0f) return
        commit(_elements.value.map { e -> if (e.id == id) translated(e, dx, dy) else e })
    }

    /** Troca um elemento pelo novo (mesmo id): redimensionar, editar tabela, etc. */
    fun replaceElement(element: EditorElement) {
        if (_elements.value.none { it.id == element.id }) return
        commit(_elements.value.map { if (it.id == element.id) element else it })
    }

    fun duplicate(id: Long) {
        val original = _elements.value.firstOrNull { it.id == id } ?: return
        val copy = translated(original, 16f, 16f).withId(nextId++)
        commit(_elements.value + copy)
        selectedId = copy.id
    }

    /** Borracha parcial: corta os traços ao longo de [trail] (x, y, x, y...) em coordenadas da página. */
    fun eraseParts(trail: FloatArray, radius: Float) {
        if (trail.isEmpty()) return
        var changed = false
        val out = ArrayList<EditorElement>()
        _elements.value.forEach { e ->
            if (e !is StrokeElement) { out.add(e); return@forEach }
            val pieces = StrokeEraser.cut(e.points, e.pressure, trail, radius)
            if (pieces.size == 1 && pieces[0].points === e.points) { out.add(e); return@forEach }
            changed = true
            pieces.forEachIndexed { i, piece ->
                val id = if (i == 0) e.id else nextId++
                out.add(StrokeElement(id, piece.points, e.color, e.width, e.highlighter, e.brush, piece.pressure))
            }
        }
        if (changed) commit(out)
    }

    fun copySelected() {
        val e = _elements.value.firstOrNull { it.id == selectedId } ?: return
        EditorClipboard.items = listOf(e)
    }

    fun cutSelected() {
        val id = selectedId ?: return
        copySelected()
        remove(setOf(id))
    }

    fun paste() {
        val first = EditorClipboard.items.firstOrNull() ?: return
        val copy = translated(first, 24f, 24f).withId(nextId++)
        EditorClipboard.items = listOf(copy)
        commit(_elements.value + copy)
        selectedId = copy.id
    }

    fun bringToFront(id: Long) {
        val e = _elements.value.firstOrNull { it.id == id } ?: return
        if (_elements.value.last().id == id) return
        commit(_elements.value.filter { it.id != id } + e)
    }

    fun sendToBack(id: Long) {
        val e = _elements.value.firstOrNull { it.id == id } ?: return
        if (_elements.value.first().id == id) return
        commit(listOf(e) + _elements.value.filter { it.id != id })
    }

    fun addShape(kind: ShapeKind, x0: Float, y0: Float, x1: Float, y1: Float) {
        if (abs(x1 - x0) < 4f && abs(y1 - y0) < 4f) return
        commit(_elements.value + makeShape(nextId++, kind, x0, y0, x1, y1, penColor, shapeFilled, penWidth))
    }

    fun addTable(center: Pair<Float, Float>, rows: Int = 3, cols: Int = 3) {
        val table = newTable(nextId++, (center.first - 200f).coerceAtLeast(10f), (center.second - rows * 14f).coerceAtLeast(10f), rows, cols)
        insertAndSelect(table)
    }

    fun addChecklist(center: Pair<Float, Float>) {
        val list = ChecklistElement(
            nextId++, (center.first - 120f).coerceAtLeast(10f), (center.second - 40f).coerceAtLeast(10f), 240f,
            listOf(ChecklistItem("Item 1", false), ChecklistItem("Item 2", false), ChecklistItem("Item 3", false)),
            fontSize = 14f, color = penColor,
        )
        insertAndSelect(list)
    }

    fun toggleChecklistItem(id: Long, index: Int) {
        val e = _elements.value.firstOrNull { it.id == id } as? ChecklistElement ?: return
        if (index !in e.items.indices) return
        replaceElement(e.copy(items = e.items.mapIndexed { i, item -> if (i == index) item.copy(done = !item.done) else item }))
    }

    /** [strokes] em coordenadas de 0 a 1; [aspect] é largura/altura da área onde foi desenhada. */
    fun addSignature(strokes: List<FloatArray>, aspect: Float, center: Pair<Float, Float>) {
        if (strokes.isEmpty()) return
        val w = 180f
        val h = w / aspect.coerceIn(0.5f, 8f)
        insertAndSelect(
            SignatureElement(nextId++, (center.first - w / 2f).coerceAtLeast(10f), (center.second - h / 2f).coerceAtLeast(10f), w, h, strokes, penColor),
        )
    }

    fun addDate(millis: Long, label: String, center: Pair<Float, Float>) {
        insertAndSelect(DateElement(nextId++, (center.first - 60f).coerceAtLeast(10f), center.second.coerceAtLeast(10f), millis, label, 14f, penColor))
    }

    fun updateDate(id: Long, millis: Long, label: String) {
        val e = _elements.value.firstOrNull { it.id == id } as? DateElement ?: return
        replaceElement(e.copy(millis = millis, label = label))
    }

    /** Cabeçalho ou rodapé: um por página; texto vazio remove. */
    fun setHeaderFooter(kind: HeaderFooterKind, text: String, fontSize: Float, color: Int) {
        val others = _elements.value.filterNot { it is HeaderFooterElement && it.kind == kind }
        commit(if (text.isBlank()) others else others + HeaderFooterElement(nextId++, kind, text, fontSize, color))
    }

    fun headerFooter(kind: HeaderFooterKind): HeaderFooterElement? =
        _elements.value.firstOrNull { it is HeaderFooterElement && it.kind == kind } as? HeaderFooterElement

    /** Importa da galeria ou da câmera e coloca no centro da área visível. */
    fun addImage(uri: Uri, center: Pair<Float, Float>, cameraFile: File? = null) {
        viewModelScope.launch {
            val imported = if (cameraFile != null) imageStore.importCameraFile(cameraFile, uri) else imageStore.import(uri)
            if (imported == null) { imageError = true; return@launch }
            val w = min(260f, imported.width.toFloat())
            val h = w * imported.height / imported.width
            insertAndSelect(
                ImageElement(nextId++, imported.file, (center.first - w / 2f).coerceAtLeast(10f), (center.second - h / 2f).coerceAtLeast(10f), w, h),
            )
        }
    }

    private fun insertAndSelect(element: EditorElement) {
        commit(_elements.value + element)
        tool = EditorTool.SELECT
        selectedId = element.id
    }

    fun remove(ids: Set<Long>) {
        if (ids.isEmpty()) return
        if (selectedId in ids) selectedId = null
        commit(_elements.value.filter { it.id !in ids })
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_elements.value)
        _elements.value = previous
        selectedId = null
        afterHistoryChange()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_elements.value)
        _elements.value = next
        selectedId = null
        afterHistoryChange()
    }

    fun setBackground(background: String) {
        _page.value = _page.value?.copy(background = background)
        viewModelScope.launch { content.updateBackground(pageId, background) }
    }

    fun setPaper(paperSize: String, landscape: Boolean) {
        val current = _page.value ?: return
        val updated = current.copy(paperSize = paperSize, orientation = if (landscape) "LANDSCAPE" else "PORTRAIT")
        _page.value = updated
        viewModelScope.launch { content.updatePaper(pageId, paperSize, updated.orientation) }
    }

    /** Grava a página atual (papel, fundo e elementos) como template do usuário. */
    fun saveAsTemplate(name: String, onDone: () -> Unit) {
        val current = _page.value ?: return
        val rows = _elements.value.mapIndexed { i, e -> ElementCodec.toEntity(e, 0, i) }
        val structure = TemplateStructure(current.paperSize, current.orientation == "LANDSCAPE", current.background, rows)
        viewModelScope.launch {
            templateRepository.save(name, structure)
            onDone()
        }
    }

    fun newPageAfter(onCreated: (Long) -> Unit) {
        val notebookId = _page.value?.notebookId ?: return
        flushNow()
        viewModelScope.launch { onCreated(pageRepository.add(notebookId)) }
    }

    private fun commit(list: List<EditorElement>) {
        undoStack.addLast(_elements.value)
        if (undoStack.size > 100) undoStack.removeFirst()
        redoStack.clear()
        _elements.value = list
        afterHistoryChange()
    }

    private fun afterHistoryChange() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
        dirty = true
        scheduleSave()
    }

    // ---- salvamento automático ----

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            saving = true
            delay(800)
            save()
        }
    }

    /** Grava já (ao pausar o app, trocar de página ou sair do editor). */
    fun flushNow() {
        saveJob?.cancel()
        if (dirty) save()
    }

    /** Grava e espera a gravação terminar (usado antes de exportar o PDF, que lê do banco). */
    suspend fun flushAndWait() {
        flushNow()
        lastWrite?.join()
    }

    private fun save() {
        val page = _page.value ?: return
        if (!loaded || !dirty) { saving = false; return }
        dirty = false
        val snapshot = _elements.value
        val extra = opaque
        lastWrite = appScope.launch {
            saveMutex.withLock {
                val entities = snapshot.mapIndexed { index, e -> ElementCodec.toEntity(e, page.id, index) } +
                    extra.map { it.copy(id = 0, pageId = page.id, zIndex = snapshot.size + it.zIndex) }
                content.replaceElements(page, entities)
            }
            saving = false
        }
    }

    override fun onCleared() {
        flushNow()
    }
}
