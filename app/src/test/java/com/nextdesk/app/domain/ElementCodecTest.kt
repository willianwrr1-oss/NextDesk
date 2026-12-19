package com.nextdesk.app.domain

import com.nextdesk.app.database.entity.PageElement
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ElementCodecTest {
    private fun roundTrip(e: EditorElement): EditorElement? =
        ElementCodec.fromEntity(ElementCodec.toEntity(e, 7, 0), e.id)

    @Test fun strokeRoundTrip() {
        val stroke = StrokeElement(1, floatArrayOf(10f, 20.5f, 30f, 40f), 0xFF112233.toInt(), 2.5f, true)
        val back = roundTrip(stroke) as StrokeElement
        assertArrayEquals(stroke.points, back.points, 0.01f)
        assertEquals(2.5f, back.width, 0.001f)
        assertTrue(back.highlighter)
    }

    @Test fun textRoundTrip() {
        val text = TextElement(1, 50f, 60f, "Ata da reunião\nlinha 2", 18f, 0xFF2F4BD0.toInt())
        assertEquals(text, roundTrip(text))
    }

    @Test fun shapeRoundTrip() {
        val line = ShapeElement(2, ShapeKind.ARROW, 10f, 20f, -50f, 30f, 0xFF000000.toInt(), 0, 2f)
        assertEquals(line, roundTrip(line))
    }

    @Test fun imageRoundTrip() {
        val img = ImageElement(3, "abc.jpg", 5f, 6f, 200f, 100f)
        assertEquals(img, roundTrip(img))
    }

    @Test fun tableRoundTrip() {
        val table = newTable(4, 30f, 40f, 3, 2).let { it.copy(cells = it.cells.mapIndexed { i, _ -> "c$i" }) }
        val back = roundTrip(table) as TableElement
        assertEquals(3, back.rows)
        assertEquals(2, back.columns)
        assertEquals("c3", back.cell(1, 1))
    }

    @Test fun checklistRoundTrip() {
        val c = ChecklistElement(5, 1f, 2f, 220f, listOf(ChecklistItem("Item A", true), ChecklistItem("Item B", false)), 14f, 0xFF111827.toInt())
        assertEquals(c, roundTrip(c))
    }

    @Test fun signatureRoundTrip() {
        val s = SignatureElement(6, 1f, 2f, 160f, 60f, listOf(floatArrayOf(0.1f, 0.2f, 0.5f, 0.6f)), 0xFF111827.toInt())
        val back = roundTrip(s) as SignatureElement
        assertEquals(1, back.strokes.size)
        assertArrayEquals(s.strokes[0], back.strokes[0], 0.01f)
    }

    @Test fun dateAndHeaderRoundTrip() {
        val d = DateElement(7, 1f, 2f, 1_766_000_000_000L, "Data:", 12f, 0xFF111827.toInt())
        assertEquals(d, roundTrip(d))
        val h = HeaderFooterElement(8, HeaderFooterKind.FOOTER, "Página {pagina} de {total}", 10f, 0xFF475569.toInt())
        assertEquals(h, roundTrip(h))
    }

    @Test fun unknownTypeIsIgnored() {
        assertNull(ElementCodec.fromEntity(PageElement(pageId = 1, type = "FUTURO", payload = "{}"), 1))
    }

    @Test fun headerTokens() {
        assertEquals("Página 2 de 5 - 18/12/2026", resolveHeaderFooter("Página {pagina} de {total} - {data}", 2, 5, "18/12/2026"))
    }

    @Test fun resizeImageKeepsAspect() {
        val img = ImageElement(1, "a.jpg", 0f, 0f, 200f, 100f)
        val r = resized(img, ElementBox(0f, 0f, 200f, 100f), 100f, 999f) as ImageElement
        assertEquals(100f, r.w, 0.001f)
        assertEquals(50f, r.h, 0.001f)
    }

    @Test fun resizeTableScalesColumns() {
        val t = newTable(1, 0f, 0f, 2, 2, width = 200f)
        val r = resized(t, ElementBox(0f, 0f, 200f, 56f), 400f, 112f) as TableElement
        assertEquals(400f, r.colWidths.sum(), 0.01f)
        assertEquals(112f, r.rowHeights.sum(), 0.01f)
    }

    @Test fun translateShape() {
        val s = ShapeElement(1, ShapeKind.RECT, 10f, 10f, 20f, 20f, 0, 0, 1f)
        assertEquals(15f, (translated(s, 5f, 0f) as ShapeElement).x, 0.001f)
    }

    @Test fun dateFormat() {
        assertEquals("18/12/2026", formatDateBr(1_797_552_000_000L))
        assertEquals("Data: 18/12/2026", DateElement(1, 0f, 0f, 1_797_552_000_000L, "Data:", 12f, 0).displayText())
    }

    @Test fun withIdKeepsContent() {
        val t = TextElement(1, 1f, 2f, "x", 10f, 0)
        assertEquals(9L, t.withId(9).id)
        val s = StrokeElement(1, floatArrayOf(1f, 2f), 0, 1f, false)
        assertEquals(9L, s.withId(9).id)
    }

    @Test fun makeShapeNormalizesRect() {
        val r = makeShape(1, ShapeKind.RECT, 100f, 80f, 40f, 20f, 0xFF000000.toInt(), true, 2f)
        assertEquals(40f, r.x, 0.001f)
        assertEquals(20f, r.y, 0.001f)
        assertEquals(60f, r.w, 0.001f)
        assertEquals(60f, r.h, 0.001f)
        assertTrue(r.fill != 0)
    }

    @Test fun makeShapeKeepsLineDirection() {
        val l = makeShape(1, ShapeKind.ARROW, 100f, 80f, 40f, 20f, 0xFF000000.toInt(), true, 2f)
        assertEquals(-60f, l.w, 0.001f)
        assertEquals(0, l.fill)
    }

    @Test fun a4Sizes() {
        assertEquals(595f to 842f, pageSizePoints("A4", false))
        assertEquals(842f to 595f, pageSizePoints("A4", true))
    }
}
