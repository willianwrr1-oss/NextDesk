package com.nextdesk.app.domain

/** Regra de negócio pura (sem Android): saudação conforme a hora do dia. */
fun greetingFor(hourOfDay: Int): String = when (hourOfDay) {
    in 5..11 -> "Bom dia"
    in 12..17 -> "Boa tarde"
    else -> "Boa noite"
}
