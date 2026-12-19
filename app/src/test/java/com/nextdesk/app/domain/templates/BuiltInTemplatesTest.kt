package com.nextdesk.app.domain.templates

import com.nextdesk.app.domain.ElementCodec
import com.nextdesk.app.domain.TableElement
import com.nextdesk.app.domain.fixedBox
import com.nextdesk.app.domain.pageSizePoints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInTemplatesTest {
    private val priority = listOf(
        "sipoc", "turtle", "fmea", "control_plan", "a3", "apqp", "ppap",
        "work_instruction", "process_sheet", "kpi_dashboard", "gantt", "risk_matrix",
        "oee", "pcp", "audit_process", "audit_product", "d8", "five_whys", "ishikawa", "rnc",
    )

    @Test fun keysAreUniqueAndPriorityTemplatesExist() {
        val keys = BuiltInTemplates.all.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        priority.forEach { assertNotNull("falta $it", BuiltInTemplates.byKey(it)) }
    }

    @Test fun everyElementFitsInsideThePage() {
        BuiltInTemplates.all.forEach { def ->
            val page = def.build()
            val (w, h) = pageSizePoints(page.paperSize, page.landscape)
            page.elements.forEach { e ->
                val box = e.fixedBox() ?: return@forEach
                assertTrue("${def.key}: esquerda/topo", box.l >= 0f && box.t >= 0f)
                assertTrue("${def.key}: direita ${box.l + box.w} > $w", box.l + box.w <= w + 0.5f)
                assertTrue("${def.key}: embaixo ${box.t + box.h} > $h", box.t + box.h <= h + 0.5f)
            }
        }
    }

    @Test fun tablesHaveConsistentCells() {
        BuiltInTemplates.all.forEach { def ->
            def.build().elements.filterIsInstance<TableElement>().forEach { t ->
                assertEquals("${def.key}: células", t.rows * t.columns, t.cells.size)
            }
        }
    }

    @Test fun structuresSurviveJsonRoundTrip() {
        BuiltInTemplates.all.forEach { def ->
            val original = def.build().toStructure()
            val back = TemplateJson.decode(TemplateJson.encode(original))
            assertNotNull(def.key, back)
            assertEquals(original.rows.size, back!!.rows.size)
            assertEquals(original.paperSize, back.paperSize)
            assertEquals(original.landscape, back.landscape)
            back.rows.forEachIndexed { i, row ->
                assertEquals(original.rows[i].type, row.type)
                assertNotNull("${def.key} linha $i", ElementCodec.fromEntity(row, i.toLong()))
            }
        }
    }

    @Test fun sharedFormatIsRecognised() {
        val s = BuiltInTemplates.byKey("sipoc")!!.build().toStructure()
        val shared = TemplateJson.decodeShared(TemplateJson.encodeShared("Meu SIPOC", "MEUS", s))
        assertEquals("Meu SIPOC", shared?.name)
        assertEquals(s.rows.size, shared?.structure?.rows?.size)
        assertNull(TemplateJson.decodeShared("{\"nome\":1}"))
        assertNull(TemplateJson.decodeShared("isto não é json"))
    }

    @Test fun riskMatrixHasTwentyFiveCells() {
        val shapes = BuiltInTemplates.byKey("risk_matrix")!!.build().elements
            .filterIsInstance<com.nextdesk.app.domain.ShapeElement>().filter { it.fill != 0 }
        assertEquals(25, shapes.size)
    }
}
