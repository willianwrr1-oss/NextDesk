package com.nextdesk.app.core.storage

/** 1536 -> "1,5 KB". */
fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB")
    var value = bytes / 1024.0
    var i = 0
    while (value >= 1024 && i < units.lastIndex) { value /= 1024; i++ }
    return String.format(java.util.Locale("pt", "BR"), "%.1f %s", value, units[i])
}
