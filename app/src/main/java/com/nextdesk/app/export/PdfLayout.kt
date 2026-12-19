package com.nextdesk.app.export

import com.nextdesk.app.domain.pageSizePoints
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Onde e em que escala o conteúdo de uma página do caderno cai na folha do PDF. Medidas em pontos (1/72 pol). */
data class SheetPlan(
    val sheetW: Int, val sheetH: Int,
    val scale: Float, val offsetX: Float, val offsetY: Float,
    val margin: Float,
)

object PdfLayout {
    const val POINTS_PER_MM = 72f / 25.4f
    private const val MIN_MARGIN_WITH_TEXT_MM = 8

    fun plan(options: PdfOptions, pageW: Float, pageH: Float): SheetPlan {
        val hasText = options.header.isNotBlank() || options.footer.isNotBlank() || options.pageNumbers
        val marginMm = max(options.marginMm.coerceIn(0, 40), if (hasText) MIN_MARGIN_WITH_TEXT_MM else 0)
        val margin = marginMm * POINTS_PER_MM

        if (options.paperSize == PdfPaper.PAGE) {
            return SheetPlan(
                (pageW + 2 * margin).roundToInt(), (pageH + 2 * margin).roundToInt(),
                1f, margin, margin, margin,
            )
        }
        val landscape = when (options.orientation) {
            PdfOrientation.LANDSCAPE -> true
            PdfOrientation.PORTRAIT -> false
            else -> pageW > pageH
        }
        val (sw, sh) = pageSizePoints(options.paperSize, landscape)
        val boxW = max(sw - 2 * margin, 20f)
        val boxH = max(sh - 2 * margin, 20f)
        val scale = min(boxW / pageW, boxH / pageH)
        return SheetPlan(
            sw.roundToInt(), sh.roundToInt(), scale,
            (sw - pageW * scale) / 2f, (sh - pageH * scale) / 2f, margin,
        )
    }

    /** Nome de arquivo seguro: só letras, números, espaço, ponto, hífen e sublinhado. */
    fun safeFileName(name: String, fallback: String = "NextDesk"): String {
        val cleaned = name.map { if (it.isLetterOrDigit() || it in " ._-") it else ' ' }
            .joinToString("").replace(Regex("\\s+"), " ").trim().trim('.')
        return cleaned.take(60).trim().ifEmpty { fallback }
    }

    /** Fator de redução (potência de 2) para uma imagem de [sourceWidth] caber em ~[targetWidth] pixels. */
    fun sampleFor(sourceWidth: Int, targetWidth: Int): Int {
        var sample = 1
        val target = targetWidth.coerceAtLeast(64)
        while (sourceWidth / (sample * 2) >= target) sample *= 2
        return sample
    }
}
