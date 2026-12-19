package com.nextdesk.app.export

import android.net.Uri
import java.io.File

/** Fase 7: exportação de cadernos e páginas em PDF (A4 e outros tamanhos). */
interface PdfExporter {
    /** Grava o PDF em [destination] (Uri do seletor de arquivos). Devolve o número de páginas. */
    suspend fun export(notebookId: Long, pageIds: List<Long>?, options: PdfOptions, destination: Uri): Result<Int>

    /** Grava o PDF num arquivo do app (por exemplo, para compartilhar). Devolve o número de páginas. */
    suspend fun exportToFile(notebookId: Long, pageIds: List<Long>?, options: PdfOptions, file: File): Result<Int>
}

object PdfPaper {
    /** Cada página sai no tamanho em que foi criada, sem reduzir. */
    const val PAGE = "PAGE"
}

object PdfOrientation {
    const val AUTO = "AUTO"
    const val PORTRAIT = "PORTRAIT"
    const val LANDSCAPE = "LANDSCAPE"
}

data class PdfOptions(
    /** [PdfPaper.PAGE], "A4", "A3", "A5" ou "LETTER". */
    val paperSize: String = PdfPaper.PAGE,
    /** [PdfOrientation.AUTO] segue a orientação de cada página. */
    val orientation: String = PdfOrientation.AUTO,
    val marginMm: Int = 10,
    /** Texto no topo da folha; aceita {pagina}, {total} e {data}. */
    val header: String = "",
    /** Texto no pé da folha; aceita {pagina}, {total} e {data}. */
    val footer: String = "",
    val pageNumbers: Boolean = true,
    val includeBackground: Boolean = true,
)
