package com.nextdesk.app.domain

/** Tamanho da página em pontos (1/72 de polegada), em retrato. */
fun pageSizePoints(paperSize: String, landscape: Boolean): Pair<Float, Float> {
    val (w, h) = when (paperSize) {
        "A3" -> 842f to 1191f
        "A5" -> 420f to 595f
        "LETTER" -> 612f to 792f
        else -> 595f to 842f
    }
    return if (landscape) h to w else w to h
}
