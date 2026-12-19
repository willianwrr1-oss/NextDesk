package com.nextdesk.app.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter

/**
 * Formato de data e primeiro dia da semana escolhidos nas Configurações. São estados do Compose:
 * quem lê dentro de uma tela é redesenhado sozinho quando a pessoa muda a opção.
 */
object AppFormats {
    const val DEFAULT_DATE = "dd/MM/yyyy"

    var datePattern by mutableStateOf(DEFAULT_DATE)
    var firstDay by mutableStateOf(DayOfWeek.SUNDAY)

    fun date(): DateTimeFormatter = DateTimeFormatter.ofPattern(datePattern)
    fun dateTime(): DateTimeFormatter = DateTimeFormatter.ofPattern("$datePattern HH:mm")
}
