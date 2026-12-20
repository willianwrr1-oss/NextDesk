package com.nextdesk.app.ui.editor

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ControlPointDuplicate
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.HighlightAlt
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.nextdesk.app.R
import com.nextdesk.app.export.PdfExporter
import com.nextdesk.app.ui.export.PdfExportDialog
import com.nextdesk.app.domain.ChecklistElement
import com.nextdesk.app.domain.DateElement
import com.nextdesk.app.domain.HeaderFooterKind
import com.nextdesk.app.domain.BrushType
import com.nextdesk.app.domain.ShapeKind
import com.nextdesk.app.domain.TableElement
import com.nextdesk.app.domain.TextElement
import com.nextdesk.app.domain.pageSizePoints
import java.io.File

enum class InsertAction { TABLE, GALLERY, CAMERA, CHECKLIST, SIGNATURE, DATE, HEADER, FOOTER }

@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    exporter: PdfExporter,
    onBack: () -> Unit,
    onOpenPage: (Long) -> Unit,
) {
    val page by viewModel.page.collectAsStateWithLifecycleCompat()
    val elements by viewModel.elements.collectAsStateWithLifecycleCompat()
    val viewport = remember { EditorViewport() }
    var textDialog by remember { mutableStateOf<TextDialogState?>(null) }
    var tableDialog by remember { mutableStateOf<TableElement?>(null) }
    var checklistDialog by remember { mutableStateOf<ChecklistElement?>(null) }
    var dateDialog by remember { mutableStateOf<DateDialogState?>(null) }
    var headerDialog by remember { mutableStateOf<HeaderFooterKind?>(null) }
    var signatureDialog by remember { mutableStateOf(false) }
    var saveTemplateDialog by remember { mutableStateOf(false) }
    var exportDialog by remember { mutableStateOf(false) }
    var templateSaved by remember { mutableStateOf(false) }
    var cameraUri by rememberSaveable { mutableStateOf<String?>(null) }
    var cameraPath by rememberSaveable { mutableStateOf<String?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.flushNow() }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.addImage(uri, viewport.centerOnPage())
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uriText = cameraUri
        val path = cameraPath
        cameraUri = null
        cameraPath = null
        if (uriText != null && path != null) {
            if (ok) viewModel.addImage(Uri.parse(uriText), viewport.centerOnPage(), File(path)) else File(path).delete()
        }
    }

    fun insert(action: InsertAction) {
        when (action) {
            InsertAction.TABLE -> viewModel.addTable(viewport.centerOnPage())
            InsertAction.CHECKLIST -> viewModel.addChecklist(viewport.centerOnPage())
            InsertAction.GALLERY -> pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            InsertAction.CAMERA -> {
                val (uri, file) = viewModel.imageStore.newCameraTarget()
                cameraUri = uri.toString()
                cameraPath = file.path
                try {
                    takePicture.launch(uri)
                } catch (e: ActivityNotFoundException) {
                    cameraUri = null
                    cameraPath = null
                    viewModel.imageError = true
                }
            }
            InsertAction.SIGNATURE -> signatureDialog = true
            InsertAction.DATE -> dateDialog = DateDialogState(null, todayPickerMillis(), "")
            InsertAction.HEADER -> headerDialog = HeaderFooterKind.HEADER
            InsertAction.FOOTER -> headerDialog = HeaderFooterKind.FOOTER
        }
    }

    val current = page
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (!viewModel.toolbarBottom) { EditorToolbar(
            viewModel, viewport, current?.let { pageSizePoints(it.paperSize, it.orientation == "LANDSCAPE") },
            onBack, onOpenPage, ::insert, { saveTemplateDialog = true }, { exportDialog = true },
        )
        HorizontalDivider() }
        Box(Modifier.weight(1f).fillMaxSize()) {
            if (current != null) {
                val (w, h) = pageSizePoints(current.paperSize, current.orientation == "LANDSCAPE")
                EditorCanvas(
                    viewModel = viewModel,
                    viewport = viewport,
                    pageW = w,
                    pageH = h,
                    background = current.background,
                    pageNumber = viewModel.pageIndex + 1,
                    pageTotal = viewModel.siblings.size,
                    onTextTap = { p, existing ->
                        textDialog = if (existing != null) {
                            TextDialogState(existing.id, existing.text, existing.fontSize, existing.color, existing.x, existing.y)
                        } else {
                            TextDialogState(null, "", 18f, viewModel.penColor, p.x, p.y)
                        }
                    },
                )
            }
            val selected = elements.firstOrNull { it.id == viewModel.selectedId }
            if (selected != null && viewModel.tool == EditorTool.SELECT) {
                Surface(
                    Modifier.align(Alignment.BottomCenter).padding(16.dp),
                    shape = CircleShape, tonalElevation = 6.dp, shadowElevation = 4.dp,
                ) {
                    Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        val canEdit = selected is TextElement || selected is DateElement || selected is TableElement || selected is ChecklistElement
                        if (canEdit) {
                            IconButton(onClick = {
                                when (selected) {
                                    is TextElement -> textDialog = TextDialogState(selected.id, selected.text, selected.fontSize, selected.color, selected.x, selected.y)
                                    is DateElement -> dateDialog = DateDialogState(selected.id, selected.millis, selected.label)
                                    is TableElement -> tableDialog = selected
                                    is ChecklistElement -> checklistDialog = selected
                                    else -> {}
                                }
                            }) { Icon(Icons.Filled.Edit, stringResource(R.string.action_edit)) }
                        }
                        IconButton(onClick = viewModel::copySelected) { Icon(Icons.Filled.ContentCopy, stringResource(R.string.editor_copy)) }
                        IconButton(onClick = viewModel::cutSelected) { Icon(Icons.Filled.ContentCut, stringResource(R.string.editor_cut)) }
                        IconButton(onClick = { viewModel.bringToFront(selected.id) }) { Icon(Icons.Filled.FlipToFront, stringResource(R.string.editor_to_front)) }
                        IconButton(onClick = { viewModel.sendToBack(selected.id) }) { Icon(Icons.Filled.FlipToBack, stringResource(R.string.editor_to_back)) }
                        IconButton(onClick = { viewModel.duplicate(selected.id) }) {
                            Icon(Icons.Filled.ControlPointDuplicate, stringResource(R.string.editor_duplicate))
                        }
                        IconButton(onClick = { viewModel.remove(setOf(selected.id)) }) {
                            Icon(Icons.Filled.Delete, stringResource(R.string.action_delete))
                        }
                    }
                }
            }
            if (viewModel.saving) {
                Text(
                    stringResource(R.string.editor_saving),
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (viewModel.toolbarBottom) {
            HorizontalDivider()
            EditorToolbar(
                viewModel, viewport, current?.let { pageSizePoints(it.paperSize, it.orientation == "LANDSCAPE") },
                onBack, onOpenPage, ::insert, { saveTemplateDialog = true }, { exportDialog = true },
            )
        }
    }

    textDialog?.let { state ->
        TextEditDialog(
            state = state,
            onDismiss = { textDialog = null },
            onConfirm = { text, size, color ->
                if (state.id == null) viewModel.addText(state.x, state.y, text, size, color)
                else viewModel.updateText(state.id, text, size, color)
                textDialog = null
            },
        )
    }
    tableDialog?.let { table ->
        TableEditDialog(table, onDismiss = { tableDialog = null }, onConfirm = { viewModel.replaceElement(it); tableDialog = null })
    }
    checklistDialog?.let { list ->
        ChecklistEditDialog(list, onDismiss = { checklistDialog = null }, onConfirm = { viewModel.replaceElement(it); checklistDialog = null })
    }
    dateDialog?.let { state ->
        DateEditDialog(
            state, onDismiss = { dateDialog = null },
            onConfirm = { millis, label ->
                if (state.id == null) viewModel.addDate(millis, label, viewport.centerOnPage()) else viewModel.updateDate(state.id, millis, label)
                dateDialog = null
            },
        )
    }
    headerDialog?.let { kind ->
        HeaderFooterDialog(
            kind, viewModel.headerFooter(kind), onDismiss = { headerDialog = null },
            onConfirm = { text, size, color -> viewModel.setHeaderFooter(kind, text, size, color); headerDialog = null },
        )
    }
    if (signatureDialog) {
        SignatureDialog(
            onDismiss = { signatureDialog = false },
            onConfirm = { strokes, aspect ->
                viewModel.addSignature(strokes, aspect, viewport.centerOnPage())
                signatureDialog = false
            },
        )
    }
    if (exportDialog) {
        current?.let { pg ->
            PdfExportDialog(
                exporter = exporter, notebookId = pg.notebookId, pageIds = listOf(pg.id),
                suggestedName = stringResource(R.string.export_page_file_name),
                onDismiss = { exportDialog = false },
                beforeExport = { viewModel.flushAndWait() },
            )
        }
    }
    if (saveTemplateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { saveTemplateDialog = false },
            title = { Text(stringResource(R.string.editor_save_template_title)) },
            text = {
                OutlinedTextField(
                    name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.field_name)) },
                )
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    viewModel.saveAsTemplate(name) { templateSaved = true }
                    saveTemplateDialog = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { saveTemplateDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (templateSaved) {
        AlertDialog(
            onDismissRequest = { templateSaved = false },
            text = { Text(stringResource(R.string.editor_template_saved)) },
            confirmButton = { TextButton(onClick = { templateSaved = false }) { Text(stringResource(R.string.action_ok)) } },
        )
    }
    if (viewModel.imageError) {
        AlertDialog(
            onDismissRequest = { viewModel.imageError = false },
            text = { Text(stringResource(R.string.editor_image_error)) },
            confirmButton = { TextButton(onClick = { viewModel.imageError = false }) { Text(stringResource(R.string.action_ok)) } },
        )
    }
}

@Composable
private fun EditorToolbar(
    vm: EditorViewModel,
    viewport: EditorViewport,
    size: Pair<Float, Float>?,
    onBack: () -> Unit,
    onOpenPage: (Long) -> Unit,
    onInsert: (InsertAction) -> Unit,
    onSaveTemplate: () -> Unit,
    onExport: () -> Unit,
) {
    var colorDialog by remember { mutableStateOf(false) }
    var bgMenu by remember { mutableStateOf(false) }
    var paperMenu by remember { mutableStateOf(false) }
    var insertMenu by remember { mutableStateOf(false) }
    val page = vm.page.collectAsStateWithLifecycleCompat().value
    val currentBackground = page?.background ?: "BLANK"
    val currentPaper = page?.paperSize ?: "A4"
    val landscape = page?.orientation == "LANDSCAPE"

    if (colorDialog) {
        ColorPickerDialog(vm.penColor, vm.recentColors.toList(), onDismiss = { colorDialog = false }, onPick = { vm.pickColor(it); colorDialog = false })
    }
    Surface(tonalElevation = 1.dp, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = RoundedCornerShape(50), tonalElevation = 3.dp, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconButton(onClick = { vm.flushNow(); onBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
            }
            ToolButton(Icons.Filled.Edit, R.string.tool_pen, vm.tool == EditorTool.PEN) { vm.tool = EditorTool.PEN }
            ToolButton(Icons.Filled.Brush, R.string.tool_marker, vm.tool == EditorTool.MARKER) { vm.tool = EditorTool.MARKER }
            ToolButton(Icons.Filled.CleaningServices, R.string.tool_eraser, vm.tool == EditorTool.ERASER) { vm.tool = EditorTool.ERASER }
            ToolButton(Icons.Filled.TextFields, R.string.tool_text, vm.tool == EditorTool.TEXT) { vm.tool = EditorTool.TEXT }
            ToolButton(Icons.Filled.Category, R.string.tool_shape, vm.tool == EditorTool.SHAPE) { vm.tool = EditorTool.SHAPE }
            ToolButton(Icons.Filled.HighlightAlt, R.string.tool_select, vm.tool == EditorTool.SELECT) { vm.tool = EditorTool.SELECT }
            Box {
                IconButton(onClick = { insertMenu = true }) { Icon(Icons.Filled.AddBox, stringResource(R.string.editor_insert)) }
                DropdownMenu(expanded = insertMenu, onDismissRequest = { insertMenu = false }) {
                    listOf(
                        Triple(InsertAction.TABLE, Icons.Filled.TableChart, R.string.insert_table),
                        Triple(InsertAction.GALLERY, Icons.Filled.Image, R.string.insert_gallery),
                        Triple(InsertAction.CAMERA, Icons.Filled.PhotoCamera, R.string.insert_camera),
                        Triple(InsertAction.CHECKLIST, Icons.Filled.CheckBox, R.string.insert_checklist),
                        Triple(InsertAction.SIGNATURE, Icons.Filled.Gesture, R.string.insert_signature),
                        Triple(InsertAction.DATE, Icons.Filled.CalendarToday, R.string.insert_date),
                        Triple(InsertAction.HEADER, Icons.Filled.VerticalAlignTop, R.string.insert_header),
                        Triple(InsertAction.FOOTER, Icons.Filled.VerticalAlignBottom, R.string.insert_footer),
                    ).forEach { (action, icon, label) ->
                        DropdownMenuItem(
                            text = { Text(stringResource(label)) },
                            leadingIcon = { Icon(icon, null) },
                            onClick = { insertMenu = false; onInsert(action) },
                        )
                    }
                }
            }
            Box(Modifier.width(8.dp))

            IconButton(enabled = vm.canUndo, onClick = vm::undo) { Icon(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.editor_undo)) }
            IconButton(enabled = vm.canRedo, onClick = vm::redo) { Icon(Icons.AutoMirrored.Filled.Redo, stringResource(R.string.editor_redo)) }
            IconButton(onClick = { size?.let { viewport.fit(it.first, it.second) } }) {
                Icon(Icons.Filled.FitScreen, stringResource(R.string.editor_fit))
            }
            Box {
                IconButton(onClick = { bgMenu = true }) { Icon(Icons.Filled.GridOn, stringResource(R.string.editor_background)) }
                DropdownMenu(expanded = bgMenu, onDismissRequest = { bgMenu = false }) {
                    listOf(
                        "BLANK" to R.string.bg_blank, "RULED" to R.string.bg_ruled,
                        "GRID" to R.string.bg_grid, "DOTTED" to R.string.bg_dotted,
                    ).forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(stringResource(label) + if (value == currentBackground) "  ✓" else "") },
                            onClick = { vm.setBackground(value); bgMenu = false },
                        )
                    }
                }
            }
            Box {
                IconButton(onClick = { paperMenu = true }) { Icon(Icons.Filled.Description, stringResource(R.string.editor_paper)) }
                DropdownMenu(expanded = paperMenu, onDismissRequest = { paperMenu = false }) {
                    listOf(
                        "A4" to R.string.paper_a4, "A3" to R.string.paper_a3,
                        "A5" to R.string.paper_a5, "LETTER" to R.string.paper_letter,
                    ).forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(stringResource(label) + if (value == currentPaper) "  ✓" else "") },
                            onClick = { vm.setPaper(value, landscape); paperMenu = false },
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.orientation_portrait) + if (!landscape) "  ✓" else "") },
                        onClick = { vm.setPaper(currentPaper, false); paperMenu = false },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.orientation_landscape) + if (landscape) "  ✓" else "") },
                        onClick = { vm.setPaper(currentPaper, true); paperMenu = false },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.editor_save_template)) },
                        onClick = { paperMenu = false; onSaveTemplate() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.export_page_pdf)) },
                        onClick = { paperMenu = false; onExport() },
                    )
                }
            }
            Box(Modifier.width(8.dp))

            val index = vm.pageIndex
            IconButton(enabled = index > 0, onClick = { vm.flushNow(); onOpenPage(vm.siblings[index - 1]) }) {
                Icon(Icons.AutoMirrored.Filled.NavigateBefore, stringResource(R.string.editor_prev_page))
            }
            if (index >= 0) Text(stringResource(R.string.editor_page_of, index + 1, vm.siblings.size), style = MaterialTheme.typography.labelLarge)
            IconButton(enabled = index in 0 until vm.siblings.lastIndex, onClick = { vm.flushNow(); onOpenPage(vm.siblings[index + 1]) }) {
                Icon(Icons.AutoMirrored.Filled.NavigateNext, stringResource(R.string.editor_next_page))
            }
            IconButton(onClick = { vm.newPageAfter(onOpenPage) }) { Icon(Icons.Filled.Add, stringResource(R.string.pages_add)) }
            IconButton(onClick = vm::moveToolbar) {
                Icon(
                    if (vm.toolbarBottom) Icons.Filled.VerticalAlignTop else Icons.Filled.VerticalAlignBottom,
                    stringResource(if (vm.toolbarBottom) R.string.toolbar_move_up else R.string.toolbar_move_down),
                )
            }
        }
        }
        Surface(shape = RoundedCornerShape(22.dp), tonalElevation = 3.dp, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                InputSegment(Icons.Filled.Edit, R.string.input_pen_only, vm.penOnly) { vm.setPenOnlyMode(true) }
                InputSegment(Icons.Filled.TouchApp, R.string.input_pen_finger, !vm.penOnly) { vm.setPenOnlyMode(false) }
            }
            VerticalDivider(Modifier.height(36.dp).padding(horizontal = 2.dp))
            when (vm.tool) {
                EditorTool.PEN -> {
                    BrushType.penBrushes.forEach { b ->
                        BrushTile(b, vm.brush == b) { vm.selectBrush(b) }
                    }
                    VerticalDivider(Modifier.height(36.dp).padding(horizontal = 2.dp))
                    inkColors.take(6).forEach { c -> ColorDot(c, (c and 0xFFFFFF) == (vm.penColor and 0xFFFFFF) && (vm.penColor ushr 24) == 255) { vm.pickColor(c) } }
                    Box(
                        Modifier.size(32.dp).clip(CircleShape)
                            .background(androidx.compose.ui.graphics.Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                            .clickable(onClickLabel = stringResource(R.string.pick_color)) { colorDialog = true },
                    )
                    Text(stringResource(R.string.pen_width_short), style = MaterialTheme.typography.labelSmall)
                    Slider(vm.penWidth, { vm.penWidth = it }, valueRange = 0.5f..24f, modifier = Modifier.width(120.dp))
                    Text(stringResource(R.string.pen_stabilizer), style = MaterialTheme.typography.labelSmall)
                    Slider(
                        vm.stabilizer, { vm.stabilizer = it }, onValueChangeFinished = vm::saveStabilizer,
                        valueRange = 0f..1f, modifier = Modifier.width(100.dp),
                    )
                    PenPresets(vm)
                    FilterChip(selected = vm.ruler, onClick = { vm.ruler = !vm.ruler }, label = { Text(stringResource(R.string.tool_ruler)) })
                    FilterChip(selected = vm.autoShape, onClick = { vm.autoShape = !vm.autoShape }, label = { Text(stringResource(R.string.tool_autoshape)) })
                }
                EditorTool.MARKER -> {
                    listOf(0xFFFACC15, 0xFF4ADE80, 0xFF38BDF8, 0xFFF472B6, 0xFFFB923C).map { it.toInt() }
                        .forEach { c -> ColorDot(c, c == vm.markerColor) { vm.markerColor = c } }
                    Slider(vm.markerWidth, { vm.markerWidth = it }, valueRange = 10f..36f, modifier = Modifier.width(120.dp))
                }
                EditorTool.ERASER -> {
                    FilterChip(selected = !vm.eraserPartial, onClick = { vm.eraserPartial = false }, label = { Text(stringResource(R.string.eraser_stroke)) })
                    FilterChip(selected = vm.eraserPartial, onClick = { vm.eraserPartial = true }, label = { Text(stringResource(R.string.eraser_partial)) })
                    Slider(vm.eraserRadius, { vm.eraserRadius = it }, valueRange = 6f..40f, modifier = Modifier.width(140.dp))
                }
                EditorTool.SELECT -> {
                    IconButton(enabled = EditorClipboard.items.isNotEmpty(), onClick = vm::paste) {
                        Icon(Icons.Filled.ContentPaste, stringResource(R.string.editor_paste))
                    }
                }
                EditorTool.SHAPE -> {
                    listOf(
                        ShapeKind.RECT to R.string.shape_rect, ShapeKind.ELLIPSE to R.string.shape_ellipse,
                        ShapeKind.LINE to R.string.shape_line, ShapeKind.ARROW to R.string.shape_arrow,
                    ).forEach { (kind, label) ->
                        FilterChip(selected = vm.shapeKind == kind, onClick = { vm.shapeKind = kind }, label = { Text(stringResource(label)) })
                    }
                    FilterChip(selected = vm.shapeFilled, onClick = { vm.shapeFilled = !vm.shapeFilled }, label = { Text(stringResource(R.string.shape_filled)) })
                    inkColors.take(6).forEach { c -> ColorDot(c, c == vm.penColor) { vm.penColor = c } }
                    Slider(vm.penWidth, { vm.penWidth = it }, valueRange = 1f..12f, modifier = Modifier.width(100.dp))
                }
                else -> {}
            }
        }
        }
        }
    }
}

@Composable
private fun InputSegment(icon: ImageVector, label: Int, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.clip(RoundedCornerShape(11.dp))
            .background(if (selected) cs.surface else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = if (selected) cs.primary else cs.onSurfaceVariant)
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = if (selected) cs.onSurface else cs.onSurfaceVariant)
    }
}

/** Cartão do pincel com uma prévia do traço. */
@Composable
private fun BrushTile(b: BrushType, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ink = if (selected) cs.primary else cs.onSurfaceVariant
    Column(
        Modifier.width(72.dp).clip(RoundedCornerShape(14.dp))
            .background(if (selected) cs.primaryContainer.copy(alpha = 0.5f) else cs.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) cs.primary else cs.outlineVariant, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(top = 6.dp, bottom = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.width(52.dp).height(18.dp)) {
            val path = Path().apply {
                moveTo(2f, size.height * 0.75f)
                cubicTo(size.width * 0.25f, -size.height * 0.1f, size.width * 0.55f, size.height * 1.1f, size.width - 2f, size.height * 0.25f)
            }
            val w = (b.widthFactor * 2.2.dp.toPx()).coerceIn(1.5.dp.toPx(), 7.dp.toPx())
            val cap = if (b == BrushType.CALLIGRAPHY) StrokeCap.Butt else StrokeCap.Round
            val effect = when (b) {
                BrushType.CRAYON -> PathEffect.dashPathEffect(floatArrayOf(5f, 2f))
                BrushType.SPRAY -> PathEffect.dashPathEffect(floatArrayOf(1f, 6f))
                BrushType.PENCIL -> PathEffect.dashPathEffect(floatArrayOf(9f, 1.5f))
                else -> null
            }
            if (b == BrushType.NEON) drawPath(path, ink.copy(alpha = 0.25f), style = Stroke(w * 2.4f, cap = cap))
            drawPath(path, ink.copy(alpha = b.alpha.coerceIn(0.4f, 1f)), style = Stroke(w, cap = cap, pathEffect = effect))
        }
        Text(stringResource(brushLabel(b)), style = MaterialTheme.typography.labelSmall, color = ink, maxLines = 1)
    }
}

@Composable
private fun ToolButton(icon: ImageVector, label: Int, selected: Boolean, onClick: () -> Unit) {
    IconToggleButton(
        checked = selected,
        onCheckedChange = { onClick() },
        modifier = Modifier.clip(CircleShape).background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent),
    ) {
        Icon(icon, stringResource(label), tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

internal fun brushLabelRes(b: BrushType): Int = brushLabel(b)

private fun brushLabel(b: BrushType): Int = when (b) {
    BrushType.WATERCOLOR -> R.string.brush_watercolor
    BrushType.NEON -> R.string.brush_neon
    BrushType.CRAYON -> R.string.brush_crayon
    BrushType.SPRAY -> R.string.brush_spray
    BrushType.BALLPOINT -> R.string.brush_ballpoint
    BrushType.FOUNTAIN -> R.string.brush_fountain
    BrushType.BRUSH -> R.string.brush_brush
    BrushType.CALLIGRAPHY -> R.string.brush_calligraphy
    BrushType.PENCIL -> R.string.brush_pencil
    BrushType.FELT -> R.string.brush_felt
    BrushType.HIGHLIGHTER -> R.string.tool_marker
}
