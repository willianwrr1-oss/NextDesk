package com.nextdesk.app.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfLayoutTest {
    private val bare = PdfOptions(marginMm = 0, pageNumbers = false)

    @Test fun pageSizeKeepsTheOriginalSizeWithoutMargin() {
        val plan = PdfLayout.plan(bare, 595f, 842f)
        assertEquals(595, plan.sheetW)
        assertEquals(842, plan.sheetH)
        assertEquals(1f, plan.scale, 0.0001f)
        assertEquals(0f, plan.offsetX, 0.0001f)
    }

    @Test fun marginGrowsTheSheetInPageMode() {
        val plan = PdfLayout.plan(bare.copy(marginMm = 10), 595f, 842f)
        val m = 10 * PdfLayout.POINTS_PER_MM
        assertEquals(Math.round(595 + 2 * m), plan.sheetW)
        assertEquals(m, plan.offsetX, 0.01f)
        assertEquals(1f, plan.scale, 0.0001f)
    }

    @Test fun textForcesAMinimumMargin() {
        val plan = PdfLayout.plan(bare.copy(footer = "Rev. {pagina}/{total}"), 595f, 842f)
        assertEquals(8 * PdfLayout.POINTS_PER_MM, plan.margin, 0.01f)
        val noText = PdfLayout.plan(bare, 595f, 842f)
        assertEquals(0f, noText.margin, 0.0001f)
    }

    @Test fun a3LandscapePageFitsOnA4Landscape() {
        val options = bare.copy(paperSize = "A4", marginMm = 10)
        val plan = PdfLayout.plan(options, 1191f, 842f)
        assertEquals(842, plan.sheetW)
        assertEquals(595, plan.sheetH)
        assertTrue(plan.scale < 1f)
        val usedW = 1191f * plan.scale
        val usedH = 842f * plan.scale
        val m = plan.margin
        assertTrue(plan.offsetX >= m - 0.01f && plan.offsetX + usedW <= 842f - m + 0.01f)
        assertTrue(plan.offsetY >= m - 0.01f && plan.offsetY + usedH <= 595f - m + 0.01f)
        assertEquals(plan.offsetX, 842f - usedW - plan.offsetX, 0.01f)
    }

    @Test fun forcedOrientationOverridesThePage() {
        val portrait = PdfLayout.plan(bare.copy(paperSize = "A4", orientation = PdfOrientation.PORTRAIT), 842f, 595f)
        assertEquals(595, portrait.sheetW)
        assertEquals(842, portrait.sheetH)
        val landscape = PdfLayout.plan(bare.copy(paperSize = "A4", orientation = PdfOrientation.LANDSCAPE), 595f, 842f)
        assertEquals(842, landscape.sheetW)
    }

    @Test fun smallPageIsEnlargedToFillTheSheet() {
        val plan = PdfLayout.plan(bare.copy(paperSize = "A4"), 420f, 595f)
        assertEquals(842f / 595f, plan.scale, 0.001f)
        assertEquals(0f, plan.offsetX, 0.5f)
    }

    @Test fun marginIsClamped() {
        val plan = PdfLayout.plan(bare.copy(marginMm = 500), 595f, 842f)
        assertEquals(40 * PdfLayout.POINTS_PER_MM, plan.margin, 0.01f)
    }

    @Test fun safeFileName() {
        assertEquals("Relatório 2026", PdfLayout.safeFileName("Relatório 2026"))
        assertEquals("a b c", PdfLayout.safeFileName("a/b\\c"))
        assertEquals("NextDesk", PdfLayout.safeFileName("???"))
        assertEquals("NextDesk", PdfLayout.safeFileName(".."))
        assertEquals(60, PdfLayout.safeFileName("x".repeat(100)).length)
    }

    @Test fun imageSampleSize() {
        assertEquals(1, PdfLayout.sampleFor(2000, 1500))
        assertEquals(2, PdfLayout.sampleFor(2000, 900))
        assertEquals(4, PdfLayout.sampleFor(2000, 400))
        // alvo mínimo de 64 px: 300 -> 75 px (fator 4), nunca abaixo disso
        assertEquals(4, PdfLayout.sampleFor(300, 10))
        assertEquals(1, PdfLayout.sampleFor(100, 10))
    }
}
