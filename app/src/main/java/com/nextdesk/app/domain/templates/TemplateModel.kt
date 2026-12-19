package com.nextdesk.app.domain.templates

import com.nextdesk.app.database.entity.PageElement
import com.nextdesk.app.domain.EditorElement
import com.nextdesk.app.domain.ElementCodec
import org.json.JSONArray
import org.json.JSONObject

enum class TemplateGroup(val key: String, val label: String) {
    BASICAS("BASICAS", "Páginas básicas"),
    QUALIDADE("QUALIDADE", "Gestão da qualidade"),
    INDUSTRIAL("INDUSTRIAL", "Gestão industrial"),
    ESTRATEGICA("ESTRATEGICA", "Gestão estratégica"),
    PROJETOS("PROJETOS", "Gestão de projetos"),
    MEUS("MEUS", "Meus templates");

    companion object {
        fun fromKey(key: String): TemplateGroup = entries.firstOrNull { it.key == key } ?: MEUS
    }
}

/** Página pronta, ainda com elementos do editor. */
class TemplatePage(
    val paperSize: String,
    val landscape: Boolean,
    val background: String,
    val elements: List<EditorElement>,
) {
    fun toStructure(): TemplateStructure = TemplateStructure(
        paperSize, landscape, background,
        elements.mapIndexed { i, e -> ElementCodec.toEntity(e, 0, i) },
    )
}

/** Forma gravada: o que vira uma página quando o template é usado. */
data class TemplateStructure(
    val paperSize: String,
    val landscape: Boolean,
    val background: String,
    val rows: List<PageElement>,
)

data class SharedTemplate(val name: String, val group: String, val structure: TemplateStructure)

object TemplateJson {
    private const val FORMAT = "nextdesk-template"

    fun encode(s: TemplateStructure): String = structureToJson(s).toString()

    fun decode(json: String): TemplateStructure? = runCatching { structureFromJson(JSONObject(json)) }.getOrNull()

    fun encodeShared(name: String, group: String, s: TemplateStructure): String = JSONObject().apply {
        put("format", FORMAT); put("name", name); put("group", group); put("structure", structureToJson(s))
    }.toString()

    fun decodeShared(json: String): SharedTemplate? = runCatching {
        val j = JSONObject(json)
        if (j.optString("format") != FORMAT) return@runCatching null
        SharedTemplate(j.getString("name"), j.optString("group", TemplateGroup.MEUS.key), structureFromJson(j.getJSONObject("structure")))
    }.getOrNull()

    private fun structureToJson(s: TemplateStructure) = JSONObject().apply {
        put("v", 1)
        put("paper", s.paperSize); put("landscape", s.landscape); put("bg", s.background)
        put("rows", JSONArray().also { arr ->
            s.rows.forEach { r ->
                arr.put(
                    JSONObject().put("t", r.type).put("x", r.x.toDouble()).put("y", r.y.toDouble())
                        .put("w", r.width.toDouble()).put("h", r.height.toDouble()).put("p", r.payload),
                )
            }
        })
    }

    private fun structureFromJson(j: JSONObject): TemplateStructure {
        val rows = j.getJSONArray("rows")
        return TemplateStructure(
            j.getString("paper"), j.getBoolean("landscape"), j.optString("bg", "BLANK"),
            List(rows.length()) { i ->
                val r = rows.getJSONObject(i)
                PageElement(
                    pageId = 0, type = r.getString("t"), x = r.getDouble("x").toFloat(), y = r.getDouble("y").toFloat(),
                    width = r.getDouble("w").toFloat(), height = r.getDouble("h").toFloat(), zIndex = i, payload = r.getString("p"),
                )
            },
        )
    }
}
