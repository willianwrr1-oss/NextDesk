package com.nextdesk.app.export

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.DocumentsContract
import com.nextdesk.app.core.images.ImageStore
import com.nextdesk.app.database.dao.PageElementDao
import com.nextdesk.app.database.dao.NotebookPageDao
import com.nextdesk.app.domain.ElementCodec
import com.nextdesk.app.domain.pageSizePoints
import com.nextdesk.app.domain.resolveHeaderFooter
import com.nextdesk.app.domain.todayBr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import kotlin.coroutines.coroutineContext

/** Gera o PDF com o PdfDocument do Android: texto, traços e formas ficam em vetor. */
class AndroidPdfExporter(
    private val context: Context,
    private val pages: NotebookPageDao,
    private val elements: PageElementDao,
    private val images: ImageStore,
) : PdfExporter {

    override suspend fun export(notebookId: Long, pageIds: List<Long>?, options: PdfOptions, destination: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            val result = runCatching {
                val stream = context.contentResolver.openOutputStream(destination, "w")
                    ?: error("Não foi possível abrir o destino.")
                stream.use { write(notebookId, pageIds, options, it) }
            }
            if (result.isFailure) runCatching { DocumentsContract.deleteDocument(context.contentResolver, destination) }
            result
        }

    override suspend fun exportToFile(notebookId: Long, pageIds: List<Long>?, options: PdfOptions, file: File): Result<Int> =
        withContext(Dispatchers.IO) {
            val result = runCatching {
                file.parentFile?.mkdirs()
                file.outputStream().use { write(notebookId, pageIds, options, it) }
            }
            if (result.isFailure) file.delete()
            result
        }

    private suspend fun write(notebookId: Long, pageIds: List<Long>?, options: PdfOptions, out: OutputStream): Int {
        val all = pages.getByNotebook(notebookId)
        val selected = if (pageIds == null) all else all.filter { it.id in pageIds }
        check(selected.isNotEmpty()) { "Nenhuma página para exportar." }

        val today = todayBr()
        val renderer = PdfPageRenderer({ images.file(it) }, today)
        val document = PdfDocument()
        try {
            selected.forEachIndexed { index, page ->
                coroutineContext.ensureActive()
                val (pw, ph) = pageSizePoints(page.paperSize, page.orientation == "LANDSCAPE")
                val plan = PdfLayout.plan(options, pw, ph)
                val decoded = elements.getByPage(page.id).mapNotNull { ElementCodec.fromEntity(it, it.id) }
                val data = PdfPageData(
                    pw, ph, page.background, decoded,
                    numberInNotebook = all.indexOfFirst { it.id == page.id } + 1, totalInNotebook = all.size,
                )

                val sheet = document.startPage(PdfDocument.PageInfo.Builder(plan.sheetW, plan.sheetH, index + 1).create())
                val canvas = sheet.canvas
                canvas.save()
                canvas.translate(plan.offsetX, plan.offsetY)
                canvas.scale(plan.scale, plan.scale)
                renderer.render(canvas, data, options.includeBackground, plan.scale)
                canvas.restore()
                drawSheetText(canvas, plan, options, index + 1, selected.size, today)
                document.finishPage(sheet)
            }
            document.writeTo(out)
        } finally {
            document.close()
        }
        return selected.size
    }

    /** Cabeçalho, rodapé e numeração ficam na margem da folha, fora da página escalada. */
    private fun drawSheetText(
        canvas: android.graphics.Canvas, plan: SheetPlan, options: PdfOptions,
        number: Int, total: Int, today: String,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF475569.toInt(); textSize = 9f; typeface = Typeface.DEFAULT
        }
        val side = plan.margin.coerceAtLeast(14f)
        val topBase = plan.margin / 2f + 3f
        val bottomBase = plan.sheetH - plan.margin / 2f + 3f
        if (options.header.isNotBlank()) {
            val text = resolveHeaderFooter(options.header, number, total, today)
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(text, plan.sheetW / 2f, topBase, paint)
        }
        if (options.footer.isNotBlank()) {
            val text = resolveHeaderFooter(options.footer, number, total, today)
            paint.textAlign = Paint.Align.LEFT
            canvas.drawText(text, side, bottomBase, paint)
        }
        if (options.pageNumbers) {
            paint.textAlign = Paint.Align.RIGHT
            canvas.drawText("$number / $total", plan.sheetW - side, bottomBase, paint)
        }
    }
}
