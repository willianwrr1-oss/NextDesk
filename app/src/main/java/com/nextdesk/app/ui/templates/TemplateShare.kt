package com.nextdesk.app.ui.templates

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** Compartilha o template como arquivo .nextdesk-template.json pela folha de compartilhamento do Android. */
fun shareTemplateFile(context: Context, name: String, json: String) {
    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
    val safe = name.replace(Regex("[^\\p{L}\\p{N} ._-]"), "").trim().ifEmpty { "template" }
    val file = File(dir, "$safe.nextdesk-template.json")
    file.writeText(json)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, null))
}
